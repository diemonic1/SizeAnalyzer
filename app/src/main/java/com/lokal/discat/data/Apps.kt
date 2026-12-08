package com.lokal.discat.data

import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager

/**
 * An installed app (task, part 3). [size]: the app with its data (cache included), as the system's app page shows
 * "Всего". [lastUsed]: the last time it was on the screen, or null when the system doesn't know (long unused).
 */
data class AppInfo(val pkg: String, val label: String, val size: Long, val cache: Long, val lastUsed: Long?)

/** The apps page's sorts (task, part 3); [title] is the English phrase, shown through t(). */
enum class AppSort(val title: String) {
    NAME("By name"),
    SIZE("By size"),
    CACHE("By cache"),
    UNUSED("Least used"),
    /** Unused for more than 14 days first, then the rest; big first inside both groups. */
    UNUSED_SIZE("Unused by size");

    fun sort(list: List<AppInfo>): List<AppInfo> = when (this) {
        NAME -> list.sortedBy { it.label.lowercase() }
        SIZE -> list.sortedByDescending { it.size }
        CACHE -> list.sortedByDescending { it.cache }
        // The longest unused first. "No data" (null) counts as the longest and comes first; inside that group the
        // big ones go first (the user's decision, 2026-11-29).
        UNUSED -> list.sortedWith(
            compareBy<AppInfo> { if (it.lastUsed == null) 0 else 1 }
                .thenByDescending { if (it.lastUsed == null) it.size else 0L }
                .thenBy { it.lastUsed ?: 0L }
                .thenBy { it.label.lowercase() },
        )
        UNUSED_SIZE -> {
            val now = System.currentTimeMillis()
            list.sortedWith(compareBy<AppInfo> { if (AppStats.isRare(it, now)) 0 else 1 }.thenByDescending { it.size }.thenBy { it.label.lowercase() })
        }
    }
}

object AppStats {
    /** "Редко используемые": not opened for more than this many days. */
    const val RARE_DAYS = 14
    private const val DAY = 24L * 60 * 60 * 1000

    fun isRare(app: AppInfo, now: Long = System.currentTimeMillis()): Boolean =
        app.lastUsed == null || now - app.lastUsed > RARE_DAYS * DAY

    /** Whole days since the last launch, or null when unknown. */
    fun daysUnused(app: AppInfo, now: Long = System.currentTimeMillis()): Long? = app.lastUsed?.let { (now - it).coerceAtLeast(0) / DAY }

    /** Timestamps before 2010 are the system's "never" on some phones. */
    private const val MIN_REAL_TIME = 1_262_304_000_000L

    /** Third-party apps (those the user installed and can remove), without this one. Needs "usage access". */
    fun load(context: Context): List<AppInfo> {
        val pm = context.packageManager
        val apps: List<ApplicationInfo> = if (Build.VERSION.SDK_INT >= 33) pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        else @Suppress("DEPRECATION") pm.getInstalledApplications(0)
        val own = context.packageName
        val ssm = context.getSystemService(StorageStatsManager::class.java)
        val now = System.currentTimeMillis()
        // Every interval is asked on its own and the latest time wins: queryAndAggregateUsageStats over two years
        // gave 1970 for apps used three weeks ago (the yearly bucket has no time; Samsung S24, Android 17).
        val usage = HashMap<String, Long>()
        runCatching {
            val usm = context.getSystemService(UsageStatsManager::class.java)
            for (interval in intArrayOf(UsageStatsManager.INTERVAL_DAILY, UsageStatsManager.INTERVAL_WEEKLY, UsageStatsManager.INTERVAL_MONTHLY, UsageStatsManager.INTERVAL_YEARLY)) {
                usm.queryUsageStats(interval, now - 2 * 365 * DAY, now)?.forEach { s ->
                    val t = s.lastTimeUsed
                    if (t > MIN_REAL_TIME && t > (usage[s.packageName] ?: 0L)) usage[s.packageName] = t
                }
            }
        }
        val user = Process.myUserHandle()
        return apps.filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 && it.packageName != own }.map { ai ->
            val stats = runCatching { ssm.queryStatsForPackage(ai.storageUuid ?: StorageManager.UUID_DEFAULT, ai.packageName, user) }.getOrNull()
            AppInfo(
                pkg = ai.packageName,
                label = runCatching { pm.getApplicationLabel(ai).toString() }.getOrDefault(ai.packageName),
                size = stats?.let { it.appBytes + it.dataBytes } ?: 0L,
                cache = stats?.cacheBytes ?: 0L,
                lastUsed = usage[ai.packageName],
            )
        }
    }

    fun isInstalled(context: Context, pkg: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= 33) context.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
        else @Suppress("DEPRECATION") context.packageManager.getPackageInfo(pkg, 0)
        true
    }.getOrDefault(false)
}
