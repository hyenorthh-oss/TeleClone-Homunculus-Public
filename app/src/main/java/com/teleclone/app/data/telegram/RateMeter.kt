package com.teleclone.app.data.telegram

import kotlin.math.roundToLong

data class RateSnapshot(
    val messagesPerMinute: Double,
    val messagesPerHour: Double,
    val etaSeconds: Long?,
)

/**
 * Sliding-window telemetry meter computing real-time msg/min, msg/h, and ETA.
 */
class RateMeter(
    private val windowMs: Long = DEFAULT_WINDOW_MS,
    private val minSpanMs: Long = DEFAULT_MIN_SPAN_MS,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) {
    private data class Sample(val timestampMs: Long, val count: Int)

    private val lock = Any()
    private val samples = ArrayDeque<Sample>()
    private var firstRecordedMs: Long? = null

    fun reset() {
        synchronized(lock) {
            samples.clear()
            firstRecordedMs = null
        }
    }

    fun recordConfirmed(count: Int, timestampMs: Long = nowMs()) {
        if (count <= 0) return
        synchronized(lock) {
            if (firstRecordedMs == null) {
                firstRecordedMs = timestampMs
            }
            samples.addLast(Sample(timestampMs, count))
            pruneLocked(timestampMs)
        }
    }

    fun snapshot(remainingItems: Int, now: Long = nowMs()): RateSnapshot {
        val ratePerMin = messagesPerMinute(now)
        val ratePerHour = ratePerMin * 60.0
        val eta = if (ratePerMin > 0.0 && remainingItems > 0) {
            (remainingItems / (ratePerMin / 60.0)).roundToLong().coerceAtLeast(1L)
        } else {
            null
        }
        return RateSnapshot(
            messagesPerMinute = ratePerMin,
            messagesPerHour = ratePerHour,
            etaSeconds = eta,
        )
    }

    fun messagesPerMinute(now: Long = nowMs()): Double {
        synchronized(lock) {
            pruneLocked(now)
            if (samples.isEmpty()) return 0.0
            val total = samples.sumOf { it.count }
            if (total <= 0) return 0.0
            val start = firstRecordedMs ?: samples.first().timestampMs
            val spanMs = (now - start).coerceIn(minSpanMs, windowMs)
            return total * (60_000.0 / spanMs.toDouble())
        }
    }

    fun messagesPerHour(now: Long = nowMs()): Double = messagesPerMinute(now) * 60.0

    fun estimatedRemainingSeconds(remainingItems: Int, now: Long = nowMs()): Long? {
        return snapshot(remainingItems, now).etaSeconds
    }

    private fun pruneLocked(now: Long) {
        val cutoff = now - windowMs
        while (samples.isNotEmpty() && samples.first().timestampMs < cutoff) {
            samples.removeFirst()
        }
    }

    companion object {
        const val DEFAULT_WINDOW_MS = 120_000L
        const val DEFAULT_MIN_SPAN_MS = 5_000L

        fun formatEta(seconds: Long?): String {
            if (seconds == null || seconds < 0L) return "--"
            val hrs = seconds / 3600L
            val mins = (seconds % 3600L) / 60L
            val secs = seconds % 60L
            return when {
                hrs > 0L -> String.format(java.util.Locale.US, "%dh %02dm", hrs, mins)
                mins > 0L -> String.format(java.util.Locale.US, "%02dm %02ds", mins, secs)
                else -> String.format(java.util.Locale.US, "%02ds", secs)
            }
        }
    }
}
