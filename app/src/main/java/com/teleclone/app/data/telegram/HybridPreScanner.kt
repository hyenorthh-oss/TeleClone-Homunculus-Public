package com.teleclone.app.data.telegram

import androidx.compose.runtime.Immutable
import com.teleclone.app.data.model.CloneMessageEntity
import com.teleclone.app.data.model.CloneMessageStatus
import com.teleclone.app.data.model.CloneSettings
import kotlinx.coroutines.delay

enum class SearchFilterKind {
    VIDEO,
    PHOTO,
    DOCUMENT,
    AUDIO,
}

@Immutable
data class ForumTopicDescriptor(
    val threadId: Long,
    val name: String,
    val iconColor: Int = 0,
    val iconCustomEmojiId: Long = 0L,
    val isGeneral: Boolean = false,
) {
    companion object {
        const val ALL_TOPICS_ID = 0L
        const val TARGET_AUTO_MIRROR_ID = 0L
        const val TARGET_GENERAL_CHAT_ID = -1L
    }
}

data class TopicMappingResult(
    val sourceIsForum: Boolean,
    val targetIsForum: Boolean,
    val topicCount: Int,
    val threadMap: Map<Long, Long>,
    val topicTitlesByTargetThread: Map<Long, String> = emptyMap(),
)

data class SearchPageResult<T>(
    val messages: List<CloneableMessage<T>>,
    val nextFromMessageId: Long,
)

data class PreScanResult<T>(
    val totalEligible: Int,
    val videoCount: Int,
    val photoCount: Int,
    val otherCount: Int,
    val topicCount: Int,
    val filteredSkippedCount: Int,
    val targetIsForum: Boolean,
    val queuedItems: List<CloneMessageEntity>,
    val messagesById: Map<Long, CloneableMessage<T>>,
    val topicTitlesByTargetThread: Map<Long, String> = emptyMap(),
)

interface HybridScanGateway<T> {
    suspend fun isForumSupergroup(chatId: Long): Boolean
    suspend fun listForumTopics(chatId: Long): List<ForumTopicDescriptor>
    suspend fun createForumTopic(chatId: Long, topic: ForumTopicDescriptor): ForumTopicDescriptor
    suspend fun fetchHistoryPage(chatId: Long, fromMessageId: Long, limit: Int): List<CloneableMessage<T>>
    suspend fun searchChatMessages(
        chatId: Long,
        filter: SearchFilterKind,
        fromMessageId: Long,
        limit: Int,
    ): SearchPageResult<T>

    suspend fun getChatMessageCountEstimate(chatId: Long, topicId: Long = 0L): Int = 0

    /**
     * Fetches up to [limit] chronological messages strictly newer than [afterMessageId] (`id > afterMessageId`),
     * ordered ascending by message ID. Default implementation adapts legacy [fetchHistoryPage].
     */
    suspend fun fetchHistoryPageForward(
        chatId: Long,
        afterMessageId: Long,
        limit: Int,
    ): List<CloneableMessage<T>> {
        val safeLimit = limit.coerceIn(1, 100)
        val raw = fetchHistoryPage(chatId, afterMessageId, safeLimit)
        return raw.asSequence()
            .filter { it.id > afterMessageId }
            .sortedBy { it.id }
            .take(safeLimit)
            .toList()
    }

    /**
     * Fetches up to [limit] chronological messages strictly belonging to forum [topicId]
     * with `id > afterMessageId`, ordered ascending by message ID.
     */
    suspend fun fetchForumTopicHistoryPageForward(
        chatId: Long,
        topicId: Long,
        afterMessageId: Long,
        limit: Int,
    ): List<CloneableMessage<T>> {
        val safeLimit = limit.coerceIn(1, 100)
        val raw = fetchHistoryPage(chatId, afterMessageId, safeLimit)
        return raw.asSequence()
            .filter { it.id > afterMessageId && it.originThreadId == topicId }
            .sortedBy { it.id }
            .take(safeLimit)
            .toList()
    }
}

object HybridPreScanner {

    const val HISTORY_CACHE_MISS_RETRIES = 3
    const val HISTORY_CACHE_MISS_DELAY_MS = 1_500L

    private suspend fun <R> runWithReliability(
        timeoutMs: Long,
        delayFn: (suspend (Long) -> Unit)?,
        onFloodWaitTick: (suspend (Int) -> Unit)?,
        block: suspend () -> R,
    ): R {
        return when (
            val outcome = CloneReliabilityExecutor.executeWithPolicy(
                timeoutMs = timeoutMs,
                skipOnForwardsRestricted = false,
                onFloodWaitTick = onFloodWaitTick,
                delayFn = delayFn,
                block = block,
            )
        ) {
            is ReliabilityOutcome.Success -> outcome.value
            is ReliabilityOutcome.RestrictedSkipped -> throw IllegalStateException(outcome.reason)
        }
    }

    suspend fun <T> mapForumTopics(
        sourceChatId: Long,
        targetChatId: Long,
        gateway: HybridScanGateway<T>,
        timeoutMs: Long = CloneReliabilityExecutor.DEFAULT_TIMEOUT_MS,
        delayFn: (suspend (Long) -> Unit)? = null,
        onFloodWaitTick: (suspend (Int) -> Unit)? = null,
        selectedSourceTopicId: Long = ForumTopicDescriptor.ALL_TOPICS_ID,
        selectedTargetTopicId: Long = ForumTopicDescriptor.TARGET_AUTO_MIRROR_ID,
    ): TopicMappingResult {
        val sourceIsForum = runWithReliability(timeoutMs, delayFn, onFloodWaitTick) {
            gateway.isForumSupergroup(sourceChatId)
        }
        val targetIsForum = runWithReliability(timeoutMs, delayFn, onFloodWaitTick) {
            gateway.isForumSupergroup(targetChatId)
        }

        if (!sourceIsForum && selectedTargetTopicId == ForumTopicDescriptor.TARGET_AUTO_MIRROR_ID) {
            return TopicMappingResult(
                sourceIsForum = false,
                targetIsForum = targetIsForum,
                topicCount = 0,
                threadMap = emptyMap(),
            )
        }

        val sourceTopics = if (sourceIsForum) {
            val all = runWithReliability(timeoutMs, delayFn, onFloodWaitTick) {
                gateway.listForumTopics(sourceChatId)
            }
            if (selectedSourceTopicId > 0L) {
                all.filter { it.threadId == selectedSourceTopicId }
                    .ifEmpty { listOf(ForumTopicDescriptor(selectedSourceTopicId, "Tópico #$selectedSourceTopicId")) }
            } else {
                all
            }
        } else {
            emptyList()
        }

        if (!targetIsForum) {
            val fallbackMap = sourceTopics.associate { it.threadId to 0L }
            return TopicMappingResult(
                sourceIsForum = sourceIsForum,
                targetIsForum = false,
                topicCount = sourceTopics.size,
                threadMap = fallbackMap,
            )
        }

        val targetTopics = runWithReliability(timeoutMs, delayFn, onFloodWaitTick) {
            gateway.listForumTopics(targetChatId)
        }
        val targetGeneral = targetTopics.firstOrNull { it.isGeneral }

        // Explicit target routing override: General chat or specific target topic
        if (selectedTargetTopicId == ForumTopicDescriptor.TARGET_GENERAL_CHAT_ID) {
            val generalId = targetGeneral?.threadId ?: 0L
            val effectiveForumTarget = generalId > 0L
            val forcedMap = if (sourceTopics.isNotEmpty()) {
                sourceTopics.associate { it.threadId to generalId }
            } else {
                mapOf(0L to generalId)
            }
            val titles = if (generalId > 0L) mapOf(generalId to (targetGeneral?.name ?: "Geral")) else emptyMap()
            return TopicMappingResult(
                sourceIsForum = sourceIsForum,
                targetIsForum = effectiveForumTarget,
                topicCount = sourceTopics.size,
                threadMap = forcedMap,
                topicTitlesByTargetThread = titles,
            )
        }

        if (selectedTargetTopicId > 0L) {
            val explicitTarget = targetTopics.firstOrNull { it.threadId == selectedTargetTopicId }
            val forcedMap = if (sourceTopics.isNotEmpty()) {
                sourceTopics.associate { it.threadId to selectedTargetTopicId }
            } else {
                mapOf(0L to selectedTargetTopicId)
            }
            val title = explicitTarget?.name?.ifBlank { "Tópico #$selectedTargetTopicId" }
                ?: "Tópico #$selectedTargetTopicId"
            return TopicMappingResult(
                sourceIsForum = sourceIsForum,
                targetIsForum = true,
                topicCount = sourceTopics.size,
                threadMap = forcedMap,
                topicTitlesByTargetThread = mapOf(selectedTargetTopicId to title),
            )
        }

        val targetByName = targetTopics
            .associateBy { it.name.trim().lowercase() }
            .toMutableMap()

        val mapping = LinkedHashMap<Long, Long>()
        val titlesByTarget = LinkedHashMap<Long, String>()
        for (srcTopic in sourceTopics) {
            val normalizedName = srcTopic.name.trim().lowercase()
            val matchedTarget = when {
                srcTopic.isGeneral && targetGeneral != null -> targetGeneral
                targetByName.containsKey(normalizedName) -> targetByName[normalizedName]
                else -> null
            }

            if (matchedTarget != null) {
                mapping[srcTopic.threadId] = matchedTarget.threadId
                titlesByTarget[matchedTarget.threadId] = srcTopic.name.ifBlank { matchedTarget.name }
            } else {
                val created = runWithReliability(timeoutMs, delayFn, onFloodWaitTick) {
                    gateway.createForumTopic(targetChatId, srcTopic)
                }
                mapping[srcTopic.threadId] = created.threadId
                titlesByTarget[created.threadId] = srcTopic.name.ifBlank { created.name }
                targetByName[normalizedName] = created
            }
        }

        return TopicMappingResult(
            sourceIsForum = sourceIsForum,
            targetIsForum = true,
            topicCount = sourceTopics.size,
            threadMap = mapping,
            topicTitlesByTargetThread = titlesByTarget,
        )
    }

    suspend fun <T> scan(
        taskId: Long,
        sourceChatId: Long,
        targetChatId: Long,
        settings: CloneSettings,
        gateway: HybridScanGateway<T>,
        timeoutMs: Long = CloneReliabilityExecutor.DEFAULT_TIMEOUT_MS,
        delayFn: (suspend (Long) -> Unit)? = null,
        onFloodWaitTick: (suspend (Int) -> Unit)? = null,
        onScanProgress: (suspend (scannedSoFar: Int) -> Unit)? = null,
    ): PreScanResult<T> {
        val topicMapping = mapForumTopics(
            sourceChatId = sourceChatId,
            targetChatId = targetChatId,
            gateway = gateway,
            timeoutMs = timeoutMs,
            delayFn = delayFn,
            onFloodWaitTick = onFloodWaitTick,
        )
        val merged = LinkedHashMap<Long, CloneableMessage<T>>()

        // 1. Walk GetChatHistory strictly from newest -> oldest, retrying empty cache misses up to 3x (1.5s)
        var cursorId = 0L
        var safetyPages = 0
        while (safetyPages < 500) {
            safetyPages++
            var page: List<CloneableMessage<T>> = emptyList()
            var emptyAttempt = 0
            while (emptyAttempt <= HISTORY_CACHE_MISS_RETRIES) {
                page = runWithReliability(timeoutMs, delayFn, onFloodWaitTick) {
                    gateway.fetchHistoryPage(sourceChatId, cursorId, 100)
                }
                if (page.isNotEmpty() || emptyAttempt == HISTORY_CACHE_MISS_RETRIES) {
                    break
                }
                emptyAttempt++
                if (delayFn != null) delayFn(HISTORY_CACHE_MISS_DELAY_MS) else delay(HISTORY_CACHE_MISS_DELAY_MS)
            }

            if (page.isEmpty()) break

            var addedNew = false
            for (msg in page) {
                if (!merged.containsKey(msg.id)) {
                    addedNew = true
                }
                merged[msg.id] = msg
            }

            val oldestId = page.minOf { it.id }
            if (oldestId == cursorId && !addedNew) break
            if (cursorId > 0L && oldestId >= cursorId) break
            cursorId = oldestId
            onScanProgress?.invoke(merged.size)
        }

        // 2. Complement with server-backed SearchChatMessages across media filters
        for (filter in SearchFilterKind.entries) {
            var searchCursor = 0L
            var searchPages = 0
            while (searchPages < 500) {
                searchPages++
                val res = runWithReliability(timeoutMs, delayFn, onFloodWaitTick) {
                    gateway.searchChatMessages(sourceChatId, filter, searchCursor, 100)
                }
                if (res.messages.isEmpty()) break

                for (msg in res.messages) {
                    merged[msg.id] = msg
                }
                onScanProgress?.invoke(merged.size)

                val nextId = res.nextFromMessageId
                if (nextId == 0L || nextId == searchCursor) break
                searchCursor = nextId
            }
        }

        // 3. Deduplicate, sort chronologically (oldest -> newest), classify & apply topic mapping
        val ordered = merged.values.sortedBy { it.id }
        var videoCount = 0
        var photoCount = 0
        var otherCount = 0
        var filteredSkippedCount = 0
        val queuedItems = mutableListOf<CloneMessageEntity>()
        val remappedMessages = LinkedHashMap<Long, CloneableMessage<T>>(ordered.size)

        for (rawMsg in ordered) {
            if (rawMsg.type == CloneMessageType.UNSUPPORTED) {
                continue
            }

            if (!CloneBatchPlanner.isAllowedBySettings(rawMsg.type, settings)) {
                filteredSkippedCount++
                continue
            }

            when (rawMsg.type) {
                CloneMessageType.VIDEO -> videoCount++
                CloneMessageType.PHOTO -> photoCount++
                else -> otherCount++
            }

            val resolvedTargetThread = if (topicMapping.targetIsForum) {
                topicMapping.threadMap[rawMsg.originThreadId] ?: 0L
            } else {
                0L
            }

            val updatedMsg = rawMsg.copy(targetThreadId = resolvedTargetThread)
            remappedMessages[updatedMsg.id] = updatedMsg

            queuedItems.add(
                CloneMessageEntity(
                    taskId = taskId,
                    messageId = updatedMsg.id,
                    albumId = updatedMsg.mediaAlbumId,
                    originThreadId = updatedMsg.originThreadId,
                    targetThreadId = resolvedTargetThread,
                    mediaType = updatedMsg.type.name,
                    status = CloneMessageStatus.PENDING,
                )
            )
        }

        return PreScanResult(
            totalEligible = queuedItems.size,
            videoCount = videoCount,
            photoCount = photoCount,
            otherCount = otherCount,
            topicCount = topicMapping.topicCount,
            filteredSkippedCount = filteredSkippedCount,
            targetIsForum = topicMapping.targetIsForum,
            queuedItems = queuedItems,
            messagesById = remappedMessages,
            topicTitlesByTargetThread = topicMapping.topicTitlesByTargetThread,
        )
    }
}
