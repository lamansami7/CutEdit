package com.cutedit.app.core.designsystem

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

// CutEdit signature palette: near-black ink, warm signal orange, cool mint.
val Ink = Color(0xFF0A0A0E)
val InkElevated = Color(0xFF101016)
val SurfaceOne = Color(0xFF16161E)
val SurfaceTwo = Color(0xFF1D1D27)
val SurfaceThree = Color(0xFF262632)
val Hairline = Color(0xFF31313E)
val HairlineSoft = Color(0xFF24242F)

val Signal = Color(0xFFFF7A45)
val SignalSoft = Color(0xFF3A241B)
val Mint = Color(0xFF63E6BE)
val MintSoft = Color(0xFF16332C)
val Amber = Color(0xFFFFC857)
val Violet = Color(0xFF9C8CFF)
val Sky = Color(0xFF6EC6FF)
val Danger = Color(0xFFFF5C6C)
val DangerSoft = Color(0xFF3A1C21)

val TextPrimary = Color(0xFFF6F5F8)
val TextSecondary = Color(0xFFA9A8B8)
val TextTertiary = Color(0xFF6F6E80)

val VideoTrackColor = Color(0xFF2D6C7A)
val VideoClipColor = Color(0xFF1E4B57)
val AudioTrackColor = Color(0xFF5B3F7A)
val AudioClipColor = Color(0xFF342449)
val TextTrackColor = Color(0xFF6B4D2C)
val TextClipColor = Color(0xFF3D2C1A)

val Scrim = Color(0xCC000000)
val TimelineBackground = Color(0xFF0E0E13)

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
