package com.cutedit.app.domain.model

data class AppSettings(
    val defaultResolution: ExportResolution = ExportResolution.FULL_HD_1080,
    val defaultFps: Int = 30,
    val defaultQuality: ExportQuality = ExportQuality.HIGH,
    val defaultAspect: ProjectAspect = ProjectAspect.LANDSCAPE_16_9,
    val keepScreenOn: Boolean = true,
    val autoSave: Boolean = true,
    /** Show per-clip labels (speed, mute, filter) on the timeline. */
    val showClipBadges: Boolean = true,
    val hasCompletedOnboarding: Boolean = false,
)
