package com.teleclone.app.ui.screens

import com.teleclone.app.data.model.BatchModeConfig
import com.teleclone.app.data.model.BatchModeValidator
import com.teleclone.app.data.model.BatchValidationResult
import com.teleclone.app.data.model.TelegramChatItem
import com.teleclone.app.data.model.TopicSelectionState
import com.teleclone.app.data.telegram.ForumTopicDescriptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Pure state & coroutine coordinator for chat, forum topic, and batch-mode selection,
 * decoupled from Android Context for deterministic unit testing of ViewModel transitions.
 */
class CloneSelectionCoordinator(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val loadTopicsFn: suspend (chatId: Long, forceRefresh: Boolean) -> List<ForumTopicDescriptor>,
) {
    private val _selectedSourceId = MutableStateFlow<Long?>(null)
    val selectedSourceId: StateFlow<Long?> = _selectedSourceId.asStateFlow()

    private val _selectedTargetId = MutableStateFlow<Long?>(null)
    val selectedTargetId: StateFlow<Long?> = _selectedTargetId.asStateFlow()

    private val _topicState = MutableStateFlow(TopicSelectionState())
    val topicState: StateFlow<TopicSelectionState> = _topicState.asStateFlow()

    private val _batchModeConfig = MutableStateFlow(BatchModeConfig())
    val batchModeConfig: StateFlow<BatchModeConfig> = _batchModeConfig.asStateFlow()

    val batchValidation: StateFlow<BatchValidationResult> = _batchModeConfig
        .map { BatchModeValidator.validate(it) }
        .flowOn(defaultDispatcher)
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = BatchModeValidator.validate(BatchModeConfig()),
        )

    private var sourceTopicsJob: Job? = null
    private var targetTopicsJob: Job? = null

    fun selectSourceChat(chat: TelegramChatItem?) {
        val chatId = chat?.id
        _selectedSourceId.value = chatId
        sourceTopicsJob?.cancel()
        if (chat == null) {
            _topicState.update {
                it.copy(
                    sourceIsForum = false,
                    sourceTopics = emptyList(),
                    isLoadingSourceTopics = false,
                    sourceTopicsError = null,
                    selectedSourceTopicId = ForumTopicDescriptor.ALL_TOPICS_ID,
                )
            }
            return
        }

        val isForum = chat.isForum
        _topicState.update {
            it.copy(
                sourceIsForum = isForum,
                sourceTopics = emptyList(),
                isLoadingSourceTopics = isForum,
                sourceTopicsError = null,
                selectedSourceTopicId = ForumTopicDescriptor.ALL_TOPICS_ID,
            )
        }
        if (isForum) {
            loadSourceTopics(chat.id, forceRefresh = false)
        }
    }

    fun selectTargetChat(chat: TelegramChatItem?) {
        val chatId = chat?.id
        _selectedTargetId.value = chatId
        targetTopicsJob?.cancel()
        if (chat == null) {
            _topicState.update {
                it.copy(
                    targetIsForum = false,
                    targetTopics = emptyList(),
                    isLoadingTargetTopics = false,
                    targetTopicsError = null,
                    selectedTargetTopicId = ForumTopicDescriptor.TARGET_AUTO_MIRROR_ID,
                )
            }
            return
        }

        val isForum = chat.isForum
        _topicState.update {
            it.copy(
                targetIsForum = isForum,
                targetTopics = emptyList(),
                isLoadingTargetTopics = isForum,
                targetTopicsError = null,
                selectedTargetTopicId = ForumTopicDescriptor.TARGET_AUTO_MIRROR_ID,
            )
        }
        if (isForum) {
            loadTargetTopics(chat.id, forceRefresh = false)
        }
    }

    fun retryLoadSourceTopics() {
        val id = _selectedSourceId.value ?: return
        if (_topicState.value.sourceIsForum) {
            loadSourceTopics(id, forceRefresh = true)
        }
    }

    fun retryLoadTargetTopics() {
        val id = _selectedTargetId.value ?: return
        if (_topicState.value.targetIsForum) {
            loadTargetTopics(id, forceRefresh = true)
        }
    }

    private fun loadSourceTopics(chatId: Long, forceRefresh: Boolean) {
        sourceTopicsJob?.cancel()
        sourceTopicsJob = scope.launch {
            _topicState.update {
                it.copy(isLoadingSourceTopics = true, sourceTopicsError = null)
            }
            try {
                val loaded = withContext(ioDispatcher) {
                    loadTopicsFn(chatId, forceRefresh)
                }
                if (_selectedSourceId.value == chatId) {
                    _topicState.update {
                        it.copy(
                            sourceTopics = loaded,
                            isLoadingSourceTopics = false,
                            sourceTopicsError = null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_selectedSourceId.value == chatId) {
                    _topicState.update {
                        it.copy(
                            isLoadingSourceTopics = false,
                            sourceTopicsError = e.message ?: "Erro ao carregar tópicos do fórum",
                        )
                    }
                }
            }
        }
    }

    private fun loadTargetTopics(chatId: Long, forceRefresh: Boolean) {
        targetTopicsJob?.cancel()
        targetTopicsJob = scope.launch {
            _topicState.update {
                it.copy(isLoadingTargetTopics = true, targetTopicsError = null)
            }
            try {
                val loaded = withContext(ioDispatcher) {
                    loadTopicsFn(chatId, forceRefresh)
                }
                if (_selectedTargetId.value == chatId) {
                    _topicState.update {
                        it.copy(
                            targetTopics = loaded,
                            isLoadingTargetTopics = false,
                            targetTopicsError = null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_selectedTargetId.value == chatId) {
                    _topicState.update {
                        it.copy(
                            isLoadingTargetTopics = false,
                            targetTopicsError = e.message ?: "Erro ao carregar tópicos do destino",
                        )
                    }
                }
            }
        }
    }

    fun selectSourceTopic(topicId: Long) {
        _topicState.update { it.copy(selectedSourceTopicId = topicId) }
    }

    fun selectTargetTopic(topicId: Long) {
        _topicState.update { it.copy(selectedTargetTopicId = topicId) }
    }

    fun resetSelections() {
        sourceTopicsJob?.cancel()
        targetTopicsJob?.cancel()
        _selectedSourceId.value = null
        _selectedTargetId.value = null
        _topicState.value = TopicSelectionState()
    }

    fun toggleBatchMode() {
        _batchModeConfig.update { it.copy(isBatchMode = !it.isBatchMode) }
    }

    fun updateBatchBlockSize(text: String) {
        val filtered = text.filter { it.isDigit() }
        _batchModeConfig.update { it.copy(blockSizeText = filtered) }
    }

    fun updateBatchJitterMin(text: String) {
        val filtered = text.filter { it.isDigit() || it == '.' || it == ',' }
        _batchModeConfig.update { it.copy(jitterMinText = filtered) }
    }

    fun updateBatchJitterMax(text: String) {
        val filtered = text.filter { it.isDigit() || it == '.' || it == ',' }
        _batchModeConfig.update { it.copy(jitterMaxText = filtered) }
    }

    fun updateBatchAutoPauseFloodWait(enabled: Boolean) {
        _batchModeConfig.update { it.copy(autoPauseFloodWait = enabled) }
    }

    fun updateBatchVariableJitter(enabled: Boolean) {
        _batchModeConfig.update { it.copy(variableJitterEnabled = enabled) }
    }

    fun updateBatchPreserveAlbumIntegrity(enabled: Boolean) {
        _batchModeConfig.update { it.copy(preserveAlbumIntegrity = enabled) }
    }

    fun updateBatchRiskAccepted(accepted: Boolean) {
        _batchModeConfig.update { it.copy(riskAccepted = accepted) }
    }

    fun updateBatchPrefetchEnabled(enabled: Boolean) {
        _batchModeConfig.update { it.copy(prefetchEnabled = enabled) }
    }
}
