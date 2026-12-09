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
        Prefs.setMade(contact.id, MadePicture(version, options.style, options.showLetter, key, System.currentTimeMillis()))
        return Result.Done(bitmap, backedUp)
    }

    /** Removes [contact]'s picture. */
    fun remove(context: Context, contact: ContactSummary): Boolean {
        val ok = ContactsRepo.removePicture(context, contact.id)
        if (ok) Prefs.setMade(contact.id, null)
        return ok
    }

    /** Puts a backed-up photo back on contact [contactId]. */
    fun restore(context: Context, contactId: Long, bytes: ByteArray): Boolean {
        val ok = ContactsRepo.setPictureBytes(context, contactId, bytes) != null
        if (ok) Prefs.setMade(contactId, null)
        return ok
    }
}
