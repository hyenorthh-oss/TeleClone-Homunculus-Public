package com.teleclone.app.data.telegram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RateMeterTest {

    @Test
    fun `computes sliding window msg per min, msg per hour, and ETA accurately`() {
        var now = 0L
        val meter = RateMeter(
            windowMs = 60_000L,
            minSpanMs = 10_000L,
            nowMs = { now },
        )

        assertEquals(0.0, meter.messagesPerMinute(), 0.001)
        assertNull(meter.estimatedRemainingSeconds(50))

        // Record 30 messages over 30 seconds -> 60 msg/min = 3600 msg/h
        meter.recordConfirmed(10, timestampMs = 0L)
        now = 15_000L
        meter.recordConfirmed(10, timestampMs = 15_000L)
        now = 30_000L
        meter.recordConfirmed(10, timestampMs = 30_000L)

        val snap = meter.snapshot(remainingItems = 60, now = 30_000L)
        assertEquals(60.0, snap.messagesPerMinute, 0.01)
        assertEquals(3600.0, snap.messagesPerHour, 0.5)
        assertEquals(60L, snap.etaSeconds)
        assertEquals("01m 00s", RateMeter.formatEta(snap.etaSeconds))

        // Slide past window: at 80_000ms (cutoff 20_000ms), samples at 0ms & 15_000ms expired -> only 10 at 30_000ms remain over 60s = 10 msg/min
        now = 80_000L
        val prunedSnap = meter.snapshot(remainingItems = 10, now = 80_000L)
        assertEquals(10.0, prunedSnap.messagesPerMinute, 0.01)
        assertEquals(60L, prunedSnap.etaSeconds)
    }

    @Test
    fun `formatEta handles null, negative, seconds, minutes and hours formatting with US locale`() {
        assertEquals("--", RateMeter.formatEta(null))
        assertEquals("--", RateMeter.formatEta(-5L))
        assertEquals("45s", RateMeter.formatEta(45L))
        assertEquals("05m 12s", RateMeter.formatEta(312L))
        assertEquals("2h 15m", RateMeter.formatEta(8100L))
    }
}
