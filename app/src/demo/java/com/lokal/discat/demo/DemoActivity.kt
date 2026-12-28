package com.lokal.discat.demo

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.lokal.discat.data.AppSort
import com.lokal.discat.data.Perms
import com.lokal.discat.ui.App
import com.lokal.discat.ui.AppIcons
import com.lokal.discat.ui.Lk
import com.lokal.discat.ui.Nav
import com.lokal.discat.ui.Route
import com.lokal.discat.ui.Thumbs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * Takes the README screenshots (tools/screenshots/shoot.py starts it): shows the app's own pages with [DemoData], goes
 * through them and saves every one as files/shots/SK<n>.png. Only this window is copied, so nothing else on the phone (notifications,
 * the status bar) gets into a picture; the status bar is drawn here. Ends with files/shots/done or files/shots/error.
 */
class DemoActivity : ComponentActivity() {
    private val shots by lazy { File(filesDir, "shots") }

    /** Every phone gives the same layout: 384 dp wide, normal font size. */
    override fun attachBaseContext(base: Context) {
        val m = base.resources.displayMetrics
        val c = Configuration(base.resources.configuration).apply {
            densityDpi = minOf(m.widthPixels, m.heightPixels) * 160 / 384
            fontScale = 1f
        }
        super.attachBaseContext(base.createConfigurationContext(c))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return finish()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Perms.assumeGranted()
        Thumbs.source = { _, f, kind -> DemoArt.thumb(f, kind) }
        AppIcons.source = { _, pkg -> DemoArt.appIcon(pkg) }
        DemoData.show()
        setContent {
            Box(Modifier.fillMaxSize()) {
                App()
                StatusBar()
            }
        }
        lifecycleScope.launch {
            shots.deleteRecursively()
            shots.mkdirs()
            val result = runCatching { shootAll() }
            File(shots, if (result.isSuccess) "done" else "error").writeText(result.exceptionOrNull()?.stackTraceToString().orEmpty())
            finishAndRemoveTask()
        }
    }

    private suspend fun shootAll() {
        delay(1_000)
        shoot("SK1")
        scrollDown(1_098)
        shoot("SK2")
        open(Route.Folder(DemoData.TRAVEL, "Travel"))
        shoot("SK3")
        open(Route.Duplicates)
        // "Select extra" in the top bar.
        tap(dp(330), statusBar() + dp(28))
        shoot("SK4")
        open(Route.Apps(AppSort.SIZE))
        shoot("SK5")
        open(Route.History)
        shoot("SK6")
    }

    private fun open(route: Route) {
        Nav.home()
        Nav.push(route)
    }

    private fun dp(v: Int): Float = v * resources.displayMetrics.density

    private fun statusBar(): Float = window.decorView.rootWindowInsets.let {
        @Suppress("DEPRECATION") it.systemWindowInsetTop.toFloat()
    }

    private suspend fun shoot(name: String) {
        // Previews are drawn in the background, ripples fade out.
        delay(1_200)
        val v = window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        val copied = CompletableDeferred<Int>()
        PixelCopy.request(window, bmp, { copied.complete(it) }, Handler(Looper.getMainLooper()))
        val code = copied.await()
        check(code == PixelCopy.SUCCESS) { "$name: PixelCopy error $code" }
        File(shots, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun touch(action: Int, x: Float, y: Float, down: Long) {
        val e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0)
        window.decorView.dispatchTouchEvent(e)
        e.recycle()
    }

    private suspend fun tap(x: Float, y: Float) {
        delay(800)
        val down = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, x, y, down)
        delay(50)
        touch(MotionEvent.ACTION_UP, x, y, down)
    }

    /** Scrolls the page by [distance] dp with a finger that stops before it is lifted (no fling). */
    private suspend fun scrollDown(distance: Int) {
        val x = window.decorView.width / 2f
        var left = distance
        while (left > 0) {
            val part = minOf(left, 400)
            val from = window.decorView.height * 0.8f
            val down = SystemClock.uptimeMillis()
            touch(MotionEvent.ACTION_DOWN, x, from, down)
            for (i in 1..30) {
                delay(16)
                touch(MotionEvent.ACTION_MOVE, x, from - dp(part) * i / 30, down)
            }
            for (i in 1..10) {
                delay(30)
                touch(MotionEvent.ACTION_MOVE, x, from - dp(part), down)
            }
            touch(MotionEvent.ACTION_UP, x, from - dp(part), down)
            delay(200)
            left -= part
        }
    }
}

/** The clock and the battery: the phone's own status bar is another window and is not in the pictures. */
@Composable
private fun StatusBar() {
    val height = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Row(Modifier.fillMaxWidth().height(height).padding(horizontal = 24.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text("9:41", style = Lk.sansStyle(14.sp, FontWeight.SemiBold, Lk.white))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(16.dp, 11.dp)) {
                for (i in 0..3) {
                    val h = size.height * (i + 1) / 4
                    drawRoundRect(Lk.white, Offset(i * 4.4.dp.toPx(), size.height - h), Size(3.dp.toPx(), h), CornerRadius(1.dp.toPx()))
                }
            }
            Spacer(Modifier.width(7.dp))
            Canvas(Modifier.size(24.dp, 12.dp)) {
                val w = size.width - 3.dp.toPx()
                drawRoundRect(Lk.white, size = Size(w, size.height), cornerRadius = CornerRadius(3.5.dp.toPx()), style = Stroke(1.dp.toPx()))
                drawRoundRect(Lk.white, Offset(2.dp.toPx(), 2.dp.toPx()), Size((w - 4.dp.toPx()) * 0.8f, size.height - 4.dp.toPx()), CornerRadius(2.dp.toPx()))
                drawRoundRect(Lk.white, Offset(w + 1.dp.toPx(), size.height / 3), Size(2.dp.toPx(), size.height / 3), CornerRadius(1.dp.toPx()))
            }
        }
    }
}
