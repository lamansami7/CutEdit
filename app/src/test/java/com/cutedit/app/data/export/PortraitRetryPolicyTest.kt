package com.cutedit.app.data.export

import androidx.media3.transformer.ExportException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PortraitRetryPolicyTest {

    @Test
    fun `only encoder failures trigger the portrait fallback`() {
        assertTrue(shouldRetryPortrait(ExportException.ERROR_CODE_ENCODER_INIT_FAILED))
        assertTrue(shouldRetryPortrait(ExportException.ERROR_CODE_ENCODING_FAILED))
        assertTrue(shouldRetryPortrait(ExportException.ERROR_CODE_ENCODING_FORMAT_UNSUPPORTED))

        assertFalse(shouldRetryPortrait(ExportException.ERROR_CODE_MUXING_FAILED))
        assertFalse(shouldRetryPortrait(ExportException.ERROR_CODE_IO_FILE_NOT_FOUND))
        assertFalse(shouldRetryPortrait(ExportException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED))
        assertFalse(shouldRetryPortrait(null))
    }
}
