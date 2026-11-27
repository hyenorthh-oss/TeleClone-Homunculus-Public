package com.teleclone.app.ui.homunculus

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Movie
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.teleclone.app.data.model.HomunculusBackdropMode
import com.teleclone.app.data.model.HomunculusVariant
import com.teleclone.app.ui.theme.HomunculusFonts
import com.teleclone.app.ui.theme.LocalHomunculusPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

object HomunculusAssets {
    const val SELO_JARRA_E = "homunculus/selo/jarra_e.png"
    const val SELO_JARRA_D = "homunculus/selo/jarra_d.png"
    const val SELO_TITULO = "homunculus/selo/titulo.png"
    const val SELO_SIMBOLO = "homunculus/selo/simbolo.png"
    const val SELO_LINHA_E = "homunculus/selo/linha_e.png"
    const val SELO_LINHA_D = "homunculus/selo/linha_d.png"

    const val FUNDO_1 = "homunculus/fundos/fundo1.png"
    const val FUNDO_2 = "homunculus/fundos/fundo2.png"
    const val FUNDO_3 = "homunculus/fundos/fundo3.png"
    const val FUNDO_4 = "homunculus/fundos/fundo4.png"

    val ALL_FUNDOS = listOf(FUNDO_1, FUNDO_2, FUNDO_3, FUNDO_4)

    const val FOGO_GIF = "homunculus/fogo.gif"
}

private val NEON_RAINBOW_STOPS = listOf(
    Color(0xFFFF2A4D),
    Color(0xFFFF8A1F),
    Color(0xFFFFD21F),
    Color(0xFF2DFF7A),
    Color(0xFF1FD5FF),
    Color(0xFF6A88FF),
    Color(0xFFCF66FF),
)

private val CORNER_FILLET_DEFAULT = Color(0xFFCFB4E2)

private object HomunculusAssetCache {
    private val maskedSealBitmaps = ConcurrentHashMap<String, ImageBitmap>()
    private val invertedMangaBitmaps = ConcurrentHashMap<String, ImageBitmap>()

    suspend fun getMaskedSealBitmap(context: Context, assetPath: String): ImageBitmap? {
        maskedSealBitmaps[assetPath]?.let { return it }
        val appCtx = context.applicationContext
        return withContext(Dispatchers.IO) {
            maskedSealBitmaps[assetPath]?.let { return@withContext it }
            runCatching {
                val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
                val raw = appCtx.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, opts) }
                    ?: return@runCatching null

                val w = raw.width
                val h = raw.height
                val pixels = IntArray(w * h)
                raw.getPixels(pixels, 0, w, 0, 0, w, h)
                raw.recycle()

                for (i in pixels.indices) {
                    val c = pixels[i]
                    val lum = maxOf((c shr 16) and 0xFF, maxOf((c shr 8) and 0xFF, c and 0xFF))
                    val alpha = if (lum <= 16) 0 else ((lum - 16) * 255 / 239).coerceIn(0, 255)
                    pixels[i] = (alpha shl 24) or 0x00FFFFFF
                }

                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                    setPixels(pixels, 0, w, 0, 0, w, h)
                }.asImageBitmap().also { maskedSealBitmaps[assetPath] = it }
            }.getOrNull()
        }
    }

    /**
     * Loads manga backdrop in Dispatchers.IO and converts it into inverted grayscale
     * (bright linework alpha mask on transparent background) ready to be tinted cleanly
     * at 18%-25% opacity on either Dark (#050505) or Lilas (#EEE4F5).
     */
    suspend fun getInvertedGrayscaleBackdrop(context: Context, assetPath: String): ImageBitmap? {
        invertedMangaBitmaps[assetPath]?.let { return it }
        val appCtx = context.applicationContext
        return withContext(Dispatchers.IO) {
            invertedMangaBitmaps[assetPath]?.let { return@withContext it }
            runCatching {
                val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
                val raw = appCtx.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, opts) }
                    ?: return@runCatching null

                val w = raw.width
                val h = raw.height
                val pixels = IntArray(w * h)
                raw.getPixels(pixels, 0, w, 0, 0, w, h)
                raw.recycle()

                for (i in pixels.indices) {
                    val c = pixels[i]
                    val r = (c shr 16) and 0xFF
                    val g = (c shr 8) and 0xFF
                    val b = c and 0xFF
                    val gray = (r * 77 + g * 150 + b * 29) shr 8
                    val inverted = 255 - gray
                    // Noise gate on paper white while preserving fine manga hatching
                    val alpha = if (inverted <= 18) 0 else ((inverted - 18) * 255 / 237).coerceIn(0, 255)
                    val lum = (210 + (alpha * 45) / 255).coerceIn(0, 255)
                    pixels[i] = (alpha shl 24) or (lum shl 16) or (lum shl 8) or lum
                }

                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                    setPixels(pixels, 0, w, 0, 0, w, h)
                }.asImageBitmap().also { invertedMangaBitmaps[assetPath] = it }
            }.getOrNull()
        }
    }

    suspend fun loadFireDrawable(context: Context): Drawable? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        val appCtx = context.applicationContext
        return withContext(Dispatchers.IO) {
            runCatching {
                val source = android.graphics.ImageDecoder.createSource(appCtx.assets, HomunculusAssets.FOGO_GIF)
                android.graphics.ImageDecoder.decodeDrawable(source)
            }.getOrNull()
        }
    }

    @Suppress("DEPRECATION")
    suspend fun loadLegacyFireMovie(context: Context): Movie? {
        val appCtx = context.applicationContext
        return withContext(Dispatchers.IO) {
            runCatching {
                appCtx.assets.open(HomunculusAssets.FOGO_GIF).use { Movie.decodeStream(it) }
            }.getOrNull()
        }
    }
}

@Composable
fun rememberHomunculusSealBitmap(assetPath: String): ImageBitmap? {
    val context = LocalContext.current
    val state by produceState<ImageBitmap?>(initialValue = null, context, assetPath) {
        value = HomunculusAssetCache.getMaskedSealBitmap(context, assetPath)
    }
    return state
}

@Composable
fun rememberInvertedMangaBitmap(assetPath: String): ImageBitmap? {
    val context = LocalContext.current
    val state by produceState<ImageBitmap?>(initialValue = null, context, assetPath) {
        value = HomunculusAssetCache.getInvertedGrayscaleBackdrop(context, assetPath)
    }
    return state
}

private val CJK_MARGIN_PHRASES = listOf(
    "神は善い",
    "경이로워요",
    "我爱祂",
)

/**
 * Animated manga backdrop layer (`MangaBackdrop`):
 * - Loads `assets/homunculus/fundos/` on Dispatchers.IO as inverted grayscale.
 * - Crossfades smoothly every 14 seconds when in AUTO mode (or displays selected panel).
 * - Applies ~19%–23% opacity with soft radial edge vignette preserving card legibility,
 *   plus subtle ambient CJK margin column (`NotoSansCJK-Bold-subset.otf`).
 */
@Composable
fun MangaBackdrop(
    backdropMode: HomunculusBackdropMode,
    initialSlotIndex: Int = 0,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = LocalHomunculusPalette.current
    val panels = HomunculusAssets.ALL_FUNDOS
    val cjkFont = remember(context) { HomunculusFonts.notoSansCjk(context) }
    var autoIndex by remember(initialSlotIndex) {
        mutableIntStateOf(initialSlotIndex.mod(panels.size))
    }

    LaunchedEffect(backdropMode) {
        if (backdropMode != HomunculusBackdropMode.AUTO) return@LaunchedEffect
        while (isActive) {
            delay(14_000L)
            autoIndex = (autoIndex + 1) % panels.size
        }
    }

    val activePath = backdropMode.assetPath ?: panels[autoIndex]

    val cjkTransition = rememberInfiniteTransition(label = "CjkMarginPulse")
    val cjkPhase by cjkTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "CjkPhase",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        Crossfade(
            targetState = activePath,
            animationSpec = tween(durationMillis = 1_600, easing = FastOutSlowInEasing),
            label = "MangaBackdropCrossfade",
        ) { path ->
            val bitmap = rememberInvertedMangaBitmap(path)
            val tintFilter = remember(palette.isDark) {
                if (palette.isDark) {
                    ColorFilter.tint(Color(0xFFEAE6DF))
                } else {
                    ColorFilter.tint(Color(0xFF623C7E))
                }
            }
            val traceAlpha = if (palette.isDark) 0.23f else 0.19f

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val bg = palette.background
                        val radialVignette = Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                bg.copy(alpha = 0.55f),
                                bg.copy(alpha = 0.94f),
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.40f),
                            radius = maxOf(size.width, size.height) * 0.68f,
                        )
                        val verticalFade = Brush.verticalGradient(
                            0f to bg.copy(alpha = 0.72f),
                            0.25f to Color.Transparent,
                            0.78f to Color.Transparent,
                            1f to bg.copy(alpha = 0.88f),
                        )

                        onDrawBehind {
                            if (bitmap != null) {
                                val imgW = bitmap.width.toFloat()
                                val imgH = bitmap.height.toFloat()
                                val scale = maxOf(size.width / imgW, size.height / imgH)
                                val dstW = (imgW * scale).roundToInt()
                                val dstH = (imgH * scale).roundToInt()
                                val offsetX = ((size.width - dstW) * 0.5f).roundToInt()
                                val offsetY = ((size.height - dstH) * 0.28f).roundToInt()

                                drawImage(
                                    image = bitmap,
                                    dstOffset = IntOffset(offsetX, offsetY),
                                    dstSize = IntSize(dstW, dstH),
                                    alpha = traceAlpha,
                                    colorFilter = tintFilter,
                                )
                            }
                            drawRect(brush = verticalFade)
                            drawRect(brush = radialVignette)
                        }
                    },
            )
        }

        // Subtle vertical CJK margin watermark using NotoSansCJK-Bold-subset.otf
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 3.dp)
                .alpha(if (palette.isDark) 0.15f else 0.08f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CJK_MARGIN_PHRASES.forEachIndexed { phraseIdx, phrase ->
                val pulse = 0.45f + 0.55f * (0.5f + 0.5f * sin(cjkPhase - phraseIdx * 2.1f))
                Column(
                    modifier = Modifier.alpha(pulse),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    phrase.forEach { ch ->
                        Text(
                            text = ch.toString(),
                            fontFamily = cjkFont,
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            color = palette.sealTint,
                        )
                    }
                }
                if (phraseIdx < CJK_MARGIN_PHRASES.lastIndex) {
                    Text(
                        text = "◆",
                        fontSize = 7.sp,
                        color = palette.accentPrimary,
                    )
                }
            }
        }
    }
}

private data class EmberSeed(
    val xNorm: Float,
    val speed: Float,
    val radiusDp: Float,
    val phase: Float,
    val drift: Float,
)

private val HEADER_EMBER_SEEDS = List(16) { idx ->
    EmberSeed(
        xNorm = ((idx * 37 + 11) % 96 + 2) / 100f,
        speed = 0.22f + (idx % 5) * 0.06f,
        radiusDp = 1.2f + (idx % 3) * 0.65f,
        phase = (idx * 0.19f) % 1f,
        drift = 4f + (idx % 4) * 2.5f,
    )
}

/**
 * Animated 60fps Alchemical Top Header (`HomunculusHeader`):
 * - `jarra_e.png` left, `titulo.png` center, `jarra_d.png` right
 * - Connected via ornamental horizontal Canvas lines with diamond (`◆`) tips
 * - Smooth opacity pulse on side jars, diagonal specular glint across title,
 *   continuous rising ember particles, and ornamental divider below with pulsing `simbolo.png`.
 */
@Composable
fun HomunculusHeader(
    compact: Boolean = false,
    subtitleLabel: String = "TELECLONE EDITION",
    modifier: Modifier = Modifier,
) {
    val palette = LocalHomunculusPalette.current
    val jarraE = rememberHomunculusSealBitmap(HomunculusAssets.SELO_JARRA_E)
    val jarraD = rememberHomunculusSealBitmap(HomunculusAssets.SELO_JARRA_D)
    val titulo = rememberHomunculusSealBitmap(HomunculusAssets.SELO_TITULO)
    val simbolo = rememberHomunculusSealBitmap(HomunculusAssets.SELO_SIMBOLO)
    val linhaE = rememberHomunculusSealBitmap(HomunculusAssets.SELO_LINHA_E)
    val linhaD = rememberHomunculusSealBitmap(HomunculusAssets.SELO_LINHA_D)

    val transition = rememberInfiniteTransition(label = "HomunculusHeaderMotion")
    val jarPulse by transition.animateFloat(
        initialValue = 0.68f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "JarOpacityPulse",
    )
    val symbolPulse by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "SimboloPulse",
    )
    val glintProgress by transition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "TitleSpecularGlint",
    )

    // Rising ember loop driven solely in Canvas draw phase (zero recompositions)
    var emberPhaseSec by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = SystemClock.uptimeMillis()
        while (isActive) {
            withFrameMillis {
                emberPhaseSec = SystemClock.uptimeMillis() - start
            }
        }
    }

    val tintFilter = remember(palette.sealTint) { ColorFilter.tint(palette.sealTint) }
    val accentTintFilter = remember(palette.accentPrimary) { ColorFilter.tint(palette.accentPrimary) }
    val lineColor = if (palette.isDark) Color(0xFFCFB4E2) else palette.accentPrimary
    val emberColor = if (palette.isDark) palette.statusNeonAccent else palette.accentPrimary

    val jarHeight = if (compact) 38.dp else 70.dp
    val titleHeight = if (compact) 26.dp else 44.dp
    val symbolSize = if (compact) 18.dp else 22.dp

    Box(modifier = modifier.fillMaxWidth()) {
        // Continuous rising ember particles behind header
        Canvas(
            modifier = Modifier
                .matchParentSize(),
        ) {
            val t = emberPhaseSec / 1000f
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            for (seed in HEADER_EMBER_SEEDS) {
                val cycle = (t * seed.speed + seed.phase) % 1f
                val y = h * (1f - cycle)
                val x = w * seed.xNorm + sin(cycle * 6.28318f + seed.phase * 10f) * seed.drift
                val alpha = sin(cycle * Math.PI.toFloat()).coerceIn(0f, 1f) * 0.55f
                drawCircle(
                    color = emberColor.copy(alpha = alpha),
                    radius = seed.radiusDp.dp.toPx(),
                    center = Offset(x, y),
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!compact) {
                OrnamentalDiamondLineRow(
                    lineColor = lineColor,
                    modifier = Modifier.fillMaxWidth(0.92f),
                ) {
                    Text(
                        text = subtitleLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 2.4.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        color = lineColor,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                jarraE?.let { bmp ->
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        colorFilter = tintFilter,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .height(jarHeight)
                            .alpha(jarPulse),
                    )
                }

                OrnamentalDiamondConnector(
                    lineColor = lineColor,
                    modifier = Modifier
                        .weight(0.28f)
                        .height(14.dp),
                )

                // Title with 60fps diagonal specular glint sweeping across non-transparent pixels
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(titleHeight),
                    contentAlignment = Alignment.Center,
                ) {
                    titulo?.let { bmp ->
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
                        ) {
                            val scale = minOf(size.width / bmp.width, size.height / bmp.height)
                            val dstW = (bmp.width * scale).roundToInt()
                            val dstH = (bmp.height * scale).roundToInt()
                            val dx = ((size.width - dstW) * 0.5f).roundToInt()
                            val dy = ((size.height - dstH) * 0.5f).roundToInt()

                            drawImage(
                                image = bmp,
                                dstOffset = IntOffset(dx, dy),
                                dstSize = IntSize(dstW, dstH),
                                colorFilter = tintFilter,
                            )

                            val bandW = size.width * 0.28f
                            val cx = size.width * glintProgress
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.85f),
                                        Color.Transparent,
                                    ),
                                    start = Offset(cx - bandW, 0f),
                                    end = Offset(cx + bandW, size.height),
                                ),
                                blendMode = BlendMode.SrcAtop,
                            )
                        }
                    } ?: Text(
                        text = "HOMUNCULUS",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                    )
                }

                OrnamentalDiamondConnector(
                    lineColor = lineColor,
                    modifier = Modifier
                        .weight(0.28f)
                        .height(14.dp),
                )

                jarraD?.let { bmp ->
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        colorFilter = tintFilter,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .height(jarHeight)
                            .alpha(jarPulse),
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (compact) 2.dp else 6.dp))

            // Ornamental divider line below banner with linha_e/linha_d + pulsing simbolo.png
            Row(
                modifier = Modifier.fillMaxWidth(if (compact) 0.88f else 0.92f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                OrnamentalDiamondConnector(
                    lineColor = lineColor,
                    modifier = Modifier
                        .weight(0.45f)
                        .height(10.dp),
                )
                linhaE?.let { bmp ->
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        colorFilter = accentTintFilter,
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .weight(0.55f)
                            .height(if (compact) 7.dp else 9.dp),
                    )
                }
                simbolo?.let { bmp ->
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        colorFilter = accentTintFilter,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .size(symbolSize)
                            .alpha(symbolPulse),
                    )
                } ?: Text(
                    text = "◆",
                    style = MaterialTheme.typography.labelLarge,
                    color = lineColor,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                linhaD?.let { bmp ->
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        colorFilter = accentTintFilter,
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .weight(0.55f)
                            .height(if (compact) 7.dp else 9.dp),
                    )
                }
                OrnamentalDiamondConnector(
                    lineColor = lineColor,
                    modifier = Modifier
                        .weight(0.45f)
                        .height(10.dp),
                )
            }
        }
    }
}

@Composable
private fun OrnamentalDiamondConnector(
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val y = size.height * 0.5f
        val r = 3.2.dp.toPx()
        if (size.width <= r * 3f) return@Canvas
        drawLine(
            color = lineColor.copy(alpha = 0.72f),
            start = Offset(r, y),
            end = Offset(size.width - r, y),
            strokeWidth = 1.2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawDiamond(center = Offset(r, y), radius = r, color = lineColor)
        drawDiamond(center = Offset(size.width - r, y), radius = r, color = lineColor)
    }
}

@Composable
private fun OrnamentalDiamondLineRow(
    lineColor: Color,
    modifier: Modifier = Modifier,
    centerContent: @Composable () -> Unit,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        OrnamentalDiamondConnector(
            lineColor = lineColor,
            modifier = Modifier
                .weight(1f)
                .height(12.dp),
        )
        centerContent()
        OrnamentalDiamondConnector(
            lineColor = lineColor,
            modifier = Modifier
                .weight(1f)
                .height(12.dp),
        )
    }
}

private fun DrawScope.drawDiamond(
    center: Offset,
    radius: Float,
    color: Color,
) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius, center.y)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius, center.y)
        close()
    }
    drawPath(path = path, color = color)
}

/**
 * Draws 4 ornamental L-shaped corner fillets (`#CFB4E2` / accent) around cards & dialogs.
 */
fun Modifier.alchemicalCorners(
    cornerColor: Color = CORNER_FILLET_DEFAULT,
    cornerLength: Dp = 10.dp,
    strokeWidth: Dp = 1.6.dp,
    inset: Dp = 4.dp,
): Modifier = this.drawWithContent {
    drawContent()
    val len = cornerLength.toPx()
    val sw = strokeWidth.toPx()
    val pad = inset.toPx()
    val w = size.width
    val h = size.height
    if (w < len * 2.5f || h < len * 2.5f) return@drawWithContent

    // Top-left
    drawLine(cornerColor, Offset(pad, pad), Offset(pad + len, pad), sw, StrokeCap.Square)
    drawLine(cornerColor, Offset(pad, pad), Offset(pad, pad + len), sw, StrokeCap.Square)
    // Top-right
    drawLine(cornerColor, Offset(w - pad - len, pad), Offset(w - pad, pad), sw, StrokeCap.Square)
    drawLine(cornerColor, Offset(w - pad, pad), Offset(w - pad, pad + len), sw, StrokeCap.Square)
    // Bottom-left
    drawLine(cornerColor, Offset(pad, h - pad), Offset(pad + len, h - pad), sw, StrokeCap.Square)
    drawLine(cornerColor, Offset(pad, h - pad - len), Offset(pad, h - pad), sw, StrokeCap.Square)
    // Bottom-right
    drawLine(cornerColor, Offset(w - pad - len, h - pad), Offset(w - pad, h - pad), sw, StrokeCap.Square)
    drawLine(cornerColor, Offset(w - pad, h - pad - len), Offset(w - pad, h - pad), sw, StrokeCap.Square)
}

/**
 * Reusable Alchemical card (`AlchemicalCard`):
 * 1.dp thin border + 4 ornamental L-corner fillets.
 */
@Composable
fun AlchemicalCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color? = null,
    borderColor: Color? = null,
    cornerColor: Color = CORNER_FILLET_DEFAULT,
    borderWidth: Dp = 1.dp,
    cornerRadius: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    val resolvedBg = backgroundColor ?: palette.surfaceCard.copy(alpha = 0.94f)
    val resolvedBorder = borderColor ?: palette.borderSubtle
    val shape = RoundedCornerShape(cornerRadius)

    Column(
        modifier = modifier
            .clip(shape)
            .background(resolvedBg)
            .border(borderWidth, resolvedBorder, shape)
            .alchemicalCorners(cornerColor = cornerColor),
        content = content,
    )
}

/**
 * Animated per-character RGB neon text with sweeping white specular glint (`RainbowStatusBox`),
 * enclosed in a deep black `#050505` box with ornamental `#CFB4E2` L-corner brackets.
 */
@Composable
fun RainbowStatusBox(
    statusText: String,
    showFire: Boolean = false,
    fireAlpha: Float = 0.55f,
    borderColor: Color? = null,
    textStyle: TextStyle = MaterialTheme.typography.labelLarge,
    textAlign: TextAlign = TextAlign.Start,
    modifier: Modifier = Modifier,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val palette = LocalHomunculusPalette.current
    val transition = rememberInfiniteTransition(label = "RainbowStatusMotion")
    val colorPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = NEON_RAINBOW_STOPS.size.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "NeonCyclePhase",
    )
    val glintPos by transition.animateFloat(
        initialValue = -0.25f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "WhiteGlintSweep",
    )

    val animatedText = buildRainbowGlintAnnotatedString(
        text = statusText,
        colorPhase = colorPhase,
        glintPosition = glintPos,
    )

    HomunculusStatusChamber(
        showFire = showFire,
        fireAlpha = fireAlpha,
        borderColor = borderColor,
        modifier = modifier.alchemicalCorners(cornerColor = CORNER_FILLET_DEFAULT),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text(
                text = animatedText,
                style = textStyle,
                textAlign = textAlign,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            if (extraContent != null) {
                extraContent()
            }
        }
    }
}

fun buildRainbowGlintAnnotatedString(
    text: String,
    colorPhase: Float,
    glintPosition: Float,
): AnnotatedString {
    if (text.isEmpty()) return AnnotatedString("")
    val stops = NEON_RAINBOW_STOPS
    val stopCount = stops.size
    val lastIdx = (text.length - 1).coerceAtLeast(1).toFloat()

    return buildAnnotatedString {
        append(text)
        for (i in text.indices) {
            val charNorm = i / lastIdx
            val shifted = (charNorm * 3.0f + colorPhase) % stopCount
            val baseIdx = shifted.toInt().coerceIn(0, stopCount - 1)
            val nextIdx = (baseIdx + 1) % stopCount
            val frac = shifted - baseIdx
            val neonColor = lerp(stops[baseIdx], stops[nextIdx], frac)

            // Narrow white specular glint beam sweeping left-to-right
            val dist = abs(charNorm - glintPosition)
            val glintFactor = exp(-(dist * dist) / 0.008f).coerceIn(0f, 1f)
            val finalColor = lerp(neonColor, Color.White, glintFactor * 0.92f)

            addStyle(
                style = SpanStyle(color = finalColor),
                start = i,
                end = i + 1,
            )
        }
    }
}

@Composable
fun HomunculusFireAnimation(
    active: Boolean,
    alpha: Float = 0.55f,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val animatedDrawable by produceState<Drawable?>(initialValue = null, context) {
        value = HomunculusAssetCache.loadFireDrawable(context)
    }
    @Suppress("DEPRECATION")
    val legacyMovie by produceState<Movie?>(initialValue = null, context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            value = HomunculusAssetCache.loadLegacyFireMovie(context)
        }
    }

    var frameTimeMs by remember { mutableLongStateOf(0L) }

    DisposableEffect(animatedDrawable, active) {
        val drawable = animatedDrawable
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && drawable is AnimatedImageDrawable) {
            if (active) drawable.start() else drawable.stop()
        }
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && drawable is AnimatedImageDrawable) {
                drawable.stop()
            }
        }
    }

    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        val start = SystemClock.uptimeMillis()
        while (isActive) {
            withFrameMillis {
                frameTimeMs = SystemClock.uptimeMillis() - start
            }
        }
    }

    Canvas(
        modifier = modifier
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                this.alpha = alpha
            },
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val tick = frameTimeMs
        val drawable = animatedDrawable
        if (drawable != null) {
            val intrW = drawable.intrinsicWidth.takeIf { it > 0 }?.toFloat() ?: 1067f
            val intrH = drawable.intrinsicHeight.takeIf { it > 0 }?.toFloat() ?: 420f
            val scale = maxOf(w / intrW, h / intrH)
            val dstW = (intrW * scale).roundToInt()
            val dstH = (intrH * scale).roundToInt()
            val left = ((w - dstW) * 0.5f).roundToInt()
            val top = (h - dstH).roundToInt()
            drawable.setBounds(left, top, left + dstW, top + dstH)
            drawIntoCanvas { canvas ->
                drawable.draw(canvas.nativeCanvas)
            }
        } else if (legacyMovie != null) {
            val movie = legacyMovie!!
            val dur = movie.duration().takeIf { it > 0 } ?: 1900
            movie.setTime((tick % dur).toInt())
            val mw = movie.width().takeIf { it > 0 }?.toFloat() ?: 1067f
            val mh = movie.height().takeIf { it > 0 }?.toFloat() ?: 420f
            val scale = maxOf(w / mw, h / mh)
            val dx = (w - mw * scale) * 0.5f
            val dy = h - mh * scale
            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                nc.save()
                nc.translate(dx, dy)
                nc.scale(scale, scale)
                movie.draw(nc, 0f, 0f)
                nc.restore()
            }
        }

        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                0.45f to Color.Black.copy(alpha = 0.55f),
                1f to Color.Black,
            ),
            size = Size(w, h),
            blendMode = BlendMode.DstIn,
        )
    }
}

@Composable
fun HomunculusStatusChamber(
    showFire: Boolean,
    fireAlpha: Float = 0.55f,
    borderColor: Color? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    val resolvedBorder = borderColor ?: palette.statusBoxBorder

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.statusBoxBackground)
            .border(1.dp, resolvedBorder, RoundedCornerShape(16.dp)),
    ) {
        if (showFire) {
            HomunculusFireAnimation(
                active = true,
                alpha = fireAlpha,
                modifier = Modifier
                    .matchParentSize()
                    .align(Alignment.BottomCenter),
            )
        }
        content()
    }
}

@Composable
fun HomunculusVariantTogglePill(
    variant: HomunculusVariant,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalHomunculusPalette.current
    val dotColor = if (variant == HomunculusVariant.LILAS) {
        palette.accentDeep
    } else {
        palette.statusNeonAccent
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(palette.surfaceCard)
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(50))
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = variant.shortLabel,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun AlchemicalDialog(
    title: String,
    message: String,
    confirmText: String,
    cancelText: String = "Cancelar",
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    val lineColor = if (palette.isDark) Color(0xFFCFB4E2) else palette.accentPrimary
    val confirmBg = when {
        isDestructive -> palette.danger
        palette.isDark -> palette.accentPrimary
        else -> palette.accentDeep
    }

    Dialog(onDismissRequest = onDismiss) {
        AlchemicalCard(
            cornerRadius = 18.dp,
            borderColor = if (isDestructive) palette.danger.copy(alpha = 0.7f) else palette.borderSubtle,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                OrnamentalDiamondLineRow(
                    lineColor = lineColor,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "◆",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.accentPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                    ) {
                        Text(
                            text = cancelText,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary,
                        )
                    }

                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = confirmBg,
                            contentColor = palette.onAccent,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                    ) {
                        Text(
                            text = confirmText,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.onAccent,
                        )
                    }
                }
            }
        }
    }
}
