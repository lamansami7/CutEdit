package com.cutedit.app.feature.templates

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cutedit.app.core.designsystem.CutEditTopBar
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.EmptyState
import com.cutedit.app.core.designsystem.HairlineSoft
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.PrimaryButton
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.SurfaceTwo
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.core.designsystem.TextSecondary
import com.cutedit.app.core.designsystem.TextTertiary
import com.cutedit.app.domain.model.ExportSettings
import com.cutedit.app.domain.template.TemplateCatalog

/**
 * Full-screen recipe detail. A bottom sheet would be its own window and inherit a
 * light system navigation bar on some devices, so the preview lives on a real
 * route: the activity window keeps the app's dark, edge-to-edge system bars.
 */
@Composable
fun TemplatePreviewRoute(
    templateId: String,
    onBack: () -> Unit,
    onUseTemplate: (String) -> Unit,
) {
    val template = remember(templateId) { TemplateCatalog.find(templateId) }
    // Plain remember, not rememberSaveable: when the picker is popped, this screen is
    // recomposed fresh and the CTA must work again. It only needs to stop a double tap.
    var started by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)

    if (template == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Ink),
        ) {
            CutEditTopBar(title = "Recipe", onBack = onBack)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                EmptyState(
                    icon = CutIcons.AutoAwesome,
                    title = "Recipe not found",
                    message = "This template may have been removed. Pick another one from the library.",
                    actionLabel = "Back to templates",
                    onAction = onBack,
                )
            }
        }
        return
    }

    val (width, height) = remember(template.aspect) {
        ExportSettings().outputSize(template.aspect)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink),
    ) {
        CutEditTopBar(
            title = "Recipe",
            subtitle = "${template.category.label} · ${template.aspect.label} · ${template.durationLabel}",
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
            ) {
                TemplateCoverArt(
                    template = template,
                    modifier = Modifier.fillMaxSize(),
                    corner = 22,
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Signal)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        template.category.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Ink,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                }
            }

            Row(verticalAlignment = Alignment.Top) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        template.name,
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary,
                    )
                    Text(
                        template.tagline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(start = 10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceTwo)
                        .border(1.dp, HairlineSoft, RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                ) {
                    Text(
                        template.aspect.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = Signal,
                    )
                }
            }

            Text(
                "Pick your own clips next. Each one is trimmed to the ${template.slotSeconds}s slot, or kept " +
                    "whole if it is shorter; clips, text, grade, motion and music stay editable.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    CutIcons.Music,
                    contentDescription = null,
                    tint = Signal,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    template.musicTitle?.let { "Soundtrack · $it" } ?: "No soundtrack",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }

            RecipeLabel("The recipe")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FactRow(
                    "Canvas", "${template.aspect.label} · $width × $height",
                    "Clips", template.durationLabel,
                )
                FactRow(
                    "Max length", template.totalDurationLabel,
                    "Grade", template.filter.label,
                )
                FactRow(
                    "Motion", template.transition.label,
                    "Text", "${template.texts.size} editable layers",
                )
            }

            Text(
                "Original CutEdit recipe · the soundtrack ships with the app · your media never leaves " +
                    "this device.",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
            Spacer(Modifier.height(10.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to Ink.copy(alpha = 0f),
                        0.22f to Ink,
                    ),
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(HairlineSoft),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PrimaryButton(
                    text = "Use this template",
                    icon = CutIcons.AutoAwesome,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("use_template_button"),
                    onClick = {
                        // Guard a fast double tap so it cannot push the picker twice.
                        if (!started) {
                            started = true
                            onUseTemplate(template.id)
                        }
                    },
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Pick your clips next · everything stays editable",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun RecipeLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = TextTertiary,
        letterSpacing = 1.sp,
    )
}

@Composable
private fun FactRow(
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FactTile(leftLabel, leftValue, Modifier.weight(1f))
        FactTile(rightLabel, rightValue, Modifier.weight(1f))
    }
}

@Composable
private fun FactTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceTwo)
            .border(1.dp, HairlineSoft, RoundedCornerShape(12.dp))
            .padding(horizontal = 11.dp, vertical = 9.dp),
    ) {
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            letterSpacing = 0.7.sp,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
