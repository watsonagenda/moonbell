package io.github.watsonagenda.moonbell.data

import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.PowerManager
import android.os.Process
import java.time.ZoneId
import java.time.ZonedDateTime

data class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: Drawable,
    val usageTodayMs: Long,
)

/**
 * All usage-awareness reads stay on-device. The app asks for Android's
 * "usage access" (AppOps) and only reads the foreground package + daily totals.
 */
object UsageMonitor {

    /**
     * How far before a range start (or the current moment) usage events are
     * read, so a session that began earlier is still reconstructed correctly.
     */
    private const val SESSION_LOOKBACK_MS = 12L * 60L * 60L * 1000L

    fun hasUsageAccess(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        @Suppress("DEPRECATION")
        val mode = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun isScreenUnlocked(context: Context): Boolean {
        val power = context.getSystemService(PowerManager::class.java)
        if (power == null || !power.isInteractive) return false
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        return keyguard?.isKeyguardLocked != true
    }

    /**
     * The package actually in the foreground right now, or null.
     *
     * Rebuilt from resume/pause events rather than "the last resume seen in a
     * few minutes": the last resume wins until that same package pauses, and
     * the scan reaches back twelve hours, so a long uninterrupted session —
     * exactly the case the evening nudges exist for — is still detected when
     * no resume event happened recently.
     */
    fun foregroundPackage(context: Context): String? {
        // A dark screen has no app in front; skipping the event scan keeps the
        // daytime chain cheap whenever the phone sits in a pocket. The scan
        // itself reaches back hours, so it is the pricey part of a check.
        val power = context.getSystemService(PowerManager::class.java)
        if (power != null && !power.isInteractive) return null
        val usageStats = context.getSystemService(UsageStatsManager::class.java) ?: return null
        val end = System.currentTimeMillis()
        val events = usageStats.queryEvents(end - SESSION_LOOKBACK_MS, end) ?: return null
        var current: String? = null
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val resumed = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                (Build.VERSION.SDK_INT >= 29 && event.eventType == UsageEvents.Event.ACTIVITY_RESUMED)
            val paused = event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND ||
                (Build.VERSION.SDK_INT >= 29 && event.eventType == UsageEvents.Event.ACTIVITY_PAUSED)
            if (resumed) {
                current = event.packageName
            } else if (paused && event.packageName == current) {
                current = null
            }
        }
        return current
    }

    fun todayUsageByPackage(context: Context): Map<String, Long> {
        val usageStats = context.getSystemService(UsageStatsManager::class.java) ?: return emptyMap()
        val zone = ZoneId.systemDefault()
        val start = ZonedDateTime.now().toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
        val end = System.currentTimeMillis()
        val stats = usageStats.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
            ?: return emptyMap()
        return stats.associate { it.packageName to it.totalTimeInForeground }
    }

    /**
     * Foreground time per package from [startMs] to now, reconstructed from
     * usage events so the total is clipped to the range. queryUsageStats()
     * rounds up to whole daily buckets — a window that starts at 22:30 would
     * otherwise count all of the previous day after midnight — so the pull-back
     * gate uses this instead. Events are read from [SESSION_LOOKBACK_MS] before
     * [startMs] so a session already running when the range began is counted
     * from the range start rather than dropped.
     */
    fun usageBetween(context: Context, startMs: Long): Map<String, Long> {
        val usageStats = context.getSystemService(UsageStatsManager::class.java) ?: return emptyMap()
        val end = System.currentTimeMillis()
        if (startMs >= end) return emptyMap()
        val events = usageStats.queryEvents(startMs - SESSION_LOOKBACK_MS, end) ?: return emptyMap()
        val totals = mutableMapOf<String, Long>()
        val event = UsageEvents.Event()
        var current: String? = null
        var since = startMs
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            // Events before the range only establish who was in front; their
            // timestamps are clamped so no time outside the range is credited.
            val at = event.timeStamp.coerceAtLeast(startMs)
            val resumed = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                (Build.VERSION.SDK_INT >= 29 && event.eventType == UsageEvents.Event.ACTIVITY_RESUMED)
            val paused = event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND ||
                (Build.VERSION.SDK_INT >= 29 && event.eventType == UsageEvents.Event.ACTIVITY_PAUSED)
            if (resumed) {
                current?.let { if (at > since) totals[it] = (totals[it] ?: 0L) + (at - since) }
                current = event.packageName
                since = at
            } else if (paused && event.packageName == current) {
                if (at > since) {
                    totals[event.packageName] =
                        (totals[event.packageName] ?: 0L) + (at - since)
                }
                current = null
            }
        }
        current?.let { if (end > since) totals[it] = (totals[it] ?: 0L) + (end - since) }
        return totals
    }

    fun appLabel(context: Context, packageName: String): String = try {
        val pm = context.packageManager
        val info = pm.getApplicationInfo(packageName, 0)
        pm.getApplicationLabel(info).toString()
    } catch (_: Exception) {
        packageName
    }

    fun launchableApps(context: Context): List<InstalledApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, 0)
        val usage = todayUsageByPackage(context)
        return resolved.asSequence()
            .mapNotNull { it.activityInfo?.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName }
            .mapNotNull { info ->
                try {
                    InstalledApp(
                        packageName = info.packageName,
                        label = pm.getApplicationLabel(info).toString(),
                        icon = pm.getApplicationIcon(info),
                        usageTodayMs = usage[info.packageName] ?: 0L,
                    )
                } catch (_: Exception) {
                    null
                }
            }
            .sortedWith(compareByDescending<InstalledApp> { it.usageTodayMs }.thenBy { it.label.lowercase() })
            .toList()
    }
}
