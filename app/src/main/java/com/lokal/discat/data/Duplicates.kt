package com.lokal.discat.data

import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest

/**
 * Duplicates (the user's request, 2026-12-08), found the way phone cleaners do it:
 *
 * - identical files (100 %): same size → same first and last 16 KB → same MD5 of the whole file. Only files of the
 *   same size are read at all, and only the ones whose ends match are read whole;
 * - similar photos (85–99 %): a difference hash (dHash) of a small grey copy, 64 bits across and 64 down; the
 *   share of equal bits is the similarity. Photos that are re-saved, resized or shot in a burst come out 90–99 %.
 *
 * Files in the trash, hidden folders (".thumbnails", ".Statuses"…), hidden files and files under 1 KB are left out.
 * This file is pure logic, tested on the JVM; bitmaps are decoded in DuplicateFinder.
 */
object Duplicates {
    const val MIN_SIZE = 1_024L
    /** Bytes read from each end of a file before the whole file is. */
    const val PART = 16 * 1_024
    /** Photos compared by look: these types, from this size (icons and stickers are smaller). */
    val PHOTO_EXT = setOf("jpg", "jpeg", "png", "webp", "heic", "heif")
    const val MIN_PHOTO = 50 * 1_024L
    /** Below this the photos are not called similar. */
    const val MIN_SIMILARITY = 85

    fun eligible(f: FileEntry): Boolean =
        !f.trashed && f.size >= MIN_SIZE && f.path.split('/').none { it.startsWith('.') }

    fun isPhoto(f: FileEntry): Boolean = f.ext in PHOTO_EXT && f.size >= MIN_PHOTO

    /** The files that share their size with another file: the only ones that can be identical. */
    fun sameSize(files: List<FileEntry>): List<List<FileEntry>> =
        files.groupBy { it.size }.values.filter { it.size > 1 }

    /** Whether the ends hash is the whole file already (small files). */
    fun partIsWhole(size: Long): Boolean = size <= 2L * PART

    /**
     * Identical files: [sameSize] → equal [part] hash → equal [full] hash (files whose [part] is the whole file
     * skip the last step). A null hash (unreadable) drops the file.
     */
    fun exactGroups(files: List<FileEntry>, part: (FileEntry) -> String?, full: (FileEntry) -> String?): List<List<FileEntry>> {
        val out = ArrayList<List<FileEntry>>()
        for (bySize in sameSize(files)) {
            for (byPart in bySize.mapNotNull { f -> part(f)?.let { f to it } }.groupBy({ it.second }, { it.first }).values) {
                if (byPart.size < 2) continue
                if (partIsWhole(byPart[0].size)) { out += byPart; continue }
                byPart.mapNotNull { f -> full(f)?.let { f to it } }.groupBy({ it.second }, { it.first }).values
                    .filter { it.size > 1 }.forEach { out += it }
            }
        }
        return out
    }

    /**
     * Similar photos: the biggest photo not yet in a group leads one and takes every other free photo at least
     * [min] % like it (so every photo of a group is compared with the same one). The group's similarity is its
     * least alike photo's; 99 % at most — equal looks are not equal bytes.
     */
    fun similarGroups(items: List<Pair<FileEntry, ImageHash>>, min: Int = MIN_SIMILARITY): List<DupGroup> {
        val sorted = items.sortedWith(compareByDescending<Pair<FileEntry, ImageHash>> { it.first.size }.thenBy { it.first.path })
        val taken = BooleanArray(sorted.size)
        val out = ArrayList<DupGroup>()
        for (i in sorted.indices) {
            if (taken[i]) continue
            val (lead, hash) = sorted[i]
            val members = arrayListOf(lead)
            var least = 100
            for (j in i + 1 until sorted.size) {
                if (taken[j]) continue
                val s = hash.similarity(sorted[j].second)
                if (s >= min) {
                    taken[j] = true
                    members += sorted[j].first
                    least = minOf(least, s)
                }
            }
            if (members.size > 1) {
                taken[i] = true
                out += DupGroup(members, least.coerceAtMost(99), exact = false)
            }
        }
        return out
    }

    /**
     * The copy to keep: of identical files the oldest (the original; copies are made later), the shorter path on a
     * tie; of similar photos the biggest (the best quality), the oldest on a tie.
     */
    fun keepOf(files: List<FileEntry>, exact: Boolean): FileEntry =
        if (exact) files.minWith(compareBy<FileEntry> { it.modified }.thenBy { it.path.length }.thenBy { it.path })
        else files.minWith(compareByDescending<FileEntry> { it.size }.thenBy { it.modified }.thenBy { it.path })

    /**
     * dHash of an image given as ARGB pixels [w]×[h]: averaged down to a 9×9 grey grid; a bit for every
     * neighbour pair, 1 where the next cell is brighter — 8×8 across and 8×8 down.
     */
    fun dHash(argb: IntArray, w: Int, h: Int): ImageHash {
        val g = DoubleArray(81)
        for (gy in 0 until 9) {
            val y0 = gy * h / 9
            val y1 = maxOf(y0 + 1, (gy + 1) * h / 9)
            for (gx in 0 until 9) {
                val x0 = gx * w / 9
                val x1 = maxOf(x0 + 1, (gx + 1) * w / 9)
                var sum = 0.0
                for (y in y0 until y1) for (x in x0 until x1) {
                    val p = argb[y * w + x]
                    sum += 0.299 * (p shr 16 and 0xFF) + 0.587 * (p shr 8 and 0xFF) + 0.114 * (p and 0xFF)
                }
                g[gy * 9 + gx] = sum / ((y1 - y0) * (x1 - x0))
            }
        }
        var across = 0L
        var down = 0L
        var bit = 0
        for (y in 0 until 8) for (x in 0 until 8) {
            if (g[y * 9 + x + 1] > g[y * 9 + x]) across = across or (1L shl bit)
            if (g[(y + 1) * 9 + x] > g[y * 9 + x]) down = down or (1L shl bit)
            bit++
        }
        return ImageHash(across, down)
    }

    private fun md5() = MessageDigest.getInstance("MD5")
    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

    /** MD5 of the first and the last [PART] bytes (the whole file when it is small). */
    fun partHash(file: File): String? = runCatching {
        RandomAccessFile(file, "r").use { r ->
            val md = md5()
            val len = r.length()
            val buf = ByteArray(PART)
            if (partIsWhole(len)) {
                var n: Int
                while (r.read(buf).also { n = it } > 0) md.update(buf, 0, n)
            } else {
                r.readFully(buf); md.update(buf)
                r.seek(len - PART); r.readFully(buf); md.update(buf)
            }
            hex(md.digest())
        }
    }.getOrNull()

    /** MD5 of the whole file. [onRead] gets the bytes read (progress); [cancelled] stops the read. */
    fun fullHash(file: File, cancelled: () -> Boolean = { false }): String? = runCatching {
        file.inputStream().use { input ->
            val md = md5()
            val buf = ByteArray(256 * 1_024)
            var n: Int
            while (input.read(buf).also { n = it } > 0) {
                if (cancelled()) return null
                md.update(buf, 0, n)
            }
            hex(md.digest())
        }
    }.getOrNull()
}

/** A difference hash: 64 bits across, 64 bits down. */
data class ImageHash(val across: Long, val down: Long) {
    fun distance(o: ImageHash): Int = java.lang.Long.bitCount(across xor o.across) + java.lang.Long.bitCount(down xor o.down)

    /** The share of equal bits, whole percent rounded down. */
    fun similarity(o: ImageHash): Int = (BITS - distance(o)) * 100 / BITS

    override fun toString(): String = java.lang.Long.toHexString(across) + ":" + java.lang.Long.toHexString(down)

    companion object {
        const val BITS = 128
        fun parse(s: String): ImageHash? = runCatching {
            val (a, d) = s.split(':')
            ImageHash(java.lang.Long.parseUnsignedLong(a, 16), java.lang.Long.parseUnsignedLong(d, 16))
        }.getOrNull()
    }
}

/** A group of duplicates: identical files ([exact], 100 %) or similar photos ([similarity] %). */
class DupGroup(val files: List<FileEntry>, val similarity: Int, val exact: Boolean) {
    /** The copy suggested to keep ([Duplicates.keepOf]); it is listed first. */
    val keep: FileEntry = Duplicates.keepOf(files, exact)
    val sorted: List<FileEntry> = listOf(keep) + files.filter { it !== keep }.sortedWith(compareByDescending<FileEntry> { it.size }.thenBy { it.path })
    val total: Long = files.sumOf { it.size }
    /** What deleting all but [keep] frees: the "weight" of the group. */
    val extra: Long = total - keep.size
}

/** A level of the report: the groups whose similarity is in [min]..[max]. [title] is the English phrase. */
enum class DupLevel(val min: Int, val max: Int, val title: String) {
    EXACT(100, 100, "Identical files"),
    NEAR(95, 99, "Almost identical photos"),
    HIGH(90, 94, "Very similar photos"),
    SIMILAR(Duplicates.MIN_SIMILARITY, 89, "Similar photos");

    fun has(g: DupGroup) = g.similarity in min..max
}

/** The found duplicates, every list by [DupGroup.extra], big first. */
class DupReport(groups: List<DupGroup>) {
    val groups: List<DupGroup> = groups.sortedWith(compareByDescending<DupGroup> { it.extra }.thenByDescending { it.similarity })
    val extra: Long = this.groups.sumOf { it.extra }

    /** The non-empty levels, from identical down. */
    val levels: List<Pair<DupLevel, List<DupGroup>>> =
        DupLevel.entries.map { l -> l to this.groups.filter { l.has(it) } }.filter { it.second.isNotEmpty() }

    /**
     * The files to delete so that one copy of every group is left: all but the kept ones. A file kept in one group
     * is never picked in another (an original that also looks like another photo stays).
     */
    fun extras(): List<FileEntry> {
        val kept = groups.mapTo(HashSet()) { it.keep.path }
        return groups.flatMap { g -> g.files.filter { it.path !in kept } }.distinctBy { it.path }
    }

    /** The report without the files at [paths] (deleted): groups left with one file are dropped. */
    fun without(paths: Set<String>): DupReport =
        if (paths.isEmpty()) this
        else DupReport(groups.mapNotNull { g ->
            val left = g.files.filter { it.path !in paths }
            when {
                left.size == g.files.size -> g
                left.size > 1 -> DupGroup(left, g.similarity, g.exact)
                else -> null
            }
        })

    companion object {
        val EMPTY = DupReport(emptyList())
    }
}
