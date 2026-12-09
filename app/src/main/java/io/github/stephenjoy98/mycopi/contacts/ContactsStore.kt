package io.github.stephenjoy98.mycopi.contacts

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** The contacts list, kept fresh while the app runs (reloads shortly after the address book changes). */
object ContactsStore {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _contacts = MutableStateFlow<List<ContactSummary>?>(null)

    /** Null until the first load finishes. */
    val contacts: StateFlow<List<ContactSummary>?> = _contacts
    private var observing = false
    private var pending: Job? = null

    fun refresh(context: Context, delayMs: Long = 0) {
        val app = context.applicationContext
        pending?.cancel()
        pending = scope.launch {
            if (delayMs > 0) delay(delayMs)
            _contacts.value = ContactsRepo.all(app)
            if (!observing && ContactsRepo.canRead(app)) {
                observing = true
                app.contentResolver.registerContentObserver(
                    ContactsContract.Contacts.CONTENT_URI, true,
                    object : ContentObserver(Handler(Looper.getMainLooper())) {
                        override fun onChange(selfChange: Boolean) = refresh(app, 400)
                    },
                )
            }
        }
    }
}
