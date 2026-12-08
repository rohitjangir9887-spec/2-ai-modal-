package com.phoneuse.agent

import com.phoneuse.model.InputItem
import com.phoneuse.screen.ScreenSnapshot
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AskAndFinishToolTest {
    private fun call(name: String, args: String) = InputItem.FunctionCall("c1", name, args)
    private val gate = FakeUserGate()
    private val ex = ToolExecutor(FakeDeviceController(listOf(ScreenSnapshot("com.app", 1080, 2400, emptyList()))), gate)

    @Test fun finishCarriesStayInApp() = runTest {
        assertTrue(ex.execute(call("finish", """{"summary":"재생 중","stay_in_app":true}"""), null).stayInApp)
        assertFalse(ex.execute(call("finish", """{"summary":"보냈어요"}"""), null).stayInApp)
    }

    @Test fun askWithFewerThanTwoOptionsStillShowsTheCard() = runTest {
        gate.askResult = "내일"
        val r = ex.execute(call("ask_user", """{"question":"언제요?","options":["내일"]}"""), null)
        assertEquals("User answered: 내일", r.output)
        val r2 = ex.execute(call("ask_user", """{"question":"이름?"}"""), null)
        assertEquals("User answered: 내일", r2.output)
        assertEquals(listOf("언제요?" to listOf("내일"), "이름?" to emptyList<String>()), gate.asks)
    }

    @Test fun developerModeSuppressesDuplicateClarificationButNotNewInstructions() = runTest {
        val developerGate = FakeUserGate().apply { askResult = "Tomorrow" }
        val developer = ToolExecutor(
            FakeDeviceController(listOf(ScreenSnapshot("com.app", 1080, 2400, emptyList()))),
            developerGate,
            developerMode = true,
        )
        val question = call("ask_user", """{"question":"When?","options":["Today","Tomorrow"]}""")
        developer.userSaid("Create a reminder")
        assertEquals("User answered: Tomorrow", developer.execute(question, null).output)
        val repeated = developer.execute(question, null).output
        assertTrue(repeated.startsWith("ERROR:"))
        assertFalse(repeated.startsWith("User answered:"))
        assertEquals(1, developerGate.asks.size)
        developer.userSaid("Actually change the date")
        assertEquals("User answered: Tomorrow", developer.execute(question, null).output)
        assertEquals(2, developerGate.asks.size)
        developer.execute(call("hand_to_user", """{"reason":"Sign in"}"""), null)
        assertEquals(listOf("Sign in"), developerGate.handoffs)
    }

    @Test fun normalModeDoesNotDeduplicateClarifications() = runTest {
        gate.askResult = "Today"
        val question = call("ask_user", """{"question":"When?","options":["Today","Tomorrow"]}""")
        repeat(2) { assertEquals("User answered: Today", ex.execute(question, null).output) }
        assertEquals(2, gate.asks.size)
    }

    @Test fun askSchemaWantsTwoToFourOptions() {
        val specs = ex.specs
        val ask = specs.first { it.name == "ask_user" }
        val options = (ask.parameters["properties"] as JsonObject)["options"] as JsonObject
        assertEquals(JsonPrimitive(2), options["minItems"])
        assertEquals(JsonPrimitive(4), options["maxItems"])
        val finish = specs.first { it.name == "finish" }
        assertTrue("stay_in_app" in (finish.parameters["properties"] as JsonObject))
    }
}
