package com.example.media

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.example.model.AudioTrack
import com.example.model.SavedFolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
        tryTakePersistablePermission(context.contentResolver, treeUri)

        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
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

    suspend fun resolvePickedFiles(
        context: Context,
        uris: List<Uri>
    ): List<AudioTrack> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        uris.mapNotNull { uri ->
            tryTakePersistablePermission(resolver, uri)
            val name = queryDisplayName(resolver, uri) ?: uri.lastPathSegment ?: "Audio Track"
            val mime = resolver.getType(uri).orEmpty()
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
