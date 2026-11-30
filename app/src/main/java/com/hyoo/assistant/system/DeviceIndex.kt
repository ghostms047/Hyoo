package com.hyoo.assistant.system

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Builds and keeps the on-device index Hyoo answers from: installed apps,
 * MediaStore files, songs and playlists.
 *
 * Called at startup and again whenever permissions are re-checked, so as soon
 * as the user grants media access the library is scanned once and every later
 * search is served from memory.
 */
class DeviceIndex(
    private val apps: AppController,
    private val files: FilesController,
    private val music: MusicController,
    private val mediaAccess: () -> Boolean,
) {

    data class Report(
        val apps: Int,
        val files: Int,
        val songs: Int,
        val playlists: Int,
        val at: Long,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()

    @Volatile private var lastScanAt = 0L
    @Volatile private var lastHadMedia = false

    @Volatile
    var report: Report? = null
        private set

    /**
     * Scans in the background. Repeats at most every five minutes, except when
     * media permission just appeared — then the empty first scan is replaced
     * right away.
     */
    fun requestScan(force: Boolean = false) {
        val now = System.currentTimeMillis()
        val hasMedia = mediaAccess()
        if (!force && report != null && hasMedia == lastHadMedia && now - lastScanAt < STALE_MS) return
        lastScanAt = now
        lastHadMedia = hasMedia
        scope.launch { scan() }
    }

    private suspend fun scan() = lock.withLock {
        val appCount = apps.refresh()
        val fileCount = files.refreshIndex(force = true)
        val (songCount, playlistCount) = music.refresh(force = true)
        report = Report(appCount, fileCount, songCount, playlistCount, System.currentTimeMillis())
    }

    private companion object {
        const val STALE_MS = 5 * 60_000L
    }
}
