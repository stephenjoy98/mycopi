package io.github.stephenjoy98.mycopi.storage

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.ContextCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A contact's picture saved before Mycopi replaced it. */
data class Backup(val uri: Uri, val contactId: Long, val name: String, val time: Long)

/**
 * Pictures/Mycopi (saved pictures) and Pictures/Mycopi/Backups (photos kept before they were replaced), through
 * MediaStore on Android 10+ and as plain files (with the storage permission) on Android 8 and 9.
 */
object Pictures {
    private const val TAG = "Pictures"
    private const val FOLDER = "Mycopi"
    private const val BACKUPS = "Backups"
    private val stamp get() = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)

    /** Android 8 and 9 need the storage permission to write to Pictures. */
    fun needsPermission(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED

    /** Saves a generated picture to Pictures/Mycopi. Returns false if it couldn't. */
    fun saveCreated(context: Context, bitmap: Bitmap, name: String): Boolean {
        val fileName = "${safe(name)}_${stamp.format(Date())}.png"
        return write(context, FOLDER, fileName, "image/png") { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
    }

    /** Keeps [bytes] (the contact's current photo) in Pictures/Mycopi/Backups. */
    fun backUp(context: Context, contactId: Long, name: String, bytes: ByteArray): Boolean {
        val png = bytes.size > 4 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte()
        val fileName = "${contactId}_${safe(name)}_${stamp.format(Date())}.${if (png) "png" else "jpg"}"
        return write(context, "$FOLDER/$BACKUPS", fileName, if (png) "image/png" else "image/jpeg") { it.write(bytes) }
    }

    private fun safe(name: String) = name.replace(Regex("[^\\p{L}\\p{N} .-]"), "").trim().replace(' ', '-').ifEmpty { "contact" }

    private fun write(context: Context, folder: String, fileName: String, mime: String, body: (java.io.OutputStream) -> Unit): Boolean =
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val cr = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$folder")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
                try {
                    cr.openOutputStream(uri)?.use(body) ?: error("no stream")
                    cr.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
                } catch (e: Exception) {
                    cr.delete(uri, null, null)
                    throw e
                }
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), folder)
                dir.mkdirs()
                val file = File(dir, fileName)
                file.outputStream().use(body)
                MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mime), null)
            }
            true
        }.getOrElse {
            Log.w(TAG, "saving $fileName failed", it)
            false
        }

    /** Backups this app can see, newest first. After a reinstall Android hides the older ones from it. */
    fun backups(context: Context): List<Backup> = runCatching {
        val out = ArrayList<Backup>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME, MediaStore.Images.Media.DATE_ADDED),
                "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?",
                arrayOf("${Environment.DIRECTORY_PICTURES}/$FOLDER/$BACKUPS%"),
                "${MediaStore.Images.Media.DATE_ADDED} DESC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(0))
                    parse(uri, c.getString(1).orEmpty(), c.getLong(2) * 1000)?.let(out::add)
                }
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "$FOLDER/$BACKUPS")
            dir.listFiles()?.sortedByDescending { it.lastModified() }?.forEach { f ->
                parse(Uri.fromFile(f), f.name, f.lastModified())?.let(out::add)
            }
        }
        out
    }.getOrElse {
        Log.w(TAG, "listing backups failed", it)
        emptyList()
    }

    // "<contactId>_<name>_<yyyyMMdd-HHmmss>.<ext>"
    private fun parse(uri: Uri, fileName: String, fallbackTime: Long): Backup? {
        val base = fileName.substringBeforeLast('.')
        val id = base.substringBefore('_').toLongOrNull() ?: return null
        val rest = base.substringAfter('_')
        val name = rest.substringBeforeLast('_').replace('-', ' ')
        val time = runCatching { stamp.parse(rest.substringAfterLast('_'))?.time }.getOrNull() ?: fallbackTime
        return Backup(uri, id, name, time)
    }

    fun read(context: Context, backup: Backup): ByteArray? =
        runCatching { context.contentResolver.openInputStream(backup.uri)?.use { it.readBytes() } }.getOrNull()

    fun delete(context: Context, backup: Backup): Boolean = runCatching {
        if (backup.uri.scheme == "file") File(backup.uri.path!!).delete()
        else context.contentResolver.delete(backup.uri, null, null) > 0
    }.getOrDefault(false)
}
