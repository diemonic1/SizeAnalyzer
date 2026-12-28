package com.lokal.discat.ui

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.lokal.discat.data.Builtin
import com.lokal.discat.data.FileEntry
import com.lokal.discat.data.FileTypes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Collections

/**
 * Previews of files in every list (the user's request, 2026-12-08): photos and videos, the cover of a song, the icon
 * of an APK, the first page of a PDF. Only rows on the screen ask for one; two are made at a time, the rest wait and
 * drop out when their row scrolls away. Kept in memory only (at most ~10 MB, the oldest go first), nothing on disk;
 * the system's own previews (the gallery's) are used first, so most photos and videos cost almost nothing.
 */
object Thumbs {
    private const val PX = 128
    /** By size in KB: 128×128 ARGB is 64 KB, so about 160 previews. */
    private val cache = object : LruCache<String, ImageBitmap>(10 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4 / 1024
    }
    /** Files that have no preview (a song without a cover, a broken file): not tried again. */
    private val none = Collections.synchronizedSet(HashSet<String>())
    private val gate = Semaphore(2)
    /** Where a preview comes from; the demo build (src/demo) draws its own. */
    var source: (Context, FileEntry, Kind) -> Bitmap? = ::make

    fun kind(f: FileEntry): Kind? = when {
        f.ext == "pdf" -> Kind.PDF
        f.ext == "apk" -> Kind.APK
        else -> when (FileTypes.typeOf(f.ext)) {
            Builtin.IMAGES -> Kind.IMAGE
            Builtin.VIDEO -> Kind.VIDEO
            Builtin.AUDIO -> Kind.AUDIO
            else -> null
        }
    }

    enum class Kind { IMAGE, VIDEO, AUDIO, APK, PDF }

    private fun key(f: FileEntry) = "${f.path}|${f.size}|${f.modified}"

    fun cached(f: FileEntry): ImageBitmap? = cache.get(key(f))

    suspend fun load(context: Context, f: FileEntry): ImageBitmap? {
        val k = key(f)
        cache.get(k)?.let { return it }
        val kind = kind(f) ?: return null
        if (k in none) return null
        return gate.withPermit {
            cache.get(k) ?: withContext(Dispatchers.IO) { runCatching { source(context, f, kind) }.getOrNull() }
                ?.asImageBitmap()?.also { cache.put(k, it) }
                ?: run { none += k; null }
        }
    }

    private fun make(context: Context, f: FileEntry, kind: Kind): Bitmap? = when (kind) {
        Kind.IMAGE, Kind.VIDEO, Kind.AUDIO -> fromMediaStore(context, f) ?: fromFile(f, kind)
        Kind.APK -> apkIcon(context, f.path)
        Kind.PDF -> pdfPage(f.path)
    }

    /** The system's cached preview (the gallery's and the music player's), found by the file's path. */
    private fun fromMediaStore(context: Context, f: FileEntry): Bitmap? {
        if (Build.VERSION.SDK_INT < 29 || f.trashed) return null
        val files = MediaStore.Files.getContentUri("external")
        val id = context.contentResolver.query(files, arrayOf(MediaStore.Files.FileColumns._ID), "${MediaStore.Files.FileColumns.DATA}=?", arrayOf(f.path), null)
            ?.use { c -> if (c.moveToFirst()) c.getLong(0) else null } ?: return null
        return context.contentResolver.loadThumbnail(ContentUris.withAppendedId(files, id), Size(PX, PX), null)
    }

    /** Made from the file itself when the system has none (files the gallery never indexed). */
    private fun fromFile(f: FileEntry, kind: Kind): Bitmap? {
        val file = File(f.path)
        return when (kind) {
            Kind.AUDIO -> MediaMetadataRetriever().run {
                try {
                    setDataSource(f.path)
                    embeddedPicture?.let { decodeSmall(it) }
                } finally { release() }
            }
            Kind.VIDEO -> if (Build.VERSION.SDK_INT >= 29) ThumbnailUtils.createVideoThumbnail(file, Size(PX, PX), null)
                else MediaMetadataRetriever().run { try { setDataSource(f.path); getFrameAtTime(0) } finally { release() } }
            // Turned as the photo's EXIF says.
            else -> if (Build.VERSION.SDK_INT >= 29) ThumbnailUtils.createImageThumbnail(file, Size(PX, PX), null) else decodeSmall(f.path)
        }
    }

    private fun sample(w: Int, h: Int): Int {
        var s = 1
        while (minOf(w, h) / (s * 2) >= PX) s *= 2
        return s
    }

    private fun decodeSmall(bytes: ByteArray): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample(o.outWidth, o.outHeight) })
    }

    private fun decodeSmall(path: String): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, o)
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample(o.outWidth, o.outHeight) })
    }

    private fun apkIcon(context: Context, path: String): Bitmap? {
        val pm = context.packageManager
        val info = pm.getPackageArchiveInfo(path, 0) ?: return null
        val app = info.applicationInfo ?: return null
        app.sourceDir = path
        app.publicSourceDir = path
        return app.loadIcon(pm).toBitmap(PX, PX)
    }

    private fun pdfPage(path: String): Bitmap? =
        ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { r ->
                if (r.pageCount == 0) return null
                r.openPage(0).use { p ->
                    val scale = PX.toFloat() / maxOf(p.width, p.height)
                    val bmp = Bitmap.createBitmap(maxOf(1, (p.width * scale).toInt()), maxOf(1, (p.height * scale).toInt()), Bitmap.Config.ARGB_8888)
                    Canvas(bmp).drawColor(Color.WHITE)
                    p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                }
            }
        }
}

/**
 * A file's preview in a [size] box with rounded corners, the type's icon on the card colour until it is ready and
 * when there is none. An APK icon is shown whole, other previews fill the box.
 */
@Composable
fun FileThumb(f: FileEntry, size: Dp = 40.dp) {
    val context = LocalContext.current
    val bmp by produceState(Thumbs.cached(f), f.path, f.modified) {
        if (value == null && Thumbs.kind(f) != null) value = Thumbs.load(context, f)
    }
    val iconSize = if (size < 32.dp) 18.dp else 20.dp
    Box(Modifier.size(size).clip(RoundedCornerShape(if (size < 32.dp) 4.dp else 6.dp)).background(Lk.card), contentAlignment = Alignment.Center) {
        val b = bmp
        if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = if (Thumbs.kind(f) == Thumbs.Kind.APK) ContentScale.Fit else ContentScale.Crop)
        else Icon(fileIconOf(f), null, Modifier.size(iconSize), tint = Lk.muted)
    }
}
