package com.teleclone.app.data.telegram

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

data class PreparedBatchBlock<T>(
    val blockIndex: Int,
    val protectedIds: Set<Long>,
)

/**
 * Prepares and validates the next batch block on [ioDispatcher] in parallel
 * while the engine awaits the anti-ban jitter interval, avoiding read latency
 * between blocks without accelerating send cadence.
 */
class BatchPrefetcher<T>(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    fun launchPrefetch(
        scope: CoroutineScope,
        blockIndex: Int,
        block: CloneBlock<T>,
        sourceChatId: Long,
        sourceChatProtected: Boolean,
        gateway: CloneExecutionGateway<T>,
    ): Deferred<PreparedBatchBlock<T>> {
        return scope.async(ioDispatcher) {
            val allItems = block.tdLibCalls.flatMap { it.items }
            val protectedIds = LinkedHashSet<Long>()

            if (sourceChatProtected) {
                allItems.forEach { protectedIds.add(it.id) }
            } else {
                for (msg in allItems) {
                    currentCoroutineContext().ensureActive()
                    val canFwd = runCatching {
                        gateway.canForwardMessage(sourceChatId, msg)
                    }.getOrDefault(msg.canBeForwarded)
                    if (!canFwd) {
                        protectedIds.add(msg.id)
                    }
                }
                val protectedAlbums = allItems
                    .filter { protectedIds.contains(it.id) && it.mediaAlbumId != 0L }
                    .map { it.mediaAlbumId }
                    .toSet()
                if (protectedAlbums.isNotEmpty()) {
                    allItems
                        .filter { protectedAlbums.contains(it.mediaAlbumId) }
                        .forEach { protectedIds.add(it.id) }
                }
            }

            PreparedBatchBlock(
                blockIndex = blockIndex,
                protectedIds = protectedIds,
            )
        }
    }
}
