package com.longweekend.optimizer.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The app's palette. Screens use the named colours below (TealPrimary, SurfaceBg, …), which
 * resolve to the light or dark set provided by [LongWeekendTheme].
 */
@Immutable
data class AppColors(
    // Primary brand palette (Teal)
    val tealPrimary: Color,
    val tealPrimaryContainer: Color,
    val tealOnPrimary: Color,
    val tealOnPrimaryContainer: Color,
    val tealPrimaryFixed: Color,
    val tealPrimaryFixedDim: Color,
    val tealOnPrimaryFixed: Color,
    // Secondary accent palette (Amber / Gold)
    val amberSecondary: Color,
    val amberSecondaryContainer: Color,
    val amberOnSecondaryContainer: Color,
    val amberSecondaryFixed: Color,
    val amberOnSecondaryFixed: Color,
    val amberOnSecondary: Color,
    // Surfaces & Backgrounds
    val surfaceBg: Color,
    val surfaceLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    // Text & Outlines
    val textOnSurface: Color,
    val textOnSurfaceVariant: Color,
    val outlineVariant: Color,
    val outline: Color,
    // Error / Alert
    val error: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    // Filled highlight blocks (leave days, the "Total" tile): tonal teal in each theme
    val highlightFill: Color,
    val onHighlightFill: Color,
    val onHighlightFillMuted: Color,
    val highlightAccent: Color,
    // Selected chips and options: a tonal fill, not a heavy solid block
    val selectedFill: Color,
    val onSelectedFill: Color,
    // Hairline around cards; replaces drop shadows
    val cardBorder: Color,
    val isDark: Boolean
)

/**
 * Light theme: a calm, neutral base. Large areas stay pale (selected options are tonal, holidays
 * are a soft apricot), and only one primary action per screen uses the solid teal.
 */
val LightAppColors = AppColors(
    tealPrimary = Color(0xFF1F5C55),
    tealPrimaryContainer = Color(0xFF2E6F68),
    tealOnPrimary = Color(0xFFFFFFFF),
    tealOnPrimaryContainer = Color(0xFFCFEBE6),
    tealPrimaryFixed = Color(0xFFDDF0EC),
    tealPrimaryFixedDim = Color(0xFFBFE2DB),
    tealOnPrimaryFixed = Color(0xFF123F3A),
    amberSecondary = Color(0xFF8A5A00),
    amberSecondaryContainer = Color(0xFFFCE3B4),
    amberOnSecondaryContainer = Color(0xFF5C3A00),
    amberSecondaryFixed = Color(0xFFFDF0DA),
    amberOnSecondaryFixed = Color(0xFF4A2F00),
    amberOnSecondary = Color(0xFFFFFFFF),
    surfaceBg = Color(0xFFF7F8F6),
    surfaceLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F5F4),
    surfaceContainer = Color(0xFFEDF0EF),
    surfaceContainerHigh = Color(0xFFE6EAE9),
    surfaceContainerHighest = Color(0xFFDFE4E3),
    textOnSurface = Color(0xFF1C2422),
    textOnSurfaceVariant = Color(0xFF55605E),
    outlineVariant = Color(0xFFD5DBD9),
    outline = Color(0xFF7A8482),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFFCE4E1),
    onErrorContainer = Color(0xFF8C1D18),
    highlightFill = Color(0xFFCDEBE5),
    onHighlightFill = Color(0xFF123F3A),
    onHighlightFillMuted = Color(0xFF2E6F68),
    highlightAccent = Color(0xFF1F5C55),
    selectedFill = Color(0xFFDDF0EC),
    onSelectedFill = Color(0xFF123F3A),
    cardBorder = Color(0xFFE2E6E4),
    isDark = false
)

/** Same roles as [LightAppColors]: "Teal primary" is light teal on dark, amber blocks are toned down. */
val DarkAppColors = AppColors(
    tealPrimary = Color(0xFF81AEA4),
    tealPrimaryContainer = Color(0xFF709F92),
    tealOnPrimary = Color(0xFF102D29),
    tealOnPrimaryContainer = Color(0xFF0B2622),
    tealPrimaryFixed = Color(0xFF1C322F),
    tealPrimaryFixedDim = Color(0xFF284842),
    tealOnPrimaryFixed = Color(0xFF9DBEB7),
    amberSecondary = Color(0xFFC39E6D),
    amberSecondaryContainer = Color(0xFF392F20),
    amberOnSecondaryContainer = Color(0xFFD1B68B),
    amberSecondaryFixed = Color(0xFF342B1F),
    amberOnSecondaryFixed = Color(0xFFCCB58E),
    amberOnSecondary = Color(0xFF472A00),
    surfaceBg = Color(0xFF0E1415),
    surfaceLowest = Color(0xFF151C1D),
    surfaceContainerLow = Color(0xFF1B2324),
    surfaceContainer = Color(0xFF202A2B),
    surfaceContainerHigh = Color(0xFF263031),
    surfaceContainerHighest = Color(0xFF2B3536),
    textOnSurface = Color(0xFFBEC7C2),
    textOnSurfaceVariant = Color(0xFF9EACA7),
    outlineVariant = Color(0xFF404E4B),
    outline = Color(0xFF828F8C),
    error = Color(0xFFE7A29A),
    errorContainer = Color(0xFF562D2D),
    onErrorContainer = Color(0xFFF4C7C1),
    highlightFill = Color(0xFF1F3E3A),
    onHighlightFill = Color(0xFFAECFC5),
    onHighlightFillMuted = Color(0xFF98B8B0),
    highlightAccent = Color(0xFF87B5A9),
    selectedFill = Color(0xFF203934),
    onSelectedFill = Color(0xFFA4C9C0),
    cardBorder = Color(0xFF293332),
    isDark = true
)

/** Keep large OLED surfaces black. Reserve colour for content, controls and selected dates. */
val OledAppColors = AppColors(
    tealPrimary = Color(0xFF79A59B),
    tealPrimaryContainer = Color(0xFF69968B),
    tealOnPrimary = Color(0xFF081D19),
    tealOnPrimaryContainer = Color(0xFF071B18),
    tealPrimaryFixed = Color(0xFF132925),
    tealPrimaryFixedDim = Color(0xFF16302C),
    tealOnPrimaryFixed = Color(0xFF9EC5BB),
    amberSecondary = Color(0xFFB99767),
    amberSecondaryContainer = Color(0xFF292015),
    amberOnSecondaryContainer = Color(0xFFC6AC80),
    amberSecondaryFixed = Color(0xFF201A12),
    amberOnSecondaryFixed = Color(0xFFB8A27C),
    amberOnSecondary = Color(0xFF472A00),
    surfaceBg = Color(0xFF000000),
    surfaceLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF000000),
    surfaceContainer = Color(0xFF0F1413),
    surfaceContainerHigh = Color(0xFF151A19),
    surfaceContainerHighest = Color(0xFF1D2423),
    textOnSurface = Color(0xFFACB6B1),
    textOnSurfaceVariant = Color(0xFF8B9995),
    outlineVariant = Color(0xFF29312F),
    outline = Color(0xFF747F7C),
    error = Color(0xFFDC9992),
    errorContainer = Color(0xFF442423),
    onErrorContainer = Color(0xFFEBB6AE),
    // Deep teal blocks with light text instead of bright fills: far fewer lit pixels
    highlightFill = Color(0xFF15312B),
    onHighlightFill = Color(0xFFA6C9C0),
    onHighlightFillMuted = Color(0xFF93B8B0),
    highlightAccent = Color(0xFF79A59B),
    selectedFill = Color(0xFF102621),
    onSelectedFill = Color(0xFFA4C9C0),
    cardBorder = Color(0xFF293431),
    isDark = true
)

val LocalAppColors = staticCompositionLocalOf { LightAppColors }

// Named colours used across the UI; each resolves against the current theme
val TealPrimary: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.tealPrimary
val TealPrimaryContainer: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.tealPrimaryContainer
val TealOnPrimary: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.tealOnPrimary
val TealOnPrimaryContainer: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.tealOnPrimaryContainer
val TealPrimaryFixed: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.tealPrimaryFixed
val TealPrimaryFixedDim: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.tealPrimaryFixedDim
val TealOnPrimaryFixed: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.tealOnPrimaryFixed

val AmberSecondary: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.amberSecondary
val AmberSecondaryContainer: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.amberSecondaryContainer
val AmberOnSecondaryContainer: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.amberOnSecondaryContainer
val AmberSecondaryFixed: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.amberSecondaryFixed
val AmberOnSecondaryFixed: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.amberOnSecondaryFixed
val AmberOnSecondary: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.amberOnSecondary

val SurfaceBg: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.surfaceBg
val SurfaceLowest: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.surfaceLowest
val SurfaceContainerLow: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.surfaceContainerLow
val SurfaceContainer: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.surfaceContainer
val SurfaceContainerHigh: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.surfaceContainerHigh
val SurfaceContainerHighest: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.surfaceContainerHighest

val TextOnSurface: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.textOnSurface
val TextOnSurfaceVariant: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.textOnSurfaceVariant
val OutlineVariant: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.outlineVariant
val OutlineColor: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.outline

val ErrorRed: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.error
val ErrorContainer: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.errorContainer
val OnErrorContainer: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.onErrorContainer

val HighlightFill: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.highlightFill
val OnHighlightFill: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.onHighlightFill
val OnHighlightFillMuted: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.onHighlightFillMuted
val HighlightAccent: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.highlightAccent
val SelectedFill: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.selectedFill
val OnSelectedFill: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.onSelectedFill
val CardBorder: Color @Composable @ReadOnlyComposable get() = LocalAppColors.current.cardBorder
