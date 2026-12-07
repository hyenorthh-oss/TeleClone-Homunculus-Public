package com.teleclone.app.data.telegram

import com.teleclone.app.data.model.CloneCheckpointEntity
import com.teleclone.app.data.model.CloneMessageEntity
import com.teleclone.app.data.model.CloneMessageStatus
import com.teleclone.app.data.model.CloneSettings
import com.teleclone.app.data.model.CloneTaskEntity
import com.teleclone.app.data.model.CloneTaskStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.EmptyCoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
class CloneEngineV7Test {

    private fun msg(
        id: Long,
        type: CloneMessageType = CloneMessageType.TEXT,
        albumId: Long = 0L,
        originThreadId: Long = 0L,
    ) = CloneableMessage(
        id = id,
        mediaAlbumId = albumId,
        canBeSaved = true,
        type = type,
        payload = id,
        originThreadId = originThreadId,
        targetThreadId = originThreadId,
    )

    private class V7MemoryStore(initialTask: CloneTaskEntity) : TaskQueueStore {
        var task: CloneTaskEntity = initialTask
        val messages = linkedMapOf<Long, CloneMessageEntity>()
        val checkpoints = linkedMapOf<Triple<Long, Long, Long>, CloneCheckpointEntity>()

        override suspend fun saveScannedMessages(items: List<CloneMessageEntity>) {
            items.forEach { messages.putIfAbsent(it.messageId, it) }
        }

        override suspend fun getPendingMessages(taskId: Long): List<CloneMessageEntity> =
            messages.values.filter { it.taskId == taskId && it.status == CloneMessageStatus.PENDING }
                .sortedBy { it.messageId }

        override suspend fun getMaxMessageId(taskId: Long): Long =
            messages.values.filter { it.taskId == taskId }.maxOfOrNull { it.messageId } ?: 0L

        override suspend fun countByStatus(taskId: Long, status: String): Int =
            messages.values.count { it.taskId == taskId && it.status == status }

        override suspend fun markSent(taskId: Long, messageIds: List<Long>) {
            messageIds.forEach { id ->
                messages[id]?.let { messages[id] = it.copy(status = CloneMessageStatus.SENT, errorMessage = "") }
            }
        }

        override suspend fun markFailedPermanent(taskId: Long, messageIds: List<Long>, reason: String) {
            messageIds.forEach { id ->
                messages[id]?.let {
                    messages[id] = it.copy(
                        status = CloneMessageStatus.FAILED_PERMANENT,
                        attemptCount = it.attemptCount + 1,
                        errorMessage = reason,
                    )
                }
            }
        }

        override suspend fun incrementAttempt(taskId: Long, messageIds: List<Long>, reason: String) {
            messageIds.forEach { id ->
                messages[id]?.let {
                    messages[id] = it.copy(attemptCount = it.attemptCount + 1, errorMessage = reason)
                }
            }
        }

        override suspend fun updateTask(task: CloneTaskEntity) {
            this.task = task
        }

        override suspend fun updateDetailedProgress(
            taskId: Long,
            lastClonedMessageId: Long,
            clonedCount: Int,
            failedCount: Int,
            lastFailureReason: String,
            updatedAt: Long,
        ) {
            task = task.copy(
                lastClonedMessageId = lastClonedMessageId,
                clonedCount = clonedCount,
                failedPermanentCount = failedCount,
                lastFailureReason = lastFailureReason,
                updatedAt = updatedAt,
            )
        }

        override suspend fun updateStatus(taskId: Long, status: String, updatedAt: Long) {
            task = task.copy(status = status, updatedAt = updatedAt)
        }

        override suspend fun getCheckpoint(
            sourceChatId: Long,
            targetChatId: Long,
            sourceTopicId: Long,
        ): CloneCheckpointEntity? = checkpoints[Triple(sourceChatId, targetChatId, sourceTopicId)]

        override suspend fun upsertCheckpoint(checkpoint: CloneCheckpointEntity) {
            checkpoints[Triple(checkpoint.sourceChatId, checkpoint.targetChatId, checkpoint.sourceTopicId)] = checkpoint
        }
    }

    @Test
    fun `giant channel streams in small paginated batches 50-100 without loading full history at once`() = runTest {
        val totalMsgs = 650L
        val allMessages = (1L..totalMsgs).map { msg(it) }
        val requestedPageLimits = mutableListOf<Int>()
        val requestedCursors = mutableListOf<Long>()
        val sentIds = mutableListOf<Long>()

        val task = CloneTaskEntity(
            id = 10L,
            sourceChatId = -1001L,
            sourceTitle = "Canal Gigante",
            targetChatId = -1002L,
            targetTitle = "Destino",
            lastClonedMessageId = 0L,
            totalMessagesEstimate = 0,
            clonedCount = 0,
            status = CloneTaskStatus.SCANNING,
            updatedAt = 0L,
            isBatchMode = false,
        )
        val store = V7MemoryStore(task)

        val gateway = object : CloneExecutionGateway<Long> {
            override suspend fun isForumSupergroup(chatId: Long) = false
            override suspend fun listForumTopics(chatId: Long) = emptyList<ForumTopicDescriptor>()
            override suspend fun createForumTopic(chatId: Long, topic: ForumTopicDescriptor) = topic
            override suspend fun getChatMessageCountEstimate(chatId: Long, topicId: Long) = totalMsgs.toInt()
            override suspend fun fetchHistoryPage(chatId: Long, fromMessageId: Long, limit: Int): List<CloneableMessage<Long>> {
                requestedPageLimits.add(limit)
                requestedCursors.add(fromMessageId)
                return allMessages.filter { it.id > fromMessageId }.take(limit)
            }
            override suspend fun searchChatMessages(chatId: Long, filter: SearchFilterKind, fromMessageId: Long, limit: Int) =
                SearchPageResult<Long>(emptyList(), 0L)
            override suspend fun isChatProtected(chatId: Long) = false
            override suspend fun getMessage(chatId: Long, messageId: Long) = allMessages.firstOrNull { it.id == messageId }
            override suspend fun canForwardMessage(chatId: Long, message: CloneableMessage<Long>) = true
            override suspend fun forwardMessages(
                sourceChatId: Long,
                targetChatId: Long,
                targetThreadId: Long,
                targetIsForum: Boolean,
                messages: List<CloneableMessage<Long>>,
            ): List<DispatchedItemHandle> {
                messages.forEach { sentIds.add(it.id) }
                return messages.map { DispatchedItemHandle(it.id, 90_000L + it.id, DispatchedSendingState.Confirmed) }
            }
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

        val runner = CloneSessionRunner(
            gateway = gateway,
            store = store,
            settingsProvider = { CloneSettings(delaySeconds = 0.0f) },
            plannerContext = EmptyCoroutineContext,
            delayFn = { ms -> delay(ms) },
        )

        val completed = runner.run(task)
        assertEquals(CloneTaskStatus.COMPLETED, completed.status)
        assertEquals(totalMsgs.toInt(), completed.clonedCount)
        assertEquals((1L..totalMsgs).toList(), sentIds)
        // Every page fetch stayed strictly within 50..100 bounds
        assertTrue(requestedPageLimits.all { it in 50..100 })
        // Multiple sequential cursors were used instead of loading everything in 1 scan
        assertTrue(requestedCursors.size >= 9)
        assertEquals(0L, requestedCursors.first())
        val savedCp = store.getCheckpoint(-1001L, -1002L, 0L)
        assertNotNull(savedCp)
        assertEquals(totalMsgs, savedCp?.lastClonedMessageId)
    }

    @Test
    fun `resumes from saved checkpoint for source target topic pair without duplicating earlier messages`() = runTest {
        val allMessages = (1L..120L).map { msg(it, originThreadId = 42L) }
        val sentIds = mutableListOf<Long>()
        val fetchedCursors = mutableListOf<Long>()

        val task = CloneTaskEntity(
            id = 20L,
            sourceChatId = -10050L,
            sourceTitle = "Fórum Curso",
            targetChatId = -10060L,
            targetTitle = "Backup Curso",
            lastClonedMessageId = 0L,
            totalMessagesEstimate = 0,
            clonedCount = 0,
            status = CloneTaskStatus.SCANNING,
            updatedAt = 0L,
            sourceTopicId = 42L,
            sourceTopicTitle = "Módulo 2",
            targetTopicId = ForumTopicDescriptor.TARGET_GENERAL_CHAT_ID,
            targetTopicTitle = "Chat Geral",
        )
        val store = V7MemoryStore(task).apply {
            checkpoints[Triple(-10050L, -10060L, 42L)] = CloneCheckpointEntity(
                sourceChatId = -10050L,
                targetChatId = -10060L,
                sourceTopicId = 42L,
                targetTopicId = ForumTopicDescriptor.TARGET_GENERAL_CHAT_ID,
                lastClonedMessageId = 80L,
                totalClonedSoFar = 80,
                updatedAt = 100L,
            )
        }

        val gateway = object : CloneExecutionGateway<Long> {
            override suspend fun isForumSupergroup(chatId: Long) = chatId == -10050L
            override suspend fun listForumTopics(chatId: Long) =
                if (chatId == -10050L) listOf(ForumTopicDescriptor(42L, "Módulo 2")) else emptyList()
            override suspend fun createForumTopic(chatId: Long, topic: ForumTopicDescriptor) = topic
            override suspend fun fetchHistoryPage(chatId: Long, fromMessageId: Long, limit: Int) = emptyList<CloneableMessage<Long>>()
            override suspend fun fetchForumTopicHistoryPageForward(
                chatId: Long,
                topicId: Long,
                afterMessageId: Long,
                limit: Int,
            ): List<CloneableMessage<Long>> {
                fetchedCursors.add(afterMessageId)
                return allMessages.filter { it.originThreadId == topicId && it.id > afterMessageId }.take(limit)
            }
            override suspend fun searchChatMessages(chatId: Long, filter: SearchFilterKind, fromMessageId: Long, limit: Int) =
                SearchPageResult<Long>(emptyList(), 0L)
            override suspend fun isChatProtected(chatId: Long) = false
            override suspend fun getMessage(chatId: Long, messageId: Long) = allMessages.firstOrNull { it.id == messageId }
            override suspend fun canForwardMessage(chatId: Long, message: CloneableMessage<Long>) = true
            override suspend fun forwardMessages(
                sourceChatId: Long,
                targetChatId: Long,
                targetThreadId: Long,
                targetIsForum: Boolean,
                messages: List<CloneableMessage<Long>>,
            ): List<DispatchedItemHandle> {
                assertFalse(targetIsForum)
                assertEquals(0L, targetThreadId)
                messages.forEach { sentIds.add(it.id) }
                return messages.map { DispatchedItemHandle(it.id, 1000L + it.id, DispatchedSendingState.Confirmed) }
            }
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

        val runner = CloneSessionRunner(
            gateway = gateway,
            store = store,
            settingsProvider = { CloneSettings(delaySeconds = 0.0f) },
            plannerContext = EmptyCoroutineContext,
            delayFn = { ms -> delay(ms) },
        )

        val completed = runner.run(task)
        assertEquals(CloneTaskStatus.COMPLETED, completed.status)
        assertEquals(80L, fetchedCursors.first())
        assertEquals((81L..120L).toList(), sentIds)
        assertEquals(40, completed.clonedCount)
        val updatedCp = store.getCheckpoint(-10050L, -10060L, 42L)
        assertEquals(120L, updatedCp?.lastClonedMessageId)
        assertEquals(120, updatedCp?.totalClonedSoFar)
    }

    @Test
    fun `specific forum topic isolates messages strictly and routes to chosen target topic`() = runTest {
        val mixedTopicMessages = listOf(
            msg(1L, originThreadId = 10L),
            msg(2L, originThreadId = 20L),
            msg(3L, originThreadId = 10L),
            msg(4L, originThreadId = 30L),
            msg(5L, originThreadId = 20L),
        )
        val forwardedTargetThreads = mutableListOf<Long>()
        val forwardedSourceIds = mutableListOf<Long>()
        var fullHistoryCalled = false

        val task = CloneTaskEntity(
            id = 30L,
            sourceChatId = -10070L,
            sourceTitle = "Fórum Origem",
            targetChatId = -10080L,
            targetTitle = "Fórum Destino",
            lastClonedMessageId = 0L,
            totalMessagesEstimate = 0,
            clonedCount = 0,
            status = CloneTaskStatus.SCANNING,
            updatedAt = 0L,
            sourceTopicId = 20L,
            sourceTopicTitle = "Tópico B",
            targetTopicId = 999L,
            targetTopicTitle = "Destino Custom",
        )
        val store = V7MemoryStore(task)

        val gateway = object : CloneExecutionGateway<Long> {
            override suspend fun isForumSupergroup(chatId: Long) = true
            override suspend fun listForumTopics(chatId: Long) = when (chatId) {
                -10070L -> listOf(ForumTopicDescriptor(10L, "A"), ForumTopicDescriptor(20L, "Tópico B"))
                -10080L -> listOf(ForumTopicDescriptor(1L, "Geral", isGeneral = true), ForumTopicDescriptor(999L, "Destino Custom"))
                else -> emptyList()
            }
            override suspend fun createForumTopic(chatId: Long, topic: ForumTopicDescriptor) = topic
            override suspend fun fetchHistoryPage(chatId: Long, fromMessageId: Long, limit: Int): List<CloneableMessage<Long>> {
                fullHistoryCalled = true
                return mixedTopicMessages.filter { it.id > fromMessageId }.take(limit)
            }
            override suspend fun fetchForumTopicHistoryPageForward(
                chatId: Long,
                topicId: Long,
                afterMessageId: Long,
                limit: Int,
            ): List<CloneableMessage<Long>> {
                return mixedTopicMessages.filter { it.originThreadId == topicId && it.id > afterMessageId }.take(limit)
            }
            override suspend fun searchChatMessages(chatId: Long, filter: SearchFilterKind, fromMessageId: Long, limit: Int) =
                SearchPageResult<Long>(emptyList(), 0L)
            override suspend fun isChatProtected(chatId: Long) = false
            override suspend fun getMessage(chatId: Long, messageId: Long) = mixedTopicMessages.firstOrNull { it.id == messageId }
            override suspend fun canForwardMessage(chatId: Long, message: CloneableMessage<Long>) = true
            override suspend fun forwardMessages(
                sourceChatId: Long,
                targetChatId: Long,
                targetThreadId: Long,
                targetIsForum: Boolean,
                messages: List<CloneableMessage<Long>>,
            ): List<DispatchedItemHandle> {
                assertTrue(targetIsForum)
                forwardedTargetThreads.add(targetThreadId)
                messages.forEach { forwardedSourceIds.add(it.id) }
                return messages.map { DispatchedItemHandle(it.id, 5000L + it.id, DispatchedSendingState.Confirmed) }
            }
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

        val runner = CloneSessionRunner(
            gateway = gateway,
            store = store,
            settingsProvider = { CloneSettings(delaySeconds = 0.0f) },
            plannerContext = EmptyCoroutineContext,
            delayFn = { ms -> delay(ms) },
        )

        val completed = runner.run(task)
        assertFalse("Full group history should NOT be queried when topicId > 0", fullHistoryCalled)
        assertEquals(listOf(2L, 5L), forwardedSourceIds)
        assertTrue(forwardedTargetThreads.all { it == 999L })
        assertEquals(2, completed.clonedCount)
    }

    @Test
    fun `streaming handles FloodWait 429 and transient network error without losing messages`() = runTest {
        val msgs = (1L..5L).map { msg(it) }
        val floodTicks = mutableListOf<Int>()
        val sentIds = mutableListOf<Long>()
        var forwardAttempt = 0

        val task = CloneTaskEntity(
            id = 40L,
            sourceChatId = -10090L,
            sourceTitle = "Origem",
            targetChatId = -10091L,
            targetTitle = "Destino",
            lastClonedMessageId = 0L,
            totalMessagesEstimate = 0,
            clonedCount = 0,
            status = CloneTaskStatus.SCANNING,
            updatedAt = 0L,
        )
        val store = V7MemoryStore(task)

        val gateway = object : CloneExecutionGateway<Long> {
            override suspend fun isForumSupergroup(chatId: Long) = false
            override suspend fun listForumTopics(chatId: Long) = emptyList<ForumTopicDescriptor>()
            override suspend fun createForumTopic(chatId: Long, topic: ForumTopicDescriptor) = topic
            override suspend fun fetchHistoryPage(chatId: Long, fromMessageId: Long, limit: Int) =
                msgs.filter { it.id > fromMessageId }.take(limit)
            override suspend fun searchChatMessages(chatId: Long, filter: SearchFilterKind, fromMessageId: Long, limit: Int) =
                SearchPageResult<Long>(emptyList(), 0L)
            override suspend fun isChatProtected(chatId: Long) = false
            override suspend fun getMessage(chatId: Long, messageId: Long) = msgs.firstOrNull { it.id == messageId }
            override suspend fun canForwardMessage(chatId: Long, message: CloneableMessage<Long>) = true
            override suspend fun forwardMessages(
                sourceChatId: Long,
                targetChatId: Long,
                targetThreadId: Long,
                targetIsForum: Boolean,
                messages: List<CloneableMessage<Long>>,
            ): List<DispatchedItemHandle> {
                forwardAttempt++
                if (forwardAttempt == 1) {
                    throw TdLibException(429, "FLOOD_WAIT_3")
                }
                if (forwardAttempt == 2) {
                    throw TdLibException(502, "NETWORK_UNAVAILABLE")
                }
                messages.forEach { sentIds.add(it.id) }
                return messages.map { DispatchedItemHandle(it.id, 7000L + it.id, DispatchedSendingState.Confirmed) }
            }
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

        val runner = CloneSessionRunner(
            gateway = gateway,
            store = store,
            settingsProvider = { CloneSettings(delaySeconds = 0.0f) },
            plannerContext = EmptyCoroutineContext,
            backoffMs = listOf(100L, 200L),
            delayFn = { ms -> delay(ms) },
            onProgress = { _, _, floodSec, _, _ ->
                if (floodSec != null) floodTicks.add(floodSec)
            },
        )

        val completed = runner.run(task)
        assertEquals(CloneTaskStatus.COMPLETED, completed.status)
        assertEquals(listOf(4, 3, 2, 1), floodTicks)
        assertEquals(msgs.map { it.id }, sentIds)
        assertEquals(5, completed.clonedCount)
    }
}
