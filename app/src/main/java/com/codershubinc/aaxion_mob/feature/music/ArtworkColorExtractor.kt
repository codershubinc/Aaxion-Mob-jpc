package com.codershubinc.aaxion_mob.feature.music

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.codershubinc.aaxion_mob.feature.music.player.MusicArtworkCache
import com.codershubinc.aaxion_mob.ui.theme.AccentViolet
import com.codershubinc.aaxion_mob.ui.theme.StreamerGreen
import kotlin.math.abs

/**
 * Dual-color extracted artwork palette used for 2-point ambient screen auras.
 */
data class ArtworkPaletteColors(
    val primary: Color,
    val secondary: Color
)

/**
 * Bounded LRU color extractor that extracts primary & secondary high-contrast
 * accent colors from album artwork Bitmaps for ambient screen lighting.
 */
object ArtworkColorExtractor {

    private const val MAX_PALETTE_ENTRIES = 48
    private val cache = LruCache<String, ArtworkPaletteColors>(MAX_PALETTE_ENTRIES)

    fun getCachedColor(url: String?): Color? {
        return getCachedPalette(url)?.primary
    }

    private fun normalizeKey(key: String): String {
        val canonical = MusicArtworkCache.diskCacheKey(key)
        return canonical.ifBlank { key }
    }

    fun getCachedPalette(url: String?): ArtworkPaletteColors? {
        if (url.isNullOrBlank()) return null
        val normalized = normalizeKey(url)
        return synchronized(cache) { cache.get(normalized) }
    }

    /**
     * Extracts a dominant vibrant accent color from the given artwork Bitmap.
     */
    fun extractAccent(
        bitmap: Bitmap?,
        cacheKey: String? = null,
        fallback: Color = StreamerGreen
    ): Color {
        return extractPalette(
            bitmap = bitmap,
            cacheKey = cacheKey,
            primaryFallback = fallback
        ).primary
    }

    /**
     * Extracts primary and harmonious secondary accent colors from [bitmap],
     * bounded cleanly in an in-memory [LruCache].
     */
    fun extractPalette(
        bitmap: Bitmap?,
        cacheKey: String? = null,
        primaryFallback: Color = StreamerGreen,
        secondaryFallback: Color = AccentViolet
    ): ArtworkPaletteColors {
        val fallbackPalette = ArtworkPaletteColors(primaryFallback, secondaryFallback)
        if (bitmap == null || bitmap.isRecycled) return fallbackPalette

        val normalizedKey = cacheKey?.takeIf { it.isNotBlank() }?.let(::normalizeKey)
        if (normalizedKey != null) {
            synchronized(cache) {
                cache.get(normalizedKey)?.let { return it }
            }
        }

        return try {
            val width = 24
            val height = 24
            val scaled = Bitmap.createScaledBitmap(bitmap, width, height, false)
            val pixels = IntArray(width * height)
            scaled.getPixels(pixels, 0, width, 0, 0, width, height)
            if (scaled != bitmap) {
                scaled.recycle()
            }

            var bestPrimaryArgb = primaryFallback.toArgb()
            var bestPrimaryHue = -1f
            var highestScore = -1f

            var bestSecondaryArgb = secondaryFallback.toArgb()
            var highestSecondaryScore = -1f

            val hsv = FloatArray(3)
            for (pixel in pixels) {
                val alpha = (pixel ushr 24) and 0xFF
                if (alpha < 128) continue

                android.graphics.Color.colorToHSV(pixel, hsv)
                val hue = hsv[0]
                val saturation = hsv[1]
                val value = hsv[2]

                if (value < 0.20f || (value > 0.95f && saturation < 0.12f) || saturation < 0.18f) {
                    continue
                }

                val score = (saturation * 2.2f) + (1f - abs(value - 0.72f) * 1.5f)
                hsv[2] = value.coerceAtLeast(0.68f)
                hsv[1] = saturation.coerceAtLeast(0.40f)
                val tunedArgb = android.graphics.Color.HSVToColor(hsv)

                if (score > highestScore) {
                    highestScore = score
                    bestPrimaryArgb = tunedArgb
                    bestPrimaryHue = hue
                }
            }

            if (bestPrimaryHue >= 0f) {
                for (pixel in pixels) {
                    val alpha = (pixel ushr 24) and 0xFF
                    if (alpha < 128) continue

                    android.graphics.Color.colorToHSV(pixel, hsv)
                    val hue = hsv[0]
                    val saturation = hsv[1]
                    val value = hsv[2]
                    if (value < 0.20f || saturation < 0.20f) continue

                    val rawDiff = abs(hue - bestPrimaryHue)
                    val hueDistance = minOf(rawDiff, 360f - rawDiff)
                    if (hueDistance >= 36f) {
                        val secScore = (saturation * 1.9f) + (hueDistance / 180f) + (1f - abs(value - 0.68f))
                        if (secScore > highestSecondaryScore) {
                            highestSecondaryScore = secScore
                            hsv[2] = value.coerceAtLeast(0.62f)
                            hsv[1] = saturation.coerceAtLeast(0.38f)
                            bestSecondaryArgb = android.graphics.Color.HSVToColor(hsv)
                        }
                    }
                }
            }

            if (highestSecondaryScore < 0f && bestPrimaryHue >= 0f) {
                android.graphics.Color.colorToHSV(bestPrimaryArgb, hsv)
                hsv[0] = (hsv[0] + 48f) % 360f
                hsv[2] = (hsv[2] * 0.85f).coerceAtLeast(0.55f)
                bestSecondaryArgb = android.graphics.Color.HSVToColor(hsv)
            }

            val palette = ArtworkPaletteColors(
                primary = Color(bestPrimaryArgb),
                secondary = Color(bestSecondaryArgb)
            )
            if (normalizedKey != null) {
                synchronized(cache) { cache.put(normalizedKey, palette) }
            }
            palette
        } catch (_: Exception) {
            fallbackPalette
        }
    }
}
