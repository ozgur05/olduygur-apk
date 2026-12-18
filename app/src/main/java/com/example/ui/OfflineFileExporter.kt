package com.example.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import androidx.core.content.FileProvider
import java.io.File

/**
 * Zero-permission Scoped Storage exporter & share helper for the offline Old Uyghur editors.
 *
 * - Android 10+ (API 29+): saves PNGs directly into `Pictures/AncientUyghur` and text/JSON files
 *   into `Downloads/AncientUyghur` via MediaStore with zero storage permissions.
 * - Android 7-9 (API 24-28): callers fall back to Storage Access Framework (`CreateDocument`).
 */
object OfflineFileExporter {

    fun decodeDataUrlOrBase64(dataUrl: String): ByteArray {
        val base64Part = dataUrl.substringAfter(",", dataUrl)
        return Base64.decode(base64Part, Base64.DEFAULT)
    }

    fun sanitizeFilename(raw: String, defaultName: String): String {
        val cleaned = raw.trim().replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
        return cleaned.ifEmpty { defaultName }
    }

    fun saveImageToGalleryApi29(
        context: Context,
        pngBytes: ByteArray,
        filename: String
    ): Result<String> = runCatching {
        check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) { "Requires API 29+" }
        val safeName = sanitizeFilename(filename, "uyghur-image.png")
            .let { if (it.endsWith(".png", ignoreCase = true)) it else "$it.png" }

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, safeName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/AncientUyghur")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Could not create MediaStore image entry")

        try {
            resolver.openOutputStream(uri)?.use { it.write(pngBytes) }
                ?: error("Could not open image output stream")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Saved to Pictures/AncientUyghur/$safeName"
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        }
    }

    fun saveDocumentToDownloadsApi29(
        context: Context,
        bytes: ByteArray,
        filename: String,
        mimeType: String
    ): Result<String> = runCatching {
        check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) { "Requires API 29+" }
        val safeName = sanitizeFilename(filename, "uyghur-note.txt")

        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, safeName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/AncientUyghur")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("Could not create MediaStore download entry")

        try {
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: error("Could not open download output stream")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Saved to Downloads/AncientUyghur/$safeName"
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        }
    }

    fun writeBytesToUri(context: Context, uri: Uri, bytes: ByteArray): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            ?: error("Could not write to selected file")
    }

    fun sharePng(context: Context, pngBytes: ByteArray, filename: String): Result<Unit> = runCatching {
        val safeName = sanitizeFilename(filename, "uyghur-image.png")
            .let { if (it.endsWith(".png", ignoreCase = true)) it else "$it.png" }

        val dir = File(context.cacheDir, "shared_exports").apply { mkdirs() }
        val outFile = File(dir, safeName)
        outFile.writeBytes(pngBytes)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, safeName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Old Uyghur Image").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
