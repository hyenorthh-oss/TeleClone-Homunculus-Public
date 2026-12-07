package com.teleclone.app.ui.screens

import com.teleclone.app.data.model.TelegramChatItem
import com.teleclone.app.data.telegram.ForumTopicDescriptor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CloneSelectionCoordinatorTest {

    private fun chat(id: Long, title: String, isForum: Boolean) = TelegramChatItem(
        id = id,
        title = title,
        memberCount = 100,
        avatarLocalPath = null,
        canSendMessages = true,
        isChannel = false,
        isForum = isForum,
    )

    @Test
    fun `selecting forum chat loads topics, handles errors with retry, and prevents stale topic race`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val coordinatorScope = CoroutineScope(dispatcher + SupervisorJob())
        val firstForumGate = CompletableDeferred<List<ForumTopicDescriptor>>()
        var shouldFailSecond = true

        try {
            val coordinator = CloneSelectionCoordinator(
                scope = coordinatorScope,
                ioDispatcher = dispatcher,
                defaultDispatcher = dispatcher,
                loadTopicsFn = { chatId, _ ->
                    when (chatId) {
                        100L -> firstForumGate.await()
                        200L -> {
                            if (shouldFailSecond) {
                                shouldFailSecond = false
                                throw IllegalStateException("Timeout carregando tópicos")
                            }
                            listOf(
                                ForumTopicDescriptor(1L, "Geral", isGeneral = true),
                                ForumTopicDescriptor(55L, "Módulo Kotlin"),
                            )
                        }
                        else -> emptyList()
                    }
                },
            )

            // Select forum 100 -> suspends on firstForumGate
            coordinator.selectSourceChat(chat(100L, "Fórum 1", isForum = true))
            assertTrue(coordinator.topicState.value.sourceIsForum)
            assertTrue(coordinator.topicState.value.isLoadingSourceTopics)

            // Immediately switch to forum 200 before 100 finishes -> cancels 100, loads 200 (first attempt fails)
            coordinator.selectSourceChat(chat(200L, "Fórum 2", isForum = true))
            advanceUntilIdle()

            // Complete stale deferred from 100L to verify it never overwrites 200L state
            firstForumGate.complete(listOf(ForumTopicDescriptor(99L, "Stale Topic")))
            advanceUntilIdle()

            assertEquals(200L, coordinator.selectedSourceId.value)
            assertFalse(coordinator.topicState.value.isLoadingSourceTopics)
            assertEquals("Timeout carregando tópicos", coordinator.topicState.value.sourceTopicsError)
            assertTrue(coordinator.topicState.value.sourceTopics.isEmpty())

            // Retry loads topics cleanly
            coordinator.retryLoadSourceTopics()
            advanceUntilIdle()

            assertNull(coordinator.topicState.value.sourceTopicsError)
            assertEquals(2, coordinator.topicState.value.sourceTopics.size)

            // Select specific source topic and target general chat
            coordinator.selectSourceTopic(55L)
            assertEquals(55L, coordinator.topicState.value.selectedSourceTopicId)
            assertEquals("Módulo Kotlin", coordinator.topicState.value.selectedSourceTopicTitle)

            coordinator.selectTargetChat(chat(300L, "Destino Fórum", isForum = true))
            coordinator.selectTargetTopic(ForumTopicDescriptor.TARGET_GENERAL_CHAT_ID)
            assertEquals(ForumTopicDescriptor.TARGET_GENERAL_CHAT_ID, coordinator.topicState.value.selectedTargetTopicId)
            assertEquals("Chat Geral", coordinator.topicState.value.selectedTargetTopicTitle)

            // Selecting non-forum source clears topic state cleanly
            coordinator.selectSourceChat(chat(400L, "Canal Normal", isForum = false))
            assertFalse(coordinator.topicState.value.sourceIsForum)
            assertEquals(ForumTopicDescriptor.ALL_TOPICS_ID, coordinator.topicState.value.selectedSourceTopicId)
            assertTrue(coordinator.topicState.value.sourceTopics.isEmpty())
        } finally {
            coordinatorScope.cancel()
        }
    }

    @Test
    fun `batch mode state transitions update validation flow properly`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val coordinatorScope = CoroutineScope(dispatcher + SupervisorJob())
        try {
            val coordinator = CloneSelectionCoordinator(
                scope = coordinatorScope,
                ioDispatcher = dispatcher,
                defaultDispatcher = dispatcher,
                loadTopicsFn = { _, _ -> emptyList() },
            )

            assertFalse(coordinator.batchModeConfig.value.isBatchMode)
            coordinator.toggleBatchMode()
            assertTrue(coordinator.batchModeConfig.value.isBatchMode)

            coordinator.updateBatchBlockSize("150abc")
            coordinator.updateBatchJitterMin("4.5")
            coordinator.updateBatchJitterMax("9.0")
            coordinator.updateBatchAutoPauseFloodWait(true)
            coordinator.updateBatchVariableJitter(true)
            coordinator.updateBatchPreserveAlbumIntegrity(true)
            coordinator.updateBatchRiskAccepted(true)
            advanceUntilIdle()

            val validation = coordinator.batchValidation.value
            assertTrue(validation.isValid)
            assertEquals(150, validation.blockSize)
            assertEquals(4.5, validation.jitterMinSeconds ?: 0.0, 0.001)
            assertEquals(9.0, validation.jitterMaxSeconds ?: 0.0, 0.001)
        } finally {
            coordinatorScope.cancel()
        }
    }
}
