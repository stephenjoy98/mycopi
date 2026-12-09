package io.github.stephenjoy98.mycopi.contacts

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds
import android.util.Log
import android.util.LruCache
import androidx.core.content.ContextCompat
import io.github.stephenjoy98.mycopi.data.MadePicture
import io.github.stephenjoy98.mycopi.engine.Seed
import java.io.ByteArrayOutputStream

/** One row of the contacts list. [photoKey] is null when the contact has no picture. */
data class ContactSummary(
    val id: Long,
    val lookupKey: String,
    val name: String,
    val photoKey: Long?,
) {
    val hasPhoto: Boolean get() = photoKey != null

    /** Whether the contact's current picture is one Mycopi set (and nobody has replaced since). */
    fun madeHere(made: Map<Long, MadePicture>): Boolean = photoKey != null && made[id]?.photoKey == photoKey

    val uri: Uri get() = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id)
}

/** Reads contacts and their pictures, and writes pictures back. Every call does disk/database work: not on Main. */
object ContactsRepo {
    private const val TAG = "ContactsRepo"
    private val thumbs = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun canRead(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun canWrite(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) == PackageManager.PERMISSION_GRANTED

    /** Every contact with a name, sorted as the Contacts app sorts them. */
    fun all(context: Context): List<ContactSummary> {
        if (!canRead(context)) return emptyList()
        val out = ArrayList<ContactSummary>()
        val projection = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.LOOKUP_KEY,
            ContactsContract.Contacts.DISPLAY_NAME,
            ContactsContract.Contacts.PHOTO_ID,
            ContactsContract.Contacts.PHOTO_FILE_ID,
        )
        runCatching {
            context.contentResolver.query(
                ContactsContract.Contacts.CONTENT_URI, projection, null, null,
                ContactsContract.Contacts.SORT_KEY_PRIMARY,
            )?.use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(2)?.takeIf { it.isNotBlank() } ?: continue
                    out += ContactSummary(c.getLong(0), c.getString(1).orEmpty(), name, photoKeyOf(c.isNull(3), c.getLong(3), c.isNull(4), c.getLong(4)))
                }
            }
        }.onFailure { Log.w(TAG, "listing contacts failed", it) }
        return out
    }

    private fun photoKeyOf(noPhoto: Boolean, photoId: Long, noFile: Boolean, fileId: Long): Long? = when {
        !noFile && fileId > 0 -> fileId
        !noPhoto && photoId > 0 -> -photoId // thumbnail only; kept apart from file ids by sign
        else -> null
    }

    fun get(context: Context, id: Long): ContactSummary? {
        if (!canRead(context)) return null
        return runCatching {
            context.contentResolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                arrayOf(
                    ContactsContract.Contacts._ID, ContactsContract.Contacts.LOOKUP_KEY, ContactsContract.Contacts.DISPLAY_NAME,
                    ContactsContract.Contacts.PHOTO_ID, ContactsContract.Contacts.PHOTO_FILE_ID,
                ),
                "${ContactsContract.Contacts._ID}=?", arrayOf(id.toString()), null,
            )?.use { c ->
                if (!c.moveToFirst()) null
                else ContactSummary(c.getLong(0), c.getString(1).orEmpty(), c.getString(2).orEmpty(), photoKeyOf(c.isNull(3), c.getLong(3), c.isNull(4), c.getLong(4)))
            }
        }.getOrNull()
    }

    /** The details Micopi built pictures from: name, first e-mail, first phone number, birthday. */
    fun seed(context: Context, contact: ContactSummary): Seed {
        val cr = context.contentResolver
        val id = contact.id.toString()
        fun first(uri: Uri, column: String, selection: String, args: Array<String>): String? = runCatching {
            cr.query(uri, arrayOf(column), selection, args, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull()
        val phone = first(CommonDataKinds.Phone.CONTENT_URI, CommonDataKinds.Phone.NUMBER, "${CommonDataKinds.Phone.CONTACT_ID}=?", arrayOf(id))
        val email = first(CommonDataKinds.Email.CONTENT_URI, CommonDataKinds.Email.DATA, "${CommonDataKinds.Email.CONTACT_ID}=?", arrayOf(id))
        val birthday = first(
            ContactsContract.Data.CONTENT_URI, CommonDataKinds.Event.START_DATE,
            "${CommonDataKinds.Event.TYPE}=? AND ${ContactsContract.Data.MIMETYPE}=? AND ${ContactsContract.Data.CONTACT_ID}=?",
            arrayOf(CommonDataKinds.Event.TYPE_BIRTHDAY.toString(), CommonDataKinds.Event.CONTENT_ITEM_TYPE, id),
        )
        return Seed(contact.name, email, phone ?: Seed.NO_PHONE, birthday)
    }

    /** The contact's small picture, cached; null if it has none. */
    fun thumbnail(context: Context, contact: ContactSummary): Bitmap? {
        val key = "${contact.id}/${contact.photoKey ?: return null}"
        thumbs.get(key)?.let { return it }
        val bmp = runCatching {
            ContactsContract.Contacts.openContactPhotoInputStream(context.contentResolver, contact.uri, false)
                ?.use { BitmapFactory.decodeStream(it) }
        }.getOrNull() ?: return null
        thumbs.put(key, bmp)
        return bmp
    }

    /** The contact's picture as it is now, decoded at most [maxSide] px, for showing on the contact page. */
    fun picture(context: Context, contactId: Long, maxSide: Int): Bitmap? = runCatching {
        val bytes = photoBytes(context, contactId) ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()

    /** The contact's full-size picture as stored (usually JPEG), for backups. */
    fun photoBytes(context: Context, contactId: Long): ByteArray? = runCatching {
        val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
        ContactsContract.Contacts.openContactPhotoInputStream(context.contentResolver, uri, true)?.use { it.readBytes() }
    }.getOrNull()

    private fun rawContactIds(cr: ContentResolver, contactId: Long): List<Long> = runCatching {
        cr.query(
            ContactsContract.RawContacts.CONTENT_URI, arrayOf(ContactsContract.RawContacts._ID),
            "${ContactsContract.RawContacts.CONTACT_ID}=? AND ${ContactsContract.RawContacts.DELETED}=0",
            arrayOf(contactId.toString()), null,
        )?.use { c -> buildList { while (c.moveToNext()) add(c.getLong(0)) } }
    }.getOrNull().orEmpty()

    /** Sets [bitmap] as the contact's picture. Returns the new photo key, or null if no account took it. */
    fun setPicture(context: Context, contactId: Long, bitmap: Bitmap): Long? {
        val bytes = ByteArrayOutputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it); it.toByteArray() }
        return (setPictureBytes(context, contactId, bytes) as? Written.Ok)?.photoKey
    }

    /** What happened to a picture written with [setPictureBytes]. */
    sealed interface Written {
        data class Ok(val photoKey: Long) : Written
        data class Failed(val reason: String) : Written
    }

    /**
     * Writes [bytes] (any picture Android can decode) as the photo of every account the contact is stored in, so
     * it shows whichever account Contacts prefers. The picture is decoded and saved again as a JPEG of at most
     * [MAX_PHOTO] px first, so odd formats and huge files are never handed to Contacts. Each account gets the
     * full-size photo; one that refuses it gets the small photo row instead. Read-only accounts are skipped.
     */
    fun setPictureBytes(context: Context, contactId: Long, bytes: ByteArray): Written {
        val jpeg = normalise(bytes) ?: return Written.Failed("The picture couldn't be read")
        val cr = context.contentResolver
        val before = get(context, contactId)?.photoKey
        val raws = rawContactIds(cr, contactId)
        if (raws.isEmpty()) return Written.Failed("The contact isn't there any more")
        var written = 0
        var lastError: Throwable? = null
        for (raw in raws) {
            val uri = Uri.withAppendedPath(
                ContentUris.withAppendedId(ContactsContract.RawContacts.CONTENT_URI, raw),
                ContactsContract.RawContacts.DisplayPhoto.CONTENT_DIRECTORY,
            )
            val full = runCatching {
                val fd = cr.openAssetFileDescriptor(uri, "rw") ?: error("no file for raw contact $raw")
                fd.use { it.createOutputStream().use { out -> out.write(jpeg) } }
            }
            if (full.isSuccess) {
                written++
                continue
            }
            lastError = full.exceptionOrNull()
            Log.w(TAG, "raw contact $raw refused the full-size photo", lastError)
            if (writePhotoRow(cr, raw, jpeg)) written++
        }
        if (written == 0) {
            return Written.Failed("Contacts refused the picture" + (lastError?.message?.let { ": $it" } ?: " (the account may be read-only)"))
        }
        // Contacts files the photo once the stream closes; wait (up to ~4 s) until the contact shows a new one.
        var key: Long? = null
        repeat(20) {
            key = get(context, contactId)?.photoKey
            if (key != null && key != before) return Written.Ok(key!!)
            Thread.sleep(200)
        }
        makePrimary(cr, contactId)
        key = get(context, contactId)?.photoKey
        Log.w(TAG, "contact $contactId photo key stayed $before after writing (now $key)")
        return key?.let { Written.Ok(it) } ?: Written.Failed("Contacts didn't show the picture")
    }

    private const val MAX_PHOTO = 1440

    /** [bytes] as a JPEG no bigger than [MAX_PHOTO] px, or null if it isn't a picture. */
    private fun normalise(bytes: ByteArray): ByteArray? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_PHOTO) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null
        val big = maxOf(decoded.width, decoded.height)
        val bmp = if (big > MAX_PHOTO) {
            Bitmap.createScaledBitmap(decoded, decoded.width * MAX_PHOTO / big, decoded.height * MAX_PHOTO / big, true)
        } else decoded
        // JPEG has no transparency: put PNGs on white.
        val opaque = if (bmp.hasAlpha()) {
            Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888).also {
                android.graphics.Canvas(it).apply { drawColor(android.graphics.Color.WHITE); drawBitmap(bmp, 0f, 0f, null) }
            }
        } else bmp
        ByteArrayOutputStream().use { opaque.compress(Bitmap.CompressFormat.JPEG, 95, it); it.toByteArray() }
    }.onFailure { Log.w(TAG, "decoding a picture failed", it) }.getOrNull()

    /** The classic way: the photo blob in the raw contact's Photo data row (Contacts keeps it small). */
    private fun writePhotoRow(cr: ContentResolver, raw: Long, jpeg: ByteArray): Boolean = runCatching {
        val values = android.content.ContentValues().apply {
            put(ContactsContract.Data.IS_SUPER_PRIMARY, 1)
            put(CommonDataKinds.Photo.PHOTO, jpeg)
        }
        val where = "${ContactsContract.Data.RAW_CONTACT_ID}=? AND ${ContactsContract.Data.MIMETYPE}=?"
        val args = arrayOf(raw.toString(), CommonDataKinds.Photo.CONTENT_ITEM_TYPE)
        if (cr.update(ContactsContract.Data.CONTENT_URI, values, where, args) > 0) return true
        values.put(ContactsContract.Data.RAW_CONTACT_ID, raw)
        values.put(ContactsContract.Data.MIMETYPE, CommonDataKinds.Photo.CONTENT_ITEM_TYPE)
        cr.insert(ContactsContract.Data.CONTENT_URI, values) != null
    }.onFailure { Log.w(TAG, "raw contact $raw refused the photo row", it) }.getOrDefault(false)

    /** Marks the contact's photo rows primary, so Contacts shows ours rather than another account's. */
    private fun makePrimary(cr: ContentResolver, contactId: Long) = runCatching {
        cr.update(
            ContactsContract.Data.CONTENT_URI,
            android.content.ContentValues().apply { put(ContactsContract.Data.IS_SUPER_PRIMARY, 1) },
            "${ContactsContract.Data.CONTACT_ID}=? AND ${ContactsContract.Data.MIMETYPE}=?",
            arrayOf(contactId.toString(), CommonDataKinds.Photo.CONTENT_ITEM_TYPE),
        )
    }.onFailure { Log.w(TAG, "marking photos primary failed", it) }

    /** Removes the contact's picture from every account it's stored in. */
    fun removePicture(context: Context, contactId: Long): Boolean {
        val cr = context.contentResolver
        val raws = rawContactIds(cr, contactId)
        if (raws.isEmpty()) return false
        var removed = 0
        for (raw in raws) {
            removed += runCatching {
                cr.delete(
                    ContactsContract.Data.CONTENT_URI,
                    "${ContactsContract.Data.RAW_CONTACT_ID}=? AND ${ContactsContract.Data.MIMETYPE}=?",
                    arrayOf(raw.toString(), CommonDataKinds.Photo.CONTENT_ITEM_TYPE),
                )
            }.getOrDefault(0)
        }
        return removed > 0
    }
}
