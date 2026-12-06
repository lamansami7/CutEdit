package com.cutedit.app.core.media

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cutedit.app.domain.model.TextOverlay
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TextBitmapRendererTest {

    @Test
    fun extremeLongTextAtMaximumSizeRendersWithoutCrashing() {
        val overlay = TextOverlay(
            id = "extreme",
            text = "A very long caption ".repeat(20),
            startMs = 0L,
            endMs = 3_000L,
            fontSizeFraction = 0.2f,
            backgroundEnabled = true,
            xFraction = 0.98f,
            yFraction = 0.02f,
        )

        val bitmap = TextBitmapRenderer.render(listOf(overlay), 720, 1280)

        assertNotNull(bitmap)
        assertTrue(bitmap!!.width == 720)
        assertTrue(bitmap.height == 1280)
        bitmap.recycle()
    }

    @Test
    fun tightOverlayKeepsOnlyTheCaptionPixels() {
        val overlay = TextOverlay(
            id = "short",
            text = "Short caption",
            startMs = 0L,
            endMs = 3_000L,
            fontSizeFraction = 0.05f,
            backgroundEnabled = true,
        )

        val rendered = TextBitmapRenderer.renderTight(listOf(overlay), 720, 1280)

        assertNotNull(rendered)
        assertTrue(rendered!!.bitmap.width < 720)
        assertTrue(rendered.bitmap.height < 1280)
        assertTrue(rendered.left >= 0f)
        assertTrue(rendered.top >= 0f)
        rendered.bitmap.recycle()
    }
}
