package com.lokal.discat.data

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.MediaStore
import java.io.File
import java.nio.file.Files

/** Total and free space of the phone's own storage. */
data class StorageNumbers(val total: Long, val free: Long) {
    val used: Long get() = (total - free).coerceAtLeast(0)
}

/** Walks the shared storage (/storage/emulated/0) with "all files access" and reads the storage totals. */
object Scanner {
    val root: File get() = Environment.getExternalStorageDirectory()

    val downloadsDir: String get() = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).path

    /**
     * The storage size as the system shows it: StorageStatsManager gives the size on the box (256 ГБ, not the
     * 238 GiB of the partition). StatFs of /data when that fails.
     */
    fun storage(context: Context): StorageNumbers = runCatching {
        val ssm = context.getSystemService(StorageStatsManager::class.java)
        StorageNumbers(ssm.getTotalBytes(StorageManager.UUID_DEFAULT), ssm.getFreeBytes(StorageManager.UUID_DEFAULT))
    }.getOrElse {
        val st = StatFs(Environment.getDataDirectory().path)
        StorageNumbers(st.totalBytes, st.availableBytes)
    }

    /**
     * When every file appeared on the phone (path → ms), from the system's media library: it notes the time it first
     * sees a file, while a copied file may keep the old time of its last change. Empty when the library can't be read.
     */
    @Suppress("DEPRECATION") // DATA: the only way to match the library's rows with the scanned paths.
    fun addedDates(context: Context): Map<String, Long> = runCatching {
        val out = HashMap<String, Long>(20_000)
        val columns = arrayOf(MediaStore.MediaColumns.DATA, MediaStore.MediaColumns.DATE_ADDED)
        context.contentResolver.query(MediaStore.Files.getContentUri("external"), columns, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val path = c.getString(0) ?: continue
                val seconds = c.getLong(1)
                if (seconds > 0) out[path] = seconds * 1000
            }
        }
        out
    }.getOrDefault(emptyMap())

    /**
     * Every file of the shared storage. Android/data and Android/obb are closed to other apps since Android 11: their
     * size is part of the apps' size. Symbolic links are not followed. [added]: [addedDates].
     * [onProgress] gets the number found so far.
     */
    fun scan(added: Map<String, Long> = emptyMap(), onProgress: (Int) -> Unit = {}): List<FileEntry> {
        val out = ArrayList<FileEntry>(20_000)
        val base = root
        val skip = setOf(File(base, "Android/data").path, File(base, "Android/obb").path)
        val stack = ArrayDeque<File>()
        stack.addLast(base)
        while (stack.isNotEmpty()) {
            val dir = stack.removeLast()
            val children = dir.listFiles() ?: continue
            for (f in children) {
                if (f.isDirectory) {
                    if (f.path in skip) continue
                    if (runCatching { Files.isSymbolicLink(f.toPath()) }.getOrDefault(false)) continue
                    stack.addLast(f)
                } else {
                    val modified = f.lastModified()
                    out += FileEntry(f.path, f.length(), modified, added[f.path] ?: modified)
                    if (out.size % 500 == 0) onProgress(out.size)
                }
            }
        }
        onProgress(out.size)
        return out
    }
}
