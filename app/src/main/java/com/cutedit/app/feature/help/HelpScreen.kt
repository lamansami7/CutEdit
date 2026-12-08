package com.cutedit.app.feature.help

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cutedit.app.core.designsystem.CutEditSearchField
import com.cutedit.app.core.designsystem.CutEditTopBar
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.EmptyState
import com.cutedit.app.core.designsystem.HairlineSoft
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.SurfaceOne
import com.cutedit.app.core.designsystem.SurfaceTwo
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.core.designsystem.TextSecondary
import com.cutedit.app.core.designsystem.TextTertiary

private data class HelpEntry(val question: String, val answer: String)

private data class HelpSection(val title: String, val entries: List<HelpEntry>)

private val helpSections = listOf(
    HelpSection(
        title = "Start here",
        entries = listOf(
            HelpEntry(
                "How do I make my first edit?",
                "Tap Create, choose clips from your library (or the system picker), pick a canvas ratio, then tap Add. " +
                    "The clips land on the timeline. Tap a clip to trim it, drag its orange handles to shorten it, " +
                    "and use the tool rail for speed, filters, crop, text, music and transitions. Export is the cyan " +
                    "pill in the top bar.",
            ),
            HelpEntry(
                "Do I need an account?",
                "No. CutEdit has no sign-in, no cloud and no upload. Projects, imported media and exports stay on " +
                    "this device. Deleting a project removes its imported copies, never your original gallery files.",
            ),
            HelpEntry(
                "What happens when I leave the editor?",
                "Edits autosave shortly after you stop changing things, and whenever CutEdit goes to the background. " +
                    "The top bar shows Saved, Unsaved changes or a missing-media count. There is no silent discard: " +
                    "if a save fails, CutEdit keeps you in the editor and tells you why.",
            ),
            HelpEntry(
                "Can I change the canvas later?",
                "The canvas ratio is chosen when the project is created. Changing it after clips are arranged would " +
                    "reframe every clip, so this build keeps the original ratio and offers crop and rotation per clip " +
                    "instead. Templates set the ratio for you.",
            ),
        ),
    ),
    HelpSection(
        title = "Timeline and gestures",
        entries = listOf(
            HelpEntry(
                "Trim, split and reorder",
                "Tap a clip to select it, then use Trim for exact in/out points or drag the orange edge handles. " +
                    "Split cuts at the playhead. Earlier/Later (or dragging a clip onto another) reorders the video " +
                    "track. Duplicate and Delete sit beside them.",
            ),
            HelpEntry(
                "Zoom the timeline",
                "Use the zoom-out / zoom-in buttons beside the ruler. Pinch is not implemented in this build, so " +
                    "zoom never fights with scrolling or clip dragging.",
            ),
            HelpEntry(
                "Where are text and audio?",
                "Text creates its own editable lane above the video. Music opens the sound library; audio from your " +
                    "phone and the library both get a waveform lane. Drag a text or audio block to move it in time.",
            ),
            HelpEntry(
                "How do transitions work?",
                "Select the clip that should come in, open Transition, pick a style and set the duration. A transition " +
                    "can never consume more than a third of either neighbour, so short clips stay stable. The first " +
                    "clip has nothing to transition from and keeps the effect disabled.",
            ),
        ),
    ),
    HelpSection(
        title = "Text, music and sound",
        entries = listOf(
            HelpEntry(
                "Is the music really free to use?",
                "Yes. Every track in the sound library is an original instrumental synthesised for CutEdit, shipped " +
                    "inside the app. There are no licensed commercial recordings and nothing is streamed. " +
                    "Attribution is not required.",
            ),
            HelpEntry(
                "Can I use my own audio?",
                "Yes. Music → Add audio from phone imports an audio file into the project. Trim, fade in/out, " +
                    "volume and mute are editable, and the export includes them.",
            ),
            HelpEntry(
                "Why do my photos have a duration?",
                "A still image has no source length, so the timeline gives it a hold time. Set it in Trim → Photo " +
                    "duration. Videos use their real source range.",
            ),
        ),
    ),
    HelpSection(
        title = "Export and storage",
        entries = listOf(
            HelpEntry(
                "What does Export produce?",
                "An MP4 with H.264 video and AAC audio, rendered on this device with Media3 Transformer. " +
                    "720p or 1080p, 30 or 60 fps, and a quality preset. The size shown before export is an estimate " +
                    "based on bitrate and duration.",
            ),
            HelpEntry(
                "Where is my video saved?",
                "Android 10 and newer: Gallery → Movies → CutEdit. Android 8–9: CutEdit's app storage, with a Share " +
                    "button that can send it to Gallery or another app. Projects remain editable after export.",
            ),
            HelpEntry(
                "An export failed. What now?",
                "Check free storage and the project's missing-media count first. CutEdit keeps the error message and " +
                    "allows retry without losing edits. Very large 1080p60 exports need the app to stay in recent apps; " +
                    "a foreground notification is posted while rendering.",
            ),
            HelpEntry(
                "How do I free space?",
                "Settings → Storage shows project media, temporary cache and free space. Clear cache removes only " +
                    "temporary image files; project thumbnails, source copies and exports are never deleted from that " +
                    "button.",
            ),
        ),
    ),
    HelpSection(
        title = "Privacy and permissions",
        entries = listOf(
            HelpEntry(
                "Why does CutEdit ask for photo access?",
                "Only to show your video and photo library in the picker. On Android 14 you can grant access to " +
                    "selected items only. The system picker also works without broad library access. CutEdit never " +
                    "uploads media and has no network permission.",
            ),
            HelpEntry(
                "What data leaves the device?",
                "Nothing. There is no analytics, no account, no cloud sync and no AI service. Project data lives in " +
                    "a local database and app storage. Uninstalling CutEdit removes all of it.",
            ),
            HelpEntry(
                "Why notifications?",
                "On Android 13+ a single progress notification keeps a long export alive while you switch apps. " +
                    "Denying it does not block exporting; the encoder still runs while CutEdit is in recent apps.",
            ),
        ),
    ),
    HelpSection(
        title = "Feature support in this build",
        entries = listOf(
            HelpEntry(
                "Working now",
                "Project import with multi-select · 16:9, 9:16, 1:1, 4:5 and 3:4 canvas · trim, split, reorder, " +
                    "duplicate, delete · speed 0.25×–4× · volume and mute · 6 filters · brightness, contrast, " +
                    "saturation · crop and 90° rotation · 5 transitions · styled text layers · 28-track original " +
                    "music library · phone audio import · waveform lanes · undo/redo · autosave and checkpoint " +
                    "recovery · 720p/1080p H.264 export with in-app preview and share sheet · templates · projects " +
                    "grid/list · FAQ.",
            ),
            HelpEntry(
                "Partial, with honest limits",
                "Preview uses the same effect pipeline as export but may drop frames on low-end devices. " +
                    "60 fps exports depend on device encoders. Missing source files are reported and can be removed, " +
                    "not relinked. Timeline zoom uses buttons rather than pinch.",
            ),
            HelpEntry(
                "Not in this build",
                "Keyframes, masks, chroma key, blend modes, stickers, video effects packs, auto captions and SRT " +
                    "import, voice-over recorder, beat detection, stabilization, background removal, 4K/HEVC, " +
                    "cloud sync and AI tools. Also: theme switching, UI languages other than English, preview-quality " +
                    "control, haptics/sound effects, an in-app feedback form, safe-zone guides and saved style " +
                    "presets. These are not shown as buttons because there is no real implementation behind them yet.",
            ),
        ),
    ),
)

@Composable
fun HelpRoute(onBack: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }

    val visible = remember(query) {
        if (query.isBlank()) {
            helpSections
        } else {
            helpSections.mapNotNull { section ->
                val matches = section.entries.filter {
                    it.question.contains(query.trim(), ignoreCase = true) ||
                        it.answer.contains(query.trim(), ignoreCase = true)
                }
                if (matches.isEmpty()) null else section.copy(entries = matches)
            }
        }
    }

    Scaffold(
        containerColor = Ink,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
                .background(Ink),
        ) {
            CutEditTopBar(
                title = "Help & FAQ",
                subtitle = "How the editor behaves, and what it does not do yet",
                onBack = onBack,
            )
            CutEditSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search help",
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(8.dp))
            if (visible.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        icon = CutIcons.Help,
                        title = "No answer found",
                        message = "Try a shorter word such as export, trim, music or privacy.",
                        actionLabel = "Clear search",
                        onAction = { query = "" },
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    visible.forEach { section ->
                        item(key = "section-${section.title}") {
                            Text(
                                section.title.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.1.sp,
                                modifier = Modifier.padding(start = 2.dp, top = 12.dp, bottom = 4.dp),
                            )
                        }
                        items(section.entries, key = { it.question }) { entry ->
                            HelpRow(
                                entry = entry,
                                expanded = expanded == entry.question,
                                onToggle = {
                                    expanded = if (expanded == entry.question) null else entry.question
                                },
                            )
                        }
                    }
                    item(key = "footer") {
                        Text(
                            "CutEdit 1.0 · offline editor · no account, no upload, no tracking",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary,
                            modifier = Modifier.padding(top = 22.dp, bottom = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HelpRow(entry: HelpEntry, expanded: Boolean, onToggle: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceOne)
            .border(1.dp, HairlineSoft, RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                entry.question,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                CutIcons.ChevronRight,
                contentDescription = if (expanded) "Collapse answer" else "Expand answer",
                tint = if (expanded) Signal else TextTertiary,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .graphicsLayer { rotationZ = if (expanded) 90f else 0f },
            )
        }
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            Text(
                entry.answer,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }
    }
}
