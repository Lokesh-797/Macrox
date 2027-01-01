package com.lokesh.macrox

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File

/**
 * Lightweight zero-dependency ContentProvider that serves shared .macrox files
 * from cacheDir/shared/ so WhatsApp, Telegram, Gmail, Drive, etc. can attach them.
 */
class MacroxFileProvider : ContentProvider() {
    override fun onCreate() = true

    private fun resolveFile(uri: Uri): File {
        val ctx = context ?: throw IllegalStateException("No context")
        val name = uri.lastPathSegment?.replace('/', '_') ?: "export.macrox"
        val dir = File(ctx.cacheDir, "shared")
        val file = File(dir, name).canonicalFile
        require(file.path.startsWith(dir.canonicalPath + File.separator)) { "Invalid path" }
        return file
    }

    override fun getType(uri: Uri): String = Store.MACROX_MIME

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val file = resolveFile(uri)
        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val row = cols.map { col ->
            when (col) {
                OpenableColumns.DISPLAY_NAME -> file.name
                OpenableColumns.SIZE -> file.length()
                else -> null
            }
        }.toTypedArray()
        return MatrixCursor(cols, 1).apply { addRow(row) }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val file = resolveFile(uri)
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        fun authority(c: Context) = "${c.packageName}.fileprovider"

        /** Writes macros as a single .macrox archive file in cache and returns its shareable content:// URI. */
        fun createShareUri(c: Context, macros: List<Macro>): Uri {
            val dir = File(c.cacheDir, "shared").apply { mkdirs() }
            val safeName = if (macros.size == 1) {
                macros[0].name.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "macro" }
            } else {
                "macrox_${macros.size}_macros"
            }
            val file = File(dir, "$safeName${Store.MACROX_EXT}")
            file.writeText(Store.exportMacrosArchive(macros), Charsets.UTF_8)
            return Uri.Builder()
                .scheme("content")
                .authority(authority(c))
                .appendPath(file.name)
                .build()
        }
    }
}
