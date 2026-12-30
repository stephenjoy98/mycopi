package io.github.stephenjoy98.mycopi

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import io.github.stephenjoy98.common.localization.Localization
import io.github.stephenjoy98.mycopi.data.Prefs
import io.github.stephenjoy98.mycopi.update.UpdateWorker
import io.github.stephenjoy98.mycopi.update.Updater

class MycopiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        // Settings › Localization (app-common): the date format, kept in Mycopi's own preferences and shared with my other apps.
        // Their choices are read in MainActivity.onStart, never here: reading starts each app in turn.
        Localization.init(getSharedPreferences("mycopi", MODE_PRIVATE))
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(Updater.CHANNEL_ID, "Updates", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "A new version of Mycopi is available or ready to install"
            },
        )
        UpdateWorker.schedule(this)
    }
}
