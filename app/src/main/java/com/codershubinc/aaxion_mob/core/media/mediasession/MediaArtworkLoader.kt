package com.codershubinc.aaxion_mob.core.media.mediasession

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.codershubinc.aaxion_mob.core.data.PosterCacheManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Handles asynchronous artwork fetching, disk cache resolution, and bitmap downsampling
 * for media notifications and lockscreen artwork.
 */
class MediaArtworkLoader(private val context: Context) {

    /**
     * Resolves the artwork bitmap:
     * 1. Checks local disk cache via [PosterCacheManager]
     * 2. Fetches via Coil with non-hardware bitmaps (required for Android Notification LargeIcon)
     * 3. Stores remote posters to disk cache for future offline playback
     */
    suspend fun loadArtworkBitmap(artworkUrl: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (artworkUrl.isNullOrBlank()) return@withContext null

        // 1. Check local disk cache
        val cached = PosterCacheManager.getInstance(context).loadCachedBitmap(artworkUrl)
        if (cached != null) return@withContext cached

        // 2. Fetch remote via Coil
        try {
            val request = ImageRequest.Builder(context)
                .data(artworkUrl)
                .allowHardware(false) // Non-hardware bitmap needed for system notifications
                .size(512, 512)
                .build()
            val result = Coil.imageLoader(context).execute(request)
            if (result is SuccessResult) {
                val bitmap = (result.drawable as? BitmapDrawable)?.bitmap
                if (bitmap != null) {
                    PosterCacheManager.getInstance(context).cachePoster(artworkUrl)
                }
                bitmap
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }
}
