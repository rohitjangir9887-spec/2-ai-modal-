package com.phoneuse.agent

import com.phoneuse.files.CsvPreview
import com.phoneuse.model.ToolSpec
import java.math.BigDecimal
import java.math.MathContext
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Deterministic calculations on supplied arguments. No network, permissions, shell, storage, or UI. */
internal class LocalUtilityModule : ToolModule {
    override val specs: List<ToolSpec> get() = SPECS

    // Output may include model-supplied or third-party text. Do not mark it as trusted user text.
    override suspend fun run(name: String, args: JsonObject, context: ToolContext): ToolResult = try {
        val result = when (name) {
            "calculate" -> buildJsonObject { put("result", Calculator(args.requireStr("expression")).parse().plain()) }
            "convert_units" -> {
                val value = args.decimal("value")
                val from = args.requireStr("from").lowercase()
                val to = args.requireStr("to").lowercase()
                val converted = convert(value, from, to)
                buildJsonObject { put("result", converted.plain()); put("unit", to) }
            }
            "date_math" -> {
                val start = LocalDate.parse(args.requireStr("date"))
                val end = args.str("end_date")
                val days = args.str("add_days")
                require((end == null) != (days == null)) { "provide exactly one of end_date or add_days" }
                if (end != null) buildJsonObject { put("days_between", ChronoUnit.DAYS.between(start, LocalDate.parse(end))) }
                else {
                    val delta = days!!.toLongOrNull() ?: error("add_days must be an integer")
                    require(delta in -365000L..365000L) { "add_days out of range" }
                    val date = start.plusDays(delta)
                    buildJsonObject { put("date", date.toString()); put("weekday", date.dayOfWeek.name) }
                }
            }
            "timezone_convert" -> {
                val time = LocalDateTime.parse(args.requireStr("local_time"))
                val from = ZoneId.of(args.requireStr("from_zone"))
                val to = ZoneId.of(args.requireStr("to_zone"))
                val offsets = from.rules.getValidOffsets(time)
                require(offsets.size == 1) { "nonexistent or ambiguous local time; provide an unambiguous time" }
                val converted = time.atOffset(offsets.single()).atZoneSameInstant(to)
                buildJsonObject {
                    put("local_time", converted.toLocalDateTime().toString())
                    put("zone", to.id)
                    put("offset", converted.offset.toString())
                }
            }
            "text_stats" -> {
                val text = args.boundedText()
                val words = Regex("[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N}_'’-]*").findAll(text).count()
                buildJsonObject {
                    put("characters", text.codePointCount(0, text.length))
                    put("words", words)
                    put("lines", if (text.isEmpty()) 0 else text.lineSequence().count())
                    put("utf8_bytes", text.toByteArray(Charsets.UTF_8).size)
                }
            }
            "json_check" -> {
                val text = args.boundedText()
                checkJsonDepth(text)
                val value = Json.parseToJsonElement(text)
                require(strictPrimitives(value))
                val pretty = prettyJson.encodeToString(JsonElement.serializer(), value)
                buildJsonObject {
                    put("valid", true)
                    if (pretty.length <= MAX_TEXT) put("formatted", pretty)
                    else put("note", "Valid JSON; formatted output is too long")
                }
            }
            "csv_inspect" -> {
                val csv = CsvPreview.parse(args.boundedText())
                buildJsonObject {
                    put("rows", csv.rows)
                    put("columns", csv.columns)
                    put("sample", JsonArray(csv.sample.map { row -> JsonArray(row.map(::JsonPrimitive)) }))
                }
            }
            "sha256_text" -> {
                val hash = MessageDigest.getInstance("SHA-256")
                    .digest(args.boundedText().toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it) }
                buildJsonObject { put("sha256", hash) }
            }
            "clean_lines" -> {
                val lines = args.boundedText().lineSequence().map(String::trim).filter(String::isNotEmpty).distinct().toList()
                val sorted = if (args.bool("sort") == true) lines.sorted() else lines
                buildJsonObject { put("count", sorted.size); put("text", sorted.joinToString("\n")) }
            }
            "number_stats" -> {
                val items = args["values"] as? JsonArray ?: error("values must be an array")
                require(items.size in 1..256) { "1 to 256 values required" }
                val values = items.map {
                    val raw = (it as? JsonPrimitive)?.content ?: error("numeric values required")
                    readNumber(raw)
                }.sorted()
                val total = values.fold(BigDecimal.ZERO) { a, b -> a.add(b, MC) }
                val mid = values.size / 2
                val median = if (values.size % 2 == 1) values[mid] else values[mid-1].add(values[mid], MC).divide(BigDecimal(2), MC)
                buildJsonObject {
                    put("count", values.size); put("sum", total.plain())
                    put("mean", total.divide(BigDecimal(values.size), MC).plain())
                    put("median", median.plain()); put("min", values.first().plain()); put("max", values.last().plain())
                }
            }
            else -> error("unknown utility")
        }
        ToolResult(result.toString(), null, null, null)
    } catch (_: IllegalArgumentException) {
        // Parser/format exceptions may include the input; never echo it into diagnostics.
        ToolResult("ERROR: invalid or out-of-range utility arguments; check the tool schema", null, null, null)
    } catch (_: ArithmeticException) {
        ToolResult("ERROR: invalid calculation (division by zero or numeric range)", null, null, null)
    } catch (_: java.time.DateTimeException) {
        ToolResult("ERROR: invalid date, time or time zone", null, null, null)
    } catch (_: IllegalStateException) {
        ToolResult("ERROR: invalid utility arguments; check the tool schema", null, null, null)
    }

    private class Calculator(private val text: String) {
        private var index = 0
        init { require(text.length in 1..256) }
        fun parse(): BigDecimal {
            val result = sum(0)
            skip()
            require(index == text.length)
            return result
        }
        private fun skip() { while (index < text.length && text[index].isWhitespace()) index++ }
        private fun take(c: Char): Boolean {
            skip()
            if (text.getOrNull(index) != c) return false
            index++
            return true
        }
        private fun sum(depth: Int): BigDecimal {
            var value = product(depth)
            while (true) value = when {
                take('+') -> value.add(product(depth), MC)
                take('-') -> value.subtract(product(depth), MC)
                else -> return value
            }
        }
        private fun product(depth: Int): BigDecimal {
            var value = factor(depth)
            while (true) value = when {
                take('*') -> value.multiply(factor(depth), MC)
                take('/') -> value.divide(factor(depth), MC)
                else -> return value
            }
        }
        private fun factor(depth: Int): BigDecimal {
            require(depth < 32)
            return when {
                take('+') -> factor(depth + 1)
                take('-') -> factor(depth + 1).negate(MC)
                take('(') -> sum(depth + 1).also { require(take(')')) }
                else -> {
                    skip()
                    val start = index
                    while (text.getOrNull(index)?.let { it in '0'..'9' || it == '.' } == true) index++
                    require(index > start)
                    readDecimal(text.substring(start, index))
                }
            }
        }
    }

    companion object {
        private const val MAX_TEXT = 12000
        private val MC = MathContext.DECIMAL128
        private val prettyJson = Json { prettyPrint = true }
        private val DECIMAL = Regex("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)")
        private val JSON_NUMBER = Regex("-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?")
        private fun strictPrimitives(value: JsonElement): Boolean = when (value) {
            is JsonObject -> value.values.all(::strictPrimitives)
            is JsonArray -> value.all(::strictPrimitives)
            is JsonPrimitive -> value.isString || value.content in setOf("true", "false", "null") || JSON_NUMBER.matches(value.content)
        }
        private fun readDecimal(text: String): BigDecimal {
            require(text.length in 1..80 && DECIMAL.matches(text))
            return BigDecimal(text, MC)
        }
        private fun BigDecimal.plain(): String {
            val result = stripTrailingZeros()
            require(result.precision() <= 34 && result.scale() in -500..500)
            return result.toPlainString()
        }
        private fun JsonObject.decimal(key: String) = readNumber(requireStr(key))
        private fun readNumber(text: String): BigDecimal {
            require(text.length in 1..80 && (DECIMAL.matches(text) || JSON_NUMBER.matches(text)))
            val value = BigDecimal(text, MC)
            require(value.scale() in -200..200)
            return value
        }
        private fun JsonObject.boundedText() = requireStr("text").also { require(it.length <= MAX_TEXT) }

        private data class UnitDef(val dimension: String, val factor: BigDecimal)
        private val units = buildMap<String, UnitDef> {
            fun add(d: String, vararg entries: Pair<String, String>) {
                entries.forEach { (name, factor) -> put(name, UnitDef(d, BigDecimal(factor))) }
            }
            add("length", "mm" to ".001", "cm" to ".01", "m" to "1", "km" to "1000", "in" to ".0254", "ft" to ".3048", "yd" to ".9144", "mi" to "1609.344")
            add("area", "m2" to "1", "ft2" to ".09290304", "ha" to "10000", "acre" to "4046.8564224", "km2" to "1000000")
            add("mass", "mg" to ".000001", "g" to ".001", "kg" to "1", "tonne" to "1000", "lb" to ".45359237", "quintal" to "100")
            add("volume", "ml" to ".001", "l" to "1", "m3" to "1000", "us_gal" to "3.785411784")
            add("time", "s" to "1", "min" to "60", "h" to "3600", "day" to "86400")
        }
        private fun convert(value: BigDecimal, from: String, to: String): BigDecimal {
            if (from in listOf("c", "f", "k") && to in listOf("c", "f", "k")) {
                val c = when (from) {
                    "f" -> value.subtract(BigDecimal(32), MC).multiply(BigDecimal(5), MC).divide(BigDecimal(9), MC)
                    "k" -> value.subtract(BigDecimal("273.15"), MC)
                    else -> value
                }
                require(c >= BigDecimal("-273.15"))
                return when (to) {
                    "f" -> c.multiply(BigDecimal(9), MC).divide(BigDecimal(5), MC).add(BigDecimal(32), MC)
                    "k" -> c.add(BigDecimal("273.15"), MC)
                    else -> c
                }
            }
            val a = units[from] ?: error("unknown unit")
            val b = units[to] ?: error("unknown unit")
            require(a.dimension == b.dimension)
            return value.multiply(a.factor, MC).divide(b.factor, MC)
        }

        // Bound nesting before the JSON parser sees adversarial or accidentally enormous input.
        private fun checkJsonDepth(text: String) {
            var depth = 0
            var quoted = false
            var escaped = false
            for (c in text) {
                if (quoted) {
                    if (escaped) escaped = false
                    else if (c == '\\') escaped = true
                    else if (c == '"') quoted = false
                } else when (c) {
                    '"' -> quoted = true
                    '{', '[' -> { depth++; require(depth <= 32) }
                    '}', ']' -> { depth--; require(depth >= 0) }
                }
            }
            require(depth == 0 && !quoted)
        }

        private fun spec(name: String, description: String, vararg props: Pair<String, JsonObject>, required: List<String> = props.map { it.first }) =
            ToolSpec(name, description, schema(required, props.toMap()))
        private val text = prop("string", "Text supplied for this operation; at most 12000 characters. Do not include credentials or secrets.")
        private val unit = enumProp("Unit symbol; c/f/k for temperature.", units.keys.toList() + listOf("c", "f", "k"))
        val SPECS = listOf(
            spec("calculate", "Evaluate decimal arithmetic locally. Operators + - * / and parentheses; no code execution.", "expression" to prop("string", "Arithmetic expression, max 256 characters.")),
            spec("convert_units", "Convert compatible physical units, including acres, hectares, quintals, and temperatures.", "value" to num(), "from" to unit, "to" to unit),
            spec("date_math", "Add calendar days or calculate days between two ISO dates.", "date" to str("YYYY-MM-DD"), "end_date" to str("YYYY-MM-DD"), "add_days" to prop("integer", "Signed number of calendar days"), required = listOf("date")),
            spec("timezone_convert", "Convert an unambiguous local date-time between IANA time zones.", "local_time" to str("ISO local date-time"), "from_zone" to str("IANA zone, e.g. Asia/Kolkata"), "to_zone" to str("IANA zone, e.g. UTC")),
            spec("text_stats", "Count Unicode characters, words, lines and UTF-8 bytes.", "text" to text),
            spec("json_check", "Validate and pretty-print supplied JSON locally.", "text" to text),
            spec("csv_inspect", "Inspect supplied CSV with consistent columns, counting all rows including the header and previewing up to five rows. Formula fields are plain text.", "text" to text),
            spec("sha256_text", "Compute SHA-256 digest of supplied non-secret UTF-8 text.", "text" to text),
            spec("clean_lines", "Trim lines, drop empty lines and exact duplicates; optionally sort.", "text" to text, "sort" to prop("boolean", "Sort alphabetically"), required = listOf("text")),
            spec("number_stats", "Calculate count, sum, mean, median, minimum and maximum of a list of 1-256 decimal numbers.", "values" to arr(num())),
        )
        val NAMES = SPECS.map { it.name }.toSet()
    }
}
