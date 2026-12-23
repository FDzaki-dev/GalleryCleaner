package com.example.gallerycleaner.ui.components

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.example.gallerycleaner.SettingsStore
import com.example.gallerycleaner.ui.theme.Cupertino
import com.example.gallerycleaner.ui.theme.LocalMaterialStyle
import com.example.gallerycleaner.ui.theme.MaterialStyle
import com.example.gallerycleaner.ui.theme.MidnightGlass
import com.example.gallerycleaner.ui.theme.Neumorph
import com.example.gallerycleaner.ui.theme.NeumorphShape
import com.example.gallerycleaner.ui.theme.Painted
import com.example.gallerycleaner.ui.theme.PaintedShape
import com.example.gallerycleaner.ui.theme.SkeuoLite

/**
 * Shared full-width CTA button for every color style — the `Button`
 * equivalent of `GlassCard`. Same [LocalMaterialStyle] branch point
 * (Batch27): Signature renders the original glass glow button unchanged;
 * Amber Reserve renders a distinct skeuomorphism-lite button; Indigo Noir
 * renders a distinct Cupertino (iOS) button as of Batch77 (was Glass since
 * Batch27 — see `MaterialStyle.kt`).
 *
 * The press behaviors are deliberately different MECHANISMS, not just
 * different colors — this is the material-language distinction, applied
 * to interaction feedback rather than just idle appearance:
 * - **Glass** (unchanged): press = brighter glow-tinted label + warmer
 *   border gradient. Floating glass doesn't get physically "pushed", so
 *   feedback reads as a light/glow change.
 * - **Skeuo-lite** (unused as of Batch36 — see `MaterialStyle.kt`): press
 *   = `skeuoPanel` → `skeuoInset` swap, shadow disappears and fill/bevel
 *   reverse to the recessed variant.
 * - **Neumorph** (Batch36, Amber Reserve): press = both offset shadow
 *   layers disappear and the flat fill swaps from [Neumorph.ClassicBrass]
 *   to [Neumorph.ClassicBrassPressed] (a darkened derivative of the same
 *   hue, not a new color) — same "shadow gone + fill swap" mechanism as
 *   skeuo-lite's press feedback, via `NeumorphSurface`'s `pressed` param
 *   instead of a manual `skeuoPanel`/`skeuoInset` modifier swap.
 * - **Cupertino** (Batch77, Indigo Noir): press = the WHOLE control (soft
 *   shadow + flat fill + label together) dims via `Modifier.alpha()` to
 *   [Cupertino.PRESSED_ALPHA] — no fill-color swap and no shadow removal,
 *   genuinely the third mechanism, via `CupertinoSurface`'s `pressed`
 *   param.
 * - **Painted** (Batch119, Sage Wash): press = a Material-3-style
 *   state-layer scrim ([Painted.PressedScrim]) drawn over the fill, and
 *   the watercolor wash blobs are skipped while pressed (so the scrim
 *   isn't fighting the same translucent blobs) — the 4th genuinely
 *   distinct mechanism, via `PaintedSurface`'s `pressed`/`showWash`
 *   params. See that file's doc comment for the full 4-way comparison.
 *
 * [Batch138] "Animate on buttons" (ROADMAP Fase E, Cleaning Options item
 * #5/9, `SettingsStore.animateButtonsEnabledFlow`): a subtle press-scale
 * shrink (1f -> 0.96f) is layered on top of whichever style-specific
 * feedback above is active, via a single `modifier` shadow at the top of
 * this function — none of the 5 branches below were touched. Off = scale
 * pinned to 1f (`Modifier.scale(1f)` is a documented no-op, so the 5
 * branches' own feedback is byte-for-byte unaffected either way).
 */
@Composable
fun GlassButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val style = LocalMaterialStyle.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    // [Batch138] See doc comment above. Local SettingsStore, same pattern
    // as VideoPlayerSurface (SwipeScreenCard.kt) — 0 of this composable's
    // 6 call sites need a new parameter threaded through.
    val context = LocalContext.current
    val settingsStore = remember { SettingsStore(context) }
    val animateButtonsEnabled by settingsStore.animateButtonsEnabledFlow.collectAsStateWithLifecycle(initialValue = true)
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && animateButtonsEnabled) 0.96f else 1f,
        label = "glassButtonPressScale"
    )
    @Suppress("NAME_SHADOWING")
    val modifier = modifier.scale(pressScale)

    when (style) {
        MaterialStyle.GLASS -> {
            val edgeBrush = if (isPressed) {
                Brush.linearGradient(
                    listOf(MidnightGlass.GlowBlue.copy(alpha = 0.9f), MidnightGlass.EdgeFade, MidnightGlass.EdgeShadow)
                )
            } else {
                MidnightGlass.EdgeGradient
            }
            Box(
                modifier = modifier
                    .height(52.dp)
                    .glassPanel(shape = RoundedCornerShape(16.dp), elevation = 6.dp, edge = edgeBrush)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null, // custom glow feedback below stands in for the ripple
                        onClick = onClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    color = if (isPressed) MidnightGlass.GlowBlue else MidnightGlass.TextBright,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
        MaterialStyle.SKEUO_LITE -> {
            Box(
                modifier = modifier
                    .height(52.dp)
                    .let {
                        if (isPressed) it.skeuoInset(shape = RoundedCornerShape(14.dp))
                        else it.skeuoPanel(shape = RoundedCornerShape(14.dp), elevation = 5.dp)
                    }
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null, // deboss swap above stands in for the ripple
                        onClick = onClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    color = if (isPressed) SkeuoLite.AccentBrass else SkeuoLite.TextBright,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
        MaterialStyle.NEUMORPH -> {
            // Batch36: Brass fill (the spec's "10% Accent — khusus tombol
            // CTA utama") rather than NeumorphSurface's NavyCard default —
            // this IS the CTA. Text is Neumorph.TextOnBrass unconditionally
            // (pressed or not), per the spec's explicit WCAG button-text
            // rule — unlike Glass/Skeuo-lite above, there's no "pressed
            // color" swap for the TEXT here, only the surface swaps.
            NeumorphSurface(
                modifier = modifier.height(52.dp),
                shape = NeumorphShape.Button,
                pressed = isPressed,
                fillColor = Neumorph.ClassicBrass,
                pressedFillColor = Neumorph.ClassicBrassPressed,
                shadowElevation = 6.dp,
                shadowOffset = 4.dp,
                contentPadding = 0.dp,
                onClick = onClick,
                interactionSource = interactionSource // indication=null handled inside NeumorphSurface
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = text,
                        color = Neumorph.TextOnBrass,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        }
        MaterialStyle.CUPERTINO -> {
            // Batch77: unlike Glass (fill/edge swap) or Neumorph (shadow
            // removal + fill swap), Cupertino's real press mechanic is
            // whole-control `.alpha()` dimming (see CupertinoSurface's doc
            // comment) — so there's no separate "pressed" fill or text
            // color to compute here; `pressed = isPressed` alone drives
            // the dim, same as CupertinoSurface's other call site
            // (GlassCard.kt). `showHairline = false` because a solid
            // accent-filled CTA doesn't want a border, unlike a grouped
            // card.
            CupertinoSurface(
                modifier = modifier.height(52.dp),
                shape = RoundedCornerShape(14.dp),
                pressed = isPressed,
                fillColor = Cupertino.AccentFill,
                shadowElevation = 6.dp,
                showHairline = false,
                contentPadding = 0.dp,
                onClick = onClick,
                interactionSource = interactionSource // indication=null handled inside CupertinoSurface
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = text,
                        color = Cupertino.TextOnAccent,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        }
        MaterialStyle.PAINTED -> {
            // Batch119: CTA fill reuses this theme's own Keep-associated
            // accent (Painted.Moss) — same "theme's own accent becomes the
            // CTA fill" choice Amber Reserve's ClassicBrass and Cupertino's
            // AccentFill (PeriwinkleKeep) already make. showWash = false:
            // a solid accent CTA doesn't want the multi-blob card texture
            // competing with its own label; showBrushStroke stays true so
            // the CTA still carries this theme's signature painted edge.
            PaintedSurface(
                modifier = modifier.height(52.dp),
                shape = PaintedShape.Button,
                pressed = isPressed,
                fillColor = Painted.Moss,
                showWash = false,
                contentPadding = 0.dp,
                onClick = onClick,
                interactionSource = interactionSource // indication=null handled inside PaintedSurface
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = text,
                        color = Painted.TextOnAccent,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        }
    }
}
