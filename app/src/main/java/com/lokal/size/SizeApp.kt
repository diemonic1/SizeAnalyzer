package com.lokal.size

import android.app.Application
import com.lokal.size.data.Prefs

class SizeApp : Application() {
    companion object {
        lateinit var instance: SizeApp
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        Prefs.init(this)
    }
}
