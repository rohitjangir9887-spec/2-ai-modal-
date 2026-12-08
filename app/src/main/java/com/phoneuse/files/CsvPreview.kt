package com.phoneuse.files

/** Parses bounded CSV, including quoted fields, doubled quotes and embedded newlines. */
internal object CsvPreview {
    data class Result(val rows: Int, val columns: Int, val sample: List<List<String>>)

    fun parse(text: String): Result {
        val input = text.removePrefix("\uFEFF")
        if (input.isEmpty()) return Result(0, 0, emptyList())
        val sample = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val field = StringBuilder()
        var rows = 0
        var columns = 0
        var index = 0
        var quoted = false
        var closedQuote = false

        fun endField() {
            require(row.size < 128)
            row += field.toString()
            field.clear()
            closedQuote = false
        }

        fun endRow() {
            endField()
            rows++
            if (rows == 1) columns = row.size
            require(row.size == columns)
            if (sample.size < 5) sample += row.map { it.take(120) }
            row.clear()
        }

        while (index < input.length) {
            val char = input[index++]
            if (quoted) {
                if (char != '"') {
                    field.append(char)
                } else if (input.getOrNull(index) == '"') {
                    field.append('"')
                    index++
                } else {
                    quoted = false
                    closedQuote = true
                }
                continue
            }
            when (char) {
                ',' -> endField()
                '\n', '\r' -> {
                    if (char == '\r' && input.getOrNull(index) == '\n') index++
                    endRow()
                }
                '"' -> {
                    require(field.isEmpty() && !closedQuote)
                    quoted = true
                }
                else -> {
                    require(!closedQuote)
                    field.append(char)
                }
            }
        }
        require(!quoted)
        if (row.isNotEmpty() || field.isNotEmpty() || closedQuote) endRow()
        return Result(rows, columns, sample)
    }
}
