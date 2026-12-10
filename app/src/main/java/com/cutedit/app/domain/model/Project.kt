package com.cutedit.app.domain.model

import com.cutedit.app.core.common.formatProjectDate

/** Frame shape for a project. */
enum class ProjectAspect(val label: String, val ratio: Float) {
    LANDSCAPE_16_9("16:9", 16f / 9f),
    PORTRAIT_9_16("9:16", 9f / 16f),
    SQUARE_1_1("1:1", 1f),
    PORTRAIT_4_5("4:5", 4f / 5f),
    PORTRAIT_3_4("3:4", 3f / 4f),
}

enum class FilterPreset(val label: String) {
    ORIGINAL("Original"),
    WARM("Warm"),
    COOL("Cool"),
    VINTAGE("Vintage"),
    CINEMATIC("Cinematic"),
    MONOCHROME("B&W"),
    FADED("Faded"),
    GOLDEN("Golden"),
    TEAL("Teal"),
    NOIR("Noir"),
}

/**
 * A colour grade as neutral-relative numbers. Preview and export both build their own effect
 * chain from this recipe, so a clip looks the same on screen and in the MP4.
 *
 * [intensity] blends every value toward neutral, which gives filters a strength slider.
 */
data class FilterRecipe(
    val redScale: Float = 1f,
    val greenScale: Float = 1f,
    val blueScale: Float = 1f,
    /** HSL saturation adjustment, -100 (grey) to 100 (vivid). */
    val saturation: Float = 0f,
    /** -1..1, the same range Media3's Contrast effect uses. */
    val contrast: Float = 0f,
    /** -1..1, the same range Media3's Brightness effect uses. */
    val brightness: Float = 0f,
) {
    val isNeutral: Boolean
        get() = redScale == 1f && greenScale == 1f && blueScale == 1f &&
            saturation == 0f && contrast == 0f && brightness == 0f

    companion object {
        fun of(preset: FilterPreset, intensity: Float = 1f): FilterRecipe {
            val strength = intensity.coerceIn(0f, 1f)
            fun scale(target: Float): Float = 1f + (target - 1f) * strength
            fun amount(target: Float): Float = target * strength
            return when (preset) {
                FilterPreset.ORIGINAL -> FilterRecipe()
                FilterPreset.WARM -> FilterRecipe(
                    redScale = scale(1.10f),
                    greenScale = scale(1.02f),
                    blueScale = scale(0.90f),
                )
                FilterPreset.COOL -> FilterRecipe(
                    redScale = scale(0.90f),
                    greenScale = scale(1.01f),
                    blueScale = scale(1.12f),
                )
                FilterPreset.VINTAGE -> FilterRecipe(
                    redScale = scale(1.08f),
                    greenScale = scale(0.98f),
                    blueScale = scale(0.82f),
                    saturation = amount(-25f),
                )
                FilterPreset.CINEMATIC -> FilterRecipe(
                    redScale = scale(1.04f),
                    greenScale = scale(0.99f),
                    blueScale = scale(1.03f),
                    contrast = amount(0.18f),
                )
                FilterPreset.MONOCHROME -> FilterRecipe(saturation = amount(-100f))
                FilterPreset.FADED -> FilterRecipe(
                    redScale = scale(1.03f),
                    greenScale = scale(1.01f),
                    blueScale = scale(1.05f),
                    saturation = amount(-20f),
                    contrast = amount(-0.14f),
                    brightness = amount(0.05f),
                )
                FilterPreset.GOLDEN -> FilterRecipe(
                    redScale = scale(1.13f),
                    greenScale = scale(1.04f),
                    blueScale = scale(0.85f),
                    saturation = amount(12f),
                    contrast = amount(0.08f),
                    brightness = amount(0.03f),
                )
                FilterPreset.TEAL -> FilterRecipe(
                    redScale = scale(0.88f),
                    greenScale = scale(1.02f),
                    blueScale = scale(1.10f),
                    contrast = amount(0.12f),
                )
                FilterPreset.NOIR -> FilterRecipe(
                    saturation = amount(-100f),
                    contrast = amount(0.30f),
                    brightness = amount(-0.05f),
                )
            }
        }
    }
}

enum class TransitionType(val label: String) {
    NONE("None"),
    FADE("Fade"),
    DISSOLVE("Dissolve"),
    SLIDE("Slide"),
    ZOOM("Zoom"),
}

data class Transition(
    val type: TransitionType = TransitionType.NONE,
    val durationMs: Long = 400L,
) {
    val isActive: Boolean get() = type != TransitionType.NONE
}

enum class OverlayFont(val label: String) {
    SANS("Sans"),
    SERIF("Serif"),
    MONO("Mono"),
    DISPLAY("Display"),
}

enum class OverlayAlign(val label: String) {
    START("Left"),
    CENTER("Center"),
    END("Right"),
}

/** One-tap text looks inspired by the styles creators use on short video apps. */
enum class TextStylePreset(
    val label: String,
    val font: OverlayFont,
    val sizeFraction: Float,
    val colorArgb: Int,
    val backgroundEnabled: Boolean,
    val outlineEnabled: Boolean,
) {
    TITLE("Title", OverlayFont.DISPLAY, 0.11f, 0xFFFFFFFF.toInt(), false, true),
    CAPTION("Caption", OverlayFont.SANS, 0.055f, 0xFFFFFFFF.toInt(), true, false),
    LABEL("Label", OverlayFont.MONO, 0.045f, 0xFF5CF5FF.toInt(), false, false),
    POP("Pop", OverlayFont.DISPLAY, 0.15f, 0xFF5CF5FF.toInt(), false, true),
}

data class TextOverlay(
    val id: String,
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val font: OverlayFont = OverlayFont.SANS,
    /** Font size as a fraction of the video frame height (0.03 - 0.20). */
    val fontSizeFraction: Float = 0.07f,
    val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val backgroundColorArgb: Int = 0xB3000000.toInt(),
    val backgroundEnabled: Boolean = false,
    val align: OverlayAlign = OverlayAlign.CENTER,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.78f,
    /** Draws a contrasting stroke around the glyphs; ignored when a background block is on. */
    val outlineEnabled: Boolean = false,
    val outlineColorArgb: Int = 0xFF101014.toInt(),
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
    val isValid: Boolean get() = text.isNotBlank() && endMs > startMs
}

data class VideoClip(
    val id: String,
    val assetId: String,
    val kind: MediaKind,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val filter: FilterPreset = FilterPreset.ORIGINAL,
    /** -1..1, 0 is neutral. */
    val brightness: Float = 0f,
    /** -1..1, 0 is neutral. */
    val contrast: Float = 0f,
    /** -1..1, 0 is neutral. */
    val saturation: Float = 0f,
    val rotationDegrees: Int = 0,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 0f,
    val cropBottom: Float = 0f,
    val transition: Transition = Transition(),
    /** Strength of [filter], 0..1. Adjustments are not scaled. */
    val filterIntensity: Float = 1f,
    /** Crop the frame to the canvas instead of showing the whole picture. */
    val fillFrame: Boolean = false,
    /** Audio fade-in for this clip's own sound, in output-timeline milliseconds. */
    val audioFadeInMs: Long = 0L,
    val audioFadeOutMs: Long = 0L,
) {
    val hasAudioFade: Boolean get() = !isVisualImage && (audioFadeInMs > 0L || audioFadeOutMs > 0L)
    val sourceDurationMs: Long get() = (trimEndMs - trimStartMs).coerceAtLeast(0L)
    val durationMs: Long get() = (sourceDurationMs / speed.coerceAtLeast(0.25f)).toLong().coerceAtLeast(1L)
    val isVisualImage: Boolean get() = kind == MediaKind.IMAGE
    val hasAdjustments: Boolean
        get() = (filter != FilterPreset.ORIGINAL && filterIntensity > 0f) ||
            brightness != 0f || contrast != 0f || saturation != 0f
}

data class AudioClip(
    val id: String,
    val assetId: String,
    val timelineStartMs: Long,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val volume: Float = 1f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val isMuted: Boolean = false,
) {
    val durationMs: Long get() = (trimEndMs - trimStartMs).coerceAtLeast(0L)
    val timelineEndMs: Long get() = timelineStartMs + durationMs
}

data class Project(
    val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val aspect: ProjectAspect = ProjectAspect.LANDSCAPE_16_9,
    val thumbnailPath: String? = null,
    val clips: List<VideoClip> = emptyList(),
    val audioClips: List<AudioClip> = emptyList(),
    val textOverlays: List<TextOverlay> = emptyList(),
    val assets: List<MediaAsset> = emptyList(),
    val exportSettings: ExportSettings = ExportSettings(),
) {
    val assetMap: Map<String, MediaAsset> get() = assets.associateBy { it.id }
    val isEmpty: Boolean get() = clips.isEmpty()
    val clipCount: Int get() = clips.size
    val visualAssetCount: Int get() = clips.size

    fun asset(assetId: String): MediaAsset? = assets.firstOrNull { it.id == assetId }
    fun clip(clipId: String): VideoClip? = clips.firstOrNull { it.id == clipId }
    fun textOverlay(overlayId: String): TextOverlay? = textOverlays.firstOrNull { it.id == overlayId }
    fun audioClip(audioId: String): AudioClip? = audioClips.firstOrNull { it.id == audioId }
}

enum class ExportResolution(val shortSide: Int, val label: String) {
    HD_720(720, "720p"),
    FULL_HD_1080(1080, "1080p"),
}

enum class ExportQuality(val label: String, val bitrateFactor: Float) {
    STANDARD("Standard", 0.8f),
    HIGH("High", 1.15f),
    MAXIMUM("Maximum", 1.6f),
}

data class ExportSettings(
    val resolution: ExportResolution = ExportResolution.FULL_HD_1080,
    val fps: Int = 30,
    val quality: ExportQuality = ExportQuality.HIGH,
) {
    /** Output dimensions for a project aspect, rounded to even numbers for H.264. */
    fun outputSize(aspect: ProjectAspect): Pair<Int, Int> {
        val short = resolution.shortSide
        val long = (short * maxOf(aspect.ratio, 1f / aspect.ratio)).toInt()
        val (w, h) = if (aspect.ratio >= 1f) long to short else short to long
        return (w + (w % 2)) to (h + (h % 2))
    }

    fun bitrate(aspect: ProjectAspect): Int {
        val (w, h) = outputSize(aspect)
        val pixels = w.toLong() * h
        val base = when {
            pixels >= 1920L * 1080L -> 12_000_000
            pixels >= 1280L * 720L -> 7_500_000
            else -> 5_000_000
        }
        val fpsFactor = if (fps >= 60) 1.5f else 1f
        return (base * quality.bitrateFactor * fpsFactor).toInt()
    }
}

data class ProjectSummary(
    val id: String,
    val name: String,
    val updatedAt: Long,
    val thumbnailPath: String?,
    val durationMs: Long,
    val clipCount: Int,
) {
    val dateLabel: String get() = formatProjectDate(updatedAt)
}
