package io.github.stephenjoy98.mycopi

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import io.github.stephenjoy98.mycopi.data.Prefs
import io.github.stephenjoy98.mycopi.update.UpdateWorker
import io.github.stephenjoy98.mycopi.update.Updater

class MycopiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(Updater.CHANNEL_ID, "Updates", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "A new version of Mycopi is available or ready to install"
            },
        )
        UpdateWorker.schedule(this)
    }
}
