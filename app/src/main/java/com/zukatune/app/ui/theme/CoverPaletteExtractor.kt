package com.zukatune.app.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Scale
import coil.size.Size
import com.zukatune.app.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

data class AmbientPalette(
    val primary: Color,
    val secondary: Color,
    val base: Color,
    val accent: Color = DefaultAccentCoral
) {
    companion object {
        val Default = AmbientPalette(
            primary = Color(0xFF282032),
            secondary = Color(0xFF191522),
            base = DefaultAmoledBlack,
            accent = DefaultAccentCoral
        )
    }
}

object CoverPaletteExtractor {
    private const val SAMPLE_SIZE = 24
    private const val HUE_BUCKETS = 12
    private val cache = LruCache<String, AmbientPalette>(64)

    fun cached(key: String): AmbientPalette? {
        if (key.isBlank()) return null
        return synchronized(cache) { cache.get(key) }
    }

    suspend fun extract(context: Context, song: Song): AmbientPalette {
        val cacheKey = cacheKeyFor(song)
        if (cacheKey.isBlank()) return AmbientPalette.Default
        cached(cacheKey)?.let { return it }

        val url = song.thumbnailForSize(128)
        if (url.isBlank()) return AmbientPalette.Default

        val appContext = context.applicationContext
        val request = ImageRequest.Builder(appContext)
            .data(url)
            .size(Size(SAMPLE_SIZE, SAMPLE_SIZE))
            .scale(Scale.FILL)
            .allowHardware(false)
            .bitmapConfig(Bitmap.Config.ARGB_8888)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .build()

        val result = runCatching { appContext.imageLoader.execute(request) }.getOrNull()
        val drawable = (result as? SuccessResult)?.drawable ?: return AmbientPalette.Default

        val palette = withContext(Dispatchers.Default) {
            val pixels = sampleDrawablePixels(drawable)
            if (pixels.isEmpty()) {
                null
            } else {
                extractPaletteFromArgbPixels(pixels)
            }
        } ?: return AmbientPalette.Default

        synchronized(cache) {
            cache.put(cacheKey, palette)
        }
        return palette
    }

    fun cacheKeyFor(song: Song): String =
        song.videoId.ifBlank { song.thumbnailUrl }

    private fun sampleDrawablePixels(drawable: Drawable): IntArray {
        if (drawable is BitmapDrawable) {
            val bmp = drawable.bitmap
            if (bmp != null && !bmp.isRecycled && bmp.width > 0 && bmp.height > 0) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bmp.config == Bitmap.Config.HARDWARE) {
                    val copy = runCatching { bmp.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
                    if (copy != null) {
                        return try {
                            sampleBitmapPixels(copy)
                        } finally {
                            copy.recycle()
                        }
                    }
                } else {
                    return sampleBitmapPixels(bmp)
                }
            }
        }
        val bitmap = Bitmap.createBitmap(SAMPLE_SIZE, SAMPLE_SIZE, Bitmap.Config.ARGB_8888)
        return try {
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, SAMPLE_SIZE, SAMPLE_SIZE)
            drawable.draw(canvas)
            sampleBitmapPixels(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private fun sampleBitmapPixels(bitmap: Bitmap): IntArray {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return IntArray(0)
        if (w <= SAMPLE_SIZE && h <= SAMPLE_SIZE) {
            return IntArray(w * h).also { bitmap.getPixels(it, 0, w, 0, 0, w, h) }
        }
        val sampleW = minOf(w, SAMPLE_SIZE)
        val sampleH = minOf(h, SAMPLE_SIZE)
        val pixels = IntArray(sampleW * sampleH)
        var idx = 0
        for (sy in 0 until sampleH) {
            val y = ((sy + 0.5f) * h / sampleH).toInt().coerceIn(0, h - 1)
            for (sx in 0 until sampleW) {
                val x = ((sx + 0.5f) * w / sampleW).toInt().coerceIn(0, w - 1)
                pixels[idx++] = bitmap.getPixel(x, y)
            }
        }
        return pixels
    }

    private class HueBucket {
        var count = 0
        var sumHue = 0f
        var sumSat = 0f
        var sumVal = 0f

        val avgHue: Float get() = if (count > 0) sumHue / count else 0f
        val avgSat: Float get() = if (count > 0) sumSat / count else 0f
        val avgVal: Float get() = if (count > 0) sumVal / count else 0f

        fun score(): Float {
            if (count == 0) return -1f
            return count * (0.4f + avgSat * 0.9f) * (1f - abs(avgVal - 0.55f))
        }
    }

    internal fun extractPaletteFromArgbPixels(pixels: IntArray): AmbientPalette {
        if (pixels.isEmpty()) return AmbientPalette.Default

        val buckets = Array(HUE_BUCKETS) { HueBucket() }
        var neutralCount = 0
        var neutralHueSum = 0f
        var neutralSatSum = 0f
        var neutralValSum = 0f

        for (argb in pixels) {
            val alpha = (argb ushr 24) and 0xFF
            if (alpha < 128) continue

            val r = ((argb ushr 16) and 0xFF) / 255f
            val g = ((argb ushr 8) and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f

            val max = maxOf(r, g, b)
            val min = minOf(r, g, b)
            val delta = max - min
            val v = max
            val s = if (max == 0f) 0f else delta / max

            if (v < 0.12f || (v > 0.94f && s < 0.10f)) continue

            val h = if (delta == 0f) {
                0f
            } else {
                val raw = when (max) {
                    r -> 60f * (((g - b) / delta) % 6f)
                    g -> 60f * (((b - r) / delta) + 2f)
                    else -> 60f * (((r - g) / delta) + 4f)
                }
                ((raw % 360f) + 360f) % 360f
            }

            if (s < 0.12f) {
                neutralCount++
                neutralHueSum += h
                neutralSatSum += s
                neutralValSum += v
                continue
            }

            val bucketIndex = (h / (360f / HUE_BUCKETS)).toInt().coerceIn(0, HUE_BUCKETS - 1)
            val bucket = buckets[bucketIndex]
            bucket.count++
            bucket.sumHue += h
            bucket.sumSat += s
            bucket.sumVal += v
        }

        val scoredBuckets = buckets
            .filter { it.count > 0 }
            .sortedByDescending { it.score() }

        val topBucket = scoredBuckets.firstOrNull()
        if (topBucket == null) {
            if (neutralCount == 0) return AmbientPalette.Default
            val avgHue = (neutralHueSum / neutralCount).coerceIn(0f, 360f)
            val avgSat = (neutralSatSum / neutralCount).coerceIn(0f, 0.14f)
            val avgVal = neutralValSum / neutralCount
            val primaryColor = hsvToComposeColor(
                hue = avgHue,
                sat = avgSat.coerceAtMost(0.14f),
                value = avgVal.coerceIn(0.24f, 0.42f)
            )
            val secondaryColor = hsvToComposeColor(
                hue = avgHue,
                sat = avgSat.coerceAtMost(0.12f),
                value = (avgVal * 0.72f).coerceIn(0.15f, 0.30f)
            )
            val baseColor = hsvToComposeColor(
                hue = avgHue,
                sat = avgSat.coerceAtMost(0.35f),
                value = (avgVal * 0.35f).coerceIn(0.05f, 0.10f)
            )
            return AmbientPalette(
                primary = primaryColor,
                secondary = secondaryColor,
                base = baseColor,
                accent = DefaultAccentCoral
            )
        }

        val secondaryBucket = scoredBuckets.firstOrNull { candidate ->
            val diff = abs(candidate.avgHue - topBucket.avgHue)
            val circularDist = minOf(diff, 360f - diff)
            circularDist >= 45f
        }

        val primaryHue = topBucket.avgHue
        val primarySat = topBucket.avgSat.coerceIn(0.22f, 0.72f)
        val primaryVal = topBucket.avgVal.coerceIn(0.24f, 0.42f)

        val secondaryHue = secondaryBucket?.avgHue ?: ((primaryHue + 25f) % 360f)
        val rawSecSat = secondaryBucket?.avgSat ?: (topBucket.avgSat * 0.85f)
        val rawSecVal = secondaryBucket?.avgVal ?: (topBucket.avgVal * 0.72f)
        val secondarySat = rawSecSat.coerceIn(0.18f, 0.65f)
        val secondaryVal = rawSecVal.coerceIn(0.15f, 0.30f)

        val baseSat = (secondarySat * 0.6f).coerceAtMost(0.35f)
        val baseVal = (secondaryVal * 0.35f).coerceIn(0.05f, 0.10f)

        val accentSat = topBucket.avgSat.coerceIn(0.55f, 0.88f)
        val accentVal = topBucket.avgVal.coerceIn(0.76f, 0.96f)

        return AmbientPalette(
            primary = hsvToComposeColor(primaryHue, primarySat, primaryVal),
            secondary = hsvToComposeColor(secondaryHue, secondarySat, secondaryVal),
            base = hsvToComposeColor(secondaryHue, baseSat, baseVal),
            accent = hsvToComposeColor(primaryHue, accentSat, accentVal)
        )
    }

    private fun hsvToComposeColor(hue: Float, sat: Float, value: Float): Color {
        val h = ((hue % 360f) + 360f) % 360f
        val s = sat.coerceIn(0f, 1f)
        val v = value.coerceIn(0f, 1f)
        val c = v * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = v - c
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = 1f
        )
    }
}

@Composable
fun rememberCoverAmbientPalette(song: Song?, enabled: Boolean): AmbientPalette {
    val context = LocalContext.current
    val fallbackBase = AmoledBlack
    val fallbackAccent = DefaultAccentCoral
    val enableAnimations = LocalThemeSpec.current.enableAnimations
    val cacheKey = remember(song?.videoId, song?.thumbnailUrl) {
        song?.let { CoverPaletteExtractor.cacheKeyFor(it) }.orEmpty()
    }
    var targetPalette by remember(cacheKey, enabled, fallbackBase) {
        mutableStateOf(
            when {
                !enabled || song == null -> AmbientPalette(fallbackBase, fallbackBase, fallbackBase, fallbackAccent)
                else -> CoverPaletteExtractor.cached(cacheKey) ?: AmbientPalette.Default
            }
        )
    }

    LaunchedEffect(song?.videoId, song?.thumbnailUrl, enabled, fallbackBase) {
        if (!enabled || song == null) {
            targetPalette = AmbientPalette(fallbackBase, fallbackBase, fallbackBase, fallbackAccent)
            return@LaunchedEffect
        }
        targetPalette = CoverPaletteExtractor.extract(context, song)
    }

    val animSpec = if (enableAnimations) tween<Color>(durationMillis = 600) else snap()
    val primary by animateColorAsState(
        targetValue = targetPalette.primary,
        animationSpec = animSpec,
        label = "ambientPrimary"
    )
    val secondary by animateColorAsState(
        targetValue = targetPalette.secondary,
        animationSpec = animSpec,
        label = "ambientSecondary"
    )
    val base by animateColorAsState(
        targetValue = targetPalette.base,
        animationSpec = animSpec,
        label = "ambientBase"
    )
    val accent by animateColorAsState(
        targetValue = targetPalette.accent,
        animationSpec = animSpec,
        label = "ambientAccent"
    )

    return AmbientPalette(primary = primary, secondary = secondary, base = base, accent = accent)
}
