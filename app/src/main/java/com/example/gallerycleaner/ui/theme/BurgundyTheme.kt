package com.example.gallerycleaner.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Old Money Burgundy. primary = Simpan (emas), secondary = Hapus (burgundy).
object Burgundy {
    // --- PRIMARY: Deep Vintage Burgundy & Oxblood ---
    val BurgundyImperial = Color(0xFF4A0E17)      // Utama Light Mode (Pekat & Berwibawa)
    val BurgundyVelvet = Color(0xFF6B1422)        // Aksen hover / elevated
    val BurgundyCrimsonMist = Color(0xFFE5B8BE)   // Utama Dark Mode (Lembut & Elegan)
    val BurgundyDeepWine = Color(0xFF2B060C)      // Bayangan terdalam / Dark Container

    // --- SECONDARY: Champagne & Antique Brass ---
    val ChampagneGold = Color(0xFFC5A059)         // Aksen mewah utama
    val AntiqueBrass = Color(0xFF9E7B3B)          // Emas tua untuk kontras teks/ikon
    val SoftGoldSilk = Color(0xFFF3E7CE)          // Container emas lembut

    // --- NEUTRALS: Warm Alabaster & Obsidian Charcoal ---
    val AlabasterPaper = Color(0xFFFAF7F2)        // Latar Light Mode (Kertas gading hangat)
    val LinenCream = Color(0xFFF2ECE1)            // Surface kartu Light Mode
    val WarmSandstone = Color(0xFFE5DDD0)         // Outline / Divider Light Mode

    val ObsidianVelvet = Color(0xFF120B0D)        // Latar Dark Mode (Hitam keunguan/merah gelap)
    val EspressoMahogany = Color(0xFF1D1215)      // Surface kartu Dark Mode
    val DarkBordeauxBorder = Color(0xFF3A2429)    // Outline / Divider Dark Mode

    // --- SEMANTIC & TEXT ---
    val InkCharcoal = Color(0xFF1E1718)           // Teks utama Light Mode (Bukan hitam mati)
    val MutedTaupe = Color(0xFF5C4F51)            // Teks sekunder Light Mode
    val IvoryText = Color(0xFFF5EFE6)             // Teks utama Dark Mode
    val DustyRoseGrey = Color(0xFFB8A9AC)         // Teks sekunder Dark Mode
}

@Immutable
data class OldMoneyExtendedColors(
    val goldAccent: Color,
    val goldMuted: Color,
    val subtleDivider: Color,
    val cardElevatedSurface: Color,
    val royalBurgundyGradient: Brush,
    val champagneGoldGradient: Brush,
    val velvetVignetteGradient: Brush
)

val LightExtendedColors = OldMoneyExtendedColors(
    goldAccent = Burgundy.AntiqueBrass,
    goldMuted = Burgundy.ChampagneGold.copy(alpha = 0.35f),
    subtleDivider = Burgundy.WarmSandstone,
    cardElevatedSurface = Color(0xFFFFFFFF),
    royalBurgundyGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF5C111D), Color(0xFF380910))
    ),
    champagneGoldGradient = Brush.linearGradient(
        colors = listOf(Color(0xFFD6B672), Color(0xFFA8833E))
    ),
    velvetVignetteGradient = Brush.verticalGradient(
        colors = listOf(Burgundy.AlabasterPaper, Burgundy.LinenCream)
    )
)

val DarkExtendedColors = OldMoneyExtendedColors(
    goldAccent = Burgundy.ChampagneGold,
    goldMuted = Burgundy.ChampagneGold.copy(alpha = 0.22f),
    subtleDivider = Burgundy.DarkBordeauxBorder,
    cardElevatedSurface = Color(0xFF25161A),
    royalBurgundyGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF4A0E17), Color(0xFF210509))
    ),
    champagneGoldGradient = Brush.linearGradient(
        colors = listOf(Color(0xFFE2C686), Color(0xFFB38E46))
    ),
    velvetVignetteGradient = Brush.verticalGradient(
        colors = listOf(Burgundy.EspressoMahogany, Burgundy.ObsidianVelvet)
    )
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

// Ganti FontFamily.Serif & FontFamily.SansSerif dengan custom FontFamily(Font(R.font...))
val EditorialSerif = FontFamily.Serif
val ClassicSans = FontFamily.SansSerif

val OldMoneyTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = EditorialSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 40.sp,
        lineHeight = 48.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = EditorialSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.25.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = EditorialSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.15.sp
    ),
    titleLarge = TextStyle(
        fontFamily = EditorialSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    titleMedium = TextStyle(
        fontFamily = ClassicSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.8.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = ClassicSans,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.25.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = ClassicSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.2.sp
    ),
    titleSmall = TextStyle(fontFamily = ClassicSans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = ClassicSans, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 18.sp, letterSpacing = 0.2.sp),
    labelMedium = TextStyle(fontFamily = ClassicSans, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.8.sp),
    labelLarge = TextStyle(
        fontFamily = ClassicSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 1.5.sp // Uppercase tracking untuk kesan mewah & tegas
    ),
    labelSmall = TextStyle(
        fontFamily = EditorialSerif,
        fontStyle = FontStyle.Italic,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp
    )
)

val OldMoneyShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),      // Tombol & Badge
    medium = RoundedCornerShape(8.dp),     // Kartu standar & Input field
    large = RoundedCornerShape(12.dp),     // Modal, BottomSheet, & Kartu Utama
    extraLarge = RoundedCornerShape(16.dp)
)

internal val LightBurgundyScheme = lightColorScheme(
    primary = Burgundy.AntiqueBrass,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF6D9DD),
    onPrimaryContainer = Burgundy.BurgundyDeepWine,
    secondary = Burgundy.BurgundyImperial,
    onSecondary = Burgundy.IvoryText,
    secondaryContainer = Burgundy.SoftGoldSilk,
    onSecondaryContainer = Color(0xFF3B2B0E),
    tertiary = Burgundy.BurgundyVelvet,
    onTertiary = Burgundy.IvoryText,
    background = Burgundy.AlabasterPaper,
    onBackground = Burgundy.InkCharcoal,
    surface = Burgundy.LinenCream,
    onSurface = Burgundy.InkCharcoal,
    surfaceVariant = Color(0xFFEBE3D5),
    onSurfaceVariant = Burgundy.MutedTaupe,
    outline = Burgundy.WarmSandstone,
    outlineVariant = Burgundy.ChampagneGold.copy(alpha = 0.4f),
    error = Color(0xFFB3261E),
    onError = Color.White
)

internal val DarkBurgundyScheme = darkColorScheme(
    primary = Burgundy.ChampagneGold,
    onPrimary = Color(0xFF261A04),
    primaryContainer = Burgundy.BurgundyImperial,
    onPrimaryContainer = Burgundy.IvoryText,
    secondary = Burgundy.BurgundyCrimsonMist,
    onSecondary = Burgundy.BurgundyDeepWine,
    secondaryContainer = Color(0xFF473514),
    onSecondaryContainer = Burgundy.SoftGoldSilk,
    tertiary = Color(0xFFD99B9B),
    onTertiary = Burgundy.BurgundyDeepWine,
    background = Burgundy.ObsidianVelvet,
    onBackground = Burgundy.IvoryText,
    surface = Burgundy.EspressoMahogany,
    onSurface = Burgundy.IvoryText,
    surfaceVariant = Color(0xFF2C1B20),
    onSurfaceVariant = Burgundy.DustyRoseGrey,
    outline = Burgundy.DarkBordeauxBorder,
    outlineVariant = Burgundy.ChampagneGold.copy(alpha = 0.3f),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)


object OldMoneyTheme {
    val extendedColors: OldMoneyExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalExtendedColors.current
}

/**
 * Bingkai garis ganda bergaya klasik (Double Hairline Frame) dengan aksen emas tipis.
 */
fun Modifier.aristocratDoubleBorder(
    outerColor: Color = Burgundy.ChampagneGold.copy(alpha = 0.65f),
    innerColor: Color = Burgundy.ChampagneGold.copy(alpha = 0.25f),
    cornerRadius: Dp = 8.dp,
    inset: Dp = 4.dp
): Modifier = this.drawBehind {
    val outerStroke = 1.dp.toPx()
    val innerStroke = 0.75.dp.toPx()
    val insetPx = inset.toPx()
    val radiusPx = cornerRadius.toPx()

    // Bingkai luar
    drawRoundRect(
        color = outerColor,
        topLeft = Offset.Zero,
        size = size,
        cornerRadius = CornerRadius(radiusPx, radiusPx),
        style = Stroke(width = outerStroke)
    )

    // Bingkai dalam (inset)
    if (size.width > insetPx * 2 && size.height > insetPx * 2) {
        val innerRadius = (radiusPx - insetPx).coerceAtLeast(0f)
        drawRoundRect(
            color = innerColor,
            topLeft = Offset(insetPx, insetPx),
            size = Size(size.width - insetPx * 2, size.height - insetPx * 2),
            cornerRadius = CornerRadius(innerRadius, innerRadius),
            style = Stroke(width = innerStroke)
        )
    }
}

/**
 * Permukaan Burgundy Beludru (Velvet Surface) dengan kilau cahaya sudut atas.
 */
fun Modifier.velvetBurgundySurface(
    cornerRadius: Dp = 10.dp
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .clip(shape)
        .background(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF6B1422), // Highlight beludru hangat
                    Color(0xFF420A13), // Burgundy utama
                    Color(0xFF28050A)  // Tepian gelap
                ),
                center = Offset(0f, 0f),
                radius = 900f
            )
        )
        .border(
            width = 1.dp,
            brush = DarkExtendedColors.champagneGoldGradient,
            shape = shape
        )
}

/**
 * Garis pemisah klasik dengan ornamen berlian emas di tengah.
 */
@Composable
fun AristocratOrnamentDivider(
    modifier: Modifier = Modifier,
    color: Color = OldMoneyTheme.extendedColors.goldAccent
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 0.75.dp,
            color = color.copy(alpha = 0.35f)
        )
        Box(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .size(6.dp)
                .rotate(45f)
                .background(color)
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 0.75.dp,
            color = color.copy(alpha = 0.35f)
        )
    }
}

/**
 * Kartu Keanggotaan / Konten Utama bergaya Heritage Velvet & Gold.
 */
@Composable
fun HeritageVelvetCard(
    eyebrow: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    footerContent: (@Composable () -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .velvetBurgundySurface(cornerRadius = 12.dp)
            .padding(6.dp)
            .aristocratDoubleBorder(cornerRadius = 8.dp, inset = 4.dp)
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = eyebrow.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = Burgundy.ChampagneGold
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = Burgundy.IvoryText
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Burgundy.DustyRoseGrey
            )
            if (footerContent != null) {
                Spacer(modifier = Modifier.height(6.dp))
                AristocratOrnamentDivider(color = Burgundy.ChampagneGold)
                Spacer(modifier = Modifier.height(4.dp))
                footerContent()
            }
        }
    }
}

/**
 * Tombol Utama bergaya Aristokrat (Solid Burgundy dengan garis tepi Emas).
 */
@Composable
fun AristocratPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(
            containerColor = Burgundy.BurgundyImperial,
            contentColor = Burgundy.IvoryText
        ),
        border = BorderStroke(1.dp, Burgundy.ChampagneGold)
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelLarge
        )
    }
}

/**
 * Kartu Editorial di atas latar Light/Dark biasa dengan bingkai garis ganda halus.
 */
@Composable
fun EditorialPaperCard(
    category: String,
    headline: String,
    body: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = OldMoneyTheme.extendedColors.cardElevatedSurface,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .padding(6.dp)
                .aristocratDoubleBorder(
                    outerColor = OldMoneyTheme.extendedColors.goldAccent.copy(alpha = 0.5f),
                    innerColor = OldMoneyTheme.extendedColors.subtleDivider,
                    cornerRadius = 6.dp,
                    inset = 3.dp
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(
                            color = OldMoneyTheme.extendedColors.goldAccent,
                            shape = RoundedCornerShape(1.dp)
                        )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = category.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = OldMoneyTheme.extendedColors.goldAccent
                )
            }
            Text(
                text = headline,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
