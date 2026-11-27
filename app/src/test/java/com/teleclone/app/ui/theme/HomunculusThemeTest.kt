package com.teleclone.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.teleclone.app.data.model.HomunculusAppearance
import com.teleclone.app.data.model.HomunculusBackdropMode
import com.teleclone.app.data.model.HomunculusVariant
import com.teleclone.app.ui.homunculus.HomunculusAssets
import com.teleclone.app.ui.homunculus.buildRainbowGlintAnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomunculusThemeTest {

    @Test
    fun `default homunculus appearance uses Dark fundopreto variant and Auto backdrop`() {
        val appearance = HomunculusAppearance()
        assertEquals(HomunculusVariant.DARK, appearance.variant)
        assertEquals(HomunculusBackdropMode.AUTO, appearance.backdropMode)
        assertEquals(HomunculusVariant.DARK, HomunculusVariant.fromStorageKey(null))
        assertEquals(HomunculusVariant.DARK, HomunculusVariant.fromStorageKey("UNKNOWN"))
        assertEquals(HomunculusVariant.LILAS, HomunculusVariant.fromStorageKey("LILAS"))
    }

    @Test
    fun `variant toggle alternates cleanly between Lilas and Dark`() {
        assertEquals(HomunculusVariant.DARK, HomunculusVariant.LILAS.toggled())
        assertEquals(HomunculusVariant.LILAS, HomunculusVariant.DARK.toggled())
    }

    @Test
    fun `backdrop mode resolves auto slot and explicit manga panels`() {
        assertEquals(
            HomunculusAssets.FUNDO_2,
            HomunculusBackdropMode.AUTO.resolveForSlot(HomunculusAssets.FUNDO_2),
        )
        assertEquals(
            HomunculusAssets.FUNDO_4,
            HomunculusBackdropMode.FUNDO_4.resolveForSlot(HomunculusAssets.FUNDO_1),
        )
    }

    @Test
    fun `lilas and dark palettes match exact Homunculus hex specification`() {
        val lilas = paletteFor(HomunculusVariant.LILAS)
        assertFalse(lilas.isDark)
        assertEquals(Color(0xFFEEE4F5), lilas.background)
        assertEquals(Color(0xFFEBDFF3), lilas.surfaceCard)
        assertEquals(Color(0xFFCFB4E2), lilas.borderSubtle)
        assertEquals(Color(0xFF2C183A), lilas.textPrimary)
        assertEquals(Color(0xFF623C7E), lilas.accentPrimary)
        assertEquals(Color(0xFF2E193D), lilas.accentDeep)
        assertEquals(Color(0xFF050505), lilas.statusBoxBackground)

        val dark = paletteFor(HomunculusVariant.DARK)
        assertTrue(dark.isDark)
        assertEquals(Color(0xFF050505), dark.background)
        assertEquals(Color(0xFF141418), dark.surfaceCard)
        assertEquals(Color(0xFF2E2E36), dark.borderSubtle)
        assertEquals(Color(0xFFEAE6DF), dark.textPrimary)
        assertEquals(Color(0xFF9B6BC2), dark.accentPrimary)
        assertEquals(Color(0xFFE53935), dark.accentDeep)
    }

    @Test
    fun `rainbow glint annotated string assigns per-character neon styles`() {
        val sample = "MTPROTO ATIVO"
        val annotated = buildRainbowGlintAnnotatedString(
            text = sample,
            colorPhase = 1.2f,
            glintPosition = 0.5f,
        )
        assertEquals(sample, annotated.text)
        assertEquals(sample.length, annotated.spanStyles.size)
    }
}
