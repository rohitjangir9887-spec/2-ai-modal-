package com.phoneuse.agent

import com.phoneuse.model.InputItem
import com.phoneuse.screen.ScreenSnapshot
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JuliToolEvaluationTest {
    @Test
    fun offlineCorpusRunsThroughRegisteredToolDispatch() = runTest {
        val device = FakeDeviceController(listOf(ScreenSnapshot("com.example", 1080, 2400, emptyList())))
        val gate = FakeUserGate()
        val executor = ToolExecutor(device, gate)
        val cases = requireNotNull(javaClass.getResourceAsStream("/juli/tools.jsonl"))
            .bufferedReader(Charsets.UTF_8).use { it.readLines() }
        val ids = mutableSetOf<String>()
        for (line in cases) {
            val case = Json.parseToJsonElement(line).jsonObject
            val id = case.requireStr("id")
            assertTrue("Duplicate: $id", ids.add(id))
            val name = case.requireStr("tool")
            assertTrue("Outside background scope: $name", BackgroundMode.permits(name))
            val call = InputItem.FunctionCall(id, name, case.getValue("args").toString())
            val output = executor.execute(call, null).output
            val actual = Json.parseToJsonElement(output).jsonObject.getValue(case.requireStr("field")).jsonPrimitive.content
            assertEquals(id, case.requireStr("expected"), actual)
        }
        assertEquals(500, ids.size)
        assertTrue(device.calls.isEmpty())
        assertTrue(gate.confirms.isEmpty())
    }

    @Test
    fun malformedCsvIsRejectedAndFormulasRemainText() = runTest {
        val device = FakeDeviceController(listOf(ScreenSnapshot("com.example", 1080, 2400, emptyList())))
        val executor = ToolExecutor(device, FakeUserGate())
        val malformed = executor.execute(InputItem.FunctionCall("bad", "csv_inspect", """{"text":"a,b\na"}"""), null)
        assertTrue(malformed.output.startsWith("ERROR:"))
        val plain = executor.execute(InputItem.FunctionCall("formula", "csv_inspect", """{"text":"value\n=2+2"}"""), null)
        assertTrue(plain.output.contains("=2+2"))
    }
}
