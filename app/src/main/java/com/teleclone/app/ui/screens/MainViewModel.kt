package com.teleclone.app.ui.screens

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.teleclone.app.data.local.AppDatabase
import com.teleclone.app.data.local.ReportExporter
import com.teleclone.app.data.local.SettingsDataStore
import com.teleclone.app.data.model.AuthState
import com.teleclone.app.data.model.BatchModeConfig
import com.teleclone.app.data.model.BatchModeValidator
import com.teleclone.app.data.model.BatchValidationResult
import com.teleclone.app.data.model.CloneCheckpointEntity
import com.teleclone.app.data.model.CloneProgressState
import com.teleclone.app.data.model.CloneSettings
import com.teleclone.app.data.model.CloneTaskEntity
import com.teleclone.app.data.model.CloneTaskStatus
import com.teleclone.app.data.model.HomunculusAppearance
import com.teleclone.app.data.model.HomunculusBackdropMode
import com.teleclone.app.data.model.HomunculusVariant
import com.teleclone.app.data.model.TelegramChatItem
import com.teleclone.app.data.model.TopicSelectionState
import com.teleclone.app.data.model.UserProfile
import com.teleclone.app.data.telegram.TdLibManager
import com.teleclone.app.service.CloneForegroundService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val dao = database.cloneTaskDao()
    private val messageDao = database.cloneMessageDao()
    private val checkpointDao = database.cloneCheckpointDao()
    private val settingsDataStore = SettingsDataStore(application)

    private val selectionCoordinator = CloneSelectionCoordinator(
        scope = viewModelScope,
        ioDispatcher = Dispatchers.IO,
        defaultDispatcher = Dispatchers.Default,
        loadTopicsFn = { chatId, forceRefresh ->
            TdLibManager.loadForumTopics(chatId, forceRefresh = forceRefresh)
        },
    )

    val authState: StateFlow<AuthState> = TdLibManager.authState

    val cloneSettings: StateFlow<CloneSettings> = settingsDataStore.cloneSettingsFlow
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Eagerly, CloneSettings())

    val homunculusAppearance: StateFlow<HomunculusAppearance> = settingsDataStore.homunculusAppearanceFlow
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Eagerly, HomunculusAppearance())

    val activeDbTask: StateFlow<CloneTaskEntity?> = dao.observeActiveTask()
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val totalClonedMessages: StateFlow<Int> = dao.observeTotalClonedMessages()
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val serviceProgress: StateFlow<CloneProgressState> = CloneForegroundService.progressState

    val batchModeConfig: StateFlow<BatchModeConfig> = selectionCoordinator.batchModeConfig
    val batchValidation: StateFlow<BatchValidationResult> = selectionCoordinator.batchValidation
    val selectedSourceId: StateFlow<Long?> = selectionCoordinator.selectedSourceId
    val selectedTargetId: StateFlow<Long?> = selectionCoordinator.selectedTargetId
    val topicSelectionState: StateFlow<TopicSelectionState> = selectionCoordinator.topicState

    val selectedPairCheckpoint: StateFlow<CloneCheckpointEntity?> = combine(
        selectedSourceId,
        selectedTargetId,
        topicSelectionState,
    ) { srcId, tgtId, topicState ->
        Triple(srcId, tgtId, topicState.selectedSourceTopicId)
    }.flatMapLatest { (srcId, tgtId, topicId) ->
        if (srcId != null && tgtId != null && srcId != tgtId) {
            checkpointDao.observeCheckpoint(srcId, tgtId, topicId)
        } else {
            flowOf(null)
        }
    }.flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _chats = MutableStateFlow<List<TelegramChatItem>>(emptyList())
    val chats: StateFlow<List<TelegramChatItem>> = _chats.asStateFlow()

    private val _isLoadingChats = MutableStateFlow(false)
    val isLoadingChats: StateFlow<Boolean> = _isLoadingChats.asStateFlow()

    private val _chatsError = MutableStateFlow<String?>(null)
    val chatsError: StateFlow<String?> = _chatsError.asStateFlow()

    private val _userProfile = MutableStateFlow<UserProfile?>(null)
    val userProfile: StateFlow<UserProfile?> = _userProfile.asStateFlow()

    private val _cacheSizeMb = MutableStateFlow(0.0)
    val cacheSizeMb: StateFlow<Double> = _cacheSizeMb.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _lastKnownAuthStep = MutableStateFlow<AuthState>(AuthState.WaitApiCredentials)
    val lastKnownAuthStep: StateFlow<AuthState> = _lastKnownAuthStep.asStateFlow()

    private val _reportExportMessage = MutableStateFlow<String?>(null)
    val reportExportMessage: StateFlow<String?> = _reportExportMessage.asStateFlow()

    private val isStartingCloning = java.util.concurrent.atomic.AtomicBoolean(false)

    init {
        viewModelScope.launch {
            authState.collect { state ->
                when (state) {
                    is AuthState.WaitApiCredentials,
                    is AuthState.WaitPhoneNumber,
                    is AuthState.WaitCode,
                    is AuthState.WaitPassword -> {
                        _lastKnownAuthStep.value = state
                        _authError.value = null
                    }
                    is AuthState.Error -> {
                        _authError.value = state.msg
                    }
                    is AuthState.Ready -> {
                        _authError.value = null
                        refreshUserProfile()
                        refreshChats()
                    }
                    is AuthState.Loading -> Unit
                }
            }
        }
        refreshCacheSize()
    }

    fun selectSourceChat(chatId: Long) {
        val item = _chats.value.firstOrNull { it.id == chatId }
        selectionCoordinator.selectSourceChat(item)
    }

    fun selectTargetChat(chatId: Long) {
        val item = _chats.value.firstOrNull { it.id == chatId }
        selectionCoordinator.selectTargetChat(item)
    }

    fun selectSourceTopic(topicId: Long) {
        selectionCoordinator.selectSourceTopic(topicId)
    }

    fun selectTargetTopic(topicId: Long) {
        selectionCoordinator.selectTargetTopic(topicId)
    }

    fun retryLoadSourceTopics() {
        selectionCoordinator.retryLoadSourceTopics()
    }

    fun retryLoadTargetTopics() {
        selectionCoordinator.retryLoadTargetTopics()
    }

    fun clearSelectedCheckpoint() {
        val srcId = selectedSourceId.value ?: return
        val tgtId = selectedTargetId.value ?: return
        val topicId = topicSelectionState.value.selectedSourceTopicId
        viewModelScope.launch(Dispatchers.IO) {
            checkpointDao.clearCheckpoint(srcId, tgtId, topicId)
        }
    }

    fun toggleBatchMode() = selectionCoordinator.toggleBatchMode()

    fun updateBatchBlockSize(text: String) = selectionCoordinator.updateBatchBlockSize(text)

    fun updateBatchJitterMin(text: String) = selectionCoordinator.updateBatchJitterMin(text)

    fun updateBatchJitterMax(text: String) = selectionCoordinator.updateBatchJitterMax(text)

    fun updateBatchAutoPauseFloodWait(enabled: Boolean) =
        selectionCoordinator.updateBatchAutoPauseFloodWait(enabled)

    fun updateBatchVariableJitter(enabled: Boolean) =
        selectionCoordinator.updateBatchVariableJitter(enabled)

    fun updateBatchPreserveAlbumIntegrity(enabled: Boolean) =
        selectionCoordinator.updateBatchPreserveAlbumIntegrity(enabled)

    fun updateBatchRiskAccepted(accepted: Boolean) =
        selectionCoordinator.updateBatchRiskAccepted(accepted)

    fun updateBatchPrefetchEnabled(enabled: Boolean) =
        selectionCoordinator.updateBatchPrefetchEnabled(enabled)

    fun submitApiCredentials(apiIdText: String, apiHash: String) {
        val parsedId = apiIdText.trim().toIntOrNull()
        if (parsedId == null || parsedId <= 0) {
            _authError.value = "Informe um API_ID numérico válido"
            return
        }
        if (apiHash.trim().length < 10) {
            _authError.value = "Informe um API_HASH válido"
            return
        }
        _authError.value = null
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                TdLibManager.submitApiCredentials(parsedId, apiHash)
            }
            res.onFailure { _authError.value = it.message ?: "Erro ao validar API_ID / API_HASH" }
        }
    }

    fun submitPhoneNumber(phone: String) {
        if (phone.isBlank()) {
            _authError.value = "Informe o número de telefone com código do país"
            return
        }
        _authError.value = null
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                TdLibManager.submitPhoneNumber(phone)
            }
            res.onFailure { _authError.value = it.message ?: "Erro ao enviar telefone" }
        }
    }

    fun submitCode(code: String) {
        if (code.isBlank()) {
            _authError.value = "Informe o código recebido"
            return
        }
        _authError.value = null
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                TdLibManager.submitCode(code)
            }
            res.onFailure { _authError.value = it.message ?: "Código inválido" }
        }
    }

    fun submitPassword(password: String) {
        if (password.isBlank()) {
            _authError.value = "Informe a senha de verificação em duas etapas"
            return
        }
        _authError.value = null
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                TdLibManager.submitPassword(password)
            }
            res.onFailure { _authError.value = it.message ?: "Senha incorreta" }
        }
    }

    fun backToApiCredentials() {
        _authError.value = null
        TdLibManager.resetToApiCredentials()
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun refreshChats(forceRefresh: Boolean = false) {
        if (_isLoadingChats.value) return
        viewModelScope.launch {
            _isLoadingChats.value = true
            _chatsError.value = null
            try {
                val loaded = withContext(Dispatchers.IO) {
                    TdLibManager.loadUserChats(forceRefresh = forceRefresh)
                }
                _chats.value = loaded
            } catch (e: Exception) {
                _chatsError.value = e.message ?: "Erro ao carregar canais"
            } finally {
                _isLoadingChats.value = false
            }
        }
    }

    fun refreshUserProfile() {
        viewModelScope.launch {
            _userProfile.value = withContext(Dispatchers.IO) {
                TdLibManager.getCurrentUserProfile()
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                TdLibManager.logout()
            }
            _chats.value = emptyList()
            _userProfile.value = null
            selectionCoordinator.resetSelections()
        }
    }

    fun startCloning(context: Context, source: TelegramChatItem, target: TelegramChatItem) {
        if (!isStartingCloning.compareAndSet(false, true)) {
            return
        }
        try {
            val currentActive = serviceProgress.value.activeTask ?: activeDbTask.value
            if (CloneTaskStatus.isActiveOrRunning(currentActive?.status) ||
                currentActive?.status == CloneTaskStatus.COMPLETED
            ) {
                return
            }
            if (source.id == target.id) return

            val config = batchModeConfig.value
            val validation = BatchModeValidator.validate(config)
            if (!BatchModeValidator.canStartCloning(
                    hasValidSourceAndTarget = true,
                    isTaskRunning = false,
                    config = config,
                    validation = validation,
                )
            ) {
                return
            }

            val topicState = topicSelectionState.value
            val sourceTopicId = if (source.isForum) topicState.selectedSourceTopicId else 0L
            val sourceTopicTitle = if (source.isForum) topicState.selectedSourceTopicTitle else ""
            val targetTopicId = if (target.isForum) topicState.selectedTargetTopicId else 0L
            val targetTopicTitle = if (target.isForum) topicState.selectedTargetTopicTitle else ""

            val generateCodes = cloneSettings.value.generateCodeIndex
            if (config.isBatchMode) {
                val minMs = ((validation.jitterMinSeconds ?: 5.0) * 1000.0).toLong().coerceAtLeast(0L)
                val maxMs = ((validation.jitterMaxSeconds ?: 8.0) * 1000.0).toLong().coerceAtLeast(minMs)
                CloneForegroundService.startCloning(
                    context = context,
                    sourceChatId = source.id,
                    sourceTitle = source.title,
                    targetChatId = target.id,
                    targetTitle = target.title,
                    isBatchMode = true,
                    batchBlockSize = validation.blockSize ?: 100,
                    batchJitterMinMs = minMs,
                    batchJitterMaxMs = maxMs,
                    preserveAlbumIntegrity = config.preserveAlbumIntegrity,
                    prefetchEnabled = config.prefetchEnabled,
                    generateCodeIndex = generateCodes,
                    sourceTopicId = sourceTopicId,
                    sourceTopicTitle = sourceTopicTitle,
                    targetTopicId = targetTopicId,
                    targetTopicTitle = targetTopicTitle,
                )
            } else {
                CloneForegroundService.startCloning(
                    context = context,
                    sourceChatId = source.id,
                    sourceTitle = source.title,
                    targetChatId = target.id,
                    targetTitle = target.title,
                    isBatchMode = false,
                    generateCodeIndex = generateCodes,
                    sourceTopicId = sourceTopicId,
                    sourceTopicTitle = sourceTopicTitle,
                    targetTopicId = targetTopicId,
                    targetTopicTitle = targetTopicTitle,
                )
            }
        } finally {
            viewModelScope.launch {
                kotlinx.coroutines.delay(1000L)
                isStartingCloning.set(false)
            }
        }
    }

    fun pauseCloning(context: Context) {
        CloneForegroundService.pauseCloning(context)
    }

    fun resumeCloning(context: Context, taskId: Long) {
        CloneForegroundService.resumeCloning(context, taskId)
    }

    fun cancelCloning(context: Context) {
        val activeFromService = serviceProgress.value.activeTask
        if (activeFromService != null) {
            // Let CloneForegroundService cancel its job first and clean up atomically
            CloneForegroundService.cancelCloning(context)
            return
        }
        viewModelScope.launch {
            val task = activeDbTask.value
            if (task != null) {
                withContext(Dispatchers.IO) {
                    messageDao.deleteForTask(task.id)
                    dao.deleteById(task.id)
                }
            }
            CloneForegroundService.cancelCloning(context)
        }
    }

    fun acknowledgeCompletedTask(context: Context) {
        _reportExportMessage.value = null
        viewModelScope.launch {
            val task = serviceProgress.value.activeTask ?: activeDbTask.value
            CloneForegroundService.dismissCompleted(context)
            if (task != null) {
                withContext(Dispatchers.IO) {
                    messageDao.deleteForTask(task.id)
                    dao.updateStatus(task.id, CloneTaskStatus.ARCHIVED, System.currentTimeMillis())
                }
            }
        }
    }

    fun saveExecutionReport(context: Context, task: CloneTaskEntity) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                ReportExporter.saveToDownloads(context, task)
            }
            _reportExportMessage.value = result.fold(
                onSuccess = { "Salvo em Downloads: ${it.fileName}" },
                onFailure = { "Falha ao salvar relatório: ${it.message ?: "erro desconhecido"}" },
            )
        }
    }

    fun clearReportExportMessage() {
        _reportExportMessage.value = null
    }

    fun updateDelaySeconds(value: Float) {
        viewModelScope.launch(Dispatchers.IO) { settingsDataStore.updateDelaySeconds(value) }
    }

    fun updateIncludeText(value: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsDataStore.updateIncludeText(value) }
    }

    fun updateIncludePhotos(value: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsDataStore.updateIncludePhotos(value) }
    }

    fun updateIncludeVideos(value: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsDataStore.updateIncludeVideos(value) }
    }

    fun updateIncludeAudio(value: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsDataStore.updateIncludeAudio(value) }
    }

    fun updateIncludeDocuments(value: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsDataStore.updateIncludeDocuments(value) }
    }

    fun updateStripMentionsAndLinks(value: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsDataStore.updateStripMentionsAndLinks(value) }
    }

    fun updateCustomSignature(value: String) {
        viewModelScope.launch(Dispatchers.IO) { settingsDataStore.updateCustomSignature(value) }
    }

    fun updateGenerateCodeIndex(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsDataStore.updateGenerateCodeIndex(enabled) }
    }

    fun toggleHomunculusVariant() {
        val next = homunculusAppearance.value.variant.toggled()
        viewModelScope.launch(Dispatchers.IO) { settingsDataStore.updateHomunculusVariant(next) }
    }

    fun setHomunculusVariant(variant: HomunculusVariant) {
        viewModelScope.launch(Dispatchers.IO) { settingsDataStore.updateHomunculusVariant(variant) }
    }

    fun setHomunculusBackdrop(mode: HomunculusBackdropMode) {
        viewModelScope.launch(Dispatchers.IO) { settingsDataStore.updateHomunculusBackdrop(mode) }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                calculateDirSize(getApplication<Application>().cacheDir)
            }
            _cacheSizeMb.value = bytes / (1024.0 * 1024.0)
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                deleteDirContents(getApplication<Application>().cacheDir)
            }
            refreshCacheSize()
        }
    }

    private fun calculateDirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var total = 0L
        dir.listFiles()?.forEach { file ->
            total += if (file.isDirectory) calculateDirSize(file) else file.length()
        }
        return total
    }

    private fun deleteDirContents(dir: File?) {
        if (dir == null || !dir.exists()) return
        dir.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                deleteDirContents(file)
            }
            file.delete()
        }
    }
}
