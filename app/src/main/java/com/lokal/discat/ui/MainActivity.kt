package com.lokal.discat.ui

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.lokal.discat.data.Perms
import com.lokal.discat.data.Store

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        // Known before the first frame: no flash of the permissions page when both are given.
        Perms.refresh(this)
        setContent { App() }
    }

    override fun onResume() {
        super.onResume()
        // Back from the permission screens, the system's app page (cache) or the uninstall dialog: read again.
        Perms.refresh(this)
        Store.onResume()
    }
}
