package com.example.gallerycleaner.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Palet Nocturnal Mangrove: laut dalam dan kanopi bakau. */
object Mangrove {
    val AbyssalOceanDeep = Color(0xFF06111A)
    val MangroveTideDark = Color(0xFF0B1C26)
    val BrackishWaterMid = Color(0xFF112936)
    val MoonlightMist = Color(0xFF193847)
    val BiolumeTeal = Color(0xFF38B2AC)
    val MangroveLeaf = Color(0xFF2F855A)
    val FireflyMoss = Color(0xFF68D391)
    val PeatBarkBronze = Color(0xFFA0825A)
    val FoamWhite = Color(0xFFE2E8F0)
    val SeafoamMuted = Color(0xFF94A3B8)
    val DeepWaterText = Color(0xFF04141A)
    val CoralWarning = Color(0xFFE57373)
}

internal val MangroveDarkScheme = darkColorScheme(
    primary = Mangrove.BiolumeTeal,
    onPrimary = Mangrove.DeepWaterText,
    primaryContainer = Mangrove.BrackishWaterMid,
    onPrimaryContainer = Mangrove.FoamWhite,
    secondary = Mangrove.MangroveLeaf,
    onSecondary = Mangrove.FoamWhite,
    secondaryContainer = Color(0xFF14362B),
    onSecondaryContainer = Mangrove.FireflyMoss,
    tertiary = Mangrove.PeatBarkBronze,
    onTertiary = Mangrove.DeepWaterText,
    background = Mangrove.AbyssalOceanDeep,
    onBackground = Mangrove.FoamWhite,
    surface = Mangrove.MangroveTideDark,
    onSurface = Mangrove.FoamWhite,
    surfaceVariant = Mangrove.BrackishWaterMid,
    onSurfaceVariant = Mangrove.SeafoamMuted,
    outline = Mangrove.MoonlightMist,
    error = Mangrove.CoralWarning,
    onError = Mangrove.DeepWaterText
)

/** Turunan terang agar pengaturan mode Terang tetap dihormati. */
internal val MangroveLightScheme = lightColorScheme(
    primary = Color(0xFF17706B),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF276749),
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF7A5F3B),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFE9F3F1),
    onBackground = Color(0xFF0B1C26),
    surface = Color(0xFFF8FCFB),
    onSurface = Color(0xFF0B1C26),
    surfaceVariant = Color(0xFFD6E7E4),
    onSurfaceVariant = Color(0xFF3F5663),
    outline = Color(0xFFA8CBC4),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF)
)

/** Warna dekorasi latar. */
@Immutable
data class MangroveColors(
    val waterTop: Color,
    val waterBottom: Color,
    val rootSilhouette: Color,
    val subtleGlow: Color,
    val ripple: Color
)

internal val MangroveDarkColors = MangroveColors(
    waterTop = Mangrove.AbyssalOceanDeep,
    waterBottom = Color(0xFF09222E),
    rootSilhouette = Color(0xFF040B10),
    subtleGlow = Mangrove.BiolumeTeal.copy(alpha = 0.08f),
    ripple = Mangrove.MoonlightMist.copy(alpha = 0.35f)
)

internal val MangroveLightColors = MangroveColors(
    waterTop = Color(0xFFE9F3F1),
    waterBottom = Color(0xFFD6E7E4),
    rootSilhouette = Color(0xFFC3DAD5),
    subtleGlow = Mangrove.BiolumeTeal.copy(alpha = 0.10f),
    ripple = Color(0xFFA8CBC4)
)

val LocalMangroveColors = staticCompositionLocalOf { MangroveDarkColors }

/** Bingkai kartu; dibuat sekali. */
internal val MangroveEdge: Brush = Brush.linearGradient(
    listOf(
        Mangrove.BiolumeTeal.copy(alpha = 0.25f),
        Mangrove.MoonlightMist.copy(alpha = 0.4f),
        Mangrove.MangroveLeaf.copy(alpha = 0.20f)
    )
)
