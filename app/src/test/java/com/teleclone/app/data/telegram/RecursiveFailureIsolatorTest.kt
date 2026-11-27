package com.teleclone.app.data.telegram

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecursiveFailureIsolatorTest {

    private fun item(id: Long, albumId: Long = 0L) = CloneableMessage(
        id = id,
        mediaAlbumId = albumId,
        canBeSaved = true,
        type = CloneMessageType.PHOTO,
        payload = id,
    )

    @Test
    fun `batch failure splits into original groups and breaks failing album to isolate single bad item`() = runTest {
        // Items: 1 (single), [2, 3, 4] (album 99, where item 3 is corrupted), 5 (single)
        val batch = listOf(
            item(1L),
            item(2L, albumId = 99L),
            item(3L, albumId = 99L),
            item(4L, albumId = 99L),
            item(5L),
        )
        val callShapes = mutableListOf<List<Long>>()

        val handles = RecursiveFailureIsolator.dispatchWithIsolation(batch) { slice ->
            callShapes.add(slice.map { it.id })
            if (slice.any { it.id == 3L }) {
                throw TdLibException(400, "MEDIA_EMPTY")
            }
            slice.map { DispatchedItemHandle(it.id, 1000L + it.id, DispatchedSendingState.Confirmed) }
        }

        // First call: full batch [1,2,3,4,5] -> fails
        // Level 1 (groups): [1] ok, [2,3,4] fails, [5] ok
        // Level 2 (album broken into singles): [2] ok, [3] isolated fail, [4] ok
        assertEquals(
            listOf(
                listOf(1L, 2L, 3L, 4L, 5L),
                listOf(1L),
                listOf(2L, 3L, 4L),
                listOf(2L),
                listOf(3L),
                listOf(4L),
                listOf(5L),
            ),
            callShapes,
        )

        val byId = handles.associateBy { it.sourceMessageId }
        assertEquals(DispatchedSendingState.Confirmed, byId[1L]?.sendingState)
        assertEquals(DispatchedSendingState.Confirmed, byId[2L]?.sendingState)
        assertTrue(byId[3L]?.sendingState is DispatchedSendingState.Failed)
        assertEquals(DispatchedSendingState.Confirmed, byId[4L]?.sendingState)
        assertEquals(DispatchedSendingState.Confirmed, byId[5L]?.sendingState)
    }

    @Test
    fun `FloodWait and CHAT_FORWARDS_RESTRICTED propagate without splitting batch`() = runTest {
        val batch = listOf(item(1L), item(2L))
        var calls = 0

        try {
            RecursiveFailureIsolator.dispatchWithIsolation(batch) {
                calls++
                throw TdLibException(429, "FLOOD_WAIT_12")
            }
            fail("Expected FloodWait to propagate")
        } catch (e: TdLibException) {
            assertEquals(12, e.extractFloodWaitSeconds())
            assertEquals(1, calls)
        }

        calls = 0
        try {
            RecursiveFailureIsolator.dispatchWithIsolation(batch) {
                calls++
                throw TdLibException(400, "CHAT_FORWARDS_RESTRICTED")
            }
            fail("Expected CHAT_FORWARDS_RESTRICTED to propagate")
        } catch (e: TdLibException) {
            assertTrue(CloneReliabilityExecutor.isForwardsRestrictedError(e))
            assertEquals(1, calls)
        }
    }
}
