package com.lokal.discat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    private val gb = SizeFormat.GB
    private val mb = SizeFormat.MB

    private fun g(x: Double) = (x * gb).toLong()

    @Test fun sizesAsInTheTask() {
        assertEquals("2,2 ГБ", SizeFormat.size(g(2.2)))
        assertEquals("253,8 ГБ", SizeFormat.size(g(253.8)))
        // 256 GB phone as StorageStatsManager gives it: 2^38 bytes.
        assertEquals("256 ГБ", SizeFormat.size(274_877_906_944L))
        assertEquals("893 МБ", SizeFormat.size(893 * mb))
        assertEquals("255,13 ГБ", SizeFormat.size(g(255.13)))
        // 893 МБ free of 256 ГБ: the used part.
        assertEquals("255,13 ГБ", SizeFormat.size(256 * gb - 893 * mb))
        assertEquals("0,86 %", SizeFormat.percent(g(2.2), 256 * gb))
    }

    @Test fun extensionsParsed() {
        assertEquals(listOf("jpg", "iso", "mp4"), CustomCategory.parseExtensions(" jpg, .ISO  mp4,jpg"))
    }

    @Test fun customsSurviveJson() {
        val list = listOf(CustomCategory("a", "Образы", listOf("iso")), CustomCategory("b", "Telegram", folder = "/storage/emulated/0/Telegram"))
        assertEquals(list, CustomCategory.fromJson(CustomCategory.toJson(list)))
    }

    @Test fun trashedNames() {
        val f = FileEntry("/storage/emulated/0/DCIM/.trashed-1700000000-IMG_1.jpg", 10, 0)
        assertTrue(f.trashed)
        assertEquals("IMG_1.jpg", f.name)
        assertEquals("jpg", f.ext)
    }

    @Test fun samsungTrash() {
        val t = "/storage/emulated/0/Android/.Trash/com.sec.android.app.myfiles/5d0b/1795977442926"
        val f = FileEntry("$t/storage/emulated/0/Download/.!%#@$/sa1.png", 10, 0)
        assertTrue(f.trashed)
        assertEquals("sa1.png", f.name)
        assertEquals("/storage/emulated/0/Download", f.shownFolder)
        assertEquals(listOf(CategoryKey.Std(Builtin.TRASH)), Analyzer.categoriesOf(f, emptyList(), "/storage/emulated/0/Download"))
        val g = FileEntry("/storage/emulated/0/Android/.Trash/com.sec.android.gallery3d/uuid/1795978051534/storage/emulated/0/DCIM/Camera/.!%#@$/1.jpg", 5, 0)
        assertTrue(g.trashed)
        assertEquals("/storage/emulated/0/DCIM/Camera", g.shownFolder)
        assertEquals(false, FileEntry("/storage/emulated/0/Android/.Trash/com.sec.android.app.myfiles/.nomedia", 62, 0).trashed)
    }

    @Test fun distributionCountsEveryFileOnceAndAddsUpToUsed() {
        val dl = "/s/Download"
        val customs = listOf(CustomCategory("c", "Фильмы", folder = "/s/Movies"))
        val files = listOf(
            FileEntry("/s/Download/a.apk", 100, 0), // installers win over downloads
            FileEntry("/s/Download/b.mp4", 200, 0), // video wins over downloads
            FileEntry("/s/Download/c.bin", 50, 0), // downloads: what's left
            FileEntry("/s/Movies/d.mp4", 300, 0), // video: own categories are not in the distribution
            FileEntry("/s/DCIM/.trashed-1-e.jpg", 40, 0), // trash first
            FileEntry("/s/x.dat", 10, 0), // other
        )
        val a = Analyzer.analyze(files, customs, dl)
        val rows = a.fileRows.associate { it.label to it.bytes }
        assertEquals(40L, rows["Trash"])
        assertEquals(100L, rows["Installer files"])
        assertEquals(null, rows["Фильмы"])
        assertEquals(500L, rows["Video"])
        assertEquals(50L, rows["Downloads"])
        assertEquals(10L, rows[OTHER_FILES])
        // Categories overlap: the video in Movies is in both.
        assertEquals(500L, a.bytes(CategoryKey.Std(Builtin.VIDEO)))
        assertEquals(300L, a.bytes(CategoryKey.Custom("c")))
        assertEquals(350L, a.bytes(CategoryKey.Std(Builtin.DOWNLOADS)))
        val dist = Analyzer.distribution(a.fileRows, appsBytes = 1000, used = 5000)
        assertEquals(5000L, dist.sumOf { it.bytes })
        assertEquals(5000L - 700 - 1000, dist.first { it.kind == DistKind.SYSTEM }.bytes)
    }

    @Test fun newestByTheTimeTheFileAppeared() {
        val files = listOf(
            FileEntry("/s/changed.jpg", 1, modified = 500), // unknown to the media library: the time of the change
            FileEntry("/s/copied.jpg", 1, modified = 10, added = 900), // an old photo copied today
            FileEntry("/s/old.jpg", 1, modified = 800, added = 100),
            FileEntry("/s/.trashed-1-gone.jpg", 1, modified = 1000),
        )
        assertEquals(listOf("copied.jpg", "changed.jpg", "old.jpg"), Analyzer.analyze(files, emptyList(), "/s/Download").newest.map { it.name })
    }

    @Test fun fileDateShowsTheYearOnlyWhenItIsNotThisOne() {
        val utc = java.util.TimeZone.getTimeZone("UTC")
        fun at(year: Int) = java.util.Calendar.getInstance(utc).apply { clear(); set(year, java.util.Calendar.DECEMBER, 15, 15, 34) }.timeInMillis
        assertEquals("15 декабря, 15:34", SizeFormat.fileDate(at(2026), at(2026), utc))
        assertEquals("15 декабря 2024", SizeFormat.fileDate(at(2024), at(2026), utc))
    }

    @Test fun leastUsedPutsNoDataFirstBigOnesOnTop() {
        val apps = listOf(
            AppInfo("a", "A", size = 10, cache = 0, lastUsed = 5_000),
            AppInfo("b", "B", size = 300, cache = 0, lastUsed = null),
            AppInfo("c", "C", size = 900, cache = 0, lastUsed = null),
            AppInfo("d", "D", size = 50, cache = 0, lastUsed = 1_000),
        )
        assertEquals(listOf("c", "b", "d", "a"), AppSort.UNUSED.sort(apps).map { it.pkg })
    }

    @Test fun unusedBySizeRareFirstThenBySize() {
        val now = System.currentTimeMillis()
        val day = 24L * 60 * 60 * 1000
        val apps = listOf(
            AppInfo("a", "A", size = 900, cache = 0, lastUsed = now - day), // used recently
            AppInfo("b", "B", size = 100, cache = 0, lastUsed = now - 30 * day), // rare
            AppInfo("c", "C", size = 500, cache = 0, lastUsed = null), // rare (no data)
            AppInfo("d", "D", size = 50, cache = 0, lastUsed = now - 2 * day), // used recently
        )
        assertEquals(listOf("c", "b", "a", "d"), AppSort.UNUSED_SIZE.sort(apps).map { it.pkg })
    }

    @Test fun englishSizes() {
        SizeFormat.english = true
        try {
            assertEquals("2.2 GB", SizeFormat.size(g(2.2)))
            assertEquals("0.86 %", SizeFormat.percent(g(2.2), 256 * gb))
        } finally {
            SizeFormat.english = false
        }
    }
}