package com.example.gallerycleaner.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.em
import java.util.Locale

/** Palet Synthwave Noir: neon malam yang kalem. */
object Synthwave {
    val MidnightAsphalt = Color(0xFF0F1119)
    val IndigoGlass = Color(0xFF181C2A)
    val NightWell = Color(0xFF08090E)
    val SteelRim = Color(0xFF353D59)
    val Magenta = Color(0xFF9E2A6B)
    val Orchid = Color(0xFFC84B91)
    val Plum = Color(0xFF5C143D)
    val ChromeMist = Color(0xFFD5D9E8)
    val DuskGrey = Color(0xFF7E87A6)
    val Rose = Color(0xFFE5737F)
}

internal val SynthwaveDarkScheme = darkColorScheme(
    primary = Synthwave.Magenta,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Synthwave.Plum,
    onPrimaryContainer = Synthwave.ChromeMist,
    secondary = Synthwave.Orchid,
    onSecondary = Synthwave.NightWell,
    secondaryContainer = Synthwave.IndigoGlass,
    onSecondaryContainer = Synthwave.ChromeMist,
    background = Synthwave.MidnightAsphalt,
    onBackground = Synthwave.ChromeMist,
    surface = Synthwave.IndigoGlass,
    onSurface = Synthwave.ChromeMist,
    surfaceVariant = Synthwave.NightWell,
    onSurfaceVariant = Synthwave.DuskGrey,
    outline = Synthwave.SteelRim,
    error = Synthwave.Rose,
    onError = Synthwave.NightWell
)

/** Turunan terang agar pengaturan mode Terang tetap dihormati. */
internal val SynthwaveLightScheme = lightColorScheme(
    primary = Synthwave.Magenta,
    onPrimary = Color(0xFFFFFFFF),
    secondary = Synthwave.Plum,
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFECEDF5),
    onBackground = Color(0xFF181C2A),
    surface = Color(0xFFFBFBFF),
    onSurface = Color(0xFF181C2A),
    surfaceVariant = Color(0xFFDDDFEC),
    onSurfaceVariant = Color(0xFF4A5272),
    outline = Color(0xFFB7BBD3),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF)
)

/** Judul renggang dan data monospace, memakai fon bawaan perangkat. */
internal val SynthwaveTypography: Typography = GalleryTypography.copy(
    headlineMedium = GalleryTypography.headlineMedium.copy(letterSpacing = 0.14.em),
    titleLarge = GalleryTypography.titleLarge.copy(letterSpacing = 0.14.em),
    bodySmall = GalleryTypography.bodySmall.copy(fontFamily = FontFamily.Monospace),
    labelMedium = GalleryTypography.labelMedium.copy(fontFamily = FontFamily.Monospace),
    labelSmall = GalleryTypography.labelSmall.copy(fontFamily = FontFamily.Monospace)
)

/** Judul huruf besar khas Synthwave; tema lain tidak diubah. */
@Composable
@ReadOnlyComposable
fun themedHeading(text: String): String = if (LocalMaterialStyle.current == MaterialStyle.SYNTHWAVE) {
    text.uppercase(Locale.forLanguageTag("id-ID"))
} else {
    text
}
