package com.phoneuse.agent

import com.phoneuse.model.InputItem
import com.phoneuse.screen.ScreenSnapshot
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test

class LocalUtilityModuleTest {
    private val device = FakeDeviceController(listOf(ScreenSnapshot("com.app", 1080, 2400, emptyList())))
    private val gate = FakeUserGate()
    private val executor = ToolExecutor(device, gate)
    private suspend fun run(name: String, args: String) =
        executor.execute(InputItem.FunctionCall("utility", name, args), null).output
    private suspend fun field(name: String, args: String, key: String) =
        Json.parseToJsonElement(run(name, args)).jsonObject.getValue(key).jsonPrimitive.content

    @Test fun arithmeticIsDeterministicAndNeverExecutesCode() = runTest {
        assertEquals("17.5", field("calculate", """{"expression":"(5+2)*2.5"}""", "result"))
        assertEquals("0.3", field("calculate", """{"expression":"0.1+0.2"}""", "result"))
        assertEquals("-7", field("calculate", """{"expression":"-(1+2*3)"}""", "result"))
        for (expr in listOf("1/0", "1+evil()", "1 2", "(".repeat(40) + "1" + ")".repeat(40))) {
            assertTrue(run("calculate", """{"expression":"$expr"}""").startsWith("ERROR:"))
        }
        assertTrue(device.calls.isEmpty())
        assertTrue(gate.confirms.isEmpty())
    }

    @Test fun agricultureAndTemperatureConversions() = runTest {
        assertEquals("4046.8564224", field("convert_units", """{"value":1,"from":"acre","to":"m2"}""", "result"))
        assertEquals("100", field("convert_units", """{"value":1,"from":"quintal","to":"kg"}""", "result"))
        assertEquals("0", field("convert_units", """{"value":32,"from":"f","to":"c"}""", "result"))
        assertTrue(run("convert_units", """{"value":1,"from":"m","to":"kg"}""").startsWith("ERROR:"))
    }

    @Test fun datesAndTimezonesHandleLeapYearAndDst() = runTest {
        assertEquals("2028-02-29", field("date_math", """{"date":"2028-02-28","add_days":1}""", "date"))
        assertEquals("2", field("date_math", """{"date":"2028-02-28","end_date":"2028-03-01"}""", "days_between"))
        assertEquals("2026-12-08T02:30", field("timezone_convert", """{"local_time":"2026-12-08T08:00","from_zone":"Asia/Kolkata","to_zone":"UTC"}""", "local_time"))
        assertTrue(run("timezone_convert", """{"local_time":"2026-11-01T01:30","from_zone":"America/New_York","to_zone":"UTC"}""").startsWith("ERROR:"))
    }

    @Test fun textJsonAndHashTools() = runTest {
        assertEquals("2", field("text_stats", """{"text":"Hello दुनिया"}""", "words"))
        assertEquals("1", field("text_stats", """{"text":"😀"}""", "characters"))
        assertEquals("true", field("json_check", """{"text":"{\"a\":1}"}""", "valid"))
        assertTrue(run("json_check", """{"text":"not-json"}""").startsWith("ERROR:"))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", field("sha256_text", """{"text":"abc"}""", "sha256"))
        assertEquals("a\nb", field("clean_lines", """{"text":" b\na\nb\n ","sort":true}""", "text"))
        assertTrue(run("text_stats", """{"text":"${"a".repeat(12001)}"}""").startsWith("ERROR:"))
    }

    @Test fun statisticsAndBackgroundScope() = runTest {
        assertEquals("2.5", field("number_stats", """{"values":[1,2,3,4]}""", "median"))
        assertEquals("10", field("number_stats", """{"values":[1,2,3,4]}""", "sum"))
        assertTrue(run("number_stats", """{"values":[]}""").startsWith("ERROR:"))
        assertTrue(executor.specs.map { it.name }.containsAll(LocalUtilityModule.NAMES))
        assertTrue(LocalUtilityModule.NAMES.all(BackgroundMode::permits))
        assertFalse(BackgroundMode.permits("send_sms"))
        assertTrue(device.calls.isEmpty())
    }
}
