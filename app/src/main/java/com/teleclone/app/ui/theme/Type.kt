package com.teleclone.app.ui.theme

import android.content.Context
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object HomunculusFonts {
    @Volatile
    private var cachedInterExtraBold: FontFamily? = null

    @Volatile
    private var cachedNotoCjk: FontFamily? = null

    fun interExtraBold(context: Context): FontFamily {
        cachedInterExtraBold?.let { return it }
        return synchronized(this) {
            cachedInterExtraBold ?: runCatching {
                FontFamily(
                    Font(
                        path = "homunculus/fonts/Inter-ExtraBold.otf",
                        assetManager = context.applicationContext.assets,
                        weight = FontWeight.ExtraBold,
                    )
                )
            }.getOrElse { FontFamily.SansSerif }.also { cachedInterExtraBold = it }
        }
    }

    fun notoSansCjk(context: Context): FontFamily {
        cachedNotoCjk?.let { return it }
        return synchronized(this) {
            cachedNotoCjk ?: runCatching {
                FontFamily(
                    Font(
                        path = "homunculus/fonts/NotoSansCJK-Bold-subset.otf",
                        assetManager = context.applicationContext.assets,
                        weight = FontWeight.Bold,
                    )
                )
            }.getOrElse { FontFamily.SansSerif }.also { cachedNotoCjk = it }
        }
    }
}

fun createHomunculusTypography(
    displayFontFamily: FontFamily,
    palette: HomunculusPalette,
): Typography = Typography(
    headlineLarge = TextStyle(
        fontFamily = displayFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        color = palette.textPrimary,
    ),
    headlineMedium = TextStyle(
        fontFamily = displayFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        color = palette.textPrimary,
    ),
    titleLarge = TextStyle(
        fontFamily = displayFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        color = palette.textPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = displayFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = palette.textPrimary,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = palette.textPrimary,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = palette.textSecondary,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = palette.textSecondary,
    ),
    labelLarge = TextStyle(
        fontFamily = displayFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = palette.textPrimary,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        color = palette.textSecondary,
    ),
)
