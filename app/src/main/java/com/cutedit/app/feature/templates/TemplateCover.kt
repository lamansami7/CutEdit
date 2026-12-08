package com.cutedit.app.feature.templates

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.domain.model.OverlayFont
import com.cutedit.app.domain.template.TemplateCover
import com.cutedit.app.domain.template.TemplateSpec

/**
 * Template artwork is generated from the template's own palette and cover style.
 * No stock photography and no third-party artwork is shipped with the app.
 */
@Composable
fun TemplateCoverArt(
    template: TemplateSpec,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    corner: Int = 16,
    showCopy: Boolean = true,
) {
    val accent = Color(template.accent)
    val deep = Color(template.accentDeep)
    val shape = RoundedCornerShape(corner.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.82f), deep, Ink)))
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.15f), Color.Transparent),
                    center = Offset(size.width * 0.82f, size.height * 0.08f),
                    radius = size.width * 0.85f,
                ),
            )
            drawCover(template.cover, accent)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.35f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.62f),
                    ),
                ),
        )
        if (showCopy) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(if (compact) 10.dp else 14.dp),
            ) {
                Text(
                    text = template.kicker,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary.copy(alpha = 0.82f),
                    letterSpacing = 1.1.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = template.headline,
                    color = TextPrimary,
                    fontFamily = template.texts.firstOrNull()?.font.toFontFamily(),
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 17.sp else 27.sp,
                    lineHeight = if (compact) 18.sp else 28.sp,
                    letterSpacing = (-0.6).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun OverlayFont?.toFontFamily(): FontFamily = when (this) {
    OverlayFont.SERIF -> FontFamily.Serif
    OverlayFont.MONO -> FontFamily.Monospace
    else -> FontFamily.SansSerif
}

private fun DrawScope.drawCover(style: TemplateCover, accent: Color) {
    val w = size.width
    val h = size.height
    when (style) {
        TemplateCover.NEON -> {
            repeat(5) { index ->
                val x = w * (0.05f + index * 0.22f)
                drawLine(
                    color = accent.copy(alpha = 0.30f),
                    start = Offset(x, h),
                    end = Offset(x + w * 0.42f, 0f),
                    strokeWidth = 2.dp.toPx(),
                )
            }
            drawCircle(
                color = accent.copy(alpha = 0.55f),
                radius = w * 0.2f,
                center = Offset(w * 0.78f, h * 0.24f),
                style = Stroke(width = 3.dp.toPx()),
            )
        }

        TemplateCover.SUNSET -> {
            drawCircle(
                color = Color(0xFFFFE0A8).copy(alpha = 0.7f),
                radius = w * 0.22f,
                center = Offset(w * 0.7f, h * 0.32f),
            )
            repeat(4) { index ->
                val y = h * (0.52f + index * 0.09f)
                drawLine(
                    color = Color.White.copy(alpha = 0.10f + index * 0.03f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 6.dp.toPx(),
                )
            }
        }

        TemplateCover.CONFETTI -> {
            val dots = listOf(
                0.08f to 0.12f, 0.22f to 0.28f, 0.36f to 0.1f, 0.52f to 0.22f,
                0.68f to 0.12f, 0.82f to 0.3f, 0.14f to 0.46f, 0.44f to 0.4f,
                0.72f to 0.5f, 0.9f to 0.44f, 0.28f to 0.62f, 0.6f to 0.66f,
            )
            dots.forEachIndexed { index, (x, y) ->
                drawCircle(
                    color = if (index % 3 == 0) Color(0xFFFFC857) else Color.White.copy(alpha = 0.65f),
                    radius = if (index % 2 == 0) 3.dp.toPx() else 2.dp.toPx(),
                    center = Offset(w * x, h * y),
                )
            }
        }

        TemplateCover.PRODUCT -> {
            drawRoundRect(
                color = Color.White.copy(alpha = 0.12f),
                topLeft = Offset(w * 0.28f, h * 0.42f),
                size = Size(w * 0.44f, h * 0.3f),
                cornerRadius = CornerRadius(10.dp.toPx()),
            )
            drawLine(
                color = accent.copy(alpha = 0.45f),
                start = Offset(w * 0.5f, 0f),
                end = Offset(w * 0.5f, h * 0.42f),
                strokeWidth = 1.5.dp.toPx(),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = w * 0.26f,
                center = Offset(w * 0.5f, h * 0.3f),
            )
        }

        TemplateCover.STUDY -> {
            repeat(3) { index ->
                val y = h * (0.24f + index * 0.18f)
                drawLine(
                    color = Color.White.copy(alpha = 0.10f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            repeat(3) { index ->
                val x = w * (0.25f + index * 0.25f)
                drawLine(
                    color = Color.White.copy(alpha = 0.10f),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            drawRoundRect(
                color = accent.copy(alpha = 0.30f),
                topLeft = Offset(w * 0.58f, h * 0.16f),
                size = Size(w * 0.26f, h * 0.3f),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
        }

        TemplateCover.SPORT -> {
            rotate(-14f, pivot = Offset(w * 0.5f, h * 0.5f)) {
                drawRect(
                    color = accent.copy(alpha = 0.34f),
                    topLeft = Offset(w * 0.1f, h * 0.52f),
                    size = Size(w * 0.8f, h * 0.14f),
                )
                drawRect(
                    color = Color.White.copy(alpha = 0.10f),
                    topLeft = Offset(w * 0.1f, h * 0.7f),
                    size = Size(w * 0.8f, h * 0.05f),
                )
            }
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = w * 0.17f,
                center = Offset(w * 0.76f, h * 0.24f),
                style = Stroke(width = 2.dp.toPx()),
            )
        }

        TemplateCover.GAMING -> {
            repeat(9) { index ->
                drawRect(
                    color = Color.White.copy(alpha = 0.05f),
                    topLeft = Offset(0f, h * (0.05f + index * 0.11f)),
                    size = Size(w, 1.5.dp.toPx()),
                )
            }
            repeat(7) { index ->
                val x = w * (index / 6f)
                drawLine(
                    color = accent.copy(alpha = 0.26f),
                    start = Offset(w * 0.5f, h * 0.56f),
                    end = Offset(x, h),
                    strokeWidth = 1.2.dp.toPx(),
                )
            }
            repeat(4) { index ->
                val y = h * (0.62f + index * 0.11f)
                drawLine(
                    color = accent.copy(alpha = 0.16f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            val reticle = Offset(w * 0.78f, h * 0.25f)
            drawCircle(
                color = accent.copy(alpha = 0.55f),
                radius = w * 0.1f,
                center = reticle,
                style = Stroke(width = 2.dp.toPx()),
            )
            drawLine(
                color = Color.White.copy(alpha = 0.45f),
                start = Offset(reticle.x - w * 0.15f, reticle.y),
                end = Offset(reticle.x + w * 0.15f, reticle.y),
                strokeWidth = 1.dp.toPx(),
            )
            drawLine(
                color = Color.White.copy(alpha = 0.45f),
                start = Offset(reticle.x, reticle.y - w * 0.15f),
                end = Offset(reticle.x, reticle.y + w * 0.15f),
                strokeWidth = 1.dp.toPx(),
            )
            repeat(3) { index ->
                drawRect(
                    color = accent.copy(alpha = 0.65f),
                    topLeft = Offset(w * 0.1f + index * 12.dp.toPx(), h * 0.2f),
                    size = Size(7.dp.toPx(), 7.dp.toPx()),
                )
            }
        }

        TemplateCover.PHOTO -> {
            rotate(-8f, pivot = Offset(w * 0.5f, h * 0.5f)) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.16f),
                    topLeft = Offset(w * 0.24f, h * 0.18f),
                    size = Size(w * 0.5f, h * 0.52f),
                    cornerRadius = CornerRadius(6.dp.toPx()),
                )
            }
            rotate(7f, pivot = Offset(w * 0.5f, h * 0.5f)) {
                drawRoundRect(
                    color = accent.copy(alpha = 0.2f),
                    topLeft = Offset(w * 0.3f, h * 0.24f),
                    size = Size(w * 0.44f, h * 0.48f),
                    cornerRadius = CornerRadius(6.dp.toPx()),
                )
            }
        }

        TemplateCover.RETRO -> {
            repeat(5) { index ->
                val y = h * (0.12f + index * 0.16f)
                drawRect(
                    color = if (index % 2 == 0) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                    topLeft = Offset(0f, y),
                    size = Size(w, h * 0.06f),
                )
            }
        }

        TemplateCover.POSTCARD -> {
            drawRect(
                color = Color.White.copy(alpha = 0.25f),
                topLeft = Offset(w * 0.05f, h * 0.05f),
                size = Size(w * 0.9f, h * 0.9f),
                style = Stroke(width = 1.5.dp.toPx()),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(w * 0.68f, h * 0.11f),
                size = Size(w * 0.16f, h * 0.12f),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
            repeat(3) { index ->
                val y = h * (0.2f + index * 0.05f)
                drawLine(
                    color = Color.White.copy(alpha = 0.2f),
                    start = Offset(w * 0.12f, y),
                    end = Offset(w * 0.5f, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }
        }
    }
}

/** Small highlighted ratio badge for cover corners. */
@Composable
fun CoverRatioBadge(label: String, modifier: Modifier = Modifier) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontSize = TextUnit.Unspecified,
        color = TextPrimary,
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}
