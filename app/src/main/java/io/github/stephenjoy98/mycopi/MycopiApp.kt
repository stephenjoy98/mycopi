package io.github.stephenjoy98.mycopi

import android.app.Application
import io.github.stephenjoy98.mycopi.data.Prefs

class MycopiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
    }
}
