package com.cutedit.app.domain.template

import com.cutedit.app.core.common.newId
import com.cutedit.app.domain.model.AudioClip
import com.cutedit.app.domain.model.FilterPreset
import com.cutedit.app.domain.model.MediaAsset
import com.cutedit.app.domain.model.MediaKind
import com.cutedit.app.domain.model.OverlayAlign
import com.cutedit.app.domain.model.OverlayFont
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.model.ProjectAspect
import com.cutedit.app.domain.model.TextOverlay
import com.cutedit.app.domain.model.Transition
import com.cutedit.app.domain.model.TransitionType
import com.cutedit.app.domain.model.VideoClip
import com.cutedit.app.domain.music.MusicCatalog

/**
 * Original CutEdit templates. Each one is a real, editable recipe: a canvas
 * ratio, a per-clip slot length, a grade, a transition, typography and one of
 * the sound-library tracks. Nothing here references another editor's assets or
 * wording, and no media is bundled — the user fills the slots with their own
 * clips, and every generated text layer and audio clip stays editable.
 */
enum class TemplateCategory(val label: String) {
    TRENDING("Trending"),
    VLOG("Vlog"),
    TRAVEL("Travel"),
    CELEBRATION("Big day"),
    PRODUCT("Product"),
    SCHOOL("Study"),
    SPORT("Sport"),
    GAMING("Gaming"),
    PHOTO("Photos"),
}

/** Decorative cover treatment, drawn in Compose so covers need no image assets. */
enum class TemplateCover {
    NEON,
    SUNSET,
    CONFETTI,
    PRODUCT,
    STUDY,
    SPORT,
    GAMING,
    PHOTO,
    RETRO,
    POSTCARD,
}

data class TemplateText(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val font: OverlayFont = OverlayFont.SANS,
    val sizeFraction: Float = 0.05f,
    val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val align: OverlayAlign = OverlayAlign.CENTER,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.5f,
    val backgroundEnabled: Boolean = false,
    val backgroundColorArgb: Int = 0xB3000000.toInt(),
)

data class TemplateSpec(
    val id: String,
    val name: String,
    val tagline: String,
    val category: TemplateCategory,
    val aspect: ProjectAspect,
    /** Each imported clip is trimmed to this length so the cut lands on the music. */
    val slotMs: Long,
    val maxSlots: Int,
    val musicTrackId: String?,
    val filter: FilterPreset,
    val transition: TransitionType,
    /** ARGB used for the generated cover and the template badge. */
    val accent: Long,
    val accentDeep: Long,
    val cover: TemplateCover,
    /** Display type on the cover. Kept short so it fits at every font scale. */
    val headline: String,
    val kicker: String,
    val texts: List<TemplateText>,
) {
    val slotSeconds: Float get() = slotMs / 1000f
    val totalDurationMs: Long get() = slotMs * maxSlots
    val totalDurationLabel: String
        get() {
            val seconds = totalDurationMs / 1000f
            return if (seconds % 1f == 0f) {
                "${seconds.toInt()}s"
            } else {
                String.format(java.util.Locale.US, "%.1fs", seconds)
            }
        }
    val musicTitle: String? get() = musicTrackId?.let { MusicCatalog.track(it)?.title }
    val durationLabel: String
        get() = buildString {
            append(maxSlots)
            append(if (maxSlots == 1) " clip" else " clips")
            append(" · ")
            append(trimZero(slotSeconds))
            append("s each")
        }

    private fun trimZero(value: Float): String =
        if (value % 1f == 0f) value.toInt().toString() else String.format(java.util.Locale.US, "%.1f", value)
}

object TemplateCatalog {

    val templates: List<TemplateSpec> = listOf(
        TemplateSpec(
            id = "neon-pulse",
            name = "Neon Pulse",
            tagline = "Fast city cuts with a cold neon grade.",
            category = TemplateCategory.TRENDING,
            aspect = ProjectAspect.PORTRAIT_9_16,
            slotMs = 2_400L,
            maxSlots = 6,
            musicTrackId = "neon-morning",
            filter = FilterPreset.COOL,
            transition = TransitionType.FADE,
            accent = 0xFF06DFF6,
            accentDeep = 0xFF0A2540,
            cover = TemplateCover.NEON,
            headline = "NEON\nPULSE",
            kicker = "AFTER DARK",
            texts = listOf(
                TemplateText(
                    text = "NEON PULSE",
                    startMs = 0,
                    endMs = 2_600,
                    font = OverlayFont.DISPLAY,
                    sizeFraction = 0.095f,
                    yFraction = 0.36f,
                ),
                TemplateText(
                    text = "city after dark",
                    startMs = 800,
                    endMs = 3_600,
                    font = OverlayFont.SANS,
                    sizeFraction = 0.042f,
                    yFraction = 0.52f,
                    colorArgb = 0xFF9FF6FF.toInt(),
                ),
            ),
        ),
        TemplateSpec(
            id = "golden-hour",
            name = "Golden Hour",
            tagline = "Slow, warm frames for the end of the day.",
            category = TemplateCategory.TRAVEL,
            aspect = ProjectAspect.PORTRAIT_9_16,
            slotMs = 3_000L,
            maxSlots = 5,
            musicTrackId = "golden-hour",
            filter = FilterPreset.WARM,
            transition = TransitionType.FADE,
            accent = 0xFFFFB36B,
            accentDeep = 0xFF7A3A1C,
            cover = TemplateCover.SUNSET,
            headline = "golden\nhour",
            kicker = "TRAVEL DIARY",
            texts = listOf(
                TemplateText(
                    text = "golden hour",
                    startMs = 0,
                    endMs = 3_000,
                    font = OverlayFont.SERIF,
                    sizeFraction = 0.105f,
                    yFraction = 0.34f,
                ),
                TemplateText(
                    text = "somewhere warm",
                    startMs = 900,
                    endMs = 4_000,
                    font = OverlayFont.SANS,
                    sizeFraction = 0.04f,
                    yFraction = 0.51f,
                ),
            ),
        ),
        TemplateSpec(
            id = "day-in-the-life",
            name = "Day in the Life",
            tagline = "Four honest frames from an ordinary day.",
            category = TemplateCategory.VLOG,
            aspect = ProjectAspect.PORTRAIT_9_16,
            slotMs = 3_200L,
            maxSlots = 4,
            musicTrackId = "fresh-start",
            filter = FilterPreset.WARM,
            transition = TransitionType.FADE,
            accent = 0xFF5CE1C1,
            accentDeep = 0xFF0A2E2A,
            cover = TemplateCover.PHOTO,
            headline = "day in\nthe life",
            kicker = "VLOG 01",
            texts = listOf(
                TemplateText(
                    text = "day in the life",
                    startMs = 0,
                    endMs = 3_200,
                    font = OverlayFont.SERIF,
                    sizeFraction = 0.075f,
                    align = OverlayAlign.START,
                    xFraction = 0.12f,
                    yFraction = 0.77f,
                ),
                TemplateText(
                    text = "no filter needed",
                    startMs = 900,
                    endMs = 4_200,
                    font = OverlayFont.MONO,
                    sizeFraction = 0.03f,
                    align = OverlayAlign.START,
                    xFraction = 0.16f,
                    yFraction = 0.89f,
                    colorArgb = 0xFFB8FFEE.toInt(),
                ),
            ),
        ),
        TemplateSpec(
            id = "the-big-day",
            name = "The Big Day",
            tagline = "A bright celebration cut for the group chat.",
            category = TemplateCategory.CELEBRATION,
            aspect = ProjectAspect.PORTRAIT_9_16,
            slotMs = 2_500L,
            maxSlots = 6,
            musicTrackId = "hands-up",
            filter = FilterPreset.WARM,
            transition = TransitionType.DISSOLVE,
            accent = 0xFFFFC857,
            accentDeep = 0xFF7A4A0A,
            cover = TemplateCover.CONFETTI,
            headline = "THE BIG\nDAY",
            kicker = "CELEBRATE",
            texts = listOf(
                TemplateText(
                    text = "THE BIG DAY",
                    startMs = 0,
                    endMs = 2_700,
                    font = OverlayFont.DISPLAY,
                    sizeFraction = 0.085f,
                    yFraction = 0.35f,
                    colorArgb = 0xFFFFE9A8.toInt(),
                ),
                TemplateText(
                    text = "wish you were here",
                    startMs = 900,
                    endMs = 3_800,
                    font = OverlayFont.SANS,
                    sizeFraction = 0.04f,
                    yFraction = 0.51f,
                ),
            ),
        ),
        TemplateSpec(
            id = "new-drop",
            name = "New Drop",
            tagline = "Punchy product beats with a square canvas.",
            category = TemplateCategory.PRODUCT,
            aspect = ProjectAspect.SQUARE_1_1,
            slotMs = 2_000L,
            maxSlots = 4,
            musicTrackId = "concrete",
            filter = FilterPreset.CINEMATIC,
            transition = TransitionType.SLIDE,
            accent = 0xFFFF5468,
            accentDeep = 0xFF3A0E16,
            cover = TemplateCover.PRODUCT,
            headline = "NEW\nDROP",
            kicker = "OUT NOW",
            texts = listOf(
                TemplateText(
                    text = "NEW DROP",
                    startMs = 0,
                    endMs = 2_200,
                    font = OverlayFont.DISPLAY,
                    sizeFraction = 0.08f,
                    yFraction = 0.8f,
                ),
                TemplateText(
                    text = "out now",
                    startMs = 700,
                    endMs = 3_200,
                    font = OverlayFont.MONO,
                    sizeFraction = 0.04f,
                    yFraction = 0.88f,
                    colorArgb = 0xFFFFC857.toInt(),
                ),
            ),
        ),
        TemplateSpec(
            id = "study-log",
            name = "Study Log",
            tagline = "Quiet landscape loops for a focus session.",
            category = TemplateCategory.SCHOOL,
            aspect = ProjectAspect.LANDSCAPE_16_9,
            slotMs = 4_000L,
            maxSlots = 4,
            musicTrackId = "midnight-study",
            filter = FilterPreset.COOL,
            transition = TransitionType.FADE,
            accent = 0xFF6EC6FF,
            accentDeep = 0xFF10233A,
            cover = TemplateCover.STUDY,
            headline = "study\nwith me",
            kicker = "2 HOURS",
            texts = listOf(
                TemplateText(
                    text = "study with me",
                    startMs = 0,
                    endMs = 3_800,
                    font = OverlayFont.SERIF,
                    sizeFraction = 0.062f,
                    align = OverlayAlign.START,
                    xFraction = 0.12f,
                    yFraction = 0.78f,
                    backgroundEnabled = true,
                ),
                TemplateText(
                    text = "no talking · lo-fi",
                    startMs = 1_000,
                    endMs = 4_500,
                    font = OverlayFont.MONO,
                    sizeFraction = 0.028f,
                    align = OverlayAlign.START,
                    xFraction = 0.2f,
                    yFraction = 0.86f,
                    colorArgb = 0xFF8FD9FF.toInt(),
                ),
            ),
        ),
        TemplateSpec(
            id = "game-day",
            name = "Game Day",
            tagline = "Eight quick hits for the highlight reel.",
            category = TemplateCategory.SPORT,
            aspect = ProjectAspect.LANDSCAPE_16_9,
            slotMs = 1_800L,
            maxSlots = 8,
            musicTrackId = "hands-up",
            filter = FilterPreset.ORIGINAL,
            transition = TransitionType.ZOOM,
            accent = 0xFF5CE1C1,
            accentDeep = 0xFF0C3330,
            cover = TemplateCover.SPORT,
            headline = "GAME\nDAY",
            kicker = "HIGHLIGHTS",
            texts = listOf(
                TemplateText(
                    text = "GAME DAY",
                    startMs = 0,
                    endMs = 2_000,
                    font = OverlayFont.DISPLAY,
                    sizeFraction = 0.07f,
                    align = OverlayAlign.START,
                    xFraction = 0.1f,
                    yFraction = 0.78f,
                ),
                TemplateText(
                    text = "final score",
                    startMs = 800,
                    endMs = 3_000,
                    font = OverlayFont.MONO,
                    sizeFraction = 0.032f,
                    align = OverlayAlign.START,
                    xFraction = 0.14f,
                    yFraction = 0.86f,
                    colorArgb = 0xFF5CE1C1.toInt(),
                ),
            ),
        ),
        TemplateSpec(
            id = "boss-rush",
            name = "Boss Rush",
            tagline = "Fast, punchy cuts for your best run.",
            category = TemplateCategory.GAMING,
            aspect = ProjectAspect.PORTRAIT_9_16,
            slotMs = 1_800L,
            maxSlots = 8,
            musicTrackId = "concrete",
            filter = FilterPreset.CINEMATIC,
            transition = TransitionType.ZOOM,
            accent = 0xFFB8FF3C,
            accentDeep = 0xFF17240A,
            cover = TemplateCover.GAMING,
            headline = "BOSS\nRUSH",
            kicker = "HIGH SCORE",
            texts = listOf(
                TemplateText(
                    text = "BOSS RUSH",
                    startMs = 0,
                    endMs = 1_900,
                    font = OverlayFont.DISPLAY,
                    sizeFraction = 0.08f,
                    yFraction = 0.36f,
                    colorArgb = 0xFFD6FF7A.toInt(),
                ),
                TemplateText(
                    text = "run it back",
                    startMs = 700,
                    endMs = 3_200,
                    font = OverlayFont.MONO,
                    sizeFraction = 0.034f,
                    yFraction = 0.5f,
                    colorArgb = 0xFFD6FF7A.toInt(),
                ),
            ),
        ),
        TemplateSpec(
            id = "photo-story",
            name = "Photo Story",
            tagline = "Turn stills into a soft, vintage reel.",
            category = TemplateCategory.PHOTO,
            aspect = ProjectAspect.PORTRAIT_9_16,
            slotMs = 4_000L,
            maxSlots = 5,
            musicTrackId = "sunday-window",
            filter = FilterPreset.VINTAGE,
            transition = TransitionType.FADE,
            accent = 0xFFD8BC8A,
            accentDeep = 0xFF3C2E1D,
            cover = TemplateCover.PHOTO,
            headline = "moments",
            kicker = "THIS YEAR",
            texts = listOf(
                TemplateText(
                    text = "moments",
                    startMs = 0,
                    endMs = 3_400,
                    font = OverlayFont.SERIF,
                    sizeFraction = 0.1f,
                    yFraction = 0.3f,
                ),
                TemplateText(
                    text = "this year",
                    startMs = 1_000,
                    endMs = 4_200,
                    font = OverlayFont.MONO,
                    sizeFraction = 0.032f,
                    yFraction = 0.39f,
                ),
            ),
        ),
        TemplateSpec(
            id = "retro-cut",
            name = "Retro Cut",
            tagline = "Off-centre frames and a 70s colour wash.",
            category = TemplateCategory.TRENDING,
            aspect = ProjectAspect.PORTRAIT_4_5,
            slotMs = 2_600L,
            maxSlots = 5,
            musicTrackId = "day-trip",
            filter = FilterPreset.VINTAGE,
            transition = TransitionType.SLIDE,
            accent = 0xFFFF8A5C,
            accentDeep = 0xFF3A1B10,
            cover = TemplateCover.RETRO,
            headline = "STAY\nGROOVY",
            kicker = "1978",
            texts = listOf(
                TemplateText(
                    text = "STAY GROOVY",
                    startMs = 0,
                    endMs = 2_500,
                    font = OverlayFont.DISPLAY,
                    sizeFraction = 0.075f,
                    yFraction = 0.28f,
                    colorArgb = 0xFFFFD166.toInt(),
                ),
                TemplateText(
                    text = "1978",
                    startMs = 600,
                    endMs = 3_000,
                    font = OverlayFont.MONO,
                    sizeFraction = 0.035f,
                    yFraction = 0.37f,
                ),
            ),
        ),
        TemplateSpec(
            id = "postcard",
            name = "Postcard",
            tagline = "Four calm frames in a 3:4 travel journal.",
            category = TemplateCategory.TRAVEL,
            aspect = ProjectAspect.PORTRAIT_3_4,
            slotMs = 3_500L,
            maxSlots = 4,
            musicTrackId = "wide-horizon",
            filter = FilterPreset.CINEMATIC,
            transition = TransitionType.FADE,
            accent = 0xFF9C8CFF,
            accentDeep = 0xFF231B4A,
            cover = TemplateCover.POSTCARD,
            headline = "POST\nCARD",
            kicker = "WISH YOU WERE HERE",
            texts = listOf(
                TemplateText(
                    text = "wish you were here",
                    startMs = 0,
                    endMs = 3_400,
                    font = OverlayFont.SERIF,
                    sizeFraction = 0.06f,
                    yFraction = 0.84f,
                    backgroundEnabled = true,
                ),
                TemplateText(
                    text = "postcard no. 04",
                    startMs = 1_200,
                    endMs = 4_000,
                    font = OverlayFont.MONO,
                    sizeFraction = 0.028f,
                    yFraction = 0.93f,
                ),
            ),
        ),
    )

    fun find(id: String?): TemplateSpec? = templates.firstOrNull { it.id == id }

    fun inCategory(category: TemplateCategory?): List<TemplateSpec> =
        if (category == null) templates else templates.filter { it.category == category }
}

/**
 * Applies a template recipe to a freshly imported project. Pure and testable:
 * it only rewrites project data, and every value it writes is a normal editable
 * project property (clip trim, grade, transition, text layer, audio clip).
 */
object TemplateComposer {

    private const val MIN_TEXT_WINDOW_MS = 300L
    private const val TRANSITION_MS = 400L

    fun compose(
        project: Project,
        template: TemplateSpec,
        musicAsset: MediaAsset?,
    ): Project {
        val clips = project.clips.mapIndexed { index, clip ->
            fitClip(project, clip, template, index)
        }
        val durationMs = clips.sumOf { it.durationMs }
        val overlays = buildOverlays(template, durationMs)
        val audio = buildAudio(template, musicAsset, durationMs)
        return project.copy(
            aspect = template.aspect,
            clips = clips,
            textOverlays = overlays,
            audioClips = if (audio != null) project.audioClips + audio else project.audioClips,
            assets = if (musicAsset != null) project.assets + musicAsset else project.assets,
        )
    }

    private fun fitClip(
        project: Project,
        clip: VideoClip,
        template: TemplateSpec,
        index: Int,
    ): VideoClip {
        val slot = if (clip.kind == MediaKind.IMAGE) {
            template.slotMs.coerceIn(500L, 30_000L)
        } else {
            val source = project.asset(clip.assetId)?.durationMs?.takeIf { it > 0L }
                ?: clip.trimEndMs
            slotSourceDuration(source, template.slotMs)
        }
        return clip.copy(
            trimStartMs = 0L,
            trimEndMs = if (clip.kind == MediaKind.IMAGE) slot else slot.coerceAtLeast(100L),
            filter = template.filter,
            transition = if (index == 0 || template.transition == TransitionType.NONE) {
                Transition()
            } else {
                Transition(template.transition, TRANSITION_MS.coerceAtMost(slot / 4L).coerceAtLeast(120L))
            },
        )
    }

    /** Keeps at least 100 ms of footage when a clip is shorter than the slot. */
    private fun slotSourceDuration(sourceMs: Long, slotMs: Long): Long =
        minOf(sourceMs.coerceAtLeast(100L), slotMs.coerceAtLeast(100L))

    private fun buildOverlays(template: TemplateSpec, durationMs: Long): List<TextOverlay> {
        if (durationMs < MIN_TEXT_WINDOW_MS) return emptyList()
        return template.texts.mapNotNull { text ->
            val end = text.endMs.coerceAtMost(durationMs)
            if (end < MIN_TEXT_WINDOW_MS) return@mapNotNull null
            val start = text.startMs.coerceIn(0L, (end - 200L).coerceAtLeast(0L))
            TextOverlay(
                id = newId(),
                text = text.text,
                startMs = start,
                endMs = end,
                font = text.font,
                fontSizeFraction = text.sizeFraction,
                colorArgb = text.colorArgb,
                backgroundColorArgb = text.backgroundColorArgb,
                backgroundEnabled = text.backgroundEnabled,
                align = text.align,
                xFraction = text.xFraction,
                yFraction = text.yFraction,
            )
        }
    }

    private fun buildAudio(
        template: TemplateSpec,
        musicAsset: MediaAsset?,
        durationMs: Long,
    ): AudioClip? {
        if (musicAsset == null) return null
        val sourceMs = musicAsset.durationMs.coerceAtLeast(100L)
        val playMs = minOf(sourceMs, durationMs.coerceAtLeast(1_000L))
        return AudioClip(
            id = newId(),
            assetId = musicAsset.id,
            timelineStartMs = 0L,
            trimStartMs = 0L,
            trimEndMs = playMs,
            volume = 0.8f,
            fadeInMs = 400L.coerceAtMost(playMs / 3L),
            fadeOutMs = 600L.coerceAtMost(playMs / 3L),
        )
    }
}
