package com.lokal.discat.demo

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import com.lokal.discat.data.FileEntry
import com.lokal.discat.ui.Lucide
import com.lokal.discat.ui.Thumbs
import kotlin.random.Random

/** Drawn previews and app icons of the invented phone. */
object DemoArt {
    private const val PX = 128f

    private fun hsv(h: Float, s: Float, v: Float) = Color.HSVToColor(floatArrayOf((h % 360 + 360) % 360, s, v))

    private fun gradient(top: Int, bottom: Int, right: Float = 0f) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, 0f, right, PX, top, bottom, Shader.TileMode.CLAMP) }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    fun thumb(f: FileEntry, kind: Thumbs.Kind): Bitmap {
        val seed = DemoData.looks[f.path] ?: f.path.hashCode()
        val bmp = Bitmap.createBitmap(PX.toInt(), PX.toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        when (kind) {
            Thumbs.Kind.IMAGE, Thumbs.Kind.VIDEO -> landscape(c, Random(seed))
            Thumbs.Kind.AUDIO -> cover(c, Random(seed))
            Thumbs.Kind.PDF -> page(c, Random(seed))
            Thumbs.Kind.APK -> {
                val app = DemoData.apps.firstOrNull { f.name.startsWith(it.name) }
                icon(c, app?.icon ?: Lucide.Package, app?.hue ?: 150f, PX)
            }
        }
        return bmp
    }

    /** Sky, sun and three ridges of hills. */
    private fun landscape(c: Canvas, r: Random) {
        val hue = listOf(18f, 205f, 265f, 335f, 190f, 40f)[r.nextInt(6)]
        c.drawRect(0f, 0f, PX, PX, gradient(hsv(hue + 20, 0.55f, 0.75f), hsv(hue - 15, 0.35f, 1f)))
        c.drawCircle(r.nextFloat() * 80 + 24, r.nextFloat() * 26 + 26, 13f, fill(0xF0FFF6DC.toInt()))
        for (i in 0..2) {
            val base = 66f + i * 20
            val path = Path().apply {
                moveTo(0f, PX)
                lineTo(0f, base + r.nextInt(-8, 9))
                var x = 0f
                while (x < PX) {
                    x += 24 + r.nextInt(18)
                    lineTo(x, base + r.nextInt(-20, 13) * (3 - i) / 3f)
                }
                lineTo(PX, PX)
                close()
            }
            c.drawPath(path, fill(hsv(hue + 170 - i * 12, 0.32f + i * 0.12f, 0.62f - i * 0.17f)))
        }
    }

    private fun cover(c: Canvas, r: Random) {
        val hue = r.nextFloat() * 360
        c.drawRect(0f, 0f, PX, PX, gradient(hsv(hue, 0.7f, 0.9f), hsv(hue + 60, 0.75f, 0.35f), PX))
        for (i in 4 downTo 1) c.drawCircle(PX * 0.62f, PX * 0.6f, i * 15f, fill(hsv(hue + i * 22, 0.5f, 1f) and 0x66FFFFFF))
    }

    private fun page(c: Canvas, r: Random) {
        c.drawColor(Color.WHITE)
        c.drawRect(18f, 18f, 80f, 27f, fill(0xFF333333.toInt()))
        c.drawRect(18f, 36f, 110f, 62f, fill(hsv(r.nextFloat() * 360, 0.35f, 0.9f)))
        for (i in 0..4) c.drawRect(18f, 71f + i * 10, 110f - r.nextInt(34), 75f + i * 10, fill(0xFFBBBBBB.toInt()))
    }

    private fun icon(c: Canvas, icon: ImageVector, hue: Float, size: Float) {
        c.save()
        c.scale(size / PX, size / PX)
        c.drawRoundRect(0f, 0f, PX, PX, 30f, 30f, gradient(hsv(hue - 8, 0.62f, 1f), hsv(hue + 22, 0.82f, 0.72f), PX))
        // A lucide icon is drawn in a 24×24 box.
        c.translate(30f, 30f)
        c.scale(68f / 24, 68f / 24)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 2f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for (node in icon.root) if (node is VectorPath) c.drawPath(node.pathData.toPath().asAndroidPath(), p)
        c.restore()
    }

    fun appIcon(pkg: String): Drawable {
        val app = DemoData.apps.first { it.pkg == pkg }
        return object : Drawable() {
            override fun draw(canvas: Canvas) = icon(canvas, app.icon, app.hue, bounds.width().toFloat())
            override fun setAlpha(alpha: Int) {}
            override fun setColorFilter(filter: ColorFilter?) {}
            @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
        }
    }
}
