package com.teleclone.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.teleclone.app.data.model.HomunculusVariant

@Composable
fun TeleCloneTheme(
    variant: HomunculusVariant = HomunculusVariant.LILAS,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val palette = remember(variant) { paletteFor(variant) }
    val displayFont = remember(context) { HomunculusFonts.interExtraBold(context) }
    val typography = remember(displayFont, palette) {
        createHomunculusTypography(displayFont, palette)
    }

    val colorScheme = remember(palette) {
        if (palette.isDark) {
            darkColorScheme(
                primary = palette.accentPrimary,
                onPrimary = palette.onAccent,
                primaryContainer = palette.accentContainer,
                onPrimaryContainer = palette.textPrimary,
                secondary = palette.accentDeep,
                onSecondary = palette.onAccent,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surfaceCard,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.borderSubtle,
                outlineVariant = palette.borderSubtle,
                error = palette.danger,
                onError = palette.onAccent,
            )
        } else {
            lightColorScheme(
                primary = palette.accentPrimary,
                onPrimary = palette.onAccent,
                primaryContainer = palette.accentContainer,
                onPrimaryContainer = palette.textPrimary,
                secondary = palette.accentDeep,
                onSecondary = palette.onAccent,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surfaceCard,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.borderSubtle,
                outlineVariant = palette.borderSubtle,
                error = palette.danger,
                onError = palette.onAccent,
            )
        }
    }

    CompositionLocalProvider(LocalHomunculusPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content,
        )
    }
}
