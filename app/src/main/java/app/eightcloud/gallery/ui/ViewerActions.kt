package app.eightcloud.gallery.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import app.eightcloud.gallery.data.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Viewer overflow-menu actions. None of them overwrites or deletes the original file:
 * copy and rotate write a NEW MediaStore entry; "move" is copy plus the app's own
 * reversible trash for the original.
 */
object ViewerActions {

    private fun targetCollection(item: MediaItem): Uri =
        if (item.isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        else MediaStore.Images.Media.EXTERNAL_CONTENT_URI

    private fun baseDir(item: MediaItem): String =
        if (item.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES

    /** Unique-ish name so a copy never collides with an existing file. */
    private fun copyName(name: String, suffix: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot > 0) name.substring(0, dot) + suffix + name.substring(dot) else name + suffix
    }

    /** Copies the file into <Pictures|Movies>/<album>. Returns the new Uri or null. */
    suspend fun copyToAlbum(context: Context, item: MediaItem, album: String): Uri? =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val clean = album.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { return@withContext null }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, copyName(item.name, if (item.bucket == clean) "-copy" else ""))
                put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType.ifBlank { if (item.isVideo) "video/mp4" else "image/jpeg" })
                put(MediaStore.MediaColumns.RELATIVE_PATH, baseDir(item) + "/" + clean)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
                if (item.dateMillis > 0) put(MediaStore.MediaColumns.DATE_MODIFIED, item.dateMillis / 1000)
            }
            val out = resolver.insert(targetCollection(item), values) ?: return@withContext null
            try {
                resolver.openInputStream(Uri.parse(item.uri))?.use { input ->
                    resolver.openOutputStream(out)?.use { input.copyTo(it) }
                } ?: run { resolver.delete(out, null, null); return@withContext null }
                resolver.update(out, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                out
            } catch (e: Exception) {
                runCatching { resolver.delete(out, null, null) }
                null
            }
        }

    /** Saves a rotated copy next to the original (same album). Photos only. */
    suspend fun rotateCopy(context: Context, item: MediaItem, degrees: Int): Uri? =
        withContext(Dispatchers.IO) {
            if (item.isVideo) return@withContext null
            val resolver = context.contentResolver
            val src = resolver.openInputStream(Uri.parse(item.uri))?.use { BitmapFactory.decodeStream(it) }
                ?: return@withContext null
            val rotated = Bitmap.createBitmap(
                src, 0, 0, src.width, src.height, Matrix().apply { postRotate(degrees.toFloat()) }, true
            )
            val png = item.mimeType.equals("image/png", true)
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, copyName(item.name, "-rotated").let {
                    if (png) it else it.substringBeforeLast('.', it) + "." + (it.substringAfterLast('.', "jpg"))
                })
                put(MediaStore.Images.Media.MIME_TYPE, if (png) "image/png" else "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + item.bucket.ifBlank { "Rotated" })
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val out = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
            try {
                resolver.openOutputStream(out)?.use {
                    rotated.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 95, it)
                }
                resolver.update(out, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
                out
            } catch (e: Exception) {
                runCatching { resolver.delete(out, null, null) }
                null
            }
        }

    /** Android's "Set as" chooser (wallpaper, contact photo). */
    fun setAs(context: Context, item: MediaItem) {
        val i = Intent(Intent.ACTION_ATTACH_DATA).apply {
            setDataAndType(Uri.parse(item.uri), item.mimeType.ifBlank { "image/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra("mimeType", item.mimeType.ifBlank { "image/*" })
        }
        context.startActivity(Intent.createChooser(i, "Set as"))
    }
}
