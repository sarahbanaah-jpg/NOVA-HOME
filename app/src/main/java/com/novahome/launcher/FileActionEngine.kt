package com.novahome.launcher

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import java.io.IOException

/**
 * Storage Access Framework operations used by Nova Files.
 *
 * Call these methods from a worker thread. SAF grants are owned by the app and
 * remain valid only while the user keeps the corresponding tree permission.
 */
class FileActionEngine(context: Context) {
    private val resolver: ContentResolver = context.applicationContext.contentResolver

    fun rename(uri: Uri, requestedName: String): DocumentFile {
        val name = cleanName(requestedName)
        val file = requireDocument(uri)
        return file.renameTo(name).let {
            if (!it) throw IOException("The storage provider could not rename this item.")
            requireDocument(uri)
        }
    }

    fun createFolder(parentUri: Uri, requestedName: String): DocumentFile {
        val parent = requireDirectory(parentUri)
        val name = cleanName(requestedName)
        if (parent.findFile(name) != null) throw IOException("An item with that name already exists.")
        return parent.createDirectory(name) ?: throw IOException("Could not create the folder.")
    }

    fun createFile(parentUri: Uri, mimeType: String, requestedName: String): DocumentFile {
        val parent = requireDirectory(parentUri)
        val name = cleanName(requestedName)
        if (parent.findFile(name) != null) throw IOException("An item with that name already exists.")
        return parent.createFile(mimeType.ifBlank { "application/octet-stream" }, name)
            ?: throw IOException("Could not create the file.")
    }

    fun delete(uri: Uri) {
        if (!requireDocument(uri).delete()) throw IOException("The storage provider refused to delete this item.")
    }

    fun copy(sourceUri: Uri, destinationDirectoryUri: Uri, newName: String? = null): DocumentFile {
        val source = requireDocument(sourceUri)
        val destination = requireDirectory(destinationDirectoryUri)
        val name = cleanName(newName ?: source.name ?: "Copied item")
        if (destination.findFile(name) != null) throw IOException("An item with that name already exists.")
        return copyRecursively(source, destination, name)
    }

    /**
     * Prefer the provider's native move operation. If unsupported, copy first
     * and delete the source only after the complete copy succeeds.
     */
    fun move(sourceUri: Uri, destinationDirectoryUri: Uri, newName: String? = null): DocumentFile {
        val source = requireDocument(sourceUri)
        val destination = requireDirectory(destinationDirectoryUri)
        val name = cleanName(newName ?: source.name ?: "Moved item")
        if (destination.findFile(name) != null) throw IOException("An item with that name already exists.")

        val sourceParent = source.parentFile
        if (sourceParent != null && source.uri.authority == destination.uri.authority) {
            try {
                val moved = DocumentsContract.moveDocument(
                    resolver, source.uri, sourceParent.uri, destination.uri
                )
                if (moved != null) {
                    val result = DocumentFile.fromSingleUri(nullSafeContext(), moved)
                    if (result != null && name == source.name) return result
                    if (result != null && result.renameTo(name)) return result
                }
            } catch (_: Exception) {
                // Some document providers expose SAF but do not implement move.
            }
        }

        val copied = copyRecursively(source, destination, name)
        if (!source.delete()) {
            copied.delete()
            throw IOException("The copy completed, but the original could not be removed. The original was kept.")
        }
        return copied
    }

    private fun copyRecursively(source: DocumentFile, destination: DocumentFile, name: String): DocumentFile {
        if (source.isDirectory) {
            val folder = destination.createDirectory(name)
                ?: throw IOException("Could not create destination folder: $name")
            val children = source.listFiles()
            try {
                children.forEach { child ->
                    copyRecursively(child, folder, cleanName(child.name ?: "Untitled"))
                }
            } catch (failure: Exception) {
                folder.delete()
                throw failure
            }
            return folder
        }

        val target = destination.createFile(
            source.type ?: "application/octet-stream", name
        ) ?: throw IOException("Could not create destination file: $name")

        try {
            val input = resolver.openInputStream(source.uri)
                ?: throw IOException("Could not read the source file.")
            val output = resolver.openOutputStream(target.uri, "w")
                ?: throw IOException("Could not write the destination file.")
            input.use { from -> output.use { to -> from.copyTo(to, DEFAULT_BUFFER_SIZE) } }
            return target
        } catch (failure: Exception) {
            target.delete()
            throw failure
        }
    }

    private fun requireDocument(uri: Uri): DocumentFile =
        (DocumentFile.fromSingleUri(contextForDocuments, uri)
            ?: DocumentFile.fromTreeUri(contextForDocuments, uri))
            ?.takeIf { it.exists() } ?: throw IOException("This item is no longer available.")

    private fun requireDirectory(uri: Uri): DocumentFile =
        requireDocument(uri).takeIf { it.isDirectory }
            ?: throw IOException("Choose a valid destination folder.")

    private fun cleanName(value: String): String {
        val name = value.trim()
        if (name.isEmpty() || name == "." || name == ".." ||
            name.contains('/') || name.contains('\\u0000')) {
            throw IllegalArgumentException("Enter a valid file or folder name.")
        }
        return name
    }

    companion object {
        private const val DEFAULT_BUFFER_SIZE = 64 * 1024
    }

    // A DocumentFile needs only a ContentResolver for these URI operations.
    private val contextForDocuments: Context = context.applicationContext
    private fun nullSafeContext(): Context = contextForDocuments
}
