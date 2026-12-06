package com.cutedit.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cutedit.app.domain.model.AppSettings
import com.cutedit.app.domain.model.ExportResolution
import com.cutedit.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "cutedit_settings")

class SettingsRepositoryImpl(private val context: Context) : SettingsRepository {

    override val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            defaultResolution = runCatching {
                ExportResolution.valueOf(prefs[KEY_RESOLUTION] ?: ExportResolution.FULL_HD_1080.name)
            }.getOrDefault(ExportResolution.FULL_HD_1080),
            defaultFps = (prefs[KEY_FPS] ?: 30).coerceIn(24, 60),
            keepScreenOn = prefs[KEY_KEEP_SCREEN_ON] ?: true,
            autoSave = prefs[KEY_AUTO_SAVE] ?: true,
            showClipBadges = prefs[KEY_SHOW_BADGES] ?: true,
            hasCompletedOnboarding = prefs[KEY_ONBOARDING] ?: false,
        )
    }

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsDataStore.edit { prefs ->
            val current = AppSettings(
                defaultResolution = runCatching {
                    ExportResolution.valueOf(prefs[KEY_RESOLUTION] ?: ExportResolution.FULL_HD_1080.name)
                }.getOrDefault(ExportResolution.FULL_HD_1080),
                defaultFps = prefs[KEY_FPS] ?: 30,
                keepScreenOn = prefs[KEY_KEEP_SCREEN_ON] ?: true,
                autoSave = prefs[KEY_AUTO_SAVE] ?: true,
                showClipBadges = prefs[KEY_SHOW_BADGES] ?: true,
                hasCompletedOnboarding = prefs[KEY_ONBOARDING] ?: false,
            )
            val updated = transform(current)
            prefs[KEY_RESOLUTION] = updated.defaultResolution.name
            prefs[KEY_FPS] = updated.defaultFps
            prefs[KEY_KEEP_SCREEN_ON] = updated.keepScreenOn
            prefs[KEY_AUTO_SAVE] = updated.autoSave
            prefs[KEY_SHOW_BADGES] = updated.showClipBadges
            prefs[KEY_ONBOARDING] = updated.hasCompletedOnboarding
        }
    }

    private companion object {
        val KEY_RESOLUTION = stringPreferencesKey("default_resolution")
        val KEY_FPS = intPreferencesKey("default_fps")
        val KEY_KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val KEY_AUTO_SAVE = booleanPreferencesKey("auto_save")
        val KEY_SHOW_BADGES = booleanPreferencesKey("show_clip_badges")
        val KEY_ONBOARDING = booleanPreferencesKey("onboarding_done")
    }
}
