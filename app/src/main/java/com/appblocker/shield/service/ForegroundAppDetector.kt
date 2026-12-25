package com.appblocker.shield.service

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build

/**
 * Backup foreground app detector powered by UsageStatsManager.
 * Keeps blocking working even when aggressive OEM battery managers (like Infinix XOS)
 * temporarily pause AccessibilityService events in the background.
 */
class ForegroundAppDetector {

    @Volatile
    private var lastForegroundPackage: String? = null

    fun getForegroundPackage(context: Context): String? {
        val usageStatsManager =
            context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return lastForegroundPackage

        val endTime = System.currentTimeMillis()
        val windowMs = if (lastForegroundPackage == null) COLD_START_WINDOW_MS else QUERY_WINDOW_MS
        val startTime = endTime - windowMs
        val events = runCatching {
            usageStatsManager.queryEvents(startTime, endTime)
        }.getOrNull() ?: return lastForegroundPackage

        val collected = mutableListOf<Pair<Int, String>>()
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            collected.add(event.eventType to pkg)
        }

        val resolved = resolveLatestForegroundPackage(collected, lastForegroundPackage)
        lastForegroundPackage = resolved
        return resolved
    }

    fun reset() {
        lastForegroundPackage = null
    }

    companion object {
        private const val QUERY_WINDOW_MS = 10_000L
        private const val COLD_START_WINDOW_MS = 15 * 60 * 1000L

        const val EVENT_MOVE_TO_FOREGROUND_LEGACY = 1 // UsageEvents.Event.MOVE_TO_FOREGROUND
        const val EVENT_ACTIVITY_RESUMED = 1 // UsageEvents.Event.ACTIVITY_RESUMED (same int value 1)

        /**
         * Pure function for unit tests: picks the latest resumed/foreground package from
         * chronological UsageEvents pairs, falling back to [previous] if none occurred.
         */
        internal fun resolveLatestForegroundPackage(
            events: List<Pair<Int, String>>,
            previous: String?
        ): String? {
            var latest = previous
            val targetEventType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                EVENT_ACTIVITY_RESUMED
            } else {
                EVENT_MOVE_TO_FOREGROUND_LEGACY
            }
            for ((eventType, pkg) in events) {
                if (eventType == targetEventType && pkg.isNotBlank()) {
                    latest = pkg
                }
            }
            return latest
        }
    }
}
