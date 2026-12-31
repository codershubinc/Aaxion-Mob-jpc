package com.codershubinc.aaxion_mob.core.media.mediasession

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Scale
import com.codershubinc.aaxion_mob.core.data.PosterCacheManager
import com.codershubinc.aaxion_mob.core.data.TokenManager
import com.codershubinc.aaxion_mob.feature.music.player.MusicArtworkCache
import com.codershubinc.aaxion_mob.feature.music.player.MusicOfflineCacheManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Axis-aligned crop bounds matching Compose [ContentScale.Crop] center framing.
 */
data class CenterSquareCropRect(
    val left: Int,
    val top: Int,
    val size: Int,
    val width: Int = size,
    val height: Int = size
)

/**
 * Computes centered crop bounds inside an image of [width] x [height] for [targetAspectRatio]
 * (defaults to [MusicArtworkCache.ARTWORK_CROP_ASPECT_RATIO]), matching UI cover framing.
 */
fun computeCenterCropRect(
    width: Int,
    height: Int,
    targetAspectRatio: Float = MusicArtworkCache.ARTWORK_CROP_ASPECT_RATIO
): CenterSquareCropRect {
    val safeW = width.coerceAtLeast(1)
    val safeH = height.coerceAtLeast(1)
    val safeRatio = targetAspectRatio.takeIf { it > 0.01f } ?: 1.0f
    val imageRatio = safeW.toFloat() / safeH.toFloat()

    val cropW: Int
    val cropH: Int
    if (imageRatio > safeRatio) {
        cropH = safeH
        cropW = (safeH * safeRatio).roundToInt().coerceIn(1, safeW)
    } else {
        cropW = safeW
        cropH = (safeW / safeRatio).roundToInt().coerceIn(1, safeH)
    }
    val left = (safeW - cropW) / 2
    val top = (safeH - cropH) / 2
    return CenterSquareCropRect(
        left = left,
        top = top,
        size = minOf(cropW, cropH),
        width = cropW,
        height = cropH
    )
}

/**
 * Computes centered bounds inside an image of [width] x [height] using
 * [MusicArtworkCache.ARTWORK_CROP_ASPECT_RATIO] so 16:9 covers slice side bars identically to UI cover views.
 */
fun computeCenterSquareCropRect(width: Int, height: Int): CenterSquareCropRect =
    computeCenterCropRect(width, height, MusicArtworkCache.ARTWORK_CROP_ASPECT_RATIO)

/**
 * Center-crops [source] into [targetAspectRatio] scaled at most to [maxSize] pixels,
 * matching the artwork framing displayed in the Immersive Audio screen.
 */
fun centerCropToSquareBitmap(
    source: Bitmap,
    maxSize: Int = 512,
    targetAspectRatio: Float = MusicArtworkCache.ARTWORK_CROP_ASPECT_RATIO
): Bitmap {
    if (source.isRecycled || source.width <= 0 || source.height <= 0) return source
    val crop = computeCenterCropRect(source.width, source.height, targetAspectRatio)
    val cropped = if (crop.width == source.width && crop.height == source.height) {
        source
    } else {
        Bitmap.createBitmap(source, crop.left, crop.top, crop.width, crop.height)
    }

    if (cropped.width <= maxSize && cropped.height <= maxSize) {
        return cropped
    }

    val scaleFactor = maxSize.toFloat() / maxOf(cropped.width, cropped.height).toFloat()
    val outW = (cropped.width * scaleFactor).roundToInt().coerceAtLeast(1)
    val outH = (cropped.height * scaleFactor).roundToInt().coerceAtLeast(1)
    val scaled = Bitmap.createScaledBitmap(cropped, outW, outH, true)
    if (cropped !== source && cropped !== scaled) {
        cropped.recycle()
    }
    return scaled
}

/**
 * Handles asynchronous artwork fetching, disk cache resolution, and centered 1:1 bitmap
 * cropping for media notifications and lockscreen artwork.
 */
class MediaArtworkLoader(private val context: Context) {

    /**
     * Resolves the artwork bitmap centered and cropped 1:1 to [512]px:
     * 1. Checks local disk cache via [PosterCacheManager]
     * 2. Fetches via Coil with non-hardware bitmaps and [Scale.FILL]
     * 3. Center-crops 16:9/wide covers cleanly to 1:1 square for MediaSession notifications
     */
    suspend fun loadArtworkBitmap(artworkUrl: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (artworkUrl.isNullOrBlank()) return@withContext null

        val musicCache = MusicOfflineCacheManager.getInstance(context)
        val cachedMusic = musicCache.loadCachedArtworkBitmap(artworkUrl)
        if (cachedMusic != null) return@withContext centerCropToSquareBitmap(cachedMusic)

        val cachedPoster = PosterCacheManager.getInstance(context).loadCachedBitmap(artworkUrl)
        if (cachedPoster != null) return@withContext centerCropToSquareBitmap(cachedPoster)

        val isMusicArt = artworkUrl.contains("/api/v1/images/view", ignoreCase = true) ||
            artworkUrl.contains("/api/v1/music/", ignoreCase = true)

        try {
            val authToken = TokenManager.getInstance(context).accessTokenState.value?.takeIf { it.isNotBlank() }
            val request = if (isMusicArt) {
                val baseReq = MusicArtworkCache.buildImageRequest(
                    context = context,
                    artworkUrl = artworkUrl,
                    sizePx = 512,
                    allowHardware = false
                )
                if (authToken != null && artworkUrl.startsWith("http", ignoreCase = true)) {
                    baseReq.newBuilder()
                        .addHeader("Authorization", "Bearer $authToken")
                        .build()
                } else {
                    baseReq
                }
            } else {
                ImageRequest.Builder(context)
                    .data(artworkUrl)
                    .apply {
                        if (authToken != null && artworkUrl.startsWith("http", ignoreCase = true)) {
                            addHeader("Authorization", "Bearer $authToken")
                        }
                    }
                    .allowHardware(false)
                    .size(512, 512)
                    .scale(Scale.FILL)
                    .build()
            }
            val result = Coil.imageLoader(context).execute(request)
            if (result is SuccessResult) {
                val bitmap = (result.drawable as? BitmapDrawable)?.bitmap
                if (bitmap != null) {
                    if (isMusicArt) {
                        musicCache.persistUsedArtworkAsync(artworkUrl)
                    } else {
                        PosterCacheManager.getInstance(context).cachePoster(artworkUrl)
                    }
                    centerCropToSquareBitmap(bitmap)
                } else {
                    null
                }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }
}
