package com.lokal.discat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.TimeZone
import kotlin.random.Random

class DuplicatesTest {
    private val root = "/storage/emulated/0"
    private fun f(name: String, size: Long, modified: Long = 0) = FileEntry("$root/$name", size, modified)

    @Test fun eligibleLeavesOutHiddenTrashAndTiny() {
        assertTrue(Duplicates.eligible(f("DCIM/a.jpg", 5_000)))
        assertTrue(!Duplicates.eligible(f("DCIM/.thumbnails/a.jpg", 5_000)))
        assertTrue(!Duplicates.eligible(f("DCIM/.trashed-1-a.jpg", 5_000)))
        assertTrue(!Duplicates.eligible(f("DCIM/a.jpg", 100)))
    }

    @Test fun exactGroupsGoSizeThenEndsThenWhole() {
        val big = 100_000L
        val a = f("a.mp4", big); val b = f("b.mp4", big); val c = f("c.mp4", big); val d = f("d.mp4", 7)
        val small1 = f("s1.txt", 2_000); val small2 = f("s2.txt", 2_000)
        val part = mapOf(a.path to "P", b.path to "P", c.path to "P", small1.path to "S", small2.path to "S")
        val full = mapOf(a.path to "F", b.path to "F", c.path to "G")
        val wholeRead = ArrayList<String>()
        val groups = Duplicates.exactGroups(listOf(a, b, c, d, small1, small2), { part[it.path] }) { wholeRead += it.path; full[it.path] }
        assertEquals(setOf(setOf(a, b), setOf(small1, small2)), groups.map { it.toSet() }.toSet())
        // Small files are not read whole again; the file of another size is not read at all.
        assertEquals(setOf(a.path, b.path, c.path), wholeRead.toSet())
    }

    @Test fun realFilesHash() {
        val dir = Files.createTempDirectory("dup").toFile()
        try {
            val bytes = Random(1).nextBytes(100_000)
            val one = File(dir, "1").apply { writeBytes(bytes) }
            val two = File(dir, "2").apply { writeBytes(bytes) }
            // Same ends, other middle: the ends match, the whole does not.
            val three = File(dir, "3").apply { writeBytes(bytes.copyOf().also { it[50_000] = (it[50_000] + 1).toByte() }) }
            assertEquals(Duplicates.partHash(one), Duplicates.partHash(three))
            assertEquals(Duplicates.fullHash(one), Duplicates.fullHash(two))
            assertNotEquals(Duplicates.fullHash(one), Duplicates.fullHash(three))
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun gradient(w: Int, h: Int, noise: Int = 0, seed: Int = 0): IntArray {
        val r = Random(seed)
        return IntArray(w * h) { i ->
            val x = i % w; val y = i / w
            val v = ((x * 255 / w + y * 128 / h) / 1.5).toInt() + if (noise > 0) r.nextInt(-noise, noise + 1) else 0
            val g = v.coerceIn(0, 255)
            (0xFF shl 24) or (g shl 16) or (g shl 8) or g
        }
    }

    @Test fun dHashSeesResizedAndNoisyCopiesAsSimilar() {
        val a = Duplicates.dHash(gradient(90, 72), 90, 72)
        val resized = Duplicates.dHash(gradient(180, 144), 180, 144)
        val noisy = Duplicates.dHash(gradient(90, 72, noise = 3, seed = 2), 90, 72)
        val other = Duplicates.dHash(IntArray(90 * 72) { Random(it).nextInt() or (0xFF shl 24) }, 90, 72)
        assertTrue(a.similarity(resized) >= 95)
        assertTrue(a.similarity(noisy) >= Duplicates.MIN_SIMILARITY)
        assertTrue(a.similarity(other) < Duplicates.MIN_SIMILARITY)
        assertEquals(a, ImageHash.parse(a.toString()))
    }

    @Test fun similarGroupsLedByTheBiggest() {
        val h = ImageHash(0L, 0L)
        val near = ImageHash(0b111L, 0L) // 3 bits off: 97 %
        val far = ImageHash(-1L, -1L)
        val big = f("big.jpg", 3_000_000); val small = f("small.jpg", 1_000_000); val alone = f("alone.jpg", 2_000_000)
        val groups = Duplicates.similarGroups(listOf(small to near, big to h, alone to far))
        assertEquals(1, groups.size)
        assertEquals(97, groups[0].similarity)
        assertEquals(big, groups[0].keep)
        assertEquals(DupLevel.NEAR, DupLevel.entries.first { it.has(groups[0]) })
        // Equal looks: 99 %, not 100 (that is for equal bytes).
        assertEquals(99, Duplicates.similarGroups(listOf(big to h, small to h))[0].similarity)
    }

    @Test fun reportKeepsTheOldestAndDropsDeleted() {
        val orig = f("DCIM/a.jpg", 5_000, modified = 1); val copy = f("WhatsApp/a.jpg", 5_000, modified = 9)
        val look = f("DCIM/b.jpg", 4_000, modified = 5)
        val exact = DupGroup(listOf(copy, orig), 100, exact = true)
        assertEquals(orig, exact.keep)
        assertEquals(5_000, exact.extra)
        // The original also looks like a smaller photo; it is kept there too.
        val similar = DupGroup(listOf(orig, look), 92, exact = false)
        val report = DupReport(listOf(similar, exact))
        assertEquals(listOf(exact, similar), report.groups)
        assertEquals(listOf(DupLevel.EXACT, DupLevel.HIGH), report.levels.map { it.first })
        assertEquals(setOf(copy, look), report.extras().toSet())
        val after = report.without(setOf(copy.path))
        assertEquals(1, after.groups.size)
        assertEquals(4_000, after.extra)
    }

    @Test fun historyOnceAMinuteAtMost100() {
        var list = emptyList<Snapshot>()
        list = HistoryLog.add(list, Snapshot(0, 10, 5))
        list = HistoryLog.add(list, Snapshot(30_000, 10, 4))
        assertEquals(1, list.size)
        list = HistoryLog.add(list, Snapshot(60_000, 10, 4))
        assertEquals(listOf(60_000L, 0L), list.map { it.time })
        for (i in 2..150) list = HistoryLog.add(list, Snapshot(i * 60_000L, 10, 3))
        assertEquals(100, list.size)
        assertEquals(150 * 60_000L, list.first().time)
        assertEquals(list, HistoryLog.fromJson(HistoryLog.toJson(list)))
    }

    @Test fun historyTime() {
        val utc = TimeZone.getTimeZone("UTC")
        // 2026-12-15 15:34 UTC
        val t = 1_797_348_840_000L
        assertEquals("15 декабря, 15:34", SizeFormat.dateTime(t, utc))
        SizeFormat.english = true
        try { assertEquals("December 15, 15:34", SizeFormat.dateTime(t, utc)) } finally { SizeFormat.english = false }
    }
}
