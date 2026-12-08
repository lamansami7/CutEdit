package com.cutedit.app.core.designsystem

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

// CutEdit palette. Tuned to the editing-studio look of CapCut: a near-black
// canvas, layered graphite surfaces and one electric-cyan accent that only
// appears on the things you can act on (export, playhead, selection, tools).
val Ink = Color(0xFF08080A)
val InkElevated = Color(0xFF0D0D10)
val SurfaceOne = Color(0xFF141418)
val SurfaceTwo = Color(0xFF1B1B21)
val SurfaceThree = Color(0xFF26262E)
val Hairline = Color(0xFF34343E)
val HairlineSoft = Color(0xFF22222A)

/** CapCut signature cyan. Always paired with [Ink] for readable contrast. */
val Signal = Color(0xFF06DFF6)
val SignalSoft = Color(0xFF0C3A43)
val Mint = Color(0xFF5CE1C1)
val MintSoft = Color(0xFF10322C)
val Amber = Color(0xFFFFC857)
val Violet = Color(0xFF9C8CFF)
val Sky = Color(0xFF6EC6FF)
val Danger = Color(0xFFFF5468)
val DangerSoft = Color(0xFF3A1A20)

// Editorial support colours. These never carry meaning on their own; they appear in
// generated artwork, icon chips and gradients so the studio has depth beyond one accent.
val Rose = Color(0xFFFF7A94)
val Gold = Color(0xFFFFD166)
val Ice = Color(0xFF9BE7FF)
val SignalDeep = Color(0xFF04A8BC)

/** Slightly translucent layered surface used for floating docks and player chrome. */
val SurfaceGlass = Color(0xE61A1A21)

val TextPrimary = Color(0xFFF7F7F8)
val TextSecondary = Color(0xFFA8A8B3)

/** Metadata grey. Kept above 4.5:1 on every surface so hints stay readable. */
val TextTertiary = Color(0xFF8C8C96)

// Timeline lanes. Clips stay dark so thumbnails read well; the lane tint and
// the selection outline carry the colour.
// Lane identity. Timeline chips and the matching tool panels both read these,
// so a track can never be cyan in one place and mint in another.
val VideoLaneAccent = Signal
val AudioLaneAccent = Sky
val TextLaneAccent = Amber

val VideoClipColor = Color(0xFF17333A)
val AudioClipColor = Color(0xFF1D2740)
val TextClipColor = Color(0xFF2A2011)

val Scrim = Color(0xCC000000)
val TimelineBackground = Color(0xFF0A0A0C)

val CutEditDarkColors = darkColorScheme(
    primary = Signal,
    onPrimary = Ink,
    primaryContainer = SignalSoft,
    onPrimaryContainer = Signal,
    secondary = Mint,
    onSecondary = Ink,
    secondaryContainer = MintSoft,
    onSecondaryContainer = Mint,
    tertiary = Violet,
    background = Ink,
    onBackground = TextPrimary,
    surface = SurfaceOne,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceTwo,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = SurfaceTwo,
    outline = Hairline,
    outlineVariant = HairlineSoft,
    error = Danger,
    onError = TextPrimary,
    errorContainer = DangerSoft,
    onErrorContainer = Danger,
    scrim = Scrim,
)
