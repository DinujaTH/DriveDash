package com.example.media

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.example.model.AudioTrack
import com.example.model.SavedFolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class DiscoveredStorageFolder(
    val path: String,
    val name: String,
    val trackCount: Int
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
        if (treeUri.scheme == "file" && !treeUri.path.isNullOrBlank()) {
            return@withContext scanLocalDirectory(treeUri.path!!)
        }

        tryTakePersistablePermission(context.contentResolver, treeUri)

        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }
            .getOrElse {
                runCatching { DocumentsContract.getDocumentId(treeUri) }.getOrNull().orEmpty()
            }
        if (rootDocId.isBlank()) {
            return@withContext SavedFolder(uri = treeUri.toString(), name = "Music Folder") to emptyList()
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

        while (queue.isNotEmpty() && tracks.size < MAX_TRACKS_PER_SCAN) {
            val (docId, folderName, depth) = queue.removeFirst()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)

            runCatching {
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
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
            }
        }

        val sorted = tracks.sortedWith(compareBy({ it.subtitle.lowercase() }, { it.title.lowercase() }))
        SavedFolder(uri = treeUri.toString(), name = rootFolderName) to sorted
    }

    /**
     * Fallback direct storage scanner for car head units whose ROM omits or disables DocumentsUI.
     * Safely skips directories that are unreadable under scoped storage.
     */
    suspend fun discoverReadableMusicFolders(): List<DiscoveredStorageFolder> = withContext(Dispatchers.IO) {
        val candidateRoots = LinkedHashSet<File>()
        runCatching {
            candidateRoots.add(Environment.getExternalStorageDirectory())
            candidateRoots.add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC))
            candidateRoots.add(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS))
        }
        listOf("/storage", "/mnt", "/mnt/media_rw", "/mnt/usb_storage", "/mnt/udisk").forEach { path ->
            val dir = File(path)
            if (dir.exists() && dir.isDirectory && dir.canRead()) {
                candidateRoots.add(dir)
                dir.listFiles()?.filter { it.isDirectory && it.canRead() && !it.name.startsWith(".") }
                    ?.forEach { sub -> candidateRoots.add(sub) }
            }
        }

        val discovered = LinkedHashMap<String, DiscoveredStorageFolder>()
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
            if (isSupportedAudio(name, mime) || mime.isEmpty()) {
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
