package com.cutedit.app.core.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.cutedit.app.domain.model.OverlayAlign
import com.cutedit.app.domain.model.OverlayFont
import com.cutedit.app.domain.model.TextOverlay
import kotlin.math.ceil

/** A tight text bitmap plus the frame-space coordinates where it belongs. */
data class RenderedOverlay(
    val bitmap: Bitmap,
    val left: Float,
    val top: Float,
    val frameWidth: Int,
    val frameHeight: Int,
)

/**
 * Draws text overlays into transparent ARGB bitmaps. The export pipeline uses [renderTight] so a
 * caption only retains its own pixels instead of a full 1080p frame per caption set; [render] keeps
 * the full-frame form used by geometry tests. Both paths share [prepareOne] and [draw], so preview
 * and output geometry stay identical.
 */
object TextBitmapRenderer {

    fun render(overlays: List<TextOverlay>, width: Int, height: Int): Bitmap? {
        val prepared = prepare(overlays, width, height) ?: return null
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        prepared.forEach { draw(canvas, it) }
        return bitmap
    }

    fun renderTight(overlays: List<TextOverlay>, width: Int, height: Int): RenderedOverlay? {
        val prepared = prepare(overlays, width, height) ?: return null
        val left = prepared.minOf { it.boundsLeft }.coerceAtLeast(0f)
        val top = prepared.minOf { it.boundsTop }.coerceAtLeast(0f)
        val right = prepared.maxOf { it.boundsRight }.coerceAtMost(width.toFloat())
        val bottom = prepared.maxOf { it.boundsBottom }.coerceAtMost(height.toFloat())
        val bitmapWidth = ceil(right - left).toInt().coerceAtLeast(1)
        val bitmapHeight = ceil(bottom - top).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.translate(-left, -top)
        prepared.forEach { draw(canvas, it) }
        return RenderedOverlay(
            bitmap = bitmap,
            left = left,
            top = top,
            frameWidth = width,
            frameHeight = height,
        )
    }

    private fun prepare(
        overlays: List<TextOverlay>,
        width: Int,
        height: Int,
    ): List<PreparedOverlay>? {
        val visible = overlays.filter { it.isValid }
        if (visible.isEmpty() || width <= 0 || height <= 0) return null
        return visible.map { prepareOne(it, width, height) }
    }

    private fun prepareOne(overlay: TextOverlay, width: Int, height: Int): PreparedOverlay {
        val sizePx = (overlay.fontSizeFraction.coerceIn(0.02f, 0.2f) * height).coerceAtLeast(8f)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = overlay.colorArgb
            textSize = sizePx
            typeface = typefaceFor(overlay.font)
            letterSpacing = 0.01f
            if (!overlay.backgroundEnabled) {
                setShadowLayer(sizePx * 0.10f, 0f, sizePx * 0.05f, Color.BLACK)
            }
        }
        val padding = if (overlay.backgroundEnabled) sizePx * 0.38f else 0f
        val maxWidth = (width * 0.9f - padding * 2).toInt().coerceAtLeast(40)
        val alignment = when (overlay.align) {
            OverlayAlign.START -> Layout.Alignment.ALIGN_NORMAL
            OverlayAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
            OverlayAlign.END -> Layout.Alignment.ALIGN_OPPOSITE
        }
        val text = overlay.text.take(240)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, maxWidth)
            .setAlignment(alignment)
            .setIncludePad(false)
            .setLineSpacing(0f, 1.12f)
            .setMaxLines(4)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

        // A stroke pass under the fill pass gives captions the crisp outline used on social video.
        // A background block already separates the text from the picture, so it wins.
        val outlineWidth = if (overlay.outlineEnabled && !overlay.backgroundEnabled) {
            (sizePx * 0.06f).coerceIn(1.5f, sizePx * 0.16f)
        } else {
            0f
        }
        val outlineLayout = if (outlineWidth > 0f) {
            val outlinePaint = TextPaint(paint).apply {
                style = Paint.Style.STROKE
                strokeWidth = outlineWidth
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                color = overlay.outlineColorArgb
                clearShadowLayer()
            }
            StaticLayout.Builder.obtain(text, 0, text.length, outlinePaint, maxWidth)
                .setAlignment(alignment)
                .setIncludePad(false)
                .setLineSpacing(0f, 1.12f)
                .setMaxLines(4)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
        } else {
            null
        }

        // StaticLayout width is the full wrap width. Use the real line extents so left/right/centre
        // aligned text produces the same tight block and background as the Compose preview.
        var minLineLeft = Float.MAX_VALUE
        var maxLineRight = -Float.MAX_VALUE
        for (line in 0 until layout.lineCount) {
            minLineLeft = minOf(minLineLeft, layout.getLineLeft(line))
            maxLineRight = maxOf(maxLineRight, layout.getLineRight(line))
        }
        val blockWidth = if (layout.lineCount == 0) 1f else (maxLineRight - minLineLeft)
            .coerceAtLeast(1f)
        val blockHeight = layout.height.toFloat()
        val desiredX = overlay.xFraction.coerceIn(0.02f, 0.98f) * width
        val desiredY = overlay.yFraction.coerceIn(0.02f, 0.98f) * height
        val centerX = if (blockWidth + 16f >= width) {
            width / 2f
        } else {
            desiredX.coerceIn(blockWidth / 2f + 8f, width - blockWidth / 2f - 8f)
        }
        val centerY = if (blockHeight + 16f >= height) {
            height / 2f
        } else {
            desiredY.coerceIn(blockHeight / 2f + 8f, height - blockHeight / 2f - 8f)
        }

        val shadow = if (overlay.backgroundEnabled) 0f else sizePx * 0.12f
        return PreparedOverlay(
            overlay = overlay,
            layout = layout,
            minLineLeft = minLineLeft,
            blockWidth = blockWidth,
            blockHeight = blockHeight,
            padding = padding,
            centerX = centerX,
            centerY = centerY,
            outlineLayout = outlineLayout,
            outlineWidth = outlineWidth,
            boundsLeft = centerX - blockWidth / 2f - padding - shadow - outlineWidth,
            boundsTop = centerY - blockHeight / 2f - padding * 0.6f - shadow - outlineWidth,
            boundsRight = centerX + blockWidth / 2f + padding + shadow + outlineWidth,
            boundsBottom = centerY + blockHeight / 2f + padding * 0.6f + shadow * 1.2f +
                outlineWidth,
        )
    }

    private fun draw(canvas: Canvas, prepared: PreparedOverlay) {
        val overlay = prepared.overlay
        canvas.save()
        canvas.translate(
            prepared.centerX - prepared.blockWidth / 2f,
            prepared.centerY - prepared.blockHeight / 2f,
        )
        if (overlay.backgroundEnabled) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = overlay.backgroundColorArgb }
            val rect = RectF(
                -prepared.padding,
                -prepared.padding * 0.6f,
                prepared.blockWidth + prepared.padding,
                prepared.blockHeight + prepared.padding * 0.6f,
            )
            canvas.drawRoundRect(
                rect,
                prepared.padding * 0.85f,
                prepared.padding * 0.85f,
                bgPaint,
            )
        }
        prepared.outlineLayout?.let { outline ->
            canvas.save()
            canvas.translate(-prepared.minLineLeft, 0f)
            outline.draw(canvas)
            canvas.restore()
        }
        canvas.save()
        canvas.translate(-prepared.minLineLeft, 0f)
        prepared.layout.draw(canvas)
        canvas.restore()
        canvas.restore()
    }

    fun typefaceFor(font: OverlayFont): Typeface = when (font) {
        OverlayFont.SANS -> Typeface.create("sans-serif", Typeface.NORMAL)
        OverlayFont.SERIF -> Typeface.create("serif", Typeface.NORMAL)
        OverlayFont.MONO -> Typeface.create("monospace", Typeface.NORMAL)
        OverlayFont.DISPLAY -> Typeface.create("sans-serif", Typeface.BOLD)
    }

    private data class PreparedOverlay(
        val overlay: TextOverlay,
        val layout: StaticLayout,
        val minLineLeft: Float,
        val blockWidth: Float,
        val blockHeight: Float,
        val padding: Float,
        val centerX: Float,
        val centerY: Float,
        val outlineLayout: StaticLayout?,
        val outlineWidth: Float,
        val boundsLeft: Float,
        val boundsTop: Float,
        val boundsRight: Float,
        val boundsBottom: Float,
    )
}
