package com.cutedit.app.feature.templates

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cutedit.app.core.designsystem.ChipPill
import com.cutedit.app.core.designsystem.CutEditSearchField
import com.cutedit.app.core.designsystem.CutEditTopBar
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.EmptyState
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.core.designsystem.TextSecondary
import com.cutedit.app.core.designsystem.TextTertiary
import com.cutedit.app.core.designsystem.clickablePress
import com.cutedit.app.domain.template.TemplateCatalog
import com.cutedit.app.domain.template.TemplateCategory
import com.cutedit.app.domain.template.TemplateSpec

private const val FEATURED_ID = "neon-pulse"

@Composable
fun TemplatesRoute(onPreviewTemplate: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var categoryName by rememberSaveable { mutableStateOf<String?>(null) }

    val category = categoryName?.let { name -> TemplateCategory.entries.firstOrNull { it.name == name } }
    val visible = TemplateCatalog.inCategory(category).filter { template ->
        query.isBlank() ||
            template.name.contains(query.trim(), ignoreCase = true) ||
            template.tagline.contains(query.trim(), ignoreCase = true) ||
            template.category.label.contains(query.trim(), ignoreCase = true)
    }
    val filterActive = query.isNotBlank() || category != null
    val featured = remember {
        TemplateCatalog.templates.firstOrNull { it.id == FEATURED_ID }
            ?: TemplateCatalog.templates.firstOrNull()
    }
    // The featured recipe already has a full-width card, so don't list it twice.
    val gridTemplates = if (!filterActive && featured != null) {
        visible.filterNot { it.id == featured.id }
    } else {
        visible
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink),
    ) {
        CutEditTopBar(
            title = "Templates",
            subtitle = "${TemplateCatalog.templates.size} original recipes · your clips, your cut",
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CutEditSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search templates, moods or categories",
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "all") {
                ChipPill(
                    label = "All",
                    selected = categoryName == null,
                    onClick = { categoryName = null },
                )
            }
            items(TemplateCategory.entries, key = { it.name }) { item ->
                val count = TemplateCatalog.templates.count { it.category == item }
                ChipPill(
                    label = "${item.label} · $count",
                    selected = categoryName == item.name,
                    onClick = {
                        categoryName = if (categoryName == item.name) null else item.name
                    },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (visible.isEmpty()) {
            EmptyState(
                icon = CutIcons.AutoAwesome,
                title = "No templates match",
                message = "Try another word, or browse every category.",
                actionLabel = "Clear filters",
                onAction = {
                    query = ""
                    categoryName = null
                },
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 30.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                if (!filterActive && featured != null) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        FeaturedTemplate(
                            template = featured,
                            onClick = { onPreviewTemplate(featured.id) },
                        )
                    }
                }
                items(gridTemplates, key = { it.id }) { template ->
                    TemplateCard(
                        template = template,
                        onClick = { onPreviewTemplate(template.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedTemplate(template: TemplateSpec, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(218.dp)
            .clip(shape)
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .clickablePress(onClick = onClick),
    ) {
        TemplateCoverArt(
            template = template,
            modifier = Modifier.fillMaxSize(),
            corner = 20,
            showCopy = false,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.06f),
                        0.45f to Color.Black.copy(alpha = 0.20f),
                        1f to Color.Black.copy(alpha = 0.90f),
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "FEATURED RECIPE",
                style = MaterialTheme.typography.labelSmall,
                color = Color.Black,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Signal)
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            )
            Text(
                template.category.label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                letterSpacing = 0.8.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.42f))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            )
        }
        Text(
            template.aspect.label,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.5f))
                .padding(horizontal = 6.dp, vertical = 3.dp),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
        ) {
            Text(
                template.name,
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                template.tagline,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary.copy(alpha = 0.74f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Open recipe",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    CutIcons.ChevronRight,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun TemplateCard(template: TemplateSpec, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickablePress(onClick = onClick),
    ) {
        Box {
            TemplateCoverArt(
                template = template,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(184.dp),
                corner = 16,
            )
            CoverRatioBadge(
                label = template.aspect.label,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.42f))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            ) {
                Text(
                    template.category.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    letterSpacing = 0.8.sp,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            template.name,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            template.tagline,
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${template.maxSlots} clips · up to ${template.totalDurationLabel}" +
                (template.musicTitle?.let { " · $it" } ?: ""),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

