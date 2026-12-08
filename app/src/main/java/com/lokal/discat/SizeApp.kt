package com.lokal.discat

import android.app.Application
import com.lokal.discat.data.History
import com.lokal.discat.data.Prefs

class SizeApp : Application() {
    companion object {
        lateinit var instance: SizeApp
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        Prefs.init(this)
        History.init(this)
    }
}
