package com.phoneuse.files

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.*
import org.junit.Test

class ZipPreviewTest {
    @Test fun boundedReadOnlyPreview() {
        val file = File.createTempFile("preview-", ".zip")
        try {
            ZipOutputStream(file.outputStream()).use { zip ->
                for ((name, text) in listOf("src/main.py" to "print('hello')", "large.txt" to "x".repeat(10000), "secret.txt" to "private-value", "../outside.txt" to "text")) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(text.toByteArray())
                    zip.closeEntry()
                }
            }
            val preview = ZipPreview.read(file, 8000)
            assertTrue(preview.contains("print('hello')"))
            assertTrue(preview.contains("Preview truncated"))
            assertFalse(preview.contains("private-value"))
            assertTrue(preview.contains("Unsafe archive path omitted"))
            assertFalse(preview.contains("outside.txt"))
            assertTrue(preview.length <= 8000)
        } finally {
            file.delete()
        }
    }
}
