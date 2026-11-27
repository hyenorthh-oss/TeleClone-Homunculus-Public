package com.teleclone.app.data.telegram

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * Central rate-limiter and short-lived cache for all TDLib read queries
 * (`GetChatHistory`, `SearchChatMessages`, `GetForumTopics`, `GetChats`).
 */
class ReadGuard(
    private val minIntervalMs: Long = DEFAULT_MIN_INTERVAL_MS,
    private val maxReadsPerMinute: Int = DEFAULT_MAX_READS_PER_MINUTE,
    private val cacheTtlMs: Long = DEFAULT_CACHE_TTL_MS,
    private val recoverySuccessThreshold: Int = DEFAULT_RECOVERY_READ_THRESHOLD,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val delayFn: suspend (Long) -> Unit = { delay(it) },
) {

    private data class CacheEntry<V>(
        val value: V,
        val expiresAtMs: Long,
    )

    private val pacingMutex = Mutex()
    private val recentReadTimestamps = ArrayDeque<Long>()

    @Volatile
    private var lastReadTimestampMs: Long = Long.MIN_VALUE

    @Volatile
    private var slowdownMultiplier: Double = 1.0

    @Volatile
    private var consecutiveCleanReads: Int = 0

    @Volatile
    private var chatsCache: CacheEntry<Any>? = null

    private val forumTopicsCache = ConcurrentHashMap<Long, CacheEntry<Any>>()

    fun currentSlowdownMultiplier(): Double = slowdownMultiplier

    fun currentConsecutiveCleanReads(): Int = consecutiveCleanReads

    suspend fun <R> executeRead(
        autoRetryFloodWait: Boolean = true,
        block: suspend () -> R,
    ): R {
        while (true) {
            awaitPacingWindow()
            try {
                val result = block()
                onCleanReadSuccess()
                return result
            } catch (e: CancellationException) {
                throw e
            } catch (e: TdLibException) {
                val floodSeconds = e.extractFloodWaitSeconds()
                if (floodSeconds != null) {
                    onReadFloodWait()
                    if (autoRetryFloodWait) {
                        val waitMs = ((floodSeconds + 1).coerceAtLeast(1)) * 1_000L
                        delayFn(waitMs)
                        continue
                    }
                }
                throw e
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun <R : Any> getOrLoadChats(
        forceRefresh: Boolean = false,
        loader: suspend () -> R,
    ): R {
        val now = nowMs()
        if (!forceRefresh) {
            val cached = chatsCache
            if (cached != null && now < cached.expiresAtMs) {
                return cached.value as R
            }
        }
        val loaded = executeRead { loader() }
        chatsCache = CacheEntry(value = loaded, expiresAtMs = nowMs() + cacheTtlMs)
        return loaded
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun <R : Any> getOrLoadForumTopics(
        chatId: Long,
        forceRefresh: Boolean = false,
        loader: suspend () -> R,
    ): R {
        val now = nowMs()
        if (!forceRefresh) {
            val cached = forumTopicsCache[chatId]
            if (cached != null && now < cached.expiresAtMs) {
                return cached.value as R
            }
        }
        val loaded = executeRead { loader() }
        forumTopicsCache[chatId] = CacheEntry(value = loaded, expiresAtMs = nowMs() + cacheTtlMs)
        return loaded
    }

    fun invalidateChatsCache() {
        chatsCache = null
    }

    fun invalidateTopicsCache(chatId: Long? = null) {
        if (chatId == null) {
            forumTopicsCache.clear()
        } else {
            forumTopicsCache.remove(chatId)
        }
    }

    fun invalidateAll() {
        chatsCache = null
        forumTopicsCache.clear()
    }

    private suspend fun awaitPacingWindow() {
        pacingMutex.withLock {
            // 1. Enforce adaptive minimum interval between any two reads
            val effectiveIntervalMs = (minIntervalMs * slowdownMultiplier).toLong().coerceAtLeast(0L)
            if (lastReadTimestampMs != Long.MIN_VALUE && effectiveIntervalMs > 0L) {
                val elapsed = nowMs() - lastReadTimestampMs
                val remainingInterval = effectiveIntervalMs - elapsed
                if (remainingInterval > 0L) {
                    delayFn(remainingInterval)
                }
            }

            // 2. Enforce sliding-window reads/minute ceiling
            val safeCap = maxReadsPerMinute.coerceAtLeast(1)
            while (true) {
                val now = nowMs()
                val windowStart = now - ONE_MINUTE_MS
                while (recentReadTimestamps.isNotEmpty() && recentReadTimestamps.first() <= windowStart) {
                    recentReadTimestamps.removeFirst()
                }
                if (recentReadTimestamps.size < safeCap) {
                    break
                }
                val oldest = recentReadTimestamps.first()
                val waitForWindowTurn = (oldest + ONE_MINUTE_MS - now).coerceAtLeast(1L)
                delayFn(waitForWindowTurn)
            }

            val stampedAt = nowMs()
            lastReadTimestampMs = stampedAt
            recentReadTimestamps.addLast(stampedAt)
        }
    }

    private fun onReadFloodWait() {
        slowdownMultiplier = (slowdownMultiplier * SLOWDOWN_STEP).coerceAtMost(MAX_SLOWDOWN_MULTIPLIER)
        consecutiveCleanReads = 0
    }

    private fun onCleanReadSuccess() {
        if (slowdownMultiplier <= 1.0) {
            consecutiveCleanReads = 0
            return
        }
        consecutiveCleanReads++
        if (consecutiveCleanReads >= recoverySuccessThreshold) {
            val reduced = slowdownMultiplier / SLOWDOWN_STEP
            slowdownMultiplier = if (reduced < 1.05) 1.0 else reduced
            consecutiveCleanReads = 0
        }
    }

    companion object {
        const val DEFAULT_MIN_INTERVAL_MS = 500L
        const val DEFAULT_MAX_READS_PER_MINUTE = 30
        const val DEFAULT_CACHE_TTL_MS = 10 * 60 * 1_000L
        const val DEFAULT_RECOVERY_READ_THRESHOLD = 40
        const val SLOWDOWN_STEP = 1.5
        const val MAX_SLOWDOWN_MULTIPLIER = 6.0
        private const val ONE_MINUTE_MS = 60_000L
    }
}
