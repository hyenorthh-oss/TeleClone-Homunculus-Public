package com.teleclone.app.ui.homunculus

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Movie
import android.graphics.Shader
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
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
    const val SELO_SEM_MOLDURA = "homunculus/selo/selo_sem_moldura.png"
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
                    val alpha = if (lum <= 18) 0 else ((lum - 18) * 255 / 237).coerceIn(0, 255)
                    pixels[i] = (alpha shl 24) or 0x00FFFFFF
                }

                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                    setPixels(pixels, 0, w, 0, 0, w, h)
                }.asImageBitmap().also { maskedSealBitmaps[assetPath] = it }
            }.getOrNull()
        }
    }

    /**
     * Loads manga backdrop on Dispatchers.IO and converts to inverted grayscale
     * alpha mask (light trace over transparent dark).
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

/**
 * Manga backdrop layer (`MangaBackdrop`):
 * - Inverted grayscale (~16% opacity) with soft radial edge vignette.
 * - Crossfades smoothly every 14 seconds when in AUTO mode.
 * - No lateral kanji column, preserving 100% of screen width for cards.
 */
@Composable
fun MangaBackdrop(
    backdropMode: HomunculusBackdropMode,
    initialSlotIndex: Int = 0,
    modifier: Modifier = Modifier,
) {
    val palette = LocalHomunculusPalette.current
    val panels = HomunculusAssets.ALL_FUNDOS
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
                    ColorFilter.tint(Color(0xFF2C183A))
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val bg = palette.background
                        val radialVignette = Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                bg.copy(alpha = 0.58f),
                                bg.copy(alpha = 0.96f),
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.40f),
                            radius = maxOf(size.width, size.height) * 0.68f,
                        )
                        val verticalFade = Brush.verticalGradient(
                            0f to bg.copy(alpha = 0.78f),
                            0.25f to Color.Transparent,
                            0.78f to Color.Transparent,
                            1f to bg.copy(alpha = 0.90f),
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
                                    alpha = 0.16f,
                                    colorFilter = tintFilter,
                                )
                            }
                            drawRect(brush = verticalFade)
                            drawRect(brush = radialVignette)
                        }
                    },
            )
        }
    }
}

private data class TopSparkSeed(
    val offsetXFactor: Float,
    val heightFactor: Float,
    val speed: Float,
    val radiusDp: Float,
)

private val TOP_FLAME_SPARKS = List(14) { idx ->
    TopSparkSeed(
        offsetXFactor = ((idx * 17) % 100) / 100f - 0.5f,
        heightFactor = 0.25f + (idx % 5) * 0.16f,
        speed = 1.4f + (idx % 4) * 0.45f,
        radiusDp = 0.9f + (idx % 3) * 0.5f,
    )
}

/**
 * 60fps sliding top flame (`TopWhiteFlame`):
 * - 24.dp strip above the header.
 * - White flame (#FFFFFF + soft halo) in `fundopreto`; graphite flame (#141216) in `fundolilas`.
 * - Slides smoothly left-to-right and back with fading trailing wake and sparks.
 */
@Composable
fun TopWhiteFlame(
    modifier: Modifier = Modifier,
) {
    val palette = LocalHomunculusPalette.current
    var elapsedMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        val start = SystemClock.uptimeMillis()
        while (isActive) {
            withFrameMillis {
                elapsedMs = SystemClock.uptimeMillis() - start
            }
        }
    }

    val flameColor = palette.topFlameColor
    val haloColor = palette.topFlameHalo
    val reusableFlamePath = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp),
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val tSec = elapsedMs / 1000f
        val cycleMs = 8_000f
        val raw = (elapsedMs % cycleMs.toLong()) / cycleMs
        val u = if (raw <= 0.5f) raw * 2f else (1f - raw) * 2f
        val eased = u * u * (3f - 2f * u)
        val direction = if (raw <= 0.5f) 1f else -1f

        val margin = 22.dp.toPx()
        val travelSpan = (w - margin * 2f).coerceAtLeast(1f)
        val headX = margin + travelSpan * eased
        val baseY = h - 2.dp.toPx()

        // Trailing faded flame wake behind head
        val trailSteps = 6
        for (step in trailSteps downTo 1) {
            val frac = 1f - step / (trailSteps + 1.5f)
            val lagX = headX - direction * step * 9.dp.toPx()
            val tw = (12.dp.toPx() * (0.45f + 0.55f * frac))
            val th = (h * 0.68f * (0.40f + 0.60f * frac))
            drawFlameTongue(
                path = reusableFlamePath,
                cx = lagX,
                baseY = baseY,
                width = tw,
                height = th,
                flicker = sin(tSec * 9f - step * 0.8f),
                color = flameColor.copy(alpha = 0.24f * frac * frac),
            )
        }

        // Soft halo under main flame head
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(haloColor, Color.Transparent),
                center = Offset(headX, baseY - h * 0.35f),
                radius = 22.dp.toPx(),
            ),
            radius = 22.dp.toPx(),
            center = Offset(headX, baseY - h * 0.35f),
        )

        // Main sliding flame tuft
        val mainFlicker = sin(tSec * 11.5f) * 0.6f + sin(tSec * 19.3f) * 0.4f
        drawFlameTongue(
            path = reusableFlamePath,
            cx = headX,
            baseY = baseY,
            width = 16.dp.toPx(),
            height = h * 0.85f,
            flicker = mainFlicker,
            color = flameColor.copy(alpha = 0.94f),
        )

        // Rising tiny sparks around & behind the flame
        for (idx in TOP_FLAME_SPARKS.indices) {
            val seed = TOP_FLAME_SPARKS[idx]
            val life = (tSec * seed.speed + idx * 0.17f) % 1f
            val sx = headX - direction * (life * 26.dp.toPx()) + seed.offsetXFactor * 18.dp.toPx()
            val sy = baseY - 3.dp.toPx() - life * h * 0.78f * seed.heightFactor
            val alpha = (1f - life) * (1f - life) * 0.85f
            drawCircle(
                color = flameColor.copy(alpha = alpha),
                radius = seed.radiusDp.dp.toPx() * (1f - life * 0.45f),
                center = Offset(sx, sy),
            )
        }
    }
}

private fun DrawScope.drawFlameTongue(
    path: Path,
    cx: Float,
    baseY: Float,
    width: Float,
    height: Float,
    flicker: Float,
    color: Color,
) {
    val halfW = width * 0.5f
    val tipX = cx + flicker * width * 0.24f
    val tipY = (baseY - height).coerceAtLeast(1f)
    path.rewind()
    path.moveTo(cx - halfW, baseY)
    path.cubicTo(
        cx - halfW * 0.95f,
        baseY - height * 0.42f,
        cx - halfW * 0.20f + flicker * 2f,
        baseY - height * 0.78f,
        tipX,
        tipY,
    )
    path.cubicTo(
        cx + halfW * 0.30f + flicker * 2f,
        baseY - height * 0.72f,
        cx + halfW * 0.95f,
        baseY - height * 0.38f,
        cx + halfW,
        baseY,
    )
    path.close()
    drawPath(path = path, color = color)
}

private data class EmberSeed(
    val xNorm: Float,
    val speed: Float,
    val radiusDp: Float,
    val phase: Float,
    val drift: Float,
)

private val STRIP_EMBER_SEEDS = List(20) { idx ->
    EmberSeed(
        xNorm = ((idx * 37 + 7) % 96 + 2) / 100f,
        speed = 0.24f + (idx % 5) * 0.07f,
        radiusDp = 1.0f + (idx % 3) * 0.55f,
        phase = (idx * 0.17f) % 1f,
        drift = 3.5f + (idx % 4) * 2.0f,
    )
}

/**
 * Animated Alchemical Top Header (`HomunculusHeader`):
 * - `jarra_e.png` left, `titulo.png` center, `jarra_d.png` right connected via ornamental
 *   horizontal Canvas lines with diamond (`◆`) tips.
 * - Soft opacity pulse on side jars + diagonal specular glint sweeping over `titulo.png`.
 * - Directly below: gratitude quote in `#808086` (`#623C7E` in Lilás), followed by
 *   ornamental divider with pulsing `simbolo.png` at center.
 */
@Composable
fun HomunculusHeader(
    compact: Boolean = false,
    showGratitude: Boolean = true,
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
        initialValue = 0.55f,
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

    val sealFilter = remember(palette.sealTint) { ColorFilter.tint(palette.sealTint) }
    val ornamentFilter = remember(palette.ornamentTint) { ColorFilter.tint(palette.ornamentTint) }
    val lineColor = palette.ornamentTint

    val jarHeight = if (compact) 40.dp else 70.dp
    val titleHeight = if (compact) 28.dp else 44.dp
    val symbolSize = if (compact) 18.dp else 22.dp

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            jarraE?.let { bmp ->
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    colorFilter = sealFilter,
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
                            colorFilter = sealFilter,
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
                    color = palette.sealTint,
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
                    colorFilter = sealFilter,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .height(jarHeight)
                        .alpha(jarPulse),
                )
            }
        }

        if (showGratitude) {
            Spacer(modifier = Modifier.height(if (compact) 2.dp else 4.dp))
            Text(
                text = "Se esse projeto te ajudou de alguma forma, dou mérito e graças a Deus",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = if (compact) 10.sp else 11.sp),
                color = palette.gratitudeText,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }

        Spacer(modifier = Modifier.height(if (compact) 3.dp else 6.dp))

        // Divider line with linha_e / simbolo.png / linha_d
        Row(
            modifier = Modifier.fillMaxWidth(if (compact) 0.90f else 0.94f),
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
                    colorFilter = ornamentFilter,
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
                    colorFilter = ornamentFilter,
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
                    colorFilter = ornamentFilter,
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

/**
 * Ornamental footer strip (`BottomAlchemicalStrip`):
 * Above the bottom navigation bar (`Perfil | Clonagem | Configurações`),
 * renders `linha_e.png`, `simbolo.png` at center, and `linha_d.png`
 * with rising embers in a continuous 60fps Canvas loop.
 */
@Composable
fun BottomAlchemicalStrip(
    modifier: Modifier = Modifier,
) {
    val palette = LocalHomunculusPalette.current
    val simbolo = rememberHomunculusSealBitmap(HomunculusAssets.SELO_SIMBOLO)
    val linhaE = rememberHomunculusSealBitmap(HomunculusAssets.SELO_LINHA_E)
    val linhaD = rememberHomunculusSealBitmap(HomunculusAssets.SELO_LINHA_D)

    val ornamentFilter = remember(palette.ornamentTint) { ColorFilter.tint(palette.ornamentTint) }
    val emberColor = palette.ornamentTint

    var emberTimeMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = SystemClock.uptimeMillis()
        while (isActive) {
            withFrameMillis {
                emberTimeMs = SystemClock.uptimeMillis() - start
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val t = emberTimeMs / 1000f
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            for (seed in STRIP_EMBER_SEEDS) {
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            OrnamentalDiamondConnector(
                lineColor = palette.ornamentTint,
                modifier = Modifier
                    .weight(0.35f)
                    .height(10.dp),
            )
            linhaE?.let { bmp ->
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    colorFilter = ornamentFilter,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .weight(0.65f)
                        .height(8.dp),
                )
            }
            simbolo?.let { bmp ->
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    colorFilter = ornamentFilter,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .size(18.dp),
                )
            }
            linhaD?.let { bmp ->
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    colorFilter = ornamentFilter,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .weight(0.65f)
                        .height(8.dp),
                )
            }
            OrnamentalDiamondConnector(
                lineColor = palette.ornamentTint,
                modifier = Modifier
                    .weight(0.35f)
                    .height(10.dp),
            )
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
        val r = 3.dp.toPx()
        if (size.width <= r * 3f) return@Canvas
        drawLine(
            color = lineColor.copy(alpha = 0.72f),
            start = Offset(r, y),
            end = Offset(size.width - r, y),
            strokeWidth = 1.dp.toPx(),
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
 * Clean geometric Canvas border (`1.dp` RoundedCornerShape(8.dp)) + 4 exact 90-degree
 * internal L-corner fillets (`4.dp` symmetric inset from outer edge, `10.dp` arm length).
 */
fun Modifier.alchemicalCardBorder(
    borderColor: Color,
    cornerColor: Color,
    cornerRadius: Dp = 8.dp,
    borderWidth: Dp = 1.dp,
    cornerLength: Dp = 10.dp,
    cornerInset: Dp = 4.dp,
): Modifier = this.drawWithContent {
    drawContent()
    val w = size.width
    val h = size.height
    val strokePx = borderWidth.toPx()
    val halfStroke = strokePx * 0.5f
    val radiusPx = cornerRadius.toPx()

    // Crisp outer 1.dp rounded rectangular border
    drawRoundRect(
        color = borderColor,
        topLeft = Offset(halfStroke, halfStroke),
        size = Size((w - strokePx).coerceAtLeast(0f), (h - strokePx).coerceAtLeast(0f)),
        cornerRadius = CornerRadius(radiusPx, radiusPx),
        style = Stroke(width = strokePx),
    )

    // 4 exact 90-degree internal L-corner fillets
    val len = cornerLength.toPx()
    val pad = cornerInset.toPx()
    if (w >= (pad + len) * 2.1f && h >= (pad + len) * 2.1f) {
        val topLeft = Path().apply {
            moveTo(pad, pad + len)
            lineTo(pad, pad)
            lineTo(pad + len, pad)
        }
        val topRight = Path().apply {
            moveTo(w - pad - len, pad)
            lineTo(w - pad, pad)
            lineTo(w - pad, pad + len)
        }
        val bottomLeft = Path().apply {
            moveTo(pad, h - pad - len)
            lineTo(pad, h - pad)
            lineTo(pad + len, h - pad)
        }
        val bottomRight = Path().apply {
            moveTo(w - pad - len, h - pad)
            lineTo(w - pad, h - pad)
            lineTo(w - pad, h - pad - len)
        }
        val cornerStroke = Stroke(width = strokePx, cap = StrokeCap.Square)
        drawPath(topLeft, cornerColor, style = cornerStroke)
        drawPath(topRight, cornerColor, style = cornerStroke)
        drawPath(bottomLeft, cornerColor, style = cornerStroke)
        drawPath(bottomRight, cornerColor, style = cornerStroke)
    }
}

/**
 * Geometric Alchemical Card (`AlchemicalCard`):
 * - Clean `RoundedCornerShape(8.dp)`
 * - Exact `1.dp` outer border + 4 symmetric `4.dp`-inset, `10.dp`-arm L-corners drawn via Canvas.
 */
@Composable
fun AlchemicalCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color? = null,
    borderColor: Color? = null,
    cornerColor: Color? = null,
    borderWidth: Dp = 1.dp,
    cornerRadius: Dp = 8.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    val resolvedBg = backgroundColor ?: palette.surfaceCard.copy(alpha = 0.96f)
    val resolvedBorder = borderColor ?: palette.borderSubtle
    val resolvedCorner = cornerColor ?: palette.cornerFillet
    val shape = RoundedCornerShape(cornerRadius)

    Column(
        modifier = modifier
            .clip(shape)
            .background(resolvedBg)
            .alchemicalCardBorder(
                borderColor = resolvedBorder,
                cornerColor = resolvedCorner,
                cornerRadius = cornerRadius,
                borderWidth = borderWidth,
            ),
        content = content,
    )
}

/**
 * Animated per-character RGB neon text with sweeping white specular glint (`RainbowStatusBox`),
 * inside `#050505` with exact `1.dp` `RoundedCornerShape(8.dp)` border and geometric L-corners.
 */
@Composable
fun RainbowStatusBox(
    statusText: String,
    showFire: Boolean = false,
    fireAlpha: Float = 0.50f,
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
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "NeonCyclePhase",
    )

    val rainbowBrush = remember(colorPhase) {
        val stopsInt = (NEON_RAINBOW_STOPS + NEON_RAINBOW_STOPS.first()).map { it.toArgb() }.toIntArray()
        object : ShaderBrush() {
            override fun createShader(size: Size): Shader {
                val width = size.width.coerceAtLeast(120f)
                val matrix = Matrix().apply {
                    setTranslate(-width * colorPhase, 0f)
                }
                return LinearGradient(
                    0f,
                    0f,
                    width,
                    0f,
                    stopsInt,
                    null,
                    Shader.TileMode.REPEAT,
                ).apply {
                    setLocalMatrix(matrix)
                }
            }
        }
    }

    val resolvedBorder = borderColor ?: palette.statusBoxBorder
    val shape = RoundedCornerShape(8.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.statusBoxBackground)
            .alchemicalCardBorder(
                borderColor = resolvedBorder,
                cornerColor = palette.statusBoxCorner,
                cornerRadius = 8.dp,
                borderWidth = 1.dp,
            ),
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text(
                text = statusText,
                style = textStyle.copy(brush = rainbowBrush),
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
    alpha: Float = 0.50f,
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
    fireAlpha: Float = 0.50f,
    borderColor: Color? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    val resolvedBorder = borderColor ?: palette.statusBoxBorder
    val shape = RoundedCornerShape(8.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.statusBoxBackground)
            .alchemicalCardBorder(
                borderColor = resolvedBorder,
                cornerColor = palette.statusBoxCorner,
                cornerRadius = 8.dp,
                borderWidth = 1.dp,
            ),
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
    val dotColor = if (variant == HomunculusVariant.DARK) {
        Color(0xFFEAE6DF)
    } else {
        Color(0xFF623C7E)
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
    val confirmBg = when {
        isDestructive -> palette.danger
        else -> palette.accentDeep
    }
    val confirmFg = if (isDestructive) Color(0xFFFFFFFF) else palette.onAccent

    Dialog(onDismissRequest = onDismiss) {
        AlchemicalCard(
            cornerRadius = 8.dp,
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
                    lineColor = palette.ornamentTint,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "◆",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ornamentTint,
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
                        shape = RoundedCornerShape(8.dp),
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
                            contentColor = confirmFg,
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                    ) {
                        Text(
                            text = confirmText,
                            style = MaterialTheme.typography.labelLarge,
                            color = confirmFg,
                        )
                    }
                }
            }
        }
    }
}
