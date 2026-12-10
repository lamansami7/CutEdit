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
    fun outlinedTextDrawsBothStrokeAndFillPixels() {
        val fill = 0xFFFFFFFF.toInt()
        val stroke = 0xFF06DFF6.toInt()
        val overlay = TextOverlay(
            id = "outline",
            text = "OUTLINE",
            startMs = 0L,
            endMs = 3_000L,
            fontSizeFraction = 0.12f,
            colorArgb = fill,
            backgroundEnabled = false,
            outlineEnabled = true,
            outlineColorArgb = stroke,
        )

        val rendered = TextBitmapRenderer.renderTight(listOf(overlay), 720, 1280)

        assertNotNull(rendered)
        val bitmap = rendered!!.bitmap
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val strokePixels = pixels.count { it == stroke }
        val fillPixels = pixels.count { it == fill }
        // Antialiasing blends the stroke edge, so also accept clearly cyan pixels.
        val cyanPixels = pixels.count { pixel ->
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            (pixel ushr 24) > 0x80 && b > 180 && g > 170 && r < 120
        }
        assertTrue(
            "stroke=$strokePixels cyan=$cyanPixels fill=$fillPixels opaque=" +
                pixels.count { (it ushr 24) > 0 },
            strokePixels > 20 || cyanPixels > 20,
        )
        assertTrue("fill pixels: $fillPixels", fillPixels > 20)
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
