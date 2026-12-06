package com.cutedit.app.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cutedit.app.BuildConfig
import com.cutedit.app.core.designsystem.CutEditCard
import com.cutedit.app.core.designsystem.CutEditTopBar
import com.cutedit.app.core.designsystem.CutIcons
import com.cutedit.app.core.designsystem.Ink
import com.cutedit.app.core.designsystem.Mint
import com.cutedit.app.core.designsystem.SegmentedRows
import com.cutedit.app.core.designsystem.Signal
import com.cutedit.app.core.designsystem.SurfaceThree
import com.cutedit.app.core.designsystem.SurfaceTwo
import com.cutedit.app.core.designsystem.TextPrimary
import com.cutedit.app.core.designsystem.TextSecondary
import com.cutedit.app.core.designsystem.TextTertiary
import com.cutedit.app.domain.model.AppSettings
import com.cutedit.app.domain.model.ExportResolution

@Composable
fun SettingsRoute(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreen(
        settings = state.settings,
        onBack = onBack,
        onKeepScreenOn = viewModel::setKeepScreenOn,
        onAutoSave = viewModel::setAutoSave,
        onShowBadges = viewModel::setShowClipBadges,
        onResolution = viewModel::setDefaultResolution,
        onFps = viewModel::setDefaultFps,
    )
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onAutoSave: (Boolean) -> Unit,
    onShowBadges: (Boolean) -> Unit,
    onResolution: (ExportResolution) -> Unit,
    onFps: (Int) -> Unit,
) {
    Scaffold(
        containerColor = Ink,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
        ) {
            CutEditTopBar(
                title = "Settings",
                subtitle = "Tune how CutEdit works",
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
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        "EDITOR",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    CutEditCard {
                        SettingSwitch(
                            title = "Keep screen on",
                            description = "Stops the display from sleeping while the editor is open.",
                            checked = settings.keepScreenOn,
                            onChange = onKeepScreenOn,
                        )
                        Spacer(Modifier.height(4.dp))
                        SettingSwitch(
                            title = "Auto-save",
                            description = "Saves edits shortly after you make them, and when you leave the editor.",
                            checked = settings.autoSave,
                            onChange = onAutoSave,
                        )
                        Spacer(Modifier.height(4.dp))
                        SettingSwitch(
                            title = "Timeline badges",
                            description = "Shows speed, mute and transition labels on clips.",
                            checked = settings.showClipBadges,
                            onChange = onShowBadges,
                        )
                    }

                    Text(
                        "DEFAULT EXPORT",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    CutEditCard {
                        Text(
                            "Resolution for new projects",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                        )
                        Spacer(Modifier.height(10.dp))
                        SegmentedRows(
                            options = listOf("720p", "1080p"),
                            selectedIndex = if (settings.defaultResolution == ExportResolution.HD_720) 0 else 1,
                            onSelect = {
                                onResolution(
                                    if (it == 0) ExportResolution.HD_720 else ExportResolution.FULL_HD_1080,
                                )
                            },
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "Frame rate for new projects",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                        )
                        Spacer(Modifier.height(10.dp))
                        SegmentedRows(
                            options = listOf("30 fps", "60 fps"),
                            selectedIndex = if (settings.defaultFps >= 60) 1 else 0,
                            onSelect = { onFps(if (it == 0) 30 else 60) },
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "You can still change both settings per project before exporting.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary,
                        )
                    }

                    Text(
                        "ABOUT",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    CutEditCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .height(42.dp)
                                    .width(42.dp)
                                    .clip(CircleShape)
                                    .background(Signal.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                androidx.compose.material3.Icon(
                                    CutIcons.AutoAwesome,
                                    contentDescription = null,
                                    tint = Signal,
                                    modifier = Modifier.width(22.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "CutEdit",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                )
                                Text(
                                    "Version ${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextTertiary,
                                )
                            }
                            Text(
                                "MP4 · H.264",
                                style = MaterialTheme.typography.labelSmall,
                                color = Mint,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(SurfaceTwo)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Projects and imported media stay on this device. Exports are written to Gallery on Android 10+ " +
                                "and to app storage on older versions. CutEdit does not upload your media.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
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
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(description, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Ink,
                checkedTrackColor = Signal,
                uncheckedThumbColor = TextTertiary,
                uncheckedTrackColor = SurfaceThree,
            ),
        )
    }
}
