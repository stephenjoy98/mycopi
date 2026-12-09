package io.github.stephenjoy98.mycopi.contacts

import android.content.Context
import android.graphics.Bitmap
import io.github.stephenjoy98.mycopi.data.MadePicture
import io.github.stephenjoy98.mycopi.data.Prefs
import io.github.stephenjoy98.mycopi.engine.PictureFactory
import io.github.stephenjoy98.mycopi.engine.PictureOptions
import io.github.stephenjoy98.mycopi.storage.Pictures

/** Setting and removing pictures, with the backup and bookkeeping that go with it. Not on Main. */
object Assign {
    sealed interface Result {
        data class Done(val bitmap: Bitmap, val backedUp: Boolean) : Result
        data object NoName : Result
        data object Refused : Result
    }

    /**
     * Draws [contact]'s picture at [version] with [options] (or uses [ready] if it's already drawn) and sets it.
     * A photo that Mycopi didn't make is backed up first when backups are on.
     */
    fun set(context: Context, contact: ContactSummary, version: Int, options: PictureOptions, ready: Bitmap? = null): Result {
        val bitmap = ready ?: PictureFactory.make(context, ContactsRepo.seed(context, contact), version, options)
            ?: return Result.NoName
        var backedUp = false
        if (contact.hasPhoto && !contact.madeHere(Prefs.made.value) && Prefs.backups.value && !Pictures.needsPermission(context)) {
            ContactsRepo.photoBytes(context, contact.id)?.let { backedUp = Pictures.backUp(context, contact.id, contact.name, it) }
        }
        val key = ContactsRepo.setPicture(context, contact.id, bitmap) ?: return Result.Refused
        Prefs.setMade(contact.id, MadePicture(version, options.style, options.letters, options.mix, key, System.currentTimeMillis()))
        return Result.Done(bitmap, backedUp)
    }

    /** Removes [contact]'s picture. */
    fun remove(context: Context, contact: ContactSummary): Boolean {
        val ok = ContactsRepo.removePicture(context, contact.id)
        if (ok) Prefs.setMade(contact.id, null)
        return ok
    }

    /** Puts a backed-up (or downloaded) photo on contact [contactId]; null when done, else why it failed. */
    fun restore(context: Context, contactId: Long, bytes: ByteArray): String? =
        when (val w = ContactsRepo.setPictureBytes(context, contactId, bytes)) {
            is ContactsRepo.Written.Ok -> { Prefs.setMade(contactId, null); null }
            is ContactsRepo.Written.Failed -> w.reason
        }

    /** How to take back [setPhoto]: the photo the contact had before (null = none) and Mycopi's note on it. */
    class Previous(val bytes: ByteArray?, val made: MadePicture?)

    /**
     * Sets a picture from elsewhere (a web image) on [contact], keeping the old photo in Backups first when backups
     * are on and Mycopi didn't make it. Returns the error, or null and how to undo it.
     */
    fun setPhoto(context: Context, contact: ContactSummary, bitmap: Bitmap): Pair<String?, Previous?> {
        val madeBefore = Prefs.made.value[contact.id]?.takeIf { contact.madeHere(Prefs.made.value) }
        val old = if (contact.hasPhoto) ContactsRepo.photoBytes(context, contact.id) else null
        if (old != null && madeBefore == null && Prefs.backups.value && !Pictures.needsPermission(context)) {
            Pictures.backUp(context, contact.id, contact.name, old)
        }
        val jpeg = java.io.ByteArrayOutputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it); it.toByteArray() }
        return when (val w = ContactsRepo.setPictureBytes(context, contact.id, jpeg)) {
            is ContactsRepo.Written.Ok -> {
                Prefs.setMade(contact.id, null)
                null to Previous(old, madeBefore)
            }
            is ContactsRepo.Written.Failed -> w.reason to null
        }
    }

    /** Undoes [setPhoto]. */
    fun undo(context: Context, contactId: Long, previous: Previous): Boolean {
        val bytes = previous.bytes
        if (bytes == null) {
            val ok = ContactsRepo.removePicture(context, contactId)
            if (ok) Prefs.setMade(contactId, null)
            return ok
        }
        val w = ContactsRepo.setPictureBytes(context, contactId, bytes) as? ContactsRepo.Written.Ok ?: return false
        Prefs.setMade(contactId, previous.made?.copy(photoKey = w.photoKey))
        return true
    }
}
