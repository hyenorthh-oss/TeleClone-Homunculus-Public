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
    val cornerFillet: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val gratitudeText: Color,
    val accentPrimary: Color,
    val accentDeep: Color,
    val accentContainer: Color,
    val onAccent: Color,
    val sealTint: Color,
    val ornamentTint: Color,
    val topFlameColor: Color,
    val topFlameHalo: Color,
    val statusBoxBackground: Color,
    val statusBoxSurface: Color,
    val statusBoxBorder: Color,
    val statusBoxCorner: Color,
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
 * Edição fundopreto (Padrão):
 * - Fundo #050505, cards #0E0E10, bordas 1.dp #2A2A2E.
 * - Textos #EAE6DF (branco-osso), secundários #8E8E94, gratidão #808086.
 * - Jarras, título, linhas, losangos, rodapé e cantoneiras em #EAE6DF (zero tons roxos/lilases).
 * - Caixa de status #050505 com borda #2A2A2E e cantoneiras #EAE6DF.
 */
val DarkHomunculusPalette = HomunculusPalette(
    variant = HomunculusVariant.DARK,
    isDark = true,
    background = Color(0xFF050505),
    surfaceCard = Color(0xFF0E0E10),
    surfaceElevated = Color(0xFF17171A),
    borderSubtle = Color(0xFF2A2A2E),
    cornerFillet = Color(0xFFEAE6DF),
    textPrimary = Color(0xFFEAE6DF),
    textSecondary = Color(0xFF8E8E94),
    gratitudeText = Color(0xFF808086),
    accentPrimary = Color(0xFFEAE6DF),
    accentDeep = Color(0xFFEAE6DF),
    accentContainer = Color(0xFF1A1A1E),
    onAccent = Color(0xFF050505),
    sealTint = Color(0xFFEAE6DF),
    ornamentTint = Color(0xFFEAE6DF),
    topFlameColor = Color(0xFFFFFFFF),
    topFlameHalo = Color(0x66EAE6DF),
    statusBoxBackground = Color(0xFF050505),
    statusBoxSurface = Color(0xFF0E0E10),
    statusBoxBorder = Color(0xFF2A2A2E),
    statusBoxCorner = Color(0xFFEAE6DF),
    statusBoxTextPrimary = Color(0xFFEAE6DF),
    statusBoxTextSecondary = Color(0xFF8E8E94),
    statusNeonAccent = Color(0xFFEAE6DF),
    statusBoxSuccess = Color(0xFF2ECC71),
    statusBoxWarning = Color(0xFFF39C12),
    statusBoxDanger = Color(0xFFE53935),
    statusSuccess = Color(0xFF2ECC71),
    statusWarning = Color(0xFFF39C12),
    danger = Color(0xFFE53935),
)

/**
 * Edição fundolilas (Alternador para Lilás):
 * - Fundo #EEE4F5, cards #EBDFF3, bordas 1.dp #CFB4E2.
 * - Textos principais #2C183A, secundários / gratidão #623C7E.
 * - Jarras, título, linhas ornamentais e faixa do rodapé em preto #080808.
 * - Caixa de status #050505 com borda #CFB4E2 e cantoneiras #CFB4E2.
 */
val LilasHomunculusPalette = HomunculusPalette(
    variant = HomunculusVariant.LILAS,
    isDark = false,
    background = Color(0xFFEEE4F5),
    surfaceCard = Color(0xFFEBDFF3),
    surfaceElevated = Color(0xFFE2D1EE),
    borderSubtle = Color(0xFFCFB4E2),
    cornerFillet = Color(0xFFCFB4E2),
    textPrimary = Color(0xFF2C183A),
    textSecondary = Color(0xFF623C7E),
    gratitudeText = Color(0xFF623C7E),
    accentPrimary = Color(0xFF623C7E),
    accentDeep = Color(0xFF2E193D),
    accentContainer = Color(0xFFDFC9EE),
    onAccent = Color(0xFFFAF5FE),
    sealTint = Color(0xFF080808),
    ornamentTint = Color(0xFF080808),
    topFlameColor = Color(0xFF141216),
    topFlameHalo = Color(0x44141216),
    statusBoxBackground = Color(0xFF050505),
    statusBoxSurface = Color(0xFF141418),
    statusBoxBorder = Color(0xFFCFB4E2),
    statusBoxCorner = Color(0xFFCFB4E2),
    statusBoxTextPrimary = Color(0xFFEAE6DF),
    statusBoxTextSecondary = Color(0xFFCBB8DE),
    statusNeonAccent = Color(0xFFCFB4E2),
    statusBoxSuccess = Color(0xFF2ECC71),
    statusBoxWarning = Color(0xFFF39C12),
    statusBoxDanger = Color(0xFFE53935),
    statusSuccess = Color(0xFF1B8A4B),
    statusWarning = Color(0xFFB86B00),
    danger = Color(0xFFC62828),
)

val LocalHomunculusPalette = staticCompositionLocalOf { DarkHomunculusPalette }

fun paletteFor(variant: HomunculusVariant): HomunculusPalette = when (variant) {
    HomunculusVariant.DARK -> DarkHomunculusPalette
    HomunculusVariant.LILAS -> LilasHomunculusPalette
}
