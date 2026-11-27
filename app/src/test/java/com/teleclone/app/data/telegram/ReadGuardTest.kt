package com.teleclone.app.data.telegram

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReadGuardTest {

    @Test
    fun `enforces 500ms minimum interval and 30 reads per minute ceiling`() = runTest {
        var now = 10_000L
        val delays = mutableListOf<Long>()
        val guard = ReadGuard(
            minIntervalMs = 500L,
            maxReadsPerMinute = 30,
            nowMs = { now },
            delayFn = { ms ->
                delays.add(ms)
                now += ms
            },
        )

        repeat(31) {
            guard.executeRead { "ok" }
        }

        // First 30 reads spaced by 500ms = 29 * 500ms = 14,500ms; 31st read must wait until minute window rolls over!
        assertTrue(delays.contains(500L))
        val longWait = delays.last()
        assertTrue("Expected window rollover wait >= 40_000ms, got $longWait", longWait >= 40_000L)
    }

    @Test
    fun `adaptive slowdown scales 1_5x up to 6_0x on read FloodWait and recovers after 40 clean reads`() = runTest {
        var now = 0L
        val delays = mutableListOf<Long>()
        val guard = ReadGuard(
            minIntervalMs = 500L,
            maxReadsPerMinute = 1000,
            recoverySuccessThreshold = 40,
            nowMs = { now },
            delayFn = { ms ->
                delays.add(ms)
                now += ms
            },
        )

        // Trigger 5 FloodWaits -> 1.5 -> 2.25 -> 3.375 -> 5.0625 -> 6.0 (capped)
        repeat(5) {
            var thrown = false
            guard.executeRead {
                if (!thrown) {
                    thrown = true
                    throw TdLibException(429, "FLOOD_WAIT_1")
                }
                "ok"
            }
        }
        assertEquals(6.0, guard.currentSlowdownMultiplier(), 0.001)

        // Next read must respect 500 * 6.0 = 3000ms spacing
        delays.clear()
        guard.executeRead { "clean_1" }
        assertEquals(3000L, delays.first())

        // Execute 39 more clean reads (total 40 clean reads since last FloodWait) -> recovers 6.0 / 1.5 = 4.0
        repeat(39) {
            guard.executeRead { "clean" }
        }
        assertEquals(4.0, guard.currentSlowdownMultiplier(), 0.001)
    }

    @Test
    fun `short-lived 10-minute cache avoids duplicate chat and topic queries until expired or invalidated`() = runTest {
        var now = 1_000_000L
        var chatsLoads = 0
        var topicLoads = 0
        val guard = ReadGuard(
            minIntervalMs = 0L,
            cacheTtlMs = 600_000L,
            nowMs = { now },
            delayFn = { ms -> now += ms },
        )

        val c1 = guard.getOrLoadChats { ++chatsLoads; listOf("A", "B") }
        val c2 = guard.getOrLoadChats { ++chatsLoads; listOf("C") }
        assertEquals(listOf("A", "B"), c1)
        assertEquals(listOf("A", "B"), c2)
        assertEquals(1, chatsLoads)

        val t1 = guard.getOrLoadForumTopics(99L) { ++topicLoads; listOf("Topico 1") }
        val t2 = guard.getOrLoadForumTopics(99L) { ++topicLoads; listOf("Topico 2") }
        assertEquals(listOf("Topico 1"), t1)
        assertEquals(listOf("Topico 1"), t2)
        assertEquals(1, topicLoads)

        // Advance past 10-minute TTL
        now += 600_001L
        val c3 = guard.getOrLoadChats { ++chatsLoads; listOf("D") }
        assertEquals(listOf("D"), c3)
        assertEquals(2, chatsLoads)

        // Manual invalidation forces fresh fetch
        guard.invalidateAll()
        val t3 = guard.getOrLoadForumTopics(99L) { ++topicLoads; listOf("Topico 3") }
        assertEquals(listOf("Topico 3"), t3)
        assertEquals(2, topicLoads)
    }
}
