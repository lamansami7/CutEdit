package com.cutedit.app.data.export

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportErrorMessagesTest {

    @Test
    fun `file not found tells the user to re-import`() {
        val message = ExportErrorMessages.forCode(ExportErrorMessages.CODE_IO_FILE_NOT_FOUND)

        assertTrue(message.contains("missing", ignoreCase = true))
        assertTrue(message.contains("re-import", ignoreCase = true))
    }

    @Test
    fun `encoder failures suggest 720p or 30fps`() {
        val message = ExportErrorMessages.forCode(ExportErrorMessages.CODE_ENCODER_INIT_FAILED)

        assertTrue(message.contains("encoder", ignoreCase = true))
        assertTrue(message.contains("720p"))
        assertTrue(message.contains("30 fps"))
    }

    @Test
    fun `unknown codes never expose a blank message`() {
        val message = ExportErrorMessages.forCode(987_654)

        assertTrue(message.isNotBlank())
        assertTrue(message.contains("export", ignoreCase = true))
    }

    @Test
    fun `details are bounded and appended`() {
        val message = ExportErrorMessages.forCode(
            ExportErrorMessages.CODE_DECODING_FAILED,
            "x".repeat(500),
        )

        assertTrue(message.contains("Details:"))
        assertTrue(message.length < 400)
    }

    @Test
    fun `code 1000 is described without raw exception text`() {
        val message = ExportErrorMessages.forCode(ExportErrorMessages.CODE_UNSPECIFIED)

        assertFalse(message.contains("ExportException"))
        assertTrue(message.contains("device", ignoreCase = true))
    }
}
