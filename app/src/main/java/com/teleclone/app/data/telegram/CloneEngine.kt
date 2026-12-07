package com.teleclone.app.data.telegram

import com.teleclone.app.data.model.CloneCheckpointEntity
import com.teleclone.app.data.model.CloneMessageEntity
import com.teleclone.app.data.model.CloneMessageStatus
import com.teleclone.app.data.model.CloneSettings
import com.teleclone.app.data.model.CloneTaskEntity
import com.teleclone.app.data.model.CloneTaskStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random

data class PaginatedHistoryResult<T>(
    val messages: List<CloneableMessage<T>>,
    val maxScannedMessageId: Long,
    val isProtectedChat: Boolean = false,
)

sealed class DispatchedSendingState {
    data object Confirmed : DispatchedSendingState()
    data object Pending : DispatchedSendingState()
    data class Failed(
        val errorCode: Int,
        val errorMessage: String,
        val retryAfterSeconds: Int? = null,
    ) : DispatchedSendingState()
}

data class DispatchedItemHandle(
    val sourceMessageId: Long,
    val targetMessageId: Long,
    val sendingState: DispatchedSendingState,
    val isRestrictedOrNull: Boolean = false,
)

data class BarrierDrainResult(
    val confirmedSourceIds: List<Long>,
    val restrictedSourceIds: List<Long>,
    val retryableSourceIds: List<Long>,
    val permanentFailed: Map<Long, String>,
    val floodWaitSeconds: Int?,
)

interface CloneExecutionGateway<T> : HybridScanGateway<T> {
    suspend fun isChatProtected(chatId: Long): Boolean
    suspend fun getMessage(chatId: Long, messageId: Long): CloneableMessage<T>?
    suspend fun canForwardMessage(chatId: Long, message: CloneableMessage<T>): Boolean
    suspend fun forwardMessages(
        sourceChatId: Long,
        targetChatId: Long,
        targetThreadId: Long,
        targetIsForum: Boolean,
        messages: List<CloneableMessage<T>>,
    ): List<DispatchedItemHandle>

    suspend fun applyPostCopyTextCleanup(
        targetChatId: Long,
        handles: List<DispatchedItemHandle>,
        settings: CloneSettings,
    )

    suspend fun checkDispatchedMessageState(
        targetChatId: Long,
        targetMessageId: Long,
    ): DispatchedSendingState

    suspend fun reuploadProtectedItems(
        targetChatId: Long,
        targetThreadId: Long,
        targetIsForum: Boolean,
        items: List<CloneableMessage<T>>,
        settings: CloneSettings,
    ): List<DispatchedItemHandle>

    suspend fun sendTextMessage(
        targetChatId: Long,
        targetThreadId: Long,
        targetIsForum: Boolean,
        text: String,
    ): Long = 0L

    suspend fun pinMessage(
        targetChatId: Long,
        messageId: Long,
    ) = Unit
}

interface TaskQueueStore {
    suspend fun saveScannedMessages(items: List<CloneMessageEntity>)
    suspend fun getPendingMessages(taskId: Long): List<CloneMessageEntity>
    suspend fun getPendingMessagesPaged(
        taskId: Long,
        afterMessageId: Long,
        limit: Int,
    ): List<CloneMessageEntity> = getPendingMessages(taskId)
        .asSequence()
        .filter { it.messageId > afterMessageId }
        .take(limit.coerceAtLeast(1))
        .toList()

    suspend fun getMaxMessageId(taskId: Long): Long = 0L

    suspend fun countByStatus(taskId: Long, status: String): Int
    suspend fun markSent(taskId: Long, messageIds: List<Long>)
    suspend fun markFailedPermanent(taskId: Long, messageIds: List<Long>, reason: String)
    suspend fun incrementAttempt(taskId: Long, messageIds: List<Long>, reason: String)
    suspend fun updateTask(task: CloneTaskEntity)
    suspend fun updateDetailedProgress(
        taskId: Long,
        lastClonedMessageId: Long,
        clonedCount: Int,
        failedCount: Int,
        lastFailureReason: String,
        updatedAt: Long,
    )
    suspend fun updateStatus(taskId: Long, status: String, updatedAt: Long)

    suspend fun getCheckpoint(
        sourceChatId: Long,
        targetChatId: Long,
        sourceTopicId: Long,
    ): CloneCheckpointEntity? = null

    suspend fun upsertCheckpoint(checkpoint: CloneCheckpointEntity) = Unit
}

object HistoryPagePaginator {

    suspend fun <T> fetchBatch(
        fromMessageId: Long,
        desiredForwardableCount: Int,
        pageLimit: Int = 50,
        maxSafetyPages: Int = 30,
        isChatProtected: suspend () -> Boolean,
        fetchPage: suspend (cursorId: Long, limit: Int) -> List<CloneableMessage<T>>,
        fetchOldestFallback: suspend (limit: Int) -> List<CloneableMessage<T>>,
        isForwardable: (CloneableMessage<T>) -> Boolean = {
            it.canBeSaved && it.type != CloneMessageType.UNSUPPORTED
        },
    ): PaginatedHistoryResult<T> {
        if (isChatProtected()) {
            return PaginatedHistoryResult(
                messages = emptyList(),
                maxScannedMessageId = fromMessageId,
                isProtectedChat = true,
            )
        }

        val targetCount = desiredForwardableCount.coerceIn(1, 1000)
        val safePageLimit = pageLimit.coerceIn(1, 99)
        val collected = LinkedHashMap<Long, CloneableMessage<T>>()
        var maxScannedId = fromMessageId
        var cursorId = if (fromMessageId > 0L) fromMessageId else 1L
        var isFirstPage = true
        var safetyPages = 0

        while (safetyPages < maxSafetyPages) {
            safetyPages++
            var rawMessages = fetchPage(cursorId, safePageLimit)

            if (rawMessages.isEmpty() && isFirstPage && fromMessageId == 0L) {
                rawMessages = fetchOldestFallback(safePageLimit)
            }
            isFirstPage = false

            if (rawMessages.isEmpty()) break

            val ordered = rawMessages
                .filter { msg ->
                    if (fromMessageId == 0L && cursorId == 1L && maxScannedId == 0L) {
                        true
                    } else {
                        msg.id > maxScannedId
                    }
                }
                .sortedBy { it.id }

            if (ordered.isEmpty()) break

            maxScannedId = maxOf(maxScannedId, ordered.last().id)
            for (msg in ordered) {
                collected[msg.id] = msg
            }

            val tailAlbumId = ordered.last().mediaAlbumId
            val forwardableCount = collected.values.count(isForwardable)
            val needsAlbumTailContinuation = tailAlbumId != 0L
            val needsMoreForBlock = forwardableCount < targetCount

            if (!needsAlbumTailContinuation && !needsMoreForBlock) {
                break
            }

            if (ordered.last().id <= cursorId && cursorId != 1L) {
                break
            }
            cursorId = ordered.last().id
        }

        return PaginatedHistoryResult(
            messages = collected.values.toList().sortedBy { it.id },
            maxScannedMessageId = maxScannedId,
            isProtectedChat = false,
        )
    }
}

object ConfirmationBarrier {

    const val DEFAULT_POLL_INTERVAL_MS = 400L
    const val DEFAULT_DRAIN_TIMEOUT_MS = 30_000L

    suspend fun <T> drainUntilSettled(
        targetChatId: Long,
        initialHandles: List<DispatchedItemHandle>,
        gateway: CloneExecutionGateway<T>,
        pollIntervalMs: Long = DEFAULT_POLL_INTERVAL_MS,
        drainTimeoutMs: Long = DEFAULT_DRAIN_TIMEOUT_MS,
        delayFn: (suspend (Long) -> Unit)? = null,
        elapsedMsProvider: (() -> Long)? = null,
    ): BarrierDrainResult {
        val currentStates = initialHandles.associateBy { it.sourceMessageId }.toMutableMap()
        var simulatedElapsed = 0L
        val startMs = elapsedMsProvider?.invoke() ?: 0L

        fun elapsed(): Long = if (elapsedMsProvider != null) {
            elapsedMsProvider.invoke() - startMs
        } else {
            simulatedElapsed
        }

        while (currentCoroutineContext().isActive && elapsed() < drainTimeoutMs) {
            val pendingHandles = currentStates.values.filter {
                !it.isRestrictedOrNull && it.sendingState is DispatchedSendingState.Pending
            }
            if (pendingHandles.isEmpty()) break

            if (delayFn != null) delayFn(pollIntervalMs) else delay(pollIntervalMs)
            simulatedElapsed += pollIntervalMs

            for (pending in pendingHandles) {
                if (pending.targetMessageId <= 0L) continue
                val updated = runCatching {
                    gateway.checkDispatchedMessageState(targetChatId, pending.targetMessageId)
                }.getOrElse { err ->
                    if (err is TdLibException && CloneReliabilityExecutor.isForwardsRestrictedError(err)) {
                        DispatchedSendingState.Failed(err.code, err.message)
                    } else {
                        pending.sendingState
                    }
                }
                currentStates[pending.sourceMessageId] = pending.copy(sendingState = updated)
            }
        }

        val confirmed = mutableListOf<Long>()
        val restricted = mutableListOf<Long>()
        val retryable = mutableListOf<Long>()
        val permanentFailed = linkedMapOf<Long, String>()
        var maxFloodWait: Int? = null

        for (handle in initialHandles) {
            val latest = currentStates[handle.sourceMessageId] ?: handle
            if (latest.isRestrictedOrNull) {
                restricted.add(latest.sourceMessageId)
                continue
            }

            when (val state = latest.sendingState) {
                is DispatchedSendingState.Confirmed -> confirmed.add(latest.sourceMessageId)
                is DispatchedSendingState.Pending -> retryable.add(latest.sourceMessageId)
                is DispatchedSendingState.Failed -> {
                    val tdErr = TdLibException(state.errorCode, state.errorMessage)
                    val waitSec = state.retryAfterSeconds?.takeIf { it > 0 }
                        ?: tdErr.extractFloodWaitSeconds()
                    when {
                        CloneReliabilityExecutor.isForwardsRestrictedError(tdErr) -> {
                            restricted.add(latest.sourceMessageId)
                        }
                        waitSec != null -> {
                            maxFloodWait = maxOf(maxFloodWait ?: 0, waitSec)
                            retryable.add(latest.sourceMessageId)
                        }
                        state.errorCode == 400 || state.errorCode == 403 -> {
                            permanentFailed[latest.sourceMessageId] = state.errorMessage
                        }
                        else -> {
                            retryable.add(latest.sourceMessageId)
                        }
                    }
                }
            }
        }

        return BarrierDrainResult(
            confirmedSourceIds = confirmed,
            restrictedSourceIds = restricted,
            retryableSourceIds = retryable,
            permanentFailed = permanentFailed,
            floodWaitSeconds = maxFloodWait,
        )
    }
}

class CloneSessionRunner<T>(
    private val gateway: CloneExecutionGateway<T>,
    private val store: TaskQueueStore,
    private val settingsProvider: suspend () -> CloneSettings,
    private val plannerContext: CoroutineContext = Dispatchers.Default,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val timeoutMs: Long = CloneReliabilityExecutor.DEFAULT_TIMEOUT_MS,
    private val backoffMs: List<Long> = CloneReliabilityExecutor.RETRY_BACKOFF_MS,
    private val pollIntervalMs: Long = ConfirmationBarrier.DEFAULT_POLL_INTERVAL_MS,
    private val drainTimeoutMs: Long = ConfirmationBarrier.DEFAULT_DRAIN_TIMEOUT_MS,
    private val random: Random = Random.Default,
    private val delayFn: (suspend (Long) -> Unit)? = null,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val rateMeter: RateMeter = RateMeter(nowMs = nowMs),
    private val onTaskUpdated: (CloneTaskEntity) -> Unit = {},
    private val onProgress: (suspend (
        task: CloneTaskEntity,
        statusText: String,
        floodWaitSeconds: Int?,
        isPaused: Boolean,
        forceImmediate: Boolean,
    ) -> Unit)? = null,
    private val onTelemetry: ((RateSnapshot, activeCode: String?) -> Unit)? = null,
    private val onLogWarning: (String) -> Unit = {},
) {

    private class RestrictedRedirectSignal(val reason: String) : Exception(reason)

    private data class StreamWindow<T>(
        val messages: List<CloneableMessage<T>>,
        val maxScannedId: Long,
    )

    private val publishedTopicCodes = LinkedHashMap<Long, IndexedBlockEntry>()
    private val topicTitlesByTargetThread = LinkedHashMap<Long, String>()
    private var baseCheckpointClonedCount: Int = 0
    private var activeTopicMapping: TopicMappingResult? = null

    @Volatile
    private var activeCode: String? = null

    private suspend fun pause(ms: Long) {
        if (delayFn != null) delayFn.invoke(ms) else delay(ms)
    }

    private suspend fun emitProgress(
        task: CloneTaskEntity,
        statusText: String,
        floodWaitSeconds: Int? = null,
        isPaused: Boolean = false,
        forceImmediate: Boolean = false,
    ) {
        val estimatedTotal = maxOf(task.totalFound, task.totalMessagesEstimate)
        val remaining = (estimatedTotal - task.clonedCount - task.failedPermanentCount).coerceAtLeast(0)
        onTelemetry?.invoke(rateMeter.snapshot(remaining, nowMs()), activeCode)
        onProgress?.invoke(task, statusText, floodWaitSeconds, isPaused, forceImmediate)
    }

    suspend fun run(initialTask: CloneTaskEntity): CloneTaskEntity {
        rateMeter.reset()
        publishedTopicCodes.clear()
        topicTitlesByTargetThread.clear()
        activeCode = null
        var currentTask = initialTask
        onTaskUpdated(currentTask)

        // ==================== FASE A: SETUP LEVE & CHECKPOINT ====================
        currentTask = currentTask.copy(
            status = CloneTaskStatus.SCANNING,
            updatedAt = nowMs(),
        )
        onTaskUpdated(currentTask)
        store.updateTask(currentTask)
        emitProgress(
            currentTask,
            "Preparando tópicos e retomada por checkpoint...",
            null,
            false,
            true,
        )

        val savedCheckpoint = store.getCheckpoint(
            sourceChatId = currentTask.sourceChatId,
            targetChatId = currentTask.targetChatId,
            sourceTopicId = currentTask.sourceTopicId,
        )
        baseCheckpointClonedCount = savedCheckpoint?.totalClonedSoFar ?: 0

        val topicMapping = HybridPreScanner.mapForumTopics(
            sourceChatId = currentTask.sourceChatId,
            targetChatId = currentTask.targetChatId,
            gateway = gateway,
            timeoutMs = timeoutMs,
            delayFn = delayFn,
            onFloodWaitTick = { remaining ->
                emitProgress(
                    currentTask,
                    "Aguardando limite do Telegram (${remaining}s)...",
                    remaining,
                    false,
                    true,
                )
            },
            selectedSourceTopicId = currentTask.sourceTopicId,
            selectedTargetTopicId = currentTask.targetTopicId,
        )
        activeTopicMapping = topicMapping
        topicTitlesByTargetThread.putAll(topicMapping.topicTitlesByTargetThread)

        val estimate = if (currentTask.totalMessagesEstimate > 0) {
            currentTask.totalMessagesEstimate
        } else {
            runCatching {
                val outcome = CloneReliabilityExecutor.executeWithPolicy(
                    timeoutMs = timeoutMs,
                    skipOnForwardsRestricted = false,
                    delayFn = delayFn,
                ) {
                    gateway.getChatMessageCountEstimate(currentTask.sourceChatId, currentTask.sourceTopicId)
                }
                (outcome as? ReliabilityOutcome.Success)?.value ?: 0
            }.getOrDefault(0)
        }

        val sentAlready = store.countByStatus(currentTask.id, CloneMessageStatus.SENT)
        val failedAlready = store.countByStatus(currentTask.id, CloneMessageStatus.FAILED_PERMANENT)
        val maxEnqueuedId = store.getMaxMessageId(currentTask.id)
        var streamCursorId = maxOf(
            currentTask.lastClonedMessageId,
            currentTask.checkpointMessageId,
            savedCheckpoint?.lastClonedMessageId ?: 0L,
            maxEnqueuedId,
        )

        currentTask = currentTask.copy(
            status = CloneTaskStatus.RUNNING,
            totalMessagesEstimate = maxOf(estimate, currentTask.totalFound),
            topicCount = maxOf(currentTask.topicCount, topicMapping.topicCount),
            targetIsForum = topicMapping.targetIsForum,
            clonedCount = sentAlready,
            failedPermanentCount = failedAlready,
            checkpointMessageId = streamCursorId,
            updatedAt = nowMs(),
        )
        onTaskUpdated(currentTask)
        store.updateTask(currentTask)

        val resumeLabel = if (streamCursorId > 0L) {
            "Retomando do checkpoint (#msg $streamCursorId)..."
        } else if (currentTask.sourceTopicId > 0L) {
            "Clonando tópico #${currentTask.sourceTopicId} em lotes..."
        } else {
            "Clonando em lotes paginados..."
        }
        emitProgress(currentTask, resumeLabel, null, false, true)

        val sourceChatProtected = runCatching {
            val outcome = CloneReliabilityExecutor.executeWithPolicy(
                timeoutMs = timeoutMs,
                skipOnForwardsRestricted = false,
                onFloodWaitTick = { remaining ->
                    emitProgress(
                        currentTask,
                        "Aguardando limite do Telegram (${remaining}s)...",
                        remaining,
                        false,
                        true,
                    )
                },
                delayFn = delayFn,
            ) { gateway.isChatProtected(currentTask.sourceChatId) }
            (outcome as? ReliabilityOutcome.Success)?.value == true
        }.getOrDefault(false)

        // Drena eventuais pendentes deixados por pausa anterior antes de avançar o cursor
        currentTask = drainPendingStorePaged(
            startTask = currentTask,
            sourceChatProtected = sourceChatProtected,
            isRecoveryPass = false,
        )

        // ==================== FASE B: STREAMING PAGINADO EM LOTES (50-100) ====================
        val pageFetchSize = if (currentTask.isBatchMode) {
            currentTask.batchBlockSize.coerceIn(MIN_STREAM_PAGE_SIZE, MAX_STREAM_PAGE_SIZE)
        } else {
            DEFAULT_STREAM_PAGE_SIZE
        }
        val targetWindowSize = if (currentTask.isBatchMode) {
            currentTask.batchBlockSize.coerceIn(1, MAX_BATCH_WINDOW_SIZE)
        } else {
            DEFAULT_STREAM_PAGE_SIZE
        }

        var hasCompletedAnyBatch = false
        while (currentCoroutineContext().isActive) {
            val window = fetchNextStreamingWindow(
                task = currentTask,
                afterMessageId = streamCursorId,
                desiredCount = targetWindowSize,
                pageSize = pageFetchSize,
            )
            if (window.messages.isEmpty()) {
                break
            }

            if (hasCompletedAnyBatch && currentTask.isBatchMode) {
                val jitterMs = CloneBatchPlanner.computeJitterDelayMs(
                    minDelayMs = currentTask.batchJitterMinMs,
                    maxDelayMs = currentTask.batchJitterMaxMs,
                    random = random,
                )
                if (jitterMs > 0L) {
                    val formatted = String.format(Locale.US, "%.1fs", jitterMs / 1000.0)
                    emitProgress(
                        currentTask,
                        "Modo Lote • Pausa jitter entre janelas: $formatted...",
                        null,
                        false,
                        true,
                    )
                    pause(jitterMs)
                }
            }

            val latestSettings = settingsProvider()
            var addVideo = 0
            var addPhoto = 0
            var addOther = 0
            var addFiltered = 0
            val batchEntities = mutableListOf<CloneMessageEntity>()
            val batchEligibleMessages = mutableListOf<CloneableMessage<T>>()

            for (rawMsg in window.messages) {
                if (currentTask.sourceTopicId > 0L && rawMsg.originThreadId != currentTask.sourceTopicId) {
                    continue
                }
                if (rawMsg.type == CloneMessageType.UNSUPPORTED) {
                    continue
                }
                if (!CloneBatchPlanner.isAllowedBySettings(rawMsg.type, latestSettings)) {
                    addFiltered++
                    continue
                }
                when (rawMsg.type) {
                    CloneMessageType.VIDEO -> addVideo++
                    CloneMessageType.PHOTO -> addPhoto++
                    else -> addOther++
                }
                val resolvedTargetThread = resolveTargetThreadId(currentTask, topicMapping, rawMsg.originThreadId)
                val mappedMsg = rawMsg.copy(targetThreadId = resolvedTargetThread)
                batchEligibleMessages.add(mappedMsg)
                batchEntities.add(
                    CloneMessageEntity(
                        taskId = currentTask.id,
                        messageId = mappedMsg.id,
                        albumId = mappedMsg.mediaAlbumId,
                        originThreadId = mappedMsg.originThreadId,
                        targetThreadId = resolvedTargetThread,
                        mediaType = mappedMsg.type.name,
                        status = CloneMessageStatus.PENDING,
                    )
                )
            }

            if (batchEntities.isNotEmpty()) {
                store.saveScannedMessages(batchEntities)
            }

            val newFound = currentTask.totalFound + batchEligibleMessages.size
            currentTask = currentTask.copy(
                totalFound = newFound,
                totalMessagesEstimate = maxOf(currentTask.totalMessagesEstimate, newFound),
                videoCount = currentTask.videoCount + addVideo,
                photoCount = currentTask.photoCount + addPhoto,
                otherCount = currentTask.otherCount + addOther,
                filteredSkippedCount = currentTask.filteredSkippedCount + addFiltered,
                updatedAt = nowMs(),
            )
            onTaskUpdated(currentTask)
            store.updateTask(currentTask)

            if (batchEligibleMessages.isNotEmpty()) {
                currentTask = dispatchBatchMessages(
                    startTask = currentTask,
                    resolvedMessages = batchEligibleMessages,
                    settings = latestSettings,
                    sourceChatProtected = sourceChatProtected,
                    isRecoveryPass = false,
                )
                hasCompletedAnyBatch = true
            }

            streamCursorId = maxOf(streamCursorId, window.maxScannedId)
            currentTask = currentTask.copy(
                checkpointMessageId = maxOf(currentTask.checkpointMessageId, streamCursorId),
                lastClonedMessageId = maxOf(currentTask.lastClonedMessageId, streamCursorId),
                updatedAt = nowMs(),
            )
            onTaskUpdated(currentTask)
            store.updateTask(currentTask)
            persistCheckpoint(currentTask, streamCursorId)
        }

        // ==================== FASE C: REPESCAGEM AUTOMÁTICA (PAGINADA) ====================
        currentTask = currentTask.copy(
            status = CloneTaskStatus.VERIFYING,
            updatedAt = nowMs(),
        )
        onTaskUpdated(currentTask)
        store.updateStatus(currentTask.id, CloneTaskStatus.VERIFYING, currentTask.updatedAt)
        emitProgress(
            currentTask,
            "Verificando integridade e repescando faltantes...",
            null,
            false,
            true,
        )

        for (round in 1..2) {
            if (!currentCoroutineContext().isActive) throw CancellationException("Cancelled")
            val firstMissingPage = store.getPendingMessagesPaged(currentTask.id, 0L, RECOVERY_PAGE_SIZE)
            if (firstMissingPage.isEmpty()) break

            emitProgress(
                currentTask,
                "Repescagem automática (rodada $round/2)...",
                null,
                false,
                true,
            )
            currentTask = drainPendingStorePaged(
                startTask = currentTask,
                sourceChatProtected = sourceChatProtected,
                isRecoveryPass = true,
            )
        }

        while (currentCoroutineContext().isActive) {
            val remainingPage = store.getPendingMessagesPaged(currentTask.id, 0L, RECOVERY_PAGE_SIZE)
            if (remainingPage.isEmpty()) break
            val reason = remainingPage.firstOrNull { it.errorMessage.isNotBlank() }?.errorMessage
                ?: "Falha persistente após repescagem"
            store.markFailedPermanent(
                taskId = currentTask.id,
                messageIds = remainingPage.map { it.messageId },
                reason = reason,
            )
            currentTask = currentTask.copy(
                lastFailureReason = currentTask.lastFailureReason.ifBlank { reason },
            )
        }

        // ==================== FASE D: RESUMO PERSISTENTE ====================
        val finalSent = store.countByStatus(currentTask.id, CloneMessageStatus.SENT)
        val finalFailed = store.countByStatus(currentTask.id, CloneMessageStatus.FAILED_PERMANENT)
        val finalTotal = maxOf(currentTask.totalFound, finalSent + finalFailed)

        var pinnedIndexId = currentTask.pinnedIndexMessageId
        val codesSummary = if (currentTask.generateCodeIndex && publishedTopicCodes.isNotEmpty()) {
            val entries = publishedTopicCodes.values.toList()
            val indexText = ShortCodeGenerator.formatConsolidatedIndex(
                sourceTitle = currentTask.sourceTitle,
                entries = entries,
                totalDelivered = finalSent,
            )
            val sentIndexId = runCatching {
                gateway.sendTextMessage(
                    targetChatId = currentTask.targetChatId,
                    targetThreadId = if (currentTask.targetTopicId > 0L) currentTask.targetTopicId else 0L,
                    targetIsForum = currentTask.targetTopicId > 0L && currentTask.targetIsForum,
                    text = indexText,
                )
            }.getOrDefault(0L)
            if (sentIndexId > 0L) {
                pinnedIndexId = sentIndexId
                runCatching { gateway.pinMessage(currentTask.targetChatId, sentIndexId) }
            }
            ShortCodeGenerator.formatSummaryLine(entries)
        } else {
            currentTask.generatedCodesSummary
        }

        val completed = currentTask.copy(
            status = CloneTaskStatus.COMPLETED,
            clonedCount = finalSent,
            failedPermanentCount = finalFailed,
            totalFound = finalTotal,
            totalMessagesEstimate = finalTotal,
            generatedCodesSummary = codesSummary,
            pinnedIndexMessageId = pinnedIndexId,
            checkpointMessageId = maxOf(currentTask.checkpointMessageId, streamCursorId),
            updatedAt = nowMs(),
        )
        onTaskUpdated(completed)
        store.updateTask(completed)
        persistCheckpoint(completed, completed.checkpointMessageId)
        emitProgress(completed, "Clonagem Concluída!", null, false, true)
        return completed
    }

    private fun resolveTargetThreadId(
        task: CloneTaskEntity,
        topicMapping: TopicMappingResult,
        originThreadId: Long,
    ): Long {
        if (!topicMapping.targetIsForum) return 0L
        if (task.targetTopicId == ForumTopicDescriptor.TARGET_GENERAL_CHAT_ID) {
            return topicMapping.threadMap[originThreadId] ?: topicMapping.threadMap[0L] ?: 0L
        }
        if (task.targetTopicId > 0L) {
            return task.targetTopicId
        }
        return topicMapping.threadMap[originThreadId] ?: 0L
    }

    private suspend fun persistCheckpoint(task: CloneTaskEntity, lastMessageId: Long) {
        if (lastMessageId <= 0L) return
        val effectiveLast = maxOf(task.checkpointMessageId, task.lastClonedMessageId, lastMessageId)
        store.upsertCheckpoint(
            CloneCheckpointEntity(
                sourceChatId = task.sourceChatId,
                targetChatId = task.targetChatId,
                sourceTopicId = task.sourceTopicId,
                targetTopicId = task.targetTopicId,
                lastClonedMessageId = effectiveLast,
                totalClonedSoFar = baseCheckpointClonedCount + task.clonedCount,
                updatedAt = nowMs(),
            )
        )
    }

    private suspend fun fetchNextStreamingWindow(
        task: CloneTaskEntity,
        afterMessageId: Long,
        desiredCount: Int,
        pageSize: Int,
    ): StreamWindow<T> {
        val collected = LinkedHashMap<Long, CloneableMessage<T>>()
        var cursor = afterMessageId
        var maxScanned = afterMessageId
        val safePageSize = pageSize.coerceIn(1, 99)
        var safetyPages = 0
        val maxPagesForWindow = 10

        while (safetyPages < maxPagesForWindow && currentCoroutineContext().isActive) {
            safetyPages++
            var rawPage: List<CloneableMessage<T>> = emptyList()
            var emptyAttempt = 0
            while (emptyAttempt <= HybridPreScanner.HISTORY_CACHE_MISS_RETRIES) {
                val outcome = CloneReliabilityExecutor.executeWithPolicy(
                    timeoutMs = timeoutMs,
                    backoffMs = backoffMs,
                    skipOnForwardsRestricted = false,
                    onFloodWaitTick = { remaining ->
                        emitProgress(
                            task,
                            "Aguardando limite do Telegram (${remaining}s)...",
                            remaining,
                            false,
                            true,
                        )
                    },
                    delayFn = delayFn,
                ) {
                    if (task.sourceTopicId > 0L) {
                        gateway.fetchForumTopicHistoryPageForward(
                            chatId = task.sourceChatId,
                            topicId = task.sourceTopicId,
                            afterMessageId = cursor,
                            limit = safePageSize,
                        )
                    } else {
                        gateway.fetchHistoryPageForward(
                            chatId = task.sourceChatId,
                            afterMessageId = cursor,
                            limit = safePageSize,
                        )
                    }
                }
                rawPage = (outcome as? ReliabilityOutcome.Success)?.value.orEmpty()
                if (rawPage.isNotEmpty() || cursor > 0L || emptyAttempt == HybridPreScanner.HISTORY_CACHE_MISS_RETRIES) {
                    break
                }
                emptyAttempt++
                pause(HybridPreScanner.HISTORY_CACHE_MISS_DELAY_MS)
            }

            if (rawPage.isEmpty()) break

            val ordered = rawPage
                .asSequence()
                .filter { it.id > maxScanned }
                .sortedBy { it.id }
                .toList()
            if (ordered.isEmpty()) break

            maxScanned = maxOf(maxScanned, ordered.last().id)
            for (msg in ordered) {
                collected[msg.id] = msg
            }

            val tailAlbumId = ordered.last().mediaAlbumId
            val needsAlbumTail = tailAlbumId != 0L && collected.size < desiredCount + 12
            val needsMoreForWindow = collected.size < desiredCount
            if (!needsAlbumTail && !needsMoreForWindow) {
                break
            }
            if (ordered.last().id <= cursor && cursor > 0L) break
            cursor = ordered.last().id
        }

        return StreamWindow(
            messages = collected.values.toList().sortedBy { it.id },
            maxScannedId = maxScanned,
        )
    }

    private suspend fun drainPendingStorePaged(
        startTask: CloneTaskEntity,
        sourceChatProtected: Boolean,
        isRecoveryPass: Boolean,
    ): CloneTaskEntity {
        var currentTask = startTask
        var cursorAfterId = 0L
        while (currentCoroutineContext().isActive) {
            val page = store.getPendingMessagesPaged(currentTask.id, cursorAfterId, RECOVERY_PAGE_SIZE)
            if (page.isEmpty()) break
            cursorAfterId = page.last().messageId
            currentTask = executeQueuePass(
                startTask = currentTask,
                queueEntities = page,
                sourceChatProtected = sourceChatProtected,
                isRecoveryPass = isRecoveryPass,
            )
        }
        return currentTask
    }

    private suspend fun executeQueuePass(
        startTask: CloneTaskEntity,
        queueEntities: List<CloneMessageEntity>,
        sourceChatProtected: Boolean,
        isRecoveryPass: Boolean,
    ): CloneTaskEntity {
        var currentTask = startTask
        val settings = settingsProvider()

        val resolvedMessages = mutableListOf<CloneableMessage<T>>()
        val missingOnOrigin = mutableListOf<Long>()

        for (entity in queueEntities) {
            if (!currentCoroutineContext().isActive) throw CancellationException("Cancelled")
            val fetched = runCatching {
                when (
                    val outcome = CloneReliabilityExecutor.executeWithPolicy(
                        timeoutMs = timeoutMs,
                        backoffMs = backoffMs,
                        skipOnForwardsRestricted = false,
                        onFloodWaitTick = { remaining ->
                            emitProgress(
                                currentTask,
                                "Aguardando limite do Telegram (${remaining}s)...",
                                remaining,
                                false,
                                true,
                            )
                        },
                        delayFn = delayFn,
                    ) {
                        gateway.getMessage(currentTask.sourceChatId, entity.messageId)
                    }
                ) {
                    is ReliabilityOutcome.Success -> outcome.value
                    is ReliabilityOutcome.RestrictedSkipped -> null
                }
            }.getOrNull()

            if (fetched == null) {
                missingOnOrigin.add(entity.messageId)
            } else {
                resolvedMessages.add(fetched.copy(targetThreadId = entity.targetThreadId))
            }
        }

        if (missingOnOrigin.isNotEmpty()) {
            store.markFailedPermanent(
                taskId = currentTask.id,
                messageIds = missingOnOrigin,
                reason = "Mensagem indisponível na origem",
            )
            currentTask = syncCountsFromStore(currentTask, missingOnOrigin.last(), "Mensagem indisponível na origem")
        }

        if (resolvedMessages.isEmpty()) return currentTask

        return dispatchBatchMessages(
            startTask = currentTask,
            resolvedMessages = resolvedMessages,
            settings = settings,
            sourceChatProtected = sourceChatProtected,
            isRecoveryPass = isRecoveryPass,
        )
    }

    private suspend fun dispatchBatchMessages(
        startTask: CloneTaskEntity,
        resolvedMessages: List<CloneableMessage<T>>,
        settings: CloneSettings,
        sourceChatProtected: Boolean,
        isRecoveryPass: Boolean,
    ): CloneTaskEntity {
        var currentTask = startTask
        val units = withContext(plannerContext) {
            CloneBatchPlanner.buildSendUnits(resolvedMessages, settings)
        }
        if (units.isEmpty()) return currentTask

        if (currentTask.isBatchMode && !isRecoveryPass) {
            val blocks = withContext(plannerContext) {
                CloneBatchPlanner.buildBlocks(
                    units = units,
                    blockSize = currentTask.batchBlockSize,
                    preserveAlbumIntegrity = currentTask.preserveAlbumIntegrity,
                )
            }
            val prefetcher = BatchPrefetcher<T>(ioDispatcher = ioDispatcher)
            coroutineScope {
                var nextPreparedDeferred: Deferred<PreparedBatchBlock<T>>? = null
                for ((blockIdx, block) in blocks.withIndex()) {
                    if (!currentCoroutineContext().isActive) throw CancellationException("Cancelled")

                    val preparedBlock = nextPreparedDeferred?.await()
                    nextPreparedDeferred = null

                    if (currentTask.generateCodeIndex && block.tdLibCalls.isNotEmpty()) {
                        val sampleItem = block.tdLibCalls.first().items.first()
                        ensureTopicCodeHeaderPublished(currentTask, sampleItem, block.messageCount)
                    }

                    for (call in block.tdLibCalls) {
                        if (!currentCoroutineContext().isActive) throw CancellationException("Cancelled")
                        currentTask = dispatchAndConfirmItems(
                            startTask = currentTask,
                            items = call.items,
                            sourceChatProtected = sourceChatProtected,
                            statusPrefix = "Modo Lote (${block.messageCount} msgs)",
                            prefetchedProtectedIds = preparedBlock?.protectedIds,
                        )
                    }

                    if (blockIdx < blocks.lastIndex && currentCoroutineContext().isActive) {
                        if (currentTask.prefetchEnabled) {
                            nextPreparedDeferred = prefetcher.launchPrefetch(
                                scope = this,
                                blockIndex = blockIdx + 1,
                                block = blocks[blockIdx + 1],
                                sourceChatId = currentTask.sourceChatId,
                                sourceChatProtected = sourceChatProtected,
                                gateway = gateway,
                            )
                        }

                        val jitterMs = CloneBatchPlanner.computeJitterDelayMs(
                            minDelayMs = currentTask.batchJitterMinMs,
                            maxDelayMs = currentTask.batchJitterMaxMs,
                            random = random,
                        )
                        val formatted = String.format(Locale.US, "%.1fs", jitterMs / 1000.0)
                        val prefetchTag = if (currentTask.prefetchEnabled) " • Prefetch IO ativo" else ""
                        emitProgress(
                            currentTask,
                            "Modo Lote (${block.messageCount} msgs) • Pausa jitter: $formatted$prefetchTag...",
                            null,
                            false,
                            true,
                        )
                        if (jitterMs > 0L) pause(jitterMs)
                    }
                }
            }
        } else {
            val calls = if (isRecoveryPass) {
                withContext(plannerContext) { CloneBatchPlanner.sliceUnitsIntoTdLibCalls(units) }
            } else {
                units.map { TdLibCallBatch(it.items) }
            }

            for ((idx, call) in calls.withIndex()) {
                if (!currentCoroutineContext().isActive) throw CancellationException("Cancelled")
                val latestSettings = settingsProvider()
                if (!isRecoveryPass && currentTask.generateCodeIndex && call.items.isNotEmpty()) {
                    val sampleItem = call.items.first()
                    val countForTopic = resolvedMessages.count { it.originThreadId == sampleItem.originThreadId }
                    ensureTopicCodeHeaderPublished(currentTask, sampleItem, countForTopic.coerceAtLeast(call.size))
                }
                val prefix = if (isRecoveryPass) "Repescagem" else "Clonando"
                currentTask = dispatchAndConfirmItems(
                    startTask = currentTask,
                    items = call.items,
                    sourceChatProtected = sourceChatProtected,
                    statusPrefix = prefix,
                )

                if (!isRecoveryPass && idx < calls.lastIndex) {
                    val cadenceMs = (latestSettings.delaySeconds * 1000f).toLong().coerceAtLeast(500L)
                    emitProgress(
                        currentTask,
                        "Aguardando cadência (${String.format(Locale.US, "%.1fs", latestSettings.delaySeconds)})...",
                        null,
                        false,
                        false,
                    )
                    pause(cadenceMs)
                }
            }
        }

        return currentTask
    }

    companion object {
        const val MIN_STREAM_PAGE_SIZE = 50
        const val MAX_STREAM_PAGE_SIZE = 99
        const val DEFAULT_STREAM_PAGE_SIZE = 75
        const val MAX_BATCH_WINDOW_SIZE = 250
        const val RECOVERY_PAGE_SIZE = 50
    }

    private suspend fun ensureTopicCodeHeaderPublished(
        task: CloneTaskEntity,
        sampleItem: CloneableMessage<T>,
        estimatedTopicCount: Int,
    ) {
        val key = sampleItem.originThreadId
        if (publishedTopicCodes.containsKey(key)) {
            activeCode = publishedTopicCodes[key]?.code
            return
        }
        val code = ShortCodeGenerator.generate(task.sourceChatId, key)
        val title = topicTitlesByTargetThread[sampleItem.targetThreadId]
            ?: if (key > 0L) "Tópico #$key" else task.sourceTitle
        activeCode = code
        publishedTopicCodes[key] = IndexedBlockEntry(
            topicId = key,
            title = title,
            code = code,
            messageCount = estimatedTopicCount,
        )
        val headerText = ShortCodeGenerator.formatBlockHeader(code, title)
        runCatching {
            gateway.sendTextMessage(
                targetChatId = task.targetChatId,
                targetThreadId = sampleItem.targetThreadId,
                targetIsForum = task.targetIsForum,
                text = headerText,
            )
        }
    }

    private suspend fun dispatchAndConfirmItems(
        startTask: CloneTaskEntity,
        items: List<CloneableMessage<T>>,
        sourceChatProtected: Boolean,
        statusPrefix: String,
        prefetchedProtectedIds: Set<Long>? = null,
    ): CloneTaskEntity {
        var currentTask = startTask
        val initialProtectedIds = mutableSetOf<Long>()

        if (prefetchedProtectedIds != null) {
            items.filter { prefetchedProtectedIds.contains(it.id) }.forEach { initialProtectedIds.add(it.id) }
        } else if (sourceChatProtected) {
            initialProtectedIds.addAll(items.map { it.id })
        } else {
            for (msg in items) {
                val canFwd = runCatching {
                    gateway.canForwardMessage(currentTask.sourceChatId, msg)
                }.getOrDefault(msg.canBeForwarded)
                if (!canFwd) {
                    initialProtectedIds.add(msg.id)
                }
            }
            // Keep album intact if any item in an album requires protected reupload
            val protectedAlbums = items.filter { initialProtectedIds.contains(it.id) && it.mediaAlbumId != 0L }
                .map { it.mediaAlbumId }
                .toSet()
            if (protectedAlbums.isNotEmpty()) {
                items.filter { protectedAlbums.contains(it.mediaAlbumId) }
                    .forEach { initialProtectedIds.add(it.id) }
            }
        }

        // Split into contiguous chronological runs of forwardable vs protected items
        val runs = mutableListOf<Pair<Boolean, List<CloneableMessage<T>>>>()
        var currentRunProtected: Boolean? = null
        var currentRunItems = mutableListOf<CloneableMessage<T>>()
        for (msg in items) {
            val isProt = initialProtectedIds.contains(msg.id)
            if (currentRunProtected != null && currentRunProtected != isProt && currentRunItems.isNotEmpty()) {
                runs.add(currentRunProtected to currentRunItems.toList())
                currentRunItems = mutableListOf()
            }
            currentRunProtected = isProt
            currentRunItems.add(msg)
        }
        if (currentRunProtected != null && currentRunItems.isNotEmpty()) {
            runs.add(currentRunProtected to currentRunItems.toList())
        }

        for ((startsProtected, runItems) in runs) {
            if (!currentCoroutineContext().isActive) throw CancellationException("Cancelled")
            currentTask = dispatchSingleHomogeneousRun(
                startTask = currentTask,
                items = runItems,
                initialForceProtected = startsProtected,
                statusPrefix = statusPrefix,
            )
        }
        return currentTask
    }

    private suspend fun dispatchSingleHomogeneousRun(
        startTask: CloneTaskEntity,
        items: List<CloneableMessage<T>>,
        initialForceProtected: Boolean,
        statusPrefix: String,
    ): CloneTaskEntity {
        var currentTask = startTask
        val itemMap = items.associateBy { it.id }
        var remainingIds = items.map { it.id }
        var transientRetryIndex = 0
        val forceProtectedIds = mutableSetOf<Long>()
        if (initialForceProtected) {
            forceProtectedIds.addAll(remainingIds)
        }

        while (remainingIds.isNotEmpty() && currentCoroutineContext().isActive) {
            val latestSettings = settingsProvider()
            val remainingItems = remainingIds.mapNotNull { itemMap[it] }
            if (remainingItems.isEmpty()) break

            val targetThreadId = remainingItems.first().targetThreadId
            val useProtectedReupload = remainingItems.all { forceProtectedIds.contains(it.id) }

            emitProgress(
                currentTask,
                when {
                    useProtectedReupload -> "$statusPrefix • Reenvio protegido (${remainingItems.size} itens)..."
                    remainingItems.size > 10 -> "$statusPrefix • Enviando bloco (${remainingItems.size} msgs)..."
                    remainingItems.size > 1 -> "$statusPrefix • Enviando álbum (${remainingItems.size} itens)..."
                    else -> "$statusPrefix • Enviando mensagem..."
                },
                null,
                false,
                false,
            )

            val handles: List<DispatchedItemHandle> = try {
                if (useProtectedReupload) {
                    val dispatchOutcome = CloneReliabilityExecutor.executeWithPolicy(
                        timeoutMs = timeoutMs,
                        backoffMs = backoffMs,
                        skipOnForwardsRestricted = false,
                        onFloodWaitTick = { remaining ->
                            emitProgress(
                                currentTask,
                                "Aguardando limite do Telegram (${remaining}s)...",
                                remaining,
                                false,
                                true,
                            )
                        },
                        onRetryAttempt = { attempt, delayMs, _ ->
                            emitProgress(
                                currentTask,
                                "Reconectando ($attempt/${backoffMs.size}) em ${delayMs / 1000}s...",
                                null,
                                false,
                                true,
                            )
                        },
                        delayFn = delayFn,
                    ) {
                        reuploadSegmented(
                            targetChatId = currentTask.targetChatId,
                            targetThreadId = targetThreadId,
                            targetIsForum = currentTask.targetIsForum,
                            items = remainingItems,
                            settings = latestSettings,
                        )
                    }
                    when (dispatchOutcome) {
                        is ReliabilityOutcome.RestrictedSkipped -> {
                            forceProtectedIds.addAll(remainingIds)
                            continue
                        }
                        is ReliabilityOutcome.Success -> dispatchOutcome.value
                    }
                } else {
                    RecursiveFailureIsolator.dispatchWithIsolation(remainingItems) { slice ->
                        val sliceOutcome = CloneReliabilityExecutor.executeWithPolicy(
                            timeoutMs = timeoutMs,
                            backoffMs = backoffMs,
                            skipOnForwardsRestricted = true,
                            onFloodWaitTick = { remaining ->
                                emitProgress(
                                    currentTask,
                                    "Aguardando limite do Telegram (${remaining}s)...",
                                    remaining,
                                    false,
                                    true,
                                )
                            },
                            onRetryAttempt = { attempt, delayMs, _ ->
                                emitProgress(
                                    currentTask,
                                    "Reconectando ($attempt/${backoffMs.size}) em ${delayMs / 1000}s...",
                                    null,
                                    false,
                                    true,
                                )
                            },
                            onRestrictedSkip = { err ->
                                onLogWarning("Direct forward restricted, routing to ProtectedContentReuploader: ${err.message}")
                            },
                            delayFn = delayFn,
                        ) {
                            gateway.forwardMessages(
                                sourceChatId = currentTask.sourceChatId,
                                targetChatId = currentTask.targetChatId,
                                targetThreadId = targetThreadId,
                                targetIsForum = currentTask.targetIsForum,
                                messages = slice,
                            )
                        }
                        when (sliceOutcome) {
                            is ReliabilityOutcome.RestrictedSkipped -> {
                                throw RestrictedRedirectSignal(sliceOutcome.reason)
                            }
                            is ReliabilityOutcome.Success -> sliceOutcome.value
                        }
                    }
                }
            } catch (e: RestrictedRedirectSignal) {
                forceProtectedIds.addAll(remainingIds)
                continue
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (transientRetryIndex < backoffMs.size && CloneReliabilityExecutor.isTransientError(e)) {
                    val waitMs = backoffMs[transientRetryIndex++]
                    store.incrementAttempt(currentTask.id, remainingIds, e.message ?: "Erro temporário")
                    emitProgress(
                        currentTask,
                        "Reenviando faltantes ($transientRetryIndex/${backoffMs.size}) em ${waitMs / 1000}s...",
                        null,
                        false,
                        true,
                    )
                    pause(waitMs)
                    continue
                }
                val reason = e.message ?: "Erro ao enviar lote"
                store.incrementAttempt(currentTask.id, remainingIds, reason)
                currentTask = currentTask.copy(lastFailureReason = currentTask.lastFailureReason.ifBlank { reason })
                onTaskUpdated(currentTask)
                break
            }

            if (!useProtectedReupload && (latestSettings.stripMentionsAndLinks || latestSettings.customSignature.isNotBlank())) {
                runCatching {
                    gateway.applyPostCopyTextCleanup(currentTask.targetChatId, handles, latestSettings)
                }.onFailure { err ->
                    if (err is TdLibException && err.extractFloodWaitSeconds() != null) {
                        onLogWarning("FloodWait during post-copy text edit: ${err.message}")
                    }
                }
            }

            val drain = ConfirmationBarrier.drainUntilSettled(
                targetChatId = currentTask.targetChatId,
                initialHandles = handles,
                gateway = gateway,
                pollIntervalMs = pollIntervalMs,
                drainTimeoutMs = drainTimeoutMs,
                delayFn = delayFn,
            )

            if (drain.confirmedSourceIds.isNotEmpty()) {
                rateMeter.recordConfirmed(drain.confirmedSourceIds.size, nowMs())
                store.markSent(currentTask.id, drain.confirmedSourceIds)
                currentTask = syncCountsFromStore(
                    currentTask,
                    drain.confirmedSourceIds.max(),
                    currentTask.lastFailureReason,
                )
                emitProgress(
                    currentTask,
                    "$statusPrefix • Confirmadas: ${currentTask.clonedCount}/${currentTask.totalFound}",
                    null,
                    false,
                    false,
                )
            }

            if (drain.permanentFailed.isNotEmpty()) {
                val groupedByReason = drain.permanentFailed.entries.groupBy({ it.value }, { it.key })
                for ((reason, ids) in groupedByReason) {
                    store.markFailedPermanent(currentTask.id, ids, reason)
                }
                val firstReason = drain.permanentFailed.values.firstOrNull().orEmpty()
                currentTask = syncCountsFromStore(
                    currentTask,
                    drain.permanentFailed.keys.max(),
                    firstReason,
                )
            }

            if (drain.restrictedSourceIds.isNotEmpty()) {
                val newlyProtected = drain.restrictedSourceIds.filter { !forceProtectedIds.contains(it) }
                if (newlyProtected.isNotEmpty()) {
                    currentTask = dispatchSingleHomogeneousRun(
                        startTask = currentTask,
                        items = newlyProtected.sorted().mapNotNull { itemMap[it] },
                        initialForceProtected = true,
                        statusPrefix = statusPrefix,
                    )
                } else {
                    store.markFailedPermanent(
                        currentTask.id,
                        drain.restrictedSourceIds,
                        "Conteúdo protegido bloqueado no reenvio",
                    )
                    currentTask = syncCountsFromStore(
                        currentTask,
                        drain.restrictedSourceIds.max(),
                        "Conteúdo protegido bloqueado no reenvio",
                    )
                }
            }

            val nextMissing = drain.retryableSourceIds
            if (nextMissing.isEmpty()) {
                break
            }

            remainingIds = nextMissing.sorted()

            val floodWait = drain.floodWaitSeconds
            if (floodWait != null) {
                val totalWait = (floodWait + 1).coerceAtLeast(1)
                for (rem in totalWait downTo 1) {
                    emitProgress(
                        currentTask,
                        "Aguardando limite do Telegram (${rem}s)...",
                        rem,
                        false,
                        true,
                    )
                    pause(1_000L)
                }
                continue
            }

            if (transientRetryIndex < backoffMs.size) {
                val waitMs = backoffMs[transientRetryIndex++]
                store.incrementAttempt(currentTask.id, remainingIds, "Falha parcial no lote; aguardando reenvio")
                emitProgress(
                    currentTask,
                    "Reenviando ${remainingIds.size} faltantes ($transientRetryIndex/${backoffMs.size}) em ${waitMs / 1000}s...",
                    null,
                    false,
                    true,
                )
                pause(waitMs)
            } else {
                store.incrementAttempt(currentTask.id, remainingIds, "Tentativas do lote esgotadas")
                currentTask = currentTask.copy(
                    lastFailureReason = currentTask.lastFailureReason.ifBlank { "Falha temporária no envio" },
                )
                onTaskUpdated(currentTask)
                break
            }
        }

        return currentTask
    }

    private suspend fun reuploadSegmented(
        targetChatId: Long,
        targetThreadId: Long,
        targetIsForum: Boolean,
        items: List<CloneableMessage<T>>,
        settings: CloneSettings,
    ): List<DispatchedItemHandle> {
        val units = withContext(plannerContext) {
            CloneBatchPlanner.buildSendUnits(items, settings)
        }
        val handles = mutableListOf<DispatchedItemHandle>()
        for (unit in units) {
            handles.addAll(
                gateway.reuploadProtectedItems(
                    targetChatId = targetChatId,
                    targetThreadId = targetThreadId,
                    targetIsForum = targetIsForum,
                    items = unit.items,
                    settings = settings,
                )
            )
        }
        return handles
    }

    private suspend fun syncCountsFromStore(
        task: CloneTaskEntity,
        latestMessageId: Long,
        failureReason: String,
    ): CloneTaskEntity {
        val sent = store.countByStatus(task.id, CloneMessageStatus.SENT)
        val failed = store.countByStatus(task.id, CloneMessageStatus.FAILED_PERMANENT)
        val now = nowMs()
        val updated = task.copy(
            clonedCount = sent,
            failedPermanentCount = failed,
            lastClonedMessageId = maxOf(task.lastClonedMessageId, latestMessageId),
            lastFailureReason = task.lastFailureReason.ifBlank { failureReason },
            updatedAt = now,
        )
        onTaskUpdated(updated)
        store.updateDetailedProgress(
            taskId = updated.id,
            lastClonedMessageId = updated.lastClonedMessageId,
            clonedCount = sent,
            failedCount = failed,
            lastFailureReason = updated.lastFailureReason,
            updatedAt = now,
        )
        return updated
    }
}
