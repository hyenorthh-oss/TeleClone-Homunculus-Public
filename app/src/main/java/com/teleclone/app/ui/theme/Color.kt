package com.teleclone.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.teleclone.app.data.model.HomunculusVariant

@Immutable
data class HomunculusPalette(
    val variant: HomunculusVariant,
    val isDark: Boolean,
    val background: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentPrimary: Color,
    val accentDeep: Color,
    val accentContainer: Color,
    val onAccent: Color,
    val sealTint: Color,
    val statusBoxBackground: Color,
    val statusBoxSurface: Color,
    val statusBoxBorder: Color,
    val statusBoxTextPrimary: Color,
    val statusBoxTextSecondary: Color,
    val statusNeonAccent: Color,
    val statusBoxSuccess: Color,
    val statusBoxWarning: Color,
    val statusBoxDanger: Color,
    val statusSuccess: Color,
    val statusWarning: Color,
    val danger: Color,
)

/**
 * Variante Lilás (Padrão - fundolilas):
 * Fundo #EEE4F5, cards #EBDFF3, bordas 1.dp #CFB4E2,
 * textos #2C183A, acentos #623C7E / #2E193D,
 * caixa de status em preto profundo #050505 para destaque neon.
 */
val LilasHomunculusPalette = HomunculusPalette(
    variant = HomunculusVariant.LILAS,
    isDark = false,
    background = Color(0xFFEEE4F5),
    surfaceCard = Color(0xFFEBDFF3),
    surfaceElevated = Color(0xFFE2D1EE),
    borderSubtle = Color(0xFFCFB4E2),
    textPrimary = Color(0xFF2C183A),
    textSecondary = Color(0xFF623C7E),
    accentPrimary = Color(0xFF623C7E),
    accentDeep = Color(0xFF2E193D),
    accentContainer = Color(0xFFDFC9EE),
    onAccent = Color(0xFFFAF5FE),
    sealTint = Color(0xFF2C183A),
    statusBoxBackground = Color(0xFF050505),
    statusBoxSurface = Color(0xFF141418),
    statusBoxBorder = Color(0xFF9B6BC2),
    statusBoxTextPrimary = Color(0xFFEAE6DF),
    statusBoxTextSecondary = Color(0xFFCBB8DE),
    statusNeonAccent = Color(0xFFC77DFF),
    statusBoxSuccess = Color(0xFF2ECC71),
    statusBoxWarning = Color(0xFFF39C12),
    statusBoxDanger = Color(0xFFE53935),
    statusSuccess = Color(0xFF1B8A4B),
    statusWarning = Color(0xFFB86B00),
    danger = Color(0xFFC62828),
)

/**
 * Variante Dark (fundopreto):
 * Fundo #050505, cards #141418, bordas #2E2E36,
 * textos branco-osso #EAE6DF, acentos roxo alquímico #9B6BC2 / #E53935.
 */
val DarkHomunculusPalette = HomunculusPalette(
    variant = HomunculusVariant.DARK,
    isDark = true,
    background = Color(0xFF050505),
    surfaceCard = Color(0xFF141418),
    surfaceElevated = Color(0xFF1C1C22),
    borderSubtle = Color(0xFF2E2E36),
    textPrimary = Color(0xFFEAE6DF),
    textSecondary = Color(0xFFA79FB2),
    accentPrimary = Color(0xFF9B6BC2),
    accentDeep = Color(0xFFE53935),
    accentContainer = Color(0xFF251A31),
    onAccent = Color(0xFFEAE6DF),
    sealTint = Color(0xFFEAE6DF),
    statusBoxBackground = Color(0xFF050505),
    statusBoxSurface = Color(0xFF141418),
    statusBoxBorder = Color(0xFF9B6BC2),
    statusBoxTextPrimary = Color(0xFFEAE6DF),
    statusBoxTextSecondary = Color(0xFFB5AAC2),
    statusNeonAccent = Color(0xFF9B6BC2),
    statusBoxSuccess = Color(0xFF2ECC71),
    statusBoxWarning = Color(0xFFF39C12),
    statusBoxDanger = Color(0xFFE53935),
    statusSuccess = Color(0xFF2ECC71),
    statusWarning = Color(0xFFF39C12),
    danger = Color(0xFFE53935),
)

val LocalHomunculusPalette = staticCompositionLocalOf { LilasHomunculusPalette }

fun paletteFor(variant: HomunculusVariant): HomunculusPalette = when (variant) {
    HomunculusVariant.LILAS -> LilasHomunculusPalette
    HomunculusVariant.DARK -> DarkHomunculusPalette
}
