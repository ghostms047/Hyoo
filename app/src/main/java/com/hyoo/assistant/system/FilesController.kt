package com.hyoo.assistant.system

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import com.hyoo.assistant.domain.model.ActionResult
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.model.MediaCollection
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.nlp.MediaMatcher
import java.io.File

/**
 * Media and document access through MediaStore and the Storage Access
 * Framework. No MANAGE_EXTERNAL_STORAGE and no silent deletion: permanent
 * deletion always goes through MediaStore's system confirmation dialog.
 */
class FilesController(
    private val context: Context,
    private val permissions: PermissionManager,
) {

    data class MediaFile(val id: Long, val uri: Uri, val name: String, val mime: String)

    private val resolver get() = context.contentResolver

    @Volatile private var index: List<MediaFile> = emptyList()
    @Volatile private var indexScannedAt = 0L

    /** Entries currently held in memory after a scan. */
    val indexedCount: Int get() = index.size

    /**
     * Reads every file MediaStore exposes once, so later searches are instant
     * instead of a fresh cursor query per request. Safe to call repeatedly.
     */
    fun refreshIndex(force: Boolean = false): Int {
        val now = System.currentTimeMillis()
        if (!force && (index.isNotEmpty() || now - indexScannedAt < INDEX_TTL_MS)) return index.size
        index = buildIndex()
        indexScannedAt = now
        return index.size
    }

    private fun buildIndex(limit: Int = 5000): List<MediaFile> {
        if (!permissions.has(Capability.MEDIA_IMAGES) && !permissions.has(Capability.MEDIA_AUDIO)) {
            return emptyList()
        }
        // One pass over Files covers audio, video, images and documents. On
        // Android 13+ partial media permissions can refuse it, so fall back to
        // the collections the user actually granted.
        val everything = readCollection(MediaStore.Files.getContentUri("external"), limit)
        if (everything.isNotEmpty()) return everything
        return buildList {
            if (permissions.has(Capability.MEDIA_AUDIO)) {
                addAll(readCollection(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, limit))
            }
            if (permissions.has(Capability.MEDIA_IMAGES)) {
                addAll(readCollection(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, limit))
                addAll(readCollection(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, limit))
            }
        }.distinctBy { it.uri }.take(limit)
    }

    private fun readCollection(collection: Uri, limit: Int): List<MediaFile> {
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.MIME_TYPE,
        )
        val result = mutableListOf<MediaFile>()
        return try {
            resolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC",
            )?.use { cursor ->
                while (cursor.moveToNext() && result.size < limit) {
                    val id = cursor.getLong(0)
                    val name = cursor.getString(1) ?: continue
                    val mime = cursor.getString(2) ?: guessMime(name)
                    result += MediaFile(id, ContentUris.withAppendedId(collection, id), name, mime)
                }
                result
            } ?: emptyList()
        } catch (error: Exception) {
            emptyList()
        }
    }
    fun recentPhotos(limit: Int = 5): List<MediaFile> {
        if (!permissions.has(Capability.MEDIA_IMAGES) && !permissions.has(Capability.CAMERA)) return emptyList()
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        return query(
            collection = collection,
            idColumn = MediaStore.Images.Media._ID,
            nameColumn = MediaStore.Images.Media.DISPLAY_NAME,
            mimeColumn = MediaStore.Images.Media.MIME_TYPE,
            limit = limit,
        )
    }

    /**
     * Smart file search: the scanned index is ranked by name, so a partial,
     * misspelled or Persian-transliterated name still finds the file.
     */
    fun searchFiles(query: String, limit: Int = 8): List<MediaFile> {
        if (query.isBlank()) return emptyList()
        refreshIndex()
        if (index.isNotEmpty()) {
            val candidates = index.mapIndexed { position, file ->
                MediaMatcher.Candidate(position.toLong(), file.name.substringBeforeLast('.'))
            }
            val hits = MediaMatcher.rank(query, candidates, limit)
            return hits.mapNotNull { hit -> index.getOrNull(hit.id.toInt()) }
        }
        return searchFilesLive(query, limit)
    }

    private fun searchFilesLive(query: String, limit: Int): List<MediaFile> {
        val collection = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.MIME_TYPE,
        )
        val results = mutableListOf<MediaFile>()
        try {
            resolver.query(
                collection,
                projection,
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?",
                arrayOf("%$query%"),
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC",
            )?.use { cursor ->
                while (cursor.moveToNext() && results.size < limit) {
                    val id = cursor.getLong(0)
                    val name = cursor.getString(1) ?: continue
                    val mime = cursor.getString(2) ?: guessMime(name)
                    results += MediaFile(id, ContentUris.withAppendedId(collection, id), name, mime)
                }
            }
        } catch (error: Exception) {
            return emptyList()
        }
        return results
    }

    private fun query(
        collection: Uri,
        idColumn: String,
        nameColumn: String,
        mimeColumn: String,
        limit: Int,
    ): List<MediaFile> {
        val results = mutableListOf<MediaFile>()
        return try {
            resolver.query(
                collection,
                arrayOf(idColumn, nameColumn, mimeColumn),
                null,
                null,
                "$idColumn DESC",
            )?.use { cursor ->
                while (cursor.moveToNext() && results.size < limit) {
                    val id = cursor.getLong(0)
                    val name = cursor.getString(1) ?: "file"
                    val mime = cursor.getString(2) ?: guessMime(name)
                    results += MediaFile(id, ContentUris.withAppendedId(collection, id), name, mime)
                }
                results
            } ?: emptyList()
        } catch (error: Exception) {
            emptyList()
        }
    }

    fun open(file: MediaFile): ActionResult = try {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(file.uri, file.mime.ifBlank { "*/*" })
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        ActionResult.Success(loc("${file.name} باز شد.", "${file.name} opened."))
    } catch (error: Exception) {
        ActionResult.Failure(loc("برنامه‌ای برای باز کردن این فایل نیست.", "No app can open that file."))
    }

    fun showCollection(collection: MediaCollection): ActionResult {
        val intent = when (collection) {
            MediaCollection.IMAGES -> Intent(Intent.ACTION_VIEW, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                .setType("image/*")
            MediaCollection.VIDEOS -> Intent(Intent.ACTION_VIEW, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
                .setType("video/*")
            MediaCollection.AUDIO -> Intent(Intent.ACTION_VIEW, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
                .setType("audio/*")
            MediaCollection.DOCUMENTS -> Intent(Intent.ACTION_OPEN_DOCUMENT)
                .setType("*/*")
                .putExtra(
                    Intent.EXTRA_MIME_TYPES,
                    arrayOf(
                        "application/pdf",
                        "application/msword",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        "text/plain",
                    ),
                )
            MediaCollection.DOWNLOADS -> Intent(Intent.ACTION_OPEN_DOCUMENT)
                .setType("*/*")
                .putExtra(
                    "android.provider.extra.INITIAL_URI",
                    Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload"),
                )
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return try {
            context.startActivity(intent)
            val labelFa = when (collection) {
                MediaCollection.IMAGES -> "عکس‌ها"
                MediaCollection.VIDEOS -> "ویدیوها"
                MediaCollection.AUDIO -> "فایل‌های صوتی"
                MediaCollection.DOCUMENTS -> "اسناد"
                MediaCollection.DOWNLOADS -> "دانلودها"
            }
            val labelEn = when (collection) {
                MediaCollection.IMAGES -> "Photos"
                MediaCollection.VIDEOS -> "Videos"
                MediaCollection.AUDIO -> "Audio files"
                MediaCollection.DOCUMENTS -> "Documents"
                MediaCollection.DOWNLOADS -> "Downloads"
            }
            ActionResult.Success(loc("$labelFa باز شد.", "$labelEn opened."))
        } catch (error: Exception) {
            ActionResult.Failure(loc("نمایش این بخش ممکن نشد.", "Couldn't open that section."))
        }
    }

    fun shareLastPhoto(): ActionResult {
        val photo = recentPhotos(1).firstOrNull()
            ?: return ActionResult.Unsupported(
                loc("عکسی برای اشتراک پیدا نشد.", "I couldn't find a photo to share."),
            )
        val send = Intent(Intent.ACTION_SEND)
            .setType(photo.mime.ifBlank { "image/jpeg" })
            .putExtra(Intent.EXTRA_STREAM, photo.uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ActionResult.Success(loc("آخرین عکس برای اشتراک آماده شد.", "Ready to share your latest photo."))
        } catch (error: Exception) {
            ActionResult.Failure(loc("اشتراک عکس ممکن نشد.", "Couldn't share the photo."))
        }
    }

    /** Returns the number of downloads and a MediaStore delete request if the OS supports it. */
    fun prepareDeleteDownloads(): Pair<Int, IntentSender?> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val downloads = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).path)
            return (downloads.listFiles()?.size ?: 0) to null
        }
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val uris = mutableListOf<Uri>()
        try {
            resolver.query(collection, arrayOf(MediaStore.Downloads._ID), null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    uris += ContentUris.withAppendedId(collection, cursor.getLong(0))
                }
            }
        } catch (error: Exception) {
            return 0 to null
        }
        if (uris.isEmpty()) return 0 to null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return uris.size to null
        return try {
            uris.size to MediaStore.createDeleteRequest(resolver, uris).intentSender
        } catch (error: Exception) {
            uris.size to null
        }
    }

    fun storageSummary(lang: Lang): String {
        val stat = android.os.StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes
        val free = stat.availableBytes
        val used = total - free
        val totalGb = total.toDouble() / (1024.0 * 1024 * 1024)
        val usedGb = used.toDouble() / (1024.0 * 1024 * 1024)
        val freeGb = free.toDouble() / (1024.0 * 1024 * 1024)
        return if (lang == Lang.FA) {
            String.format(java.util.Locale.US, "%.1f گیگابایت از %.1f گیگابایت پر شده؛ %.1f گیگابایت خالی است.", usedGb, totalGb, freeGb)
        } else {
            String.format(java.util.Locale.US, "%.1f GB of %.1f GB used, %.1f GB free.", usedGb, totalGb, freeGb)
        }
    }

    private fun guessMime(name: String): String {
        val extension = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
    }

    private companion object {
        const val INDEX_TTL_MS = 5 * 60_000L
    }
}
