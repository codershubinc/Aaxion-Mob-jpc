package com.codershubinc.aaxion_mob.feature.music.player

import com.codershubinc.aaxion_mob.core.media.ArtworkResolver
import com.codershubinc.aaxion_mob.core.media.SavedAudioQueueTrack
import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.model.MusicTrack
import com.codershubinc.aaxion_mob.core.model.cleanMusicTitle
import com.codershubinc.aaxion_mob.core.network.AaxionUrlBuilder

/**
 * Pure Kotlin queue state container for active audio tracks (supports both
 * server-indexed [MusicTrack] lists and Drive [FileItem] lists).
 */
internal sealed interface ActiveAudioItem {
    data class LibraryTrack(val track: MusicTrack) : ActiveAudioItem
    data class DriveAudioFile(val file: FileItem) : ActiveAudioItem
}

/**
 * Manages active playback queues, deterministic index transitions, shuffle/unshuffle
 * preserving the active track, and queue UI snapshots.
 */
class MusicQueueController {

    private var activeMusicQueue: List<MusicTrack> = emptyList()
    private var originalMusicQueue: List<MusicTrack> = emptyList()

    private var activeFileQueue: List<FileItem> = emptyList()
    private var originalFileQueue: List<FileItem> = emptyList()

    var currentIndex: Int = -1
        private set

    var isShuffled: Boolean = false
        private set

    val size: Int
        get() = if (activeMusicQueue.isNotEmpty()) activeMusicQueue.size else activeFileQueue.size

    fun isEmpty(): Boolean = size == 0

    fun hasMusicQueue(): Boolean = activeMusicQueue.isNotEmpty()

    fun setMusicQueue(
        tracks: List<MusicTrack>,
        startIndex: Int = 0,
        shuffle: Boolean = false
    ): Int {
        if (tracks.isEmpty()) {
            clear()
            return -1
        }
        originalMusicQueue = tracks
        originalFileQueue = emptyList()
        activeFileQueue = emptyList()

        val safeStart = startIndex.coerceIn(0, tracks.size - 1)
        isShuffled = shuffle
        if (shuffle) {
            val picked = tracks[safeStart]
            activeMusicQueue = listOf(picked) + tracks.filterIndexed { i, _ -> i != safeStart }.shuffled()
            currentIndex = 0
        } else {
            activeMusicQueue = tracks
            currentIndex = safeStart
        }
        return currentIndex
    }

    fun setFileQueue(
        files: List<FileItem>,
        startIndex: Int = 0,
        shuffle: Boolean = false
    ): Int {
        if (files.isEmpty()) {
            clear()
            return -1
        }
        originalFileQueue = files
        originalMusicQueue = emptyList()
        activeMusicQueue = emptyList()

        val safeStart = startIndex.coerceIn(0, files.size - 1)
        isShuffled = shuffle
        if (shuffle) {
            val picked = files[safeStart]
            activeFileQueue = listOf(picked) + files.filterIndexed { i, _ -> i != safeStart }.shuffled()
            currentIndex = 0
        } else {
            activeFileQueue = files
            currentIndex = safeStart
        }
        return currentIndex
    }

    fun selectIndex(index: Int): Boolean {
        if (index !in 0 until size) return false
        currentIndex = index
        return true
    }

    fun toggleShuffle(): Boolean {
        if (isEmpty()) return false
        isShuffled = !isShuffled

        if (activeMusicQueue.isNotEmpty()) {
            val current = activeMusicQueue.getOrNull(currentIndex) ?: activeMusicQueue.first()
            activeMusicQueue = if (isShuffled) {
                listOf(current) + activeMusicQueue.filter { it !== current && !(it.id == current.id && it.filePath == current.filePath) }.shuffled()
            } else {
                originalMusicQueue.ifEmpty { activeMusicQueue }
            }
            currentIndex = activeMusicQueue.indexOfFirst { it.id == current.id && it.filePath == current.filePath }
                .coerceAtLeast(0)
        } else {
            val current = activeFileQueue.getOrNull(currentIndex) ?: activeFileQueue.first()
            activeFileQueue = if (isShuffled) {
                listOf(current) + activeFileQueue.filter { it !== current && it.rawPath != current.rawPath }.shuffled()
            } else {
                originalFileQueue.ifEmpty { activeFileQueue }
            }
            currentIndex = activeFileQueue.indexOfFirst { it.rawPath == current.rawPath }
                .coerceAtLeast(0)
        }
        return isShuffled
    }

    fun hasNext(isLooping: Boolean): Boolean {
        val total = size
        return total > 0 && (currentIndex + 1 < total || isLooping)
    }

    fun hasPrevious(): Boolean {
        return size > 0 && currentIndex > 0
    }

    fun advanceNext(isLooping: Boolean): Int? {
        val total = size
        if (total == 0) return null
        val next = when {
            currentIndex + 1 < total -> currentIndex + 1
            isLooping -> 0
            else -> return null
        }
        currentIndex = next
        return next
    }

    fun stepPrevious(): Int? {
        if (size == 0) return null
        val prev = (currentIndex - 1).coerceAtLeast(0)
        currentIndex = prev
        return prev
    }

    internal fun currentItem(): ActiveAudioItem? = itemAt(currentIndex)

    internal fun itemAt(index: Int): ActiveAudioItem? {
        if (index !in 0 until size) return null
        return if (activeMusicQueue.isNotEmpty()) {
            ActiveAudioItem.LibraryTrack(activeMusicQueue[index])
        } else {
            ActiveAudioItem.DriveAudioFile(activeFileQueue[index])
        }
    }

    fun currentMusicTrack(): MusicTrack? = activeMusicQueue.getOrNull(currentIndex)

    fun currentFileItem(): FileItem? = activeFileQueue.getOrNull(currentIndex)

    fun snapshotEntries(
        baseUrl: String,
        token: String,
        siblingFiles: List<FileItem>?
    ): List<MusicQueueEntry> {
        if (activeMusicQueue.isNotEmpty()) {
            return activeMusicQueue.mapIndexed { idx, track ->
                MusicQueueEntry(
                    index = idx,
                    id = track.id,
                    title = track.cleanTitle,
                    artist = track.displayArtist,
                    album = track.album,
                    codec = track.codecLabel,
                    durationMs = (track.duration * 1000.0).toLong().coerceAtLeast(0L),
                    artworkUrl = if (baseUrl.isNotBlank() && track.imagePath.isNotBlank()) {
                        AaxionUrlBuilder.buildMusicArtworkUrl(baseUrl, track.imagePath, token)
                    } else null,
                    rawPath = track.filePath
                )
            }
        }

        return activeFileQueue.mapIndexed { idx, file ->
            MusicQueueEntry(
                index = idx,
                id = null,
                title = cleanMusicTitle(file.nameWithoutExtension.ifBlank { file.name }),
                artist = file.path.substringBeforeLast('/').substringAfterLast('/', "Drive Library"),
                album = "",
                codec = file.extension.uppercase().ifBlank { "AUDIO" },
                durationMs = 0L,
                artworkUrl = if (baseUrl.isNotEmpty()) {
                    ArtworkResolver.findArtworkUrl(file, siblingFiles, baseUrl, token)
                } else null,
                rawPath = file.rawPath
            )
        }
    }

    /**
     * Converts the active queue into lightweight persistent tracks for resume across sessions.
     */
    fun toSavedQueueTracks(
        baseUrl: String,
        token: String,
        siblingFiles: List<FileItem>?
    ): List<SavedAudioQueueTrack> {
        if (activeMusicQueue.isNotEmpty()) {
            return activeMusicQueue.take(250).map { track ->
                SavedAudioQueueTrack(
                    id = track.id,
                    title = track.cleanTitle,
                    artist = track.displayArtist,
                    album = track.album,
                    durationMs = (track.duration * 1000.0).toLong().coerceAtLeast(0L),
                    imagePath = track.imagePath,
                    artworkUrl = if (baseUrl.isNotBlank() && track.imagePath.isNotBlank()) {
                        AaxionUrlBuilder.buildMusicArtworkUrl(baseUrl, track.imagePath, token)
                    } else null,
                    rawPath = track.filePath,
                    size = track.size,
                    isLibraryTrack = true
                )
            }
        }

        return activeFileQueue.take(250).map { file ->
            SavedAudioQueueTrack(
                id = null,
                title = cleanMusicTitle(file.nameWithoutExtension.ifBlank { file.name }),
                artist = file.path.substringBeforeLast('/').substringAfterLast('/', "Drive Library"),
                album = "",
                durationMs = 0L,
                imagePath = "",
                artworkUrl = if (baseUrl.isNotEmpty()) {
                    ArtworkResolver.findArtworkUrl(file, siblingFiles, baseUrl, token)
                } else null,
                rawPath = file.rawPath,
                size = file.size,
                isLibraryTrack = false
            )
        }
    }

    enum class QueueRemoveOutcome {
        NO_OP,
        UPDATED_INACTIVE,
        SWITCHED_ACTIVE,
        QUEUE_EMPTIED
    }

    /**
     * Reorders an item from [fromIndex] to [toIndex] while tracking [currentIndex] accurately.
     */
    fun moveItem(fromIndex: Int, toIndex: Int): Boolean {
        val total = size
        if (fromIndex !in 0 until total || toIndex !in 0 until total || fromIndex == toIndex) {
            return false
        }

        if (activeMusicQueue.isNotEmpty()) {
            val mutable = activeMusicQueue.toMutableList()
            val moved = mutable.removeAt(fromIndex)
            mutable.add(toIndex, moved)
            activeMusicQueue = mutable
        } else {
            val mutable = activeFileQueue.toMutableList()
            val moved = mutable.removeAt(fromIndex)
            mutable.add(toIndex, moved)
            activeFileQueue = mutable
        }

        currentIndex = when (currentIndex) {
            fromIndex -> toIndex
            in (fromIndex + 1)..toIndex -> currentIndex - 1
            in toIndex until fromIndex -> currentIndex + 1
            else -> currentIndex
        }
        return true
    }

    /**
     * Moves the queued item at [fromIndex] so it plays immediately after [currentIndex].
     * Returns `false` if [fromIndex] is invalid, already active, or already next.
     */
    fun moveToNext(fromIndex: Int): Boolean {
        val total = size
        if (fromIndex !in 0 until total || currentIndex !in 0 until total) return false
        if (fromIndex == currentIndex || fromIndex == currentIndex + 1) return false

        // Moving an earlier item right-shifts `currentIndex` downward after removal.
        val targetIndex = if (fromIndex < currentIndex) currentIndex else currentIndex + 1
        return moveItem(fromIndex, targetIndex)
    }

    /**
     * Removes the item at [index] from the queue, advancing or adjusting [currentIndex].
     */
    fun removeItemAt(index: Int): QueueRemoveOutcome {
        val total = size
        if (index !in 0 until total) return QueueRemoveOutcome.NO_OP

        if (activeMusicQueue.isNotEmpty()) {
            val mutable = activeMusicQueue.toMutableList()
            val removed = mutable.removeAt(index)
            activeMusicQueue = mutable
            originalMusicQueue = originalMusicQueue.filterNot { it === removed && it.filePath == removed.filePath }
        } else {
            val mutable = activeFileQueue.toMutableList()
            val removed = mutable.removeAt(index)
            activeFileQueue = mutable
            originalFileQueue = originalFileQueue.filterNot { it.rawPath == removed.rawPath }
        }

        if (size == 0) {
            currentIndex = -1
            return QueueRemoveOutcome.QUEUE_EMPTIED
        }

        return when {
            index < currentIndex -> {
                currentIndex -= 1
                QueueRemoveOutcome.UPDATED_INACTIVE
            }
            index == currentIndex -> {
                currentIndex = currentIndex.coerceIn(0, size - 1)
                QueueRemoveOutcome.SWITCHED_ACTIVE
            }
            else -> QueueRemoveOutcome.UPDATED_INACTIVE
        }
    }

    /**
     * Inserts [track] right after [currentIndex] inside an active library queue.
     * Returns `true` if queue was previously empty and should start playing immediately.
     */
    fun enqueuePlayNext(track: MusicTrack): Boolean {
        if (activeMusicQueue.isEmpty()) {
            setMusicQueue(listOf(track), startIndex = 0, shuffle = false)
            return true
        }
        val insertIdx = (currentIndex + 1).coerceIn(0, activeMusicQueue.size)
        val mutable = activeMusicQueue.toMutableList()
        mutable.add(insertIdx, track)
        activeMusicQueue = mutable
        if (!isShuffled) originalMusicQueue = mutable
        return false
    }

    /**
     * Appends [track] to the end of an active library queue.
     * Returns `true` if queue was previously empty and should start playing immediately.
     */
    fun enqueueAddToEnd(track: MusicTrack): Boolean {
        if (activeMusicQueue.isEmpty()) {
            setMusicQueue(listOf(track), startIndex = 0, shuffle = false)
            return true
        }
        activeMusicQueue = activeMusicQueue + track
        if (!isShuffled) originalMusicQueue = activeMusicQueue
        return false
    }

    fun clear() {
        activeMusicQueue = emptyList()
        originalMusicQueue = emptyList()
        activeFileQueue = emptyList()
        originalFileQueue = emptyList()
        currentIndex = -1
        isShuffled = false
    }
}
