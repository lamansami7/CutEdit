package com.cutedit.app.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cutedit.app.BuildConfig
import com.cutedit.app.core.common.formatBytes
import com.cutedit.app.core.designsystem.CapCutDivider
import com.cutedit.app.core.designsystem.ChipPill
import com.cutedit.app.core.designsystem.ConfirmDialog
import com.cutedit.app.core.designsystem.CutEditSnackbarHost
import com.cutedit.app.core.designsystem.CutEditTopBar
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.Danger
import com.cutedit.app.core.designsystem.HairlineSoft
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.SegmentedRows
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.SignalSoft
import com.cutedit.app.core.designsystem.SurfaceOne
import com.cutedit.app.core.designsystem.SurfaceThree
import com.cutedit.app.core.designsystem.SurfaceTwo
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.core.designsystem.TextSecondary
import com.cutedit.app.core.designsystem.TextTertiary
import com.cutedit.app.core.designsystem.TimecodeTypography
import com.cutedit.app.domain.model.AppSettings
import com.cutedit.app.domain.model.ExportQuality
import com.cutedit.app.domain.model.ExportResolution
import com.cutedit.app.domain.model.ProjectAspect
import java.util.Locale

@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel,
    onBack: (() -> Unit)?,
    onOpenHelp: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.dismissMessage()
        }
    }

    SettingsScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onOpenHelp = onOpenHelp,
        onKeepScreenOn = viewModel::setKeepScreenOn,
        onAutoSave = viewModel::setAutoSave,
        onShowBadges = viewModel::setShowClipBadges,
        onResolution = viewModel::setDefaultResolution,
        onFps = viewModel::setDefaultFps,
        onQuality = viewModel::setDefaultQuality,
        onAspect = viewModel::setDefaultAspect,
        onRefreshStorage = viewModel::refreshStorage,
        onClearCache = viewModel::clearCache,
        onResetPreferences = viewModel::resetPreferences,
    )
}

@Composable
private fun SettingsScreen(
    state: SettingsUiState,
    snackbarHostState: SnackbarHostState,
    onBack: (() -> Unit)?,
    onOpenHelp: () -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onAutoSave: (Boolean) -> Unit,
    onShowBadges: (Boolean) -> Unit,
    onResolution: (ExportResolution) -> Unit,
    onFps: (Int) -> Unit,
    onQuality: (ExportQuality) -> Unit,
    onAspect: (ProjectAspect) -> Unit,
    onRefreshStorage: () -> Unit,
    onClearCache: () -> Unit,
    onResetPreferences: () -> Unit,
) {
    var showPrivacy by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    var showReset by remember { mutableStateOf(false) }
    val settings = state.settings

    Scaffold(
        containerColor = Ink,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { CutEditSnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            CutEditTopBar(
                title = "Settings",
                subtitle = "Studio preferences · stored on this device",
                onBack = onBack,
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StudioCard(state)
                    SettingsSectionLabel("Editor", CutIcons.Speed)
                    SettingsGroup {
                        SettingSwitch(
                            title = "Keep screen on",
                            description = "Stops the display from sleeping while the editor is open.",
                            checked = settings.keepScreenOn,
                            onChange = onKeepScreenOn,
                        )
                        SettingsDivider()
                        SettingSwitch(
                            title = "Auto-save",
                            description = "Saves edits shortly after you stop changing things, and when you leave.",
                            checked = settings.autoSave,
                            onChange = onAutoSave,
                        )
                        SettingsDivider()
                        SettingSwitch(
                            title = "Timeline badges",
                            description = "Shows speed, mute and transition labels on clips.",
                            checked = settings.showClipBadges,
                            onChange = onShowBadges,
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                    SettingsSectionLabel("New projects", CutIcons.AspectRatio)
                    SettingsGroup {
                        Column(modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                "Default canvas",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                            )
                            Text(
                                "Used for a new project until you pick another ratio in the picker.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary,
                                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ProjectAspect.entries.forEach { aspect ->
                                    ChipPill(
                                        label = aspect.label,
                                        selected = settings.defaultAspect == aspect,
                                        onClick = { onAspect(aspect) },
                                    )
                                }
                            }
                        }
                        SettingsDivider()
                        Column(modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                "Export resolution",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                            )
                            Spacer(Modifier.height(8.dp))
                            SegmentedRows(
                                options = listOf("720p", "1080p"),
                                selectedIndex = if (settings.defaultResolution == ExportResolution.HD_720) 0 else 1,
                                onSelect = {
                                    onResolution(if (it == 0) ExportResolution.HD_720 else ExportResolution.FULL_HD_1080)
                                },
                            )
                        }
                        SettingsDivider()
                        Column(modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                "Frame rate",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                            )
                            Spacer(Modifier.height(8.dp))
                            SegmentedRows(
                                options = listOf("30 fps", "60 fps"),
                                selectedIndex = if (settings.defaultFps >= 60) 1 else 0,
                                onSelect = { onFps(if (it == 0) 30 else 60) },
                            )
                        }
                        SettingsDivider()
                        Column(modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                "Quality",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                            )
                            Spacer(Modifier.height(8.dp))
                            SegmentedRows(
                                options = ExportQuality.entries.map { it.label },
                                selectedIndex = ExportQuality.entries.indexOf(settings.defaultQuality),
                                onSelect = { onQuality(ExportQuality.entries[it]) },
                            )
                        }
                    }
                    Text(
                        "You can still change resolution, frame rate and quality on the export screen for each project.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )

                    Spacer(Modifier.height(4.dp))
                    SettingsSectionLabel("Storage", CutIcons.Folder)
                    SettingsGroup {
                        StorageRow(
                            label = "Project media",
                            value = if (state.isMeasuringStorage) "…" else formatBytes(state.storage.mediaBytes),
                        )
                        SettingsDivider()
                        StorageRow(
                            label = "Temporary cache",
                            value = if (state.isMeasuringStorage) "…" else formatBytes(state.storage.cacheBytes),
                        )
                        SettingsDivider()
                        StorageRow(
                            label = "Free on device",
                            value = if (state.isMeasuringStorage) "…" else formatBytes(state.storage.freeBytes),
                        )
                        SettingsDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                "Clear cache",
                                style = MaterialTheme.typography.labelMedium,
                                color = Danger,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onClearCache)
                                    .padding(vertical = 8.dp),
                            )
                            Text(
                                if (state.isMeasuringStorage) "Measuring…" else "Refresh",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !state.isMeasuringStorage, onClick = onRefreshStorage)
                                    .padding(vertical = 8.dp),
                            )
                        }
                    }
                    Text(
                        "Clears temporary image files only. Project thumbnails, media, originals and exports are " +
                            "never deleted here.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )

                    Spacer(Modifier.height(4.dp))
                    SettingsSectionLabel("Help & about", CutIcons.Help)
                    SettingsGroup {
                        LinkRow(
                            icon = CutIcons.Help,
                            title = "Help & FAQ",
                            subtitle = "Editor behaviour, gestures, limits and troubleshooting",
                            onClick = onOpenHelp,
                        )
                        SettingsDivider()
                        LinkRow(
                            icon = CutIcons.Shield,
                            title = "Privacy",
                            subtitle = "No account, no network, no media upload",
                            onClick = { showPrivacy = true },
                        )
                        SettingsDivider()
                        LinkRow(
                            icon = CutIcons.AutoAwesome,
                            title = "Licences",
                            subtitle = "Open-source libraries and the original sound catalogue",
                            onClick = { showLicenses = true },
                        )
                        SettingsDivider()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Version",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                style = TimecodeTypography,
                                color = TextSecondary,
                            )
                        }
                    }
                    TextButton(onClick = { showReset = true }) {
                        Text("Reset preferences", color = Danger, style = MaterialTheme.typography.labelMedium)
                    }
                    Text(
                        "CutEdit does not collect analytics, create an account or upload your media. " +
                            "Uninstalling the app removes all projects and imported copies.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    if (showPrivacy) {
        InfoDialog(
            title = "Privacy",
            body = "CutEdit is an offline editor.\n\n" +
                "• The app declares no network permission, so projects, media and text cannot be uploaded.\n" +
                "• Projects live in a local database; imported copies live in app storage.\n" +
                "• Exports are written to Gallery › Movies › CutEdit on Android 10+, or app storage on Android 8–9.\n" +
                "• Media access is requested only to show your library in the picker. Android 14 lets you grant " +
                "selected items only, and the system picker works without broad access.\n" +
                "• Notification permission is used only for export progress on Android 13+.\n" +
                "• Deleting a project removes its imported copies and thumbnail, not your original gallery files.\n" +
                "• There are no accounts, ads, analytics, trackers, cloud sync or AI services.\n\n" +
                "Uninstalling CutEdit removes everything it stored.",
            onDismiss = { showPrivacy = false },
        )
    }

    if (showLicenses) {
        InfoDialog(
            title = "Licences",
            body = "CutEdit is built with open-source software:\n\n" +
                "• AndroidX, Jetpack Compose, Room, DataStore — Apache License 2.0\n" +
                "• AndroidX Media3 / ExoPlayer / Transformer — Apache License 2.0\n" +
                "• Kotlin, kotlinx.coroutines — Apache License 2.0\n" +
                "• Coil — Apache License 2.0\n" +
                "• Inter and Space Grotesk — SIL Open Font License 1.1 (bundled Latin subsets)\n\n" +
                "Icons use path data from the Apache-2.0 licensed Material Symbols set. " +
                "The two text faces are bundled in the APK so the interface renders the same offline on every device.\n\n" +
                "All 28 sound-library instrumentals were synthesised for CutEdit and are original to this app. " +
                "No commercial recordings, stock footage, stickers or third-party template assets are bundled. " +
                "Template artwork is generated from shapes and the app palette.\n\n" +
                "Each dependency ships its licence metadata inside the APK; full texts are published with the " +
                "respective projects.",
            onDismiss = { showLicenses = false },
        )
    }

    if (showReset) {
        ConfirmDialog(
            title = "Reset preferences?",
            message = "Editor, canvas and export preferences return to their defaults. " +
                "Projects, media and exports are not affected.",
            confirmLabel = "Reset",
            destructive = true,
            onConfirm = {
                showReset = false
                onResetPreferences()
            },
            onDismiss = { showReset = false },
        )
    }
}

@Composable
private fun StudioCard(state: SettingsUiState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(SignalSoft, SurfaceOne, SurfaceOne),
                ),
            )
            .border(1.dp, Signal.copy(alpha = 0.20f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(SignalSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(CutIcons.AutoAwesome, contentDescription = null, tint = Signal, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("CutEdit Studio", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    "Version ${BuildConfig.VERSION_NAME} · local-first",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
            Text(
                "OFFLINE",
                style = MaterialTheme.typography.labelSmall,
                color = Signal,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(SignalSoft)
                    .padding(horizontal = 7.dp, vertical = 4.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniStat(
                label = "Media",
                value = if (state.isMeasuringStorage) "…" else formatBytes(state.storage.mediaBytes),
                modifier = Modifier.weight(1f),
            )
            MiniStat(
                label = "Free",
                value = if (state.isMeasuringStorage) "…" else formatBytes(state.storage.freeBytes),
                modifier = Modifier.weight(1f),
            )
            MiniStat(
                label = "Cache",
                value = if (state.isMeasuringStorage) "…" else formatBytes(state.storage.cacheBytes),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceTwo)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            label.uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            letterSpacing = 0.8.sp,
        )
        Text(
            value,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
        )
    }
}

@Composable
private fun StorageRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.weight(1f),
        )
        Text(value, style = TimecodeTypography, color = TextPrimary)
    }
}

@Composable
private fun LinkRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        }
        Icon(
            CutIcons.ChevronRight,
            contentDescription = null,
            tint = TextTertiary,
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
private fun SettingsSectionLabel(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    Row(
        modifier = Modifier.padding(start = 2.dp, top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = TextTertiary,
                modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text.uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
        )
    }
}

/** Grouped settings surface: one card, hairline dividers between rows. */
@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceOne)
            .border(1.dp, HairlineSoft, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        content = content,
    )
}

@Composable
private fun SettingsDivider() {
    CapCutDivider(Modifier.padding(vertical = 11.dp))
}

@Composable
private fun SettingSwitch(
    title: String,
    description: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                description,
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = TextPrimary,
                checkedTrackColor = Signal,
                uncheckedThumbColor = TextTertiary,
                uncheckedTrackColor = SurfaceThree,
                uncheckedBorderColor = HairlineSoft,
            ),
        )
    }
}

@Composable
private fun InfoDialog(title: String, body: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceOne,
        shape = RoundedCornerShape(22.dp),
        title = { Text(title, color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                Text(body, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = Signal, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}
