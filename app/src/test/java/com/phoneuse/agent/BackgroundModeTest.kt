package com.phoneuse.agent

import org.junit.Assert.*
import org.junit.Test

class BackgroundModeTest {
    @Test fun explicitModeAndBoundaries() {
        assertTrue(BackgroundMode.requested("Background me calendar dekho"))
        assertTrue(BackgroundMode.requested("बैकग्राउंड में बैटरी देखो"))
        assertFalse(BackgroundMode.requested("Explain background mode"))
        assertFalse(BackgroundMode.requested("background meaning"))
        assertEquals("Background: battery dekho", BackgroundMode.toggle("battery dekho"))
        assertEquals("battery dekho", BackgroundMode.toggle("Background: battery dekho"))
        assertEquals("calendar dekho", BackgroundMode.toggle("background mein calendar dekho"))
        assertTrue(BackgroundMode.permits("calendar_list"))
        assertTrue(BackgroundMode.permits("device_clock"))
        for (name in ToolExecutor.DEVICE_TOOLS + setOf("delegate", "send_sms", "trash_files", "call", "hand_to_user")) {
            assertFalse(name, BackgroundMode.permits(name))
        }
    }
}
