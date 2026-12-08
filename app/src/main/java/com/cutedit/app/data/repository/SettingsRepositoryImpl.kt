package com.cutedit.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cutedit.app.domain.model.AppSettings
import com.cutedit.app.domain.model.ExportQuality
import com.cutedit.app.domain.model.ExportResolution
import com.cutedit.app.domain.model.ProjectAspect
import com.cutedit.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "cutedit_settings")

class SettingsRepositoryImpl(private val context: Context) : SettingsRepository {

    override val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs -> prefs.toSettings() }

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsDataStore.edit { prefs ->
            val updated = transform(prefs.toSettings())
            prefs[KEY_RESOLUTION] = updated.defaultResolution.name
            prefs[KEY_FPS] = updated.defaultFps
            prefs[KEY_QUALITY] = updated.defaultQuality.name
            prefs[KEY_ASPECT] = updated.defaultAspect.name
            prefs[KEY_KEEP_SCREEN_ON] = updated.keepScreenOn
            prefs[KEY_AUTO_SAVE] = updated.autoSave
            prefs[KEY_SHOW_BADGES] = updated.showClipBadges
            prefs[KEY_ONBOARDING] = updated.hasCompletedOnboarding
        }
    }

    private fun androidx.datastore.preferences.core.Preferences.toSettings(): AppSettings = AppSettings(
        defaultResolution = runCatching {
            ExportResolution.valueOf(this[KEY_RESOLUTION] ?: ExportResolution.FULL_HD_1080.name)
        }.getOrDefault(ExportResolution.FULL_HD_1080),
        defaultFps = (this[KEY_FPS] ?: 30).coerceIn(24, 60),
        defaultQuality = runCatching {
            ExportQuality.valueOf(this[KEY_QUALITY] ?: ExportQuality.HIGH.name)
        }.getOrDefault(ExportQuality.HIGH),
        defaultAspect = runCatching {
            ProjectAspect.valueOf(this[KEY_ASPECT] ?: ProjectAspect.LANDSCAPE_16_9.name)
        }.getOrDefault(ProjectAspect.LANDSCAPE_16_9),
        keepScreenOn = this[KEY_KEEP_SCREEN_ON] ?: true,
        autoSave = this[KEY_AUTO_SAVE] ?: true,
        showClipBadges = this[KEY_SHOW_BADGES] ?: true,
        hasCompletedOnboarding = this[KEY_ONBOARDING] ?: false,
    )

    private companion object {
        val KEY_RESOLUTION = stringPreferencesKey("default_resolution")
        val KEY_FPS = intPreferencesKey("default_fps")
        val KEY_QUALITY = stringPreferencesKey("default_quality")
        val KEY_ASPECT = stringPreferencesKey("default_aspect")
        val KEY_KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val KEY_AUTO_SAVE = booleanPreferencesKey("auto_save")
        val KEY_SHOW_BADGES = booleanPreferencesKey("show_clip_badges")
        val KEY_ONBOARDING = booleanPreferencesKey("onboarding_done")
    }
}
