package com.codershubinc.aaxion_mob.core.media.mediasession

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Scale
import com.codershubinc.aaxion_mob.core.data.PosterCacheManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Axis-aligned 1:1 square crop bounds matching Compose [ContentScale.Crop] center framing.
 */
data class CenterSquareCropRect(
    val left: Int,
    val top: Int,
    val size: Int
)

/**
 * Computes centered square bounds inside an image of [width] x [height] so 16:9 covers
 * have solid side pillarbox strips sliced off identically to UI cover views.
 */
fun computeCenterSquareCropRect(width: Int, height: Int): CenterSquareCropRect {
    val safeW = width.coerceAtLeast(1)
    val safeH = height.coerceAtLeast(1)
    val side = minOf(safeW, safeH)
    val left = (safeW - side) / 2
    val top = (safeH - side) / 2
    return CenterSquareCropRect(left = left, top = top, size = side)
}

/**
 * Center-crops [source] into a 1:1 square bitmap scaled at most to [maxSize] pixels,
 * matching the square artwork framing displayed in the Immersive Audio screen.
 */
fun centerCropToSquareBitmap(source: Bitmap, maxSize: Int = 512): Bitmap {
    if (source.isRecycled || source.width <= 0 || source.height <= 0) return source
    val crop = computeCenterSquareCropRect(source.width, source.height)
    val square = if (crop.size == source.width && crop.size == source.height) {
        source
    } else {
        Bitmap.createBitmap(source, crop.left, crop.top, crop.size, crop.size)
    }

    if (square.width <= maxSize && square.height <= maxSize) {
        return square
    }

    val scaled = Bitmap.createScaledBitmap(square, maxSize, maxSize, true)
    if (square !== source && square !== scaled) {
        square.recycle()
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

        val cached = PosterCacheManager.getInstance(context).loadCachedBitmap(artworkUrl)
        if (cached != null) return@withContext centerCropToSquareBitmap(cached)

        try {
            val request = ImageRequest.Builder(context)
                .data(artworkUrl)
                .allowHardware(false)
                .size(512, 512)
                .scale(Scale.FILL)
                .build()
            val result = Coil.imageLoader(context).execute(request)
            if (result is SuccessResult) {
                val bitmap = (result.drawable as? BitmapDrawable)?.bitmap
                if (bitmap != null) {
                    PosterCacheManager.getInstance(context).cachePoster(artworkUrl)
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
