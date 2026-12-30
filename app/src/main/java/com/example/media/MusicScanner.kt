package com.example.media

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.model.AudioTrack
import com.example.model.SavedFolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class DiscoveredStorageFolder(
    val path: String,
    val name: String,
    val trackCount: Int,
    val preloadedTracks: List<AudioTrack> = emptyList()
)

object MusicScanner {

    private val audioExtensions = setOf(
        "mp3", "flac", "wav", "m4a", "aac", "ogg", "opus", "wma", "alac", "aiff", "3gp"
    )

    private const val MAX_DEPTH = 5
    private const val MAX_TRACKS_PER_SCAN = 2500

    suspend fun scanFolderTree(
        context: Context,
        treeUri: Uri
    ): Pair<SavedFolder, List<AudioTrack>> = withContext(Dispatchers.IO) {
        val uriStr = treeUri.toString()
        if (uriStr.startsWith("mediastore:")) {
            val allFolders = discoverMediaStoreFolders(context)
            val match = allFolders.firstOrNull { it.path == uriStr }
            val name = match?.name ?: uriStr.removePrefix("mediastore:").ifBlank { "Media Library" }
            return@withContext SavedFolder(uri = uriStr, name = name) to (match?.preloadedTracks ?: emptyList())
        }

        if (treeUri.scheme == "file" && !treeUri.path.isNullOrBlank()) {
            return@withContext scanLocalDirectory(treeUri.path!!)
        }

        tryTakePersistablePermission(context.contentResolver, treeUri)

        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }
            .getOrElse {
                runCatching { DocumentsContract.getDocumentId(treeUri) }.getOrNull().orEmpty()
            }
        if (rootDocId.isBlank()) {
            // Some OEM pickers return a single document/content URI instead of a tree URI
            val single = resolvePickedFiles(context, listOf(treeUri))
            return@withContext SavedFolder(uri = uriStr, name = "Music Folder") to single
        }

        val rootFolderName = resolveFolderDisplayName(context.contentResolver, treeUri, rootDocId)
        val tracks = ArrayList<AudioTrack>(64)

        val queue = ArrayDeque<Triple<String, String, Int>>()
        queue.add(Triple(rootDocId, rootFolderName, 0))

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )

        var queriedAnyChildUri = false
        while (queue.isNotEmpty() && tracks.size < MAX_TRACKS_PER_SCAN) {
            val (docId, folderName, depth) = queue.removeFirst()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)

            val ok = runCatching {
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    queriedAnyChildUri = true
                    val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)

                    while (cursor.moveToNext() && tracks.size < MAX_TRACKS_PER_SCAN) {
                        val childId = if (idCol >= 0) cursor.getString(idCol) else continue
                        val displayName = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
                        val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "" else ""

                        if (displayName.startsWith(".")) continue

                        if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (depth < MAX_DEPTH) {
                                queue.add(Triple(childId, displayName.ifBlank { folderName }, depth + 1))
                            }
                        } else if (isSupportedAudio(displayName, mimeType)) {
                            val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                            tracks.add(
                                AudioTrack(
                                    uri = fileUri.toString(),
                                    title = cleanTitleFromFilename(displayName),
                                    subtitle = folderName
                                )
                            )
                        }
                    }
                }
            }.isSuccess
            if (!ok && depth == 0 && !queriedAnyChildUri) {
                val single = resolvePickedFiles(context, listOf(treeUri))
                if (single.isNotEmpty()) {
                    return@withContext SavedFolder(uri = uriStr, name = rootFolderName) to single
                }
            }
        }

        val sorted = tracks.sortedWith(compareBy({ it.subtitle.lowercase() }, { it.title.lowercase() }))
        SavedFolder(uri = uriStr, name = rootFolderName) to sorted
    }

    /**
     * Scans Android MediaStore (no broad storage permission required) plus common USB / SD
     * head-unit mount points so DriveDash finds songs even if DocumentsUI is missing on the car ROM.
     */
    suspend fun discoverReadableMusicFolders(context: Context): List<DiscoveredStorageFolder> =
        withContext(Dispatchers.IO) {
            val discovered = LinkedHashMap<String, DiscoveredStorageFolder>()

            // 1. Direct MediaStore query (works cleanly for USB/SD/Music on many car head units)
            discoverMediaStoreFolders(context).forEach { folder ->
                discovered[folder.path] = folder
            }

            // 2. Direct filesystem scan across standard Android + car head-unit USB/SD mount paths
            val candidateRoots = LinkedHashSet<File>()
            runCatching {
                candidateRoots.add(Environment.getExternalStorageDirectory())
                candidateRoots.add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC))
                candidateRoots.add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS))
            }
            listOf(
                "/storage",
                "/storage/usbdisk",
                "/storage/usbotg",
                "/storage/usb0",
                "/storage/usb1",
                "/storage/usb2",
                "/mnt",
                "/mnt/usb",
                "/mnt/usb_storage",
                "/mnt/usb_storage1",
                "/mnt/udisk",
                "/mnt/udisk1",
                "/mnt/media_rw",
                "/mnt/extsd",
                "/mnt/sdcard",
                "/sdcard/Music",
                "/sdcard/Download"
            ).forEach { path ->
                val dir = File(path)
                if (dir.exists() && dir.isDirectory && dir.canRead()) {
                    candidateRoots.add(dir)
                    runCatching { dir.listFiles() }.getOrNull()
                        ?.filter { it.isDirectory && it.canRead() && !it.name.startsWith(".") }
                        ?.forEach { sub -> candidateRoots.add(sub) }
                }
            }

            val queue = ArrayDeque<Pair<File, Int>>()
            candidateRoots.filter { it.exists() && it.isDirectory && it.canRead() }.forEach {
                queue.add(it to 0)
            }
            val visited = HashSet<String>()

            while (queue.isNotEmpty() && discovered.size < 40) {
                val (dir, depth) = queue.removeFirst()
                val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
                if (!visited.add(canonical)) continue
                if (dir.name.equals("Android", ignoreCase = true) || dir.name.startsWith(".")) continue

                val children = runCatching { dir.listFiles() }.getOrNull() ?: continue
                var audioCount = 0
                for (child in children) {
                    if (child.isFile && isSupportedAudio(child.name, "")) {
                        audioCount++
                    } else if (child.isDirectory && depth < 3 && !child.name.startsWith(".")) {
                        queue.add(child to (depth + 1))
                    }
                }
                if (audioCount > 0) {
                    val label = dir.name.ifBlank { canonical }
                    discovered[canonical] = DiscoveredStorageFolder(
                        path = canonical,
                        name = label,
                        trackCount = audioCount
                    )
                }
            }

            discovered.values.sortedByDescending { it.trackCount }
        }

    private fun discoverMediaStoreFolders(context: Context): List<DiscoveredStorageFolder> {
        return runCatching {
            val resolver = context.contentResolver
            val projection = buildList {
                add(MediaStore.Audio.Media._ID)
                add(MediaStore.Audio.Media.DISPLAY_NAME)
                add(MediaStore.Audio.Media.TITLE)
                add(MediaStore.Audio.Media.ARTIST)
                add(MediaStore.Audio.Media.DURATION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(MediaStore.Audio.Media.RELATIVE_PATH)
                }
            }.toTypedArray()

            val groups = LinkedHashMap<String, MutableList<AudioTrack>>()
            resolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                "${MediaStore.Audio.Media.TITLE} ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val durCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1

                while (cursor.moveToNext()) {
                    if (idCol < 0) continue
                    val id = cursor.getLong(idCol)
                    val displayName = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
                    val rawTitle = if (titleCol >= 0) cursor.getString(titleCol).orEmpty() else ""
                    val artist = if (artistCol >= 0) cursor.getString(artistCol).orEmpty() else ""
                    val dur = if (durCol >= 0) cursor.getLong(durCol).coerceAtLeast(0L) else 0L
                    val relPath = if (relCol >= 0) cursor.getString(relCol).orEmpty() else ""

                    val folderName = relPath.trim('/').substringAfterLast('/').ifBlank { "Device Music" }
                    val cleanTitle = rawTitle.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: cleanTitleFromFilename(displayName.ifBlank { "Track $id" })
                    val cleanArtist = artist.takeIf { it.isNotBlank() && it != "<unknown>" } ?: folderName
                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)

                    groups.getOrPut(folderName) { ArrayList() }.add(
                        AudioTrack(
                            uri = contentUri.toString(),
                            title = cleanTitle,
                            subtitle = cleanArtist,
                            durationMs = dur
                        )
                    )
                }
            }

            groups.map { (folderName, tracks) ->
                DiscoveredStorageFolder(
                    path = "mediastore:$folderName",
                    name = "$folderName (Library)",
                    trackCount = tracks.size,
                    preloadedTracks = tracks
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun scanLocalDirectory(dirPath: String): Pair<SavedFolder, List<AudioTrack>> = withContext(Dispatchers.IO) {
        val root = File(dirPath)
        val rootName = root.name.ifBlank { "Music Folder" }
        val tracks = ArrayList<AudioTrack>(64)
        if (!root.exists() || !root.isDirectory || !root.canRead()) {
            return@withContext SavedFolder(uri = Uri.fromFile(root).toString(), name = rootName) to emptyList()
        }

        val queue = ArrayDeque<Pair<File, Int>>()
        queue.add(root to 0)
        while (queue.isNotEmpty() && tracks.size < MAX_TRACKS_PER_SCAN) {
            val (dir, depth) = queue.removeFirst()
            val folderLabel = dir.name.ifBlank { rootName }
            val files = runCatching { dir.listFiles() }.getOrNull() ?: continue
            for (f in files) {
                if (tracks.size >= MAX_TRACKS_PER_SCAN) break
                if (f.name.startsWith(".")) continue
                if (f.isDirectory && depth < MAX_DEPTH) {
                    queue.add(f to (depth + 1))
                } else if (f.isFile && isSupportedAudio(f.name, "")) {
                    tracks.add(
                        AudioTrack(
                            uri = Uri.fromFile(f).toString(),
                            title = cleanTitleFromFilename(f.name),
                            subtitle = folderLabel
                        )
                    )
                }
            }
        }
        val sorted = tracks.sortedWith(compareBy({ it.subtitle.lowercase() }, { it.title.lowercase() }))
        SavedFolder(uri = Uri.fromFile(root).toString(), name = rootName) to sorted
    }

    suspend fun resolvePickedFiles(
        context: Context,
        uris: List<Uri>
    ): List<AudioTrack> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        uris.mapNotNull { uri ->
            tryTakePersistablePermission(resolver, uri)
            val name = queryDisplayName(resolver, uri) ?: uri.lastPathSegment ?: "Audio Track"
            val mime = runCatching { resolver.getType(uri) }.getOrNull().orEmpty()
            if (isSupportedAudio(name, mime) || mime == "application/octet-stream" || mime.isEmpty()) {
                AudioTrack(
                    uri = uri.toString(),
                    title = cleanTitleFromFilename(name),
                    subtitle = "Selected Files"
                )
            } else {
                null
            }
        }
    }

    private fun tryTakePersistablePermission(resolver: ContentResolver, uri: Uri) {
        runCatching {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun resolveFolderDisplayName(
        resolver: ContentResolver,
        treeUri: Uri,
        rootDocId: String
    ): String {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
        val queried = queryDisplayName(resolver, docUri)
        if (!queried.isNullOrBlank()) return queried
        val tail = rootDocId.substringAfterLast(':').substringAfterLast('/')
        return tail.ifBlank { "Music Folder" }
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? {
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }

    private fun isSupportedAudio(filename: String, mimeType: String): Boolean {
        if (mimeType.startsWith("audio/") || mimeType == "application/ogg") return true
        val ext = filename.substringAfterLast('.', "").lowercase()
        return ext in audioExtensions
    }

    fun cleanTitleFromFilename(filename: String): String {
        val base = filename.substringBeforeLast('.').ifBlank { filename }
        return base.replace('_', ' ').trim()
    }
}
