package com.teleclone.app.data.telegram

import com.teleclone.app.data.model.CloneSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BatchPrefetcherTest {

    private fun msg(
        id: Long,
        albumId: Long = 0L,
        canBeForwarded: Boolean = true,
    ) = CloneableMessage(
        id = id,
        mediaAlbumId = albumId,
        canBeSaved = true,
        type = CloneMessageType.PHOTO,
        payload = id,
        canBeForwarded = canBeForwarded,
    )

    @Test
    fun `prefetch validates next block in parallel and expands protected album integrity`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val prefetcher = BatchPrefetcher<Long>(ioDispatcher = dispatcher)

        val messages = listOf(
            msg(1L, albumId = 700L, canBeForwarded = true),
            msg(2L, albumId = 700L, canBeForwarded = false), // marks whole album 700L as protected
            msg(3L, albumId = 0L, canBeForwarded = true),
        )
        val units = CloneBatchPlanner.buildSendUnits(messages, CloneSettings())
        val blocks = CloneBatchPlanner.buildBlocks(units, blockSize = 10, preserveAlbumIntegrity = true)

        val canForwardQueries = mutableListOf<Long>()
        val gateway = object : CloneExecutionGateway<Long> {
            override suspend fun isForumSupergroup(chatId: Long) = false
            override suspend fun listForumTopics(chatId: Long) = emptyList<ForumTopicDescriptor>()
            override suspend fun createForumTopic(chatId: Long, topic: ForumTopicDescriptor) = topic
            override suspend fun fetchHistoryPage(chatId: Long, fromMessageId: Long, limit: Int) = emptyList<CloneableMessage<Long>>()
            override suspend fun searchChatMessages(chatId: Long, filter: SearchFilterKind, fromMessageId: Long, limit: Int) =
                SearchPageResult<Long>(emptyList(), 0L)
            override suspend fun isChatProtected(chatId: Long) = false
            override suspend fun getMessage(chatId: Long, messageId: Long) = null
            override suspend fun canForwardMessage(chatId: Long, message: CloneableMessage<Long>): Boolean {
                canForwardQueries.add(message.id)
                return message.canBeForwarded
            }
            override suspend fun forwardMessages(
                sourceChatId: Long,
                targetChatId: Long,
                targetThreadId: Long,
                targetIsForum: Boolean,
                messages: List<CloneableMessage<Long>>,
            ) = emptyList<DispatchedItemHandle>()
            override suspend fun applyPostCopyTextCleanup(targetChatId: Long, handles: List<DispatchedItemHandle>, settings: CloneSettings) = Unit
            override suspend fun checkDispatchedMessageState(targetChatId: Long, targetMessageId: Long) = DispatchedSendingState.Confirmed
            override suspend fun reuploadProtectedItems(
                targetChatId: Long,
                targetThreadId: Long,
                targetIsForum: Boolean,
                items: List<CloneableMessage<Long>>,
                settings: CloneSettings,
            ) = emptyList<DispatchedItemHandle>()
        }

        val prepared = prefetcher.launchPrefetch(
            scope = this,
            blockIndex = 0,
            block = blocks[0],
            sourceChatId = 100L,
            sourceChatProtected = false,
            gateway = gateway,
        ).await()

        assertEquals(0, prepared.blockIndex)
        assertEquals(setOf(1L, 2L), prepared.protectedIds)
        assertTrue(canForwardQueries.containsAll(listOf(1L, 2L, 3L)))
    }
}
