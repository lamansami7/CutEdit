package com.cutedit.app.feature.onboarding

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cutedit.app.core.designsystem.CutEditWordmark
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.PrimaryButton
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.SurfaceOne
import com.cutedit.app.core.designsystem.SurfaceThree
import com.cutedit.app.core.designsystem.SurfaceTwo
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.core.designsystem.TextSecondary
import com.cutedit.app.core.designsystem.TextTertiary
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.drawBehind

private data class OnboardingPage(
    val title: String,
    val body: String,
    val icon: ImageVector,
    val accent: Color,
)

private val pages = listOf(
    OnboardingPage(
        title = "A real editor,\nsized for your phone",
        body = "Trim, split and reorder clips, style text, score it with music and export a real MP4. " +
            "The timeline and the tool rail are built for thumbs, not a desktop pointer.",
        icon = CutIcons.Movie,
        accent = Signal,
    ),
    OnboardingPage(
        title = "Your footage\nstays yours",
        body = "No account, no cloud, no upload, no tracking. CutEdit copies the clips you choose into its own " +
            "project storage and writes exports straight to your gallery.",
        icon = CutIcons.Shield,
        accent = Color(0xFF5CE1C1),
    ),
    OnboardingPage(
        title = "Original music,\nready to cut",
        body = "28 instrumental tracks made for CutEdit, sorted by mood. Every edit autosaves, and the " +
            "same effects you see in the preview are the ones rendered into the file.",
        icon = CutIcons.Music,
        accent = Color(0xFF9C8CFF),
    ),
)

@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val current = pages[page]
    val isLast = page == pages.lastIndex

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to SurfaceOne,
                    0.45f to Ink,
                    1f to Ink,
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CutEditWordmark(iconSize = 26)
            Spacer(Modifier.weight(1f))
            Text(
                "${(page + 1).toString().padStart(2, '0')} / ${pages.size.toString().padStart(2, '0')}",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
                letterSpacing = 1.sp,
            )
            TextButton(onClick = onFinished) {
                Text("Skip", color = TextTertiary, style = MaterialTheme.typography.labelMedium)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(androidx.compose.foundation.rememberScrollState()),
        ) {
            Spacer(Modifier.height(26.dp))
            Crossfade(targetState = page, label = "onboardingArt") { index ->
                OnboardingArt(icon = pages[index].icon, accent = pages[index].accent)
            }
            Spacer(Modifier.height(34.dp))
            Crossfade(targetState = page, label = "onboardingText") { index ->
                Column(horizontalAlignment = Alignment.Start) {
                    Text(
                        pages[index].title,
                        style = MaterialTheme.typography.displayMedium,
                        color = TextPrimary,
                        letterSpacing = (-1.2).sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        pages[index].body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            pages.indices.forEach { index ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .size(width = if (index == page) 20.dp else 6.dp, height = 6.dp)
                        .clip(CircleShape)
                        .background(if (index == page) Signal else SurfaceThree),
                )
            }
        }

        PrimaryButton(
            text = if (isLast) "Start editing" else "Next",
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (isLast) onFinished() else page += 1
            },
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "No account needed · no media leaves this device",
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(18.dp))
    }
}

/**
 * A miniature editor mock: preview, three clips, playhead. Drawn from primitives so the
 * onboarding needs no bundled artwork.
 */
@Composable
private fun OnboardingArt(icon: ImageVector, accent: Color) {
            Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.2f)
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.linearGradient(
                        listOf(accent.copy(alpha = 0.24f), SurfaceTwo, Ink),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.18f), Color.Transparent),
                            center = Offset(size.width * 0.18f, size.height * 0.12f),
                            radius = size.width * 0.8f,
                        ),
                    )
                },
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Preview frame
            drawRoundRect(
                color = Color.White.copy(alpha = 0.06f),
                topLeft = Offset(w * 0.1f, h * 0.12f),
                size = androidx.compose.ui.geometry.Size(w * 0.8f, h * 0.5f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx()),
            )
            drawRoundRect(
                color = accent.copy(alpha = 0.16f),
                topLeft = Offset(w * 0.22f, h * 0.2f),
                size = androidx.compose.ui.geometry.Size(w * 0.56f, h * 0.34f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()),
            )
            // Timeline lanes
            val laneColors = listOf(accent, Color(0xFF6EC6FF), Color(0xFFFFC857))
            laneColors.forEachIndexed { index, color ->
                drawRoundRect(
                    color = color.copy(alpha = 0.30f),
                    topLeft = Offset(w * 0.12f, h * (0.7f + index * 0.08f)),
                    size = androidx.compose.ui.geometry.Size(w * (0.7f - index * 0.12f), h * 0.055f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()),
                )
            }
            // Playhead
            drawLine(
                color = accent,
                start = Offset(w * 0.58f, h * 0.64f),
                end = Offset(w * 0.58f, h * 0.92f),
                strokeWidth = 2.dp.toPx(),
            )
            drawCircle(color = accent, radius = 4.dp.toPx(), center = Offset(w * 0.58f, h * 0.64f))
        }
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Ink, modifier = Modifier.size(28.dp))
        }
    }
}
