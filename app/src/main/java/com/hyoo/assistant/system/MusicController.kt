package com.hyoo.assistant.system

import android.app.SearchManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.hyoo.assistant.domain.model.ActionResult
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.nlp.MediaMatcher

/**
 * The device's music: the default player, its songs and its playlists.
 *
 * Everything here reads MediaStore and hands playback to the user's own music
 * app; Android does not let an assistant play audio in the background, so the
 * honest contract is "open the player and start this track".
 */
class MusicController(
    private val context: Context,
    private val permissions: PermissionManager,
) {

    data class Player(val packageName: String, val label: String)

    data class Track(
        val id: Long,
        val uri: Uri,
        val title: String,
        val artist: String,
        val album: String,
    )

    data class Playlist(val id: Long, val name: String)

    @Volatile private var tracks: List<Track> = emptyList()
    @Volatile private var playlists: List<Playlist> = emptyList()
    @Volatile private var loadedAt = 0L

    private val resolver get() = context.contentResolver

    /** The app Android resolves for "play music"; null when none is installed. */
    fun player(): Player? {
        val manager = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)
        val resolved = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                manager.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0))
                    ?.activityInfo?.packageName
            } else {
                @Suppress("DEPRECATION")
                manager.resolveActivity(intent, 0)?.activityInfo?.packageName
            }
        } catch (error: Exception) {
            null
        }
        val packageName = resolved?.takeIf { it != context.packageName }
            ?: manager.queryIntentActivities(intent, 0)
                .map { it.activityInfo.packageName }
                .firstOrNull { it != context.packageName }
        return packageName?.let { Player(it, labelOf(it)) }
    }

    fun openPlayer(): ActionResult {
        val player = player()
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_APP_MUSIC)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
            return playerOpened(player)
        } catch (error: Exception) {
            val launch = player?.let { context.packageManager.getLaunchIntentForPackage(it.packageName) }
            if (launch != null) {
                try {
                    context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    return playerOpened(player)
                } catch (second: Exception) {
                    // fall through to the honest answer below
                }
            }
        }
        return ActionResult.Unsupported(
            loc(
                "پخش‌کننده موسیقی پیدا نکردم. اگر اسپاتیفای یا یوتیوب موزیک داری، بگو «اسپاتیفای رو باز کن».",
                "I couldn't find a music player. If you use Spotify or YouTube Music, say \"open Spotify\".",
            ),
        )
    }

    private fun playerOpened(player: Player?): ActionResult =
        if (player != null) {
            ActionResult.Success(loc("${player.label} باز شد.", "${player.label} opened."))
        } else {
            ActionResult.Success(loc("پخش‌کننده موسیقی باز شد.", "Music player opened."))
        }

    private fun labelOf(packageName: String): String = try {
        val info = context.packageManager.getApplicationInfo(packageName, 0)
        context.packageManager.getApplicationLabel(info).toString()
    } catch (error: Exception) {
        packageName
    }

    /** Reloads songs and playlists. Returns (songs, playlists). */
    fun refresh(force: Boolean = false): Pair<Int, Int> {
        val now = System.currentTimeMillis()
        if (!force && loadedAt != 0L && now - loadedAt < STALE_MS) {
            return tracks.size to playlists.size
        }
        if (!permissions.has(Capability.MEDIA_AUDIO)) {
            tracks = emptyList()
            playlists = emptyList()
            loadedAt = now
            return 0 to 0
        }
        tracks = loadTracks()
        playlists = loadPlaylists()
        loadedAt = now
        return tracks.size to playlists.size
    }

    val songCount: Int get() = tracks.size

    private fun ensureLoaded() {
        if (loadedAt == 0L || System.currentTimeMillis() - loadedAt > STALE_MS) refresh(force = true)
    }

    private fun loadTracks(limit: Int = 3000): List<Track> {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DISPLAY_NAME,
        )
        val result = mutableListOf<Track>()
        try {
            resolver.query(
                collection,
                projection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                null,
                "${MediaStore.Audio.Media.TITLE} ASC",
            )?.use { cursor ->
                while (cursor.moveToNext() && result.size < limit) {
                    val id = cursor.getLong(0)
                    val title = cursor.getString(1)?.takeIf { it.isNotBlank() }
                        ?: cursor.getString(4)?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                        ?: continue
                    result += Track(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id),
                        title = title,
                        artist = cursor.getString(2).orEmpty().takeUnless { it == "<unknown>" }.orEmpty(),
                        album = cursor.getString(3).orEmpty(),
                    )
                }
            }
        } catch (error: Exception) {
            return emptyList()
        }
        return result
    }

    private fun loadPlaylists(): List<Playlist> {
        val collection = MediaStore.Audio.Playlists.EXTERNAL_CONTENT_URI
        val result = mutableListOf<Playlist>()
        try {
            resolver.query(
                collection,
                arrayOf(MediaStore.Audio.Playlists._ID, MediaStore.Audio.Playlists.NAME),
                null,
                null,
                "${MediaStore.Audio.Playlists.NAME} ASC",
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(1)?.takeIf { it.isNotBlank() } ?: continue
                    result += Playlist(cursor.getLong(0), name)
                }
            }
        } catch (error: Exception) {
            return emptyList()
        }
        return result
    }

    fun search(query: String, limit: Int = 6): List<Track> {
        ensureLoaded()
        val candidates = tracks.map {
            MediaMatcher.Candidate(it.id, it.title, it.artist, it.album)
        }
        return MediaMatcher.rankScored(query, candidates, limit).map { hit ->
            tracks.first { it.id == hit.first.id }
        }
    }

    /** Highest score for a query, so a clear hit can play without a question. */
    fun topScore(query: String): Int {
        ensureLoaded()
        val candidates = tracks.map { MediaMatcher.Candidate(it.id, it.title, it.artist, it.album) }
        return MediaMatcher.rankScored(query, candidates, 1).firstOrNull()?.second ?: 0
    }

    fun playlists(): List<Playlist> {
        ensureLoaded()
        return playlists
    }

    fun playById(id: Long): ActionResult {
        ensureLoaded()
        val track = tracks.firstOrNull { it.id == id }
            ?: return ActionResult.Failure(
                loc("این آهنگ دیگر روی گوشی نیست.", "That song is no longer on this device."),
            )
        return play(track)
    }

    /** Starts a track in the user's own player, falling back to its search screen. */
    fun play(track: Track): ActionResult {
        val player = player()
        val description = if (track.artist.isNotBlank()) "${track.title} — ${track.artist}" else track.title
        val attempts = buildList {
            add(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(track.uri, "audio/*")
                    .apply { player?.let { setPackage(it.packageName) } },
            )
            add(Intent(Intent.ACTION_VIEW).setDataAndType(track.uri, "audio/*"))
            add(
                Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
                    .putExtra(SearchManager.QUERY, "${track.title} ${track.artist}".trim())
                    .apply { player?.let { setPackage(it.packageName) } },
            )
        }
        for (intent in attempts) {
            try {
                context.startActivity(
                    intent.addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    ),
                )
                return ActionResult.Success(
                    loc(
                        if (player != null) "${player.label}: $description" else "در حال پخش: $description",
                        if (player != null) "${player.label}: $description" else "Playing $description",
                    ),
                )
            } catch (error: Exception) {
                // Try the next, less specific intent.
            }
        }
        openPlayer()
        return ActionResult.Success(
            loc(
                "پخش‌کننده باز شد، ولی پخش مستقیم «${track.title}» ممکن نشد؛ از داخل پلیر بزنش.",
                "The player opened, but it couldn't start \"${track.title}\" directly; play it from there.",
            ),
            autoDismiss = false,
        )
    }

    /**
     * Opens a playlist in the player; if the player has no playlist deep link,
     * its first track is started instead so the request still does something.
     */
    fun openPlaylist(id: Long): ActionResult {
        ensureLoaded()
        val name = playlists.firstOrNull { it.id == id }?.name
        val player = player()
        val uri = ContentUris.withAppendedId(MediaStore.Audio.Playlists.EXTERNAL_CONTENT_URI, id)
        val direct = Intent(Intent.ACTION_VIEW, uri)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .apply { player?.let { setPackage(it.packageName) } }
        try {
            context.startActivity(direct)
            return ActionResult.Success(
                loc(
                    "پلی‌لیست ${name ?: ""} باز شد.".replace("  ", " "),
                    "Playlist ${name ?: ""} opened.".replace("  ", " "),
                ),
            )
        } catch (error: Exception) {
            // Fall through to its first track.
        }
        val first = firstTrackOf(id)
        if (first != null) {
            val played = play(first)
            if (played is ActionResult.Success) {
                return ActionResult.Success(
                    loc(
                        "پلی‌لیست ${name ?: ""} از اولین آهنگ (${first.title}) پخش شد.",
                        "Playlist ${name ?: ""} started from its first track (${first.title}).",
                    ),
                )
            }
            return played
        }
        return openPlayer()
    }

    private fun firstTrackOf(playlistId: Long): Track? {
        val members = MediaStore.Audio.Playlists.Members.getContentUri("external", playlistId)
        val projection = arrayOf(
            MediaStore.Audio.Playlists.Members.AUDIO_ID,
            MediaStore.Audio.Playlists.Members.TITLE,
            MediaStore.Audio.Playlists.Members.ARTIST,
            MediaStore.Audio.Playlists.Members.ALBUM,
        )
        return try {
            resolver.query(
                members,
                projection,
                null,
                null,
                "${MediaStore.Audio.Playlists.Members.PLAY_ORDER} ASC",
            )?.use { cursor ->
                if (!cursor.moveToNext()) return null
                val audioId = cursor.getLong(0)
                Track(
                    id = audioId,
                    uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, audioId),
                    title = cursor.getString(1) ?: "track",
                    artist = cursor.getString(2).orEmpty(),
                    album = cursor.getString(3).orEmpty(),
                )
            }
        } catch (error: Exception) {
            null
        }
    }

    private companion object {
        const val STALE_MS = 5 * 60_000L
    }
}
