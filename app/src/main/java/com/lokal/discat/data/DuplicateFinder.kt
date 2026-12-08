package com.lokal.discat.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext

/** What the search is doing: [stage] 1 — comparing files, 2 — comparing photos; [done] of [total]. */
data class DupProgress(val stage: Int, val done: Int, val total: Int)

/**
 * Runs [Duplicates] on the phone: reads files and decodes photos on 4 threads, keeps every hash in a cache
 * (filesDir/dup-cache.tsv, by path, size and change time), so the next search reads only new and changed files.
 */
object DuplicateFinder {
    private val pool = Dispatchers.IO.limitedParallelism(4)
    private const val CACHE = "dup-cache.tsv"

    suspend fun find(context: Context, all: List<FileEntry>, onProgress: (DupProgress) -> Unit): DupReport {
        val files = all.filter { Duplicates.eligible(it) }
        val cache = loadCache(context)
        val used = ConcurrentHashMap<String, String>()
        fun key(kind: Char, f: FileEntry) = "$kind\t${f.path}\t${f.size}\t${f.modified}"
        fun cached(kind: Char, f: FileEntry, compute: () -> String?): String? {
            val k = key(kind, f)
            val v = cache[k] ?: (compute() ?: "-")
            used[k] = v
            return v.takeIf { it != "-" }
        }

        // 1. Identical files: the ends of every file that shares its size, then whole files whose ends match.
        val sameSize = Duplicates.sameSize(files).flatten()
        val part = HashMap<String, String?>()
        val full = HashMap<String, String?>()
        val ctx = coroutineContext
        runAll(sameSize, 1, onProgress) { f -> cached('p', f) { Duplicates.partHash(File(f.path)) } }.forEach { (f, h) -> part[f.path] = h }
        val needFull = sameSize.filter { !Duplicates.partIsWhole(it.size) && part[it.path] != null }
            .groupBy { it.size to part[it.path] }.values.filter { it.size > 1 }.flatten()
        runAll(needFull, 1, onProgress, offset = sameSize.size, totalExtra = sameSize.size) { f ->
            cached('f', f) { Duplicates.fullHash(File(f.path)) { !ctx.isActiveSafe() } }
        }.forEach { (f, h) -> full[f.path] = h }
        val exact = Duplicates.exactGroups(sameSize, { part[it.path] }, { full[it.path] }).map { DupGroup(it, 100, exact = true) }

        // 2. Similar photos; of identical photos only the kept one is compared.
        val copies = exact.flatMap { g -> g.files.filter { it !== g.keep } }.mapTo(HashSet()) { it.path }
        val photos = files.filter { Duplicates.isPhoto(it) && it.path !in copies }
        val hashes = runAll(photos, 2, onProgress) { f -> cached('i', f) { imageHash(f.path)?.toString() } }
            .mapNotNull { (f, h) -> h?.let { ImageHash.parse(it) }?.let { f to it } }
        val similar = Duplicates.similarGroups(hashes)

        saveCache(context, used)
        return DupReport(exact + similar)
    }

    private fun kotlin.coroutines.CoroutineContext.isActiveSafe(): Boolean = this[kotlinx.coroutines.Job]?.isActive != false

    /** [work] on every file on the pool, progress every 25 files. */
    private suspend fun runAll(
        list: List<FileEntry>, stage: Int, onProgress: (DupProgress) -> Unit,
        offset: Int = 0, totalExtra: Int = 0, work: (FileEntry) -> String?,
    ): List<Pair<FileEntry, String?>> = coroutineScope {
        val done = AtomicInteger(0)
        val total = list.size + totalExtra
        onProgress(DupProgress(stage, offset, total))
        list.map { f ->
            async(pool) {
                ensureActive()
                val r = f to work(f)
                val n = done.incrementAndGet()
                if (n % 25 == 0) onProgress(DupProgress(stage, offset + n, total))
                r
            }
        }.awaitAll()
    }

    /** dHash of a photo decoded small (at least 64 px on the short side); null when it can't be decoded. */
    private fun imageHash(path: String): ImageHash? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val w = bounds.outWidth
        val h = bounds.outHeight
        if (w < 32 || h < 32) return null
        var sample = 1
        while (minOf(w, h) / (sample * 2) >= 64) sample *= 2
        val bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }) ?: return null
        val px = IntArray(bmp.width * bmp.height)
        bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        val hash = Duplicates.dHash(px, bmp.width, bmp.height)
        bmp.recycle()
        hash
    }.getOrNull()

    private fun loadCache(context: Context): Map<String, String> {
        val f = File(context.filesDir, CACHE)
        if (!f.exists()) return emptyMap()
        val out = HashMap<String, String>()
        runCatching {
            f.forEachLine { line ->
                val i = line.lastIndexOf('\t')
                if (i > 0) out[line.substring(0, i)] = line.substring(i + 1)
            }
        }
        return out
    }

    /** Only the hashes of this search: the files that are gone drop out. */
    private fun saveCache(context: Context, entries: Map<String, String>) {
        runCatching {
            val tmp = File(context.filesDir, "$CACHE.tmp")
            tmp.bufferedWriter().use { w ->
                for ((k, v) in entries) if ('\n' !in k) { w.write(k); w.write("\t"); w.write(v); w.write("\n") }
            }
            tmp.renameTo(File(context.filesDir, CACHE))
        }
    }
}
