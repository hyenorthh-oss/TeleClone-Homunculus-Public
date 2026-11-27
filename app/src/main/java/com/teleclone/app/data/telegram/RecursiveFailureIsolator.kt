package com.teleclone.app.data.telegram

import kotlinx.coroutines.CancellationException

/**
 * Isolates non-FloodWait batch/album failures recursively:
 * 1. Sends the full batch (`N` items).
 * 2. On non-FloodWait / non-restricted failure with `N > 1`, splits into original groups/albums (`mediaAlbumId`).
 * 3. If a single album (`size > 1`) fails, breaks the album into individual media items (`size == 1`)
 *    so only the corrupted/blocked item is marked failed while healthy items still succeed.
 */
object RecursiveFailureIsolator {

    suspend fun <T> dispatchWithIsolation(
        items: List<CloneableMessage<T>>,
        sendCall: suspend (List<CloneableMessage<T>>) -> List<DispatchedItemHandle>,
    ): List<DispatchedItemHandle> {
        if (items.isEmpty()) return emptyList()

        return try {
            sendCall(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: TdLibException) {
            if (e.extractFloodWaitSeconds() != null || CloneReliabilityExecutor.isForwardsRestrictedError(e)) {
                throw e
            }
            handleFailure(items, e, sendCall)
        } catch (e: Exception) {
            handleFailure(items, e, sendCall)
        }
    }

    private suspend fun <T> handleFailure(
        items: List<CloneableMessage<T>>,
        error: Exception,
        sendCall: suspend (List<CloneableMessage<T>>) -> List<DispatchedItemHandle>,
    ): List<DispatchedItemHandle> {
        if (items.size <= 1) {
            val code = (error as? TdLibException)?.code ?: 400
            val message = error.message ?: "Falha no item isolado"
            return listOf(
                DispatchedItemHandle(
                    sourceMessageId = items.first().id,
                    targetMessageId = 0L,
                    sendingState = DispatchedSendingState.Failed(code, message),
                )
            )
        }

        val groups = groupIntoOriginalUnits(items)
        if (groups.size > 1) {
            val aggregated = ArrayList<DispatchedItemHandle>(items.size)
            for (group in groups) {
                aggregated.addAll(dispatchWithIsolation(group, sendCall))
            }
            return aggregated
        }

        // Single album of N > 1 items failed: break album into individual items
        val aggregated = ArrayList<DispatchedItemHandle>(items.size)
        for (single in items) {
            aggregated.addAll(dispatchWithIsolation(listOf(single), sendCall))
        }
        return aggregated
    }

    internal fun <T> groupIntoOriginalUnits(
        items: List<CloneableMessage<T>>,
    ): List<List<CloneableMessage<T>>> {
        if (items.isEmpty()) return emptyList()
        val groups = mutableListOf<List<CloneableMessage<T>>>()
        var idx = 0
        while (idx < items.size) {
            val first = items[idx]
            if (first.mediaAlbumId != 0L) {
                val albumId = first.mediaAlbumId
                val threadId = first.targetThreadId
                val albumGroup = mutableListOf<CloneableMessage<T>>()
                while (idx < items.size &&
                    items[idx].mediaAlbumId == albumId &&
                    items[idx].targetThreadId == threadId
                ) {
                    albumGroup.add(items[idx])
                    idx++
                }
                groups.add(albumGroup)
            } else {
                groups.add(listOf(first))
                idx++
            }
        }
        return groups
    }
}
