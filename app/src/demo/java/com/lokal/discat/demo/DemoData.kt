package com.lokal.discat.demo

import androidx.compose.ui.graphics.vector.ImageVector
import com.lokal.discat.data.AppInfo
import com.lokal.discat.data.CatSize
import com.lokal.discat.data.DupGroup
import com.lokal.discat.data.DupReport
import com.lokal.discat.data.FileEntry
import com.lokal.discat.data.History
import com.lokal.discat.data.Prefs
import com.lokal.discat.data.SizeFormat.GB
import com.lokal.discat.data.SizeFormat.MB
import com.lokal.discat.data.StorageNumbers
import com.lokal.discat.data.Store
import com.lokal.discat.ui.Lucide
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

/** The invented phone of the README screenshots: files, apps, duplicates and history. Nothing here is real. */
object DemoData {
    const val ROOT = "/storage/emulated/0"
    const val TRAVEL = "$ROOT/Pictures/Travel"
    private const val HOUR = 3_600_000L
    private const val DAY = 24 * HOUR

    private val now = System.currentTimeMillis()
    /** Always the same numbers, so new screenshots differ only where the app does. */
    private val random = Random(7)
    private val files = ArrayList<FileEntry>()

    /** The picture of a file's preview: files with the same number look the same (duplicates). */
    val looks = HashMap<String, Int>()

    class DemoApp(val name: String, val icon: ImageVector, val hue: Float, val gb: Double, val cacheMb: Int, val daysAgo: Int?) {
        val pkg = "demo." + name.lowercase().filter { it.isLetterOrDigit() }
    }

    val apps = listOf(
        DemoApp("Realm of Embers", Lucide.Shield, 12f, 14.62, 318, 3),
        DemoApp("Skyline Racer", Lucide.Gauge, 212f, 9.84, 142, 41),
        DemoApp("Tunewave", Lucide.Music, 268f, 7.31, 2_870, 0),
        DemoApp("Clipline", Lucide.Clapperboard, 340f, 5.92, 3_640, 0),
        DemoApp("Star Courier", Lucide.Play, 232f, 4.75, 96, 63),
        DemoApp("Photo Attic", Lucide.Image, 176f, 3.48, 1_210, 1),
        DemoApp("Trail Buddy", Lucide.Sun, 140f, 2.96, 486, 9),
        DemoApp("Wander Maps", Lucide.Link2, 158f, 2.71, 742, 2),
        DemoApp("Pixel Quest", Lucide.LayoutGrid, 288f, 2.18, 64, 118),
        DemoApp("Chatterbox", Lucide.Bell, 200f, 1.94, 911, 0),
        DemoApp("Lingo Leaf", Lucide.Languages, 100f, 1.37, 128, 27),
        DemoApp("Aurora Weather", Lucide.Sun, 38f, 0.41, 87, 0),
        DemoApp("Pocket Chef", Lucide.Tag, 24f, 0.88, 203, 5),
        DemoApp("Sketch Garden", Lucide.Palette, 318f, 1.12, 54, 76),
        DemoApp("Paper Trail", Lucide.FileText, 48f, 0.67, 39, 1),
        DemoApp("Blossom Shop", Lucide.Package, 330f, 0.52, 274, 16),
        DemoApp("Night Owl Radio", Lucide.Volume2, 250f, 0.34, 158, 4),
        DemoApp("Budget Bee", Lucide.ChartPie, 52f, 0.29, 21, 0),
        DemoApp("Tiny Vault", Lucide.HardDrive, 188f, 0.23, 12, null),
        DemoApp("Focus Timer", Lucide.Clock, 4f, 0.16, 8, 2),
    )

    private fun add(path: String, size: Long, age: Long, look: Int? = null): FileEntry {
        val full = "$ROOT/$path"
        look?.let { looks[full] = it }
        return FileEntry(full, size, now - age).also { files += it }
    }

    private fun gb(v: Double) = (v * GB).toLong()
    private fun mb(v: Double) = (v * MB).toLong()

    private fun photoName(age: Long, n: Int = 0): String {
        val c = Calendar.getInstance().apply { timeInMillis = now - age }
        return String.format(Locale.US, "IMG_%tY%<tm%<td_%<tH%<tM%02d.jpg", c, n)
    }

    private fun media() {
        add("Movies/Northern Lights 4K.mkv", gb(6.84), 34 * DAY)
        add("Movies/The Lighthouse Keeper.mkv", gb(4.37), 80 * DAY)
        add("Movies/Paper Boats.mp4", gb(2.92), 52 * DAY)
        add("DCIM/Camera/Road trip, day 3.mp4", gb(3.61), 19 * DAY)
        add("DCIM/Camera/Birthday.mp4", gb(2.15), 46 * DAY)
        for (i in 0 until 46) add("DCIM/Camera/VID_%04d.mp4".format(i + 210), mb(random.nextDouble(90.0, 760.0)), random.nextLong(3 * DAY, 400 * DAY))
        for (i in 0 until 2_600) add("DCIM/Camera/" + photoName(random.nextLong(2 * DAY, 700 * DAY), i % 60).replace(".jpg", "_$i.jpg"), mb(random.nextDouble(1.8, 6.4)), random.nextLong(2 * DAY, 700 * DAY))
        for (i in 0 until 240) add("DCIM/Screenshots/Screenshot_%03d.png".format(i), mb(random.nextDouble(0.4, 2.6)), random.nextLong(2 * DAY, 300 * DAY))
        for ((album, n) in listOf("Quiet Harbor" to 12, "Paper Moons" to 10, "Neon Orchard" to 14, "Slow Rivers" to 9, "Glass Mountains" to 11, "Letters Home" to 13)) {
            for (i in 1..n) add("Music/$album/%02d. Track.flac".format(i), mb(random.nextDouble(24.0, 46.0)), 200 * DAY, album.hashCode())
        }
        for (i in 1..220) add("Music/Mixes/Mix %03d.mp3".format(i), mb(random.nextDouble(7.0, 14.0)), 260 * DAY)
        for (i in 1..28) add("Documents/Manuals/Manual %02d.pdf".format(i), mb(random.nextDouble(4.0, 60.0)), 120 * DAY)
        for (i in 1..34) add("Comics/Moonlight Patrol/Issue %02d.cbz".format(i), mb(random.nextDouble(38.0, 92.0)), 90 * DAY)
    }

    /** The own category "Travel": a folder with subfolders and files beside them. */
    private fun travel() {
        for ((place, n) in listOf("Iceland 2026" to 412, "Lisbon" to 268, "Norway fjords" to 341, "Kyoto in autumn" to 296, "Alps" to 174, "Weekend by the lake" to 63)) {
            for (i in 1..n) add("Pictures/Travel/$place/DSC_%04d.jpg".format(i), mb(random.nextDouble(6.0, 13.5)), 150 * DAY)
        }
        add("Pictures/Travel/Aerial view of the glacier.mp4", gb(1.86), 151 * DAY, 41)
        add("Pictures/Travel/Fjord panorama.tif", mb(684.0), 160 * DAY, 57)
        add("Pictures/Travel/Sunset timelapse.mp4", mb(512.0), 149 * DAY, 23)
        add("Pictures/Travel/Harbor at dawn.jpg", mb(24.6), 152 * DAY, 88)
        add("Pictures/Travel/Route map.pdf", mb(18.2), 170 * DAY)
        add("Pictures/Travel/Old town.jpg", mb(11.9), 152 * DAY, 64)
    }

    private fun downloads() {
        add("Download/Skyline Racer 4.2.xapk", gb(1.48), 43 * DAY)
        add("Download/Photo Attic 7.1.apk", mb(148.0), 30 * DAY)
        add("Download/Pocket Chef 3.0.apk", mb(86.4), 61 * DAY)
        add("Download/Camera backup.zip", gb(3.24), 74 * DAY)
        add("Download/Offline maps.zip", gb(1.07), 58 * DAY)
        // The newest files of the phone.
        add("DCIM/Camera/" + photoName(2 * HOUR), mb(4.8), 2 * HOUR, 23)
        add("DCIM/Camera/" + photoName(3 * HOUR), mb(5.3), 3 * HOUR, 88)
        add("Download/Concert ticket.pdf", mb(1.2), 9 * HOUR)
        add("Music/Paper Moons/11. Afterglow.flac", mb(31.7), 27 * HOUR, "Paper Moons".hashCode())
        add("Movies/Picnic.mp4", mb(386.0), 31 * HOUR, 64)
        for (i in 1..37) add("Android/.Trash/com.demo.gallery/$i/storage/emulated/0/DCIM/Camera/Old_%02d.mp4".format(i), mb(random.nextDouble(20.0, 90.0)), 12 * DAY)
    }

    private fun duplicates(): DupReport {
        val groups = ArrayList<DupGroup>()
        fun exact(look: Int, size: Long, vararg paths: String) {
            groups += DupGroup(paths.mapIndexed { i, p -> add(p, size, (60L - i) * DAY, look) }, 100, exact = true)
        }
        fun similar(similarity: Int, look: Int, names: List<String>, sizes: List<Double>) {
            groups += DupGroup(names.mapIndexed { i, p -> add(p, mb(sizes[i]), 20 * DAY + i * 2_000L, look) }, similarity, exact = false)
        }
        exact(31, gb(1.34), "DCIM/Camera/First snow.mp4", "Download/First snow (1).mp4")
        exact(72, mb(418.0), "Movies/School play.mp4", "Documents/For grandma/School play.mp4", "Download/School play.mp4")
        exact(5, mb(52.6), "Documents/Camera manual.pdf", "Download/Camera manual.pdf")
        similar(97, 41, listOf("DCIM/Camera/Waterfall_1.jpg", "DCIM/Camera/Waterfall_2.jpg", "DCIM/Camera/Waterfall_3.jpg"), listOf(6.4, 6.1, 5.9))
        similar(95, 57, listOf("DCIM/Camera/Mountain hut.jpg", "Pictures/Edited/Mountain hut.jpg"), listOf(7.2, 3.1))
        similar(92, 90, listOf("DCIM/Camera/Evening_1.jpg", "DCIM/Camera/Evening_2.jpg"), listOf(5.7, 5.2))
        return DupReport(groups)
    }

    private fun at(daysAgo: Int, hour: Int, minute: Int): Long = Calendar.getInstance().apply {
        timeInMillis = now
        add(Calendar.DAY_OF_YEAR, -daysAgo)
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
    }.timeInMillis

    /** Fills the app; called once, before the first page. */
    fun show() {
        Prefs.saveLanguage("en")
        if (Prefs.customs.isEmpty()) {
            Prefs.addByFolder("Travel", TRAVEL)
            Prefs.addByExtensions("Comics", listOf("cbz", "cbr"))
        }
        media()
        travel()
        downloads()
        val dups = duplicates()
        val infos = apps.map { a -> AppInfo(a.pkg, a.name, gb(a.gb), a.cacheMb * MB, a.daysAgo?.let { now - it * DAY - HOUR }) }
        val total = 256 * GB
        Store.showInvented(StorageNumbers(total, gb(47.36)), files, infos, dups)
        // Older records: the phone was filling up, then it was cleaned.
        val sizes = Store.categorySizes().orEmpty()
        fun past(video: Double, other: Double) = sizes.map { c -> CatSize(c.key, c.name, (c.bytes * if (c.key == "VIDEO" || c.key == "TRASH") video else other).toLong()) }
        History.record(StorageNumbers(total, gb(19.08)), past(1.5, 0.97), at(23, 18, 2))
        History.record(StorageNumbers(total, gb(8.71)), past(1.8, 0.99), at(6, 21, 14))
        History.record(StorageNumbers(total, gb(47.36)), sizes, at(0, 9, 38))
    }
}
