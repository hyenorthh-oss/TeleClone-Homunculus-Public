package com.teleclone.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import com.teleclone.app.MainActivity
import com.teleclone.app.data.local.AppDatabase
import com.teleclone.app.data.local.SettingsDataStore
import com.teleclone.app.data.model.CloneCheckpointEntity
import com.teleclone.app.data.model.CloneMessageEntity
import com.teleclone.app.data.model.CloneProgressState
import com.teleclone.app.data.model.CloneTaskEntity
import com.teleclone.app.data.model.CloneTaskStatus
import com.teleclone.app.data.telegram.CloneSessionRunner
import com.teleclone.app.data.telegram.RateSnapshot
import com.teleclone.app.data.telegram.TaskQueueStore
import com.teleclone.app.data.telegram.TdLibManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CloneForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var cloneJob: Job? = null

    @Volatile
    private var activeLoopTask: CloneTaskEntity? = null

    @Volatile
    private var lastProgressDispatchMs: Long = 0L

    @Volatile
    private var lastDispatchedClonedCount: Int = -1

    @Volatile
    private var latestRateSnapshot: RateSnapshot = RateSnapshot(0.0, 0.0, null)

    @Volatile
    private var latestActiveCode: String? = null

    @Volatile
    private var wakeLock: PowerManager.WakeLock? = null

    private lateinit var database: AppDatabase
    private lateinit var settingsDataStore: SettingsDataStore
    private lateinit var notificationManager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(applicationContext)
        settingsDataStore = SettingsDataStore(applicationContext)
        notificationManager = getSystemService(NotificationManager::class.java)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val sourceId = intent.getLongExtra(EXTRA_SOURCE_CHAT_ID, 0L)
                val sourceTitle = intent.getStringExtra(EXTRA_SOURCE_TITLE).orEmpty()
                val targetId = intent.getLongExtra(EXTRA_TARGET_CHAT_ID, 0L)
                val targetTitle = intent.getStringExtra(EXTRA_TARGET_TITLE).orEmpty()
                val existingTaskId = intent.getLongExtra(EXTRA_TASK_ID, 0L)
                val isBatchMode = intent.getBooleanExtra(EXTRA_IS_BATCH_MODE, false)
                val blockSize = intent.getIntExtra(EXTRA_BATCH_BLOCK_SIZE, 1).coerceAtLeast(1)
                val jitterMinMs = intent.getLongExtra(EXTRA_BATCH_JITTER_MIN_MS, 2500L).coerceAtLeast(0L)
                val jitterMaxMs = intent.getLongExtra(EXTRA_BATCH_JITTER_MAX_MS, jitterMinMs).coerceAtLeast(jitterMinMs)
                val preserveAlbumIntegrity = intent.getBooleanExtra(EXTRA_PRESERVE_ALBUM_INTEGRITY, true)
                val prefetchEnabled = intent.getBooleanExtra(EXTRA_PREFETCH_ENABLED, false)
                val generateCodeIndex = intent.getBooleanExtra(EXTRA_GENERATE_CODE_INDEX, false)
                val sourceTopicId = intent.getLongExtra(EXTRA_SOURCE_TOPIC_ID, 0L)
                val sourceTopicTitle = intent.getStringExtra(EXTRA_SOURCE_TOPIC_TITLE).orEmpty()
                val targetTopicId = intent.getLongExtra(EXTRA_TARGET_TOPIC_ID, 0L)
                val targetTopicTitle = intent.getStringExtra(EXTRA_TARGET_TOPIC_TITLE).orEmpty()

                startForegroundCompat(
                    buildNotification(
                        sourceTitle = sourceTitle,
                        targetTitle = targetTitle,
                        cloned = 0,
                        total = 0,
                        statusText = "Preparando clonagem em lotes paginados...",
                        isPaused = false,
                        isCompleted = false,
                    )
                )
                startOrResumeCloning(
                    sourceChatId = sourceId,
                    sourceTitle = sourceTitle,
                    targetChatId = targetId,
                    targetTitle = targetTitle,
                    existingTaskId = existingTaskId,
                    isBatchMode = isBatchMode,
                    blockSize = blockSize,
                    jitterMinMs = jitterMinMs,
                    jitterMaxMs = jitterMaxMs,
                    preserveAlbumIntegrity = preserveAlbumIntegrity,
                    prefetchEnabled = prefetchEnabled,
                    generateCodeIndex = generateCodeIndex,
                    sourceTopicId = sourceTopicId,
                    sourceTopicTitle = sourceTopicTitle,
                    targetTopicId = targetTopicId,
                    targetTopicTitle = targetTopicTitle,
                )
            }
            ACTION_PAUSE -> {
                pauseActiveCloning()
            }
            ACTION_RESUME -> {
                val taskId = intent.getLongExtra(EXTRA_TASK_ID, 0L)
                val current = activeLoopTask ?: _progressState.value.activeTask
                startForegroundCompat(
                    buildNotification(
                        sourceTitle = current?.sourceTitle.orEmpty(),
                        targetTitle = current?.targetTitle.orEmpty(),
                        cloned = current?.clonedCount ?: 0,
                        total = current?.totalMessagesEstimate ?: 0,
                        statusText = "Retomando clonagem...",
                        isPaused = false,
                        isCompleted = false,
                    )
                )
                resumeTaskById(taskId)
            }
            ACTION_CANCEL -> {
                cancelActiveCloning()
            }
            ACTION_DISMISS_COMPLETED -> {
                dismissCompletedTask()
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        try {
            val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = powerManager?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "TeleCloneHomunculus::CloneWakeLock"
            )?.apply {
                setReferenceCounted(false)
                acquire(6 * 60 * 60 * 1000L) // 6h timeout
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to acquire wake lock", e)
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to release wake lock", e)
        } finally {
            wakeLock = null
        }
    }

    private fun startOrResumeCloning(
        sourceChatId: Long,
        sourceTitle: String,
        targetChatId: Long,
        targetTitle: String,
        existingTaskId: Long,
        isBatchMode: Boolean,
        blockSize: Int,
        jitterMinMs: Long,
        jitterMaxMs: Long,
        preserveAlbumIntegrity: Boolean,
        prefetchEnabled: Boolean,
        generateCodeIndex: Boolean,
        sourceTopicId: Long,
        sourceTopicTitle: String,
        targetTopicId: Long,
        targetTopicTitle: String,
    ) {
        cloneJob?.cancel()
        lastDispatchedClonedCount = -1
        lastProgressDispatchMs = 0L
        acquireWakeLock()
        cloneJob = serviceScope.launch {
            val dao = database.cloneTaskDao()
            val now = System.currentTimeMillis()
            val task: CloneTaskEntity = if (existingTaskId > 0L) {
                dao.getById(existingTaskId)?.copy(
                    status = CloneTaskStatus.RUNNING,
                    updatedAt = now,
                )?.also { dao.update(it) } ?: createNewTask(
                    sourceChatId = sourceChatId,
                    sourceTitle = sourceTitle,
                    targetChatId = targetChatId,
                    targetTitle = targetTitle,
                    isBatchMode = isBatchMode,
                    blockSize = blockSize,
                    jitterMinMs = jitterMinMs,
                    jitterMaxMs = jitterMaxMs,
                    preserveAlbumIntegrity = preserveAlbumIntegrity,
                    prefetchEnabled = prefetchEnabled,
                    generateCodeIndex = generateCodeIndex,
                    sourceTopicId = sourceTopicId,
                    sourceTopicTitle = sourceTopicTitle,
                    targetTopicId = targetTopicId,
                    targetTopicTitle = targetTopicTitle,
                )
            } else {
                createNewTask(
                    sourceChatId = sourceChatId,
                    sourceTitle = sourceTitle,
                    targetChatId = targetChatId,
                    targetTitle = targetTitle,
                    isBatchMode = isBatchMode,
                    blockSize = blockSize,
                    jitterMinMs = jitterMinMs,
                    jitterMaxMs = jitterMaxMs,
                    preserveAlbumIntegrity = preserveAlbumIntegrity,
                    prefetchEnabled = prefetchEnabled,
                    generateCodeIndex = generateCodeIndex,
                    sourceTopicId = sourceTopicId,
                    sourceTopicTitle = sourceTopicTitle,
                    targetTopicId = targetTopicId,
                    targetTopicTitle = targetTopicTitle,
                )
            }

            runCloningLoop(task)
        }
    }

    private suspend fun createNewTask(
        sourceChatId: Long,
        sourceTitle: String,
        targetChatId: Long,
        targetTitle: String,
        isBatchMode: Boolean,
        blockSize: Int,
        jitterMinMs: Long,
        jitterMaxMs: Long,
        preserveAlbumIntegrity: Boolean,
        prefetchEnabled: Boolean,
        generateCodeIndex: Boolean,
        sourceTopicId: Long,
        sourceTopicTitle: String,
        targetTopicId: Long,
        targetTopicTitle: String,
    ): CloneTaskEntity {
        val task = CloneTaskEntity(
            id = System.currentTimeMillis(),
            sourceChatId = sourceChatId,
            sourceTitle = sourceTitle,
            targetChatId = targetChatId,
            targetTitle = targetTitle,
            lastClonedMessageId = 0L,
            totalMessagesEstimate = 0,
            clonedCount = 0,
            status = CloneTaskStatus.SCANNING,
            updatedAt = System.currentTimeMillis(),
            isBatchMode = isBatchMode,
            batchBlockSize = blockSize,
            batchJitterMinMs = jitterMinMs,
            batchJitterMaxMs = jitterMaxMs,
            preserveAlbumIntegrity = preserveAlbumIntegrity,
            prefetchEnabled = prefetchEnabled,
            generateCodeIndex = generateCodeIndex,
            sourceTopicId = sourceTopicId,
            sourceTopicTitle = sourceTopicTitle,
            targetTopicId = targetTopicId,
            targetTopicTitle = targetTopicTitle,
        )
        database.cloneTaskDao().insert(task)
        return task
    }

    private fun resumeTaskById(taskId: Long) {
        cloneJob?.cancel()
        acquireWakeLock()
        cloneJob = serviceScope.launch {
            val dao = database.cloneTaskDao()
            val task = if (taskId > 0L) dao.getById(taskId) else (activeLoopTask ?: _progressState.value.activeTask)
            if (task != null) {
                val updated = task.copy(
                    status = CloneTaskStatus.RUNNING,
                    updatedAt = System.currentTimeMillis(),
                )
                dao.update(updated)
                runCloningLoop(updated)
            } else {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun pauseActiveCloning() {
        val jobToCancel = cloneJob
        cloneJob = null
        jobToCancel?.cancel()
        releaseWakeLock()

        serviceScope.launch {
            withContext(NonCancellable) {
                val current = activeLoopTask ?: _progressState.value.activeTask ?: return@withContext
                val pausedTask = current.copy(
                    status = CloneTaskStatus.PAUSED,
                    updatedAt = System.currentTimeMillis(),
                )
                activeLoopTask = pausedTask
                database.cloneTaskDao().updateStatus(
                    pausedTask.id,
                    CloneTaskStatus.PAUSED,
                    pausedTask.updatedAt,
                )
                updateProgressState(
                    task = pausedTask,
                    statusText = "Clonagem pausada",
                    floodWaitSeconds = null,
                    isPaused = true,
                    forceImmediate = true,
                )
            }
        }
    }

    private fun cancelActiveCloning() {
        val jobToCancel = cloneJob
        cloneJob = null
        jobToCancel?.cancel()
        releaseWakeLock()

        serviceScope.launch {
            withContext(NonCancellable) {
                val current = activeLoopTask ?: _progressState.value.activeTask
                if (current != null) {
                    database.cloneMessageDao().deleteForTask(current.id)
                    database.cloneTaskDao().deleteById(current.id)
                }
                activeLoopTask = null
                _progressState.value = CloneProgressState()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun dismissCompletedTask() {
        releaseWakeLock()
        serviceScope.launch {
            withContext(NonCancellable) {
                val current = activeLoopTask ?: _progressState.value.activeTask
                if (current != null) {
                    database.cloneMessageDao().deleteForTask(current.id)
                    database.cloneTaskDao().updateStatus(
                        current.id,
                        CloneTaskStatus.ARCHIVED,
                        System.currentTimeMillis(),
                    )
                }
                activeLoopTask = null
                _progressState.value = CloneProgressState()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private suspend fun runCloningLoop(initialTask: CloneTaskEntity) {
        val taskDao = database.cloneTaskDao()
        val msgDao = database.cloneMessageDao()
        val checkpointDao = database.cloneCheckpointDao()
        var currentTask = initialTask
        activeLoopTask = currentTask

        val store = object : TaskQueueStore {
            override suspend fun saveScannedMessages(items: List<CloneMessageEntity>) {
                items.chunked(500).forEach { chunk ->
                    msgDao.insertAllIgnore(chunk)
                }
            }

            override suspend fun getPendingMessages(taskId: Long): List<CloneMessageEntity> {
                return msgDao.getPendingMessages(taskId)
            }

            override suspend fun getPendingMessagesPaged(
                taskId: Long,
                afterMessageId: Long,
                limit: Int,
            ): List<CloneMessageEntity> {
                return msgDao.getPendingMessagesPage(taskId, afterMessageId, limit)
            }

            override suspend fun getMaxMessageId(taskId: Long): Long {
                return msgDao.getMaxMessageId(taskId)
            }

            override suspend fun countByStatus(taskId: Long, status: String): Int {
                return msgDao.countByStatus(taskId, status)
            }

            override suspend fun markSent(taskId: Long, messageIds: List<Long>) {
                messageIds.chunked(500).forEach { chunk ->
                    msgDao.markSentChunk(taskId, chunk)
                }
            }

            override suspend fun markFailedPermanent(taskId: Long, messageIds: List<Long>, reason: String) {
                messageIds.chunked(500).forEach { chunk ->
                    msgDao.markFailedPermanentChunk(taskId, chunk, reason)
                }
            }

            override suspend fun incrementAttempt(taskId: Long, messageIds: List<Long>, reason: String) {
                messageIds.chunked(500).forEach { chunk ->
                    msgDao.incrementAttemptChunk(taskId, chunk, reason)
                }
            }

            override suspend fun updateTask(task: CloneTaskEntity) {
                taskDao.update(task)
            }

            override suspend fun updateDetailedProgress(
                taskId: Long,
                lastClonedMessageId: Long,
                clonedCount: Int,
                failedCount: Int,
                lastFailureReason: String,
                updatedAt: Long,
            ) {
                taskDao.updateDetailedProgress(
                    taskId = taskId,
                    lastClonedMessageId = lastClonedMessageId,
                    clonedCount = clonedCount,
                    failedCount = failedCount,
                    lastFailureReason = lastFailureReason,
                    updatedAt = updatedAt,
                )
            }

            override suspend fun updateStatus(taskId: Long, status: String, updatedAt: Long) {
                taskDao.updateStatus(taskId, status, updatedAt)
            }

            override suspend fun getCheckpoint(
                sourceChatId: Long,
                targetChatId: Long,
                sourceTopicId: Long,
            ): CloneCheckpointEntity? {
                return checkpointDao.getCheckpoint(sourceChatId, targetChatId, sourceTopicId)
            }

            override suspend fun upsertCheckpoint(checkpoint: CloneCheckpointEntity) {
                checkpointDao.upsertCheckpoint(checkpoint)
            }
        }

        val runner = CloneSessionRunner(
            gateway = TdLibManager.createExecutionGateway(),
            store = store,
            settingsProvider = { settingsDataStore.getCloneSettings() },
            onTaskUpdated = { updated ->
                currentTask = updated
                activeLoopTask = updated
            },
            onProgress = { task, statusText, floodWaitSeconds, isPaused, forceImmediate ->
                updateProgressState(
                    task = task,
                    statusText = statusText,
                    floodWaitSeconds = floodWaitSeconds,
                    isPaused = isPaused,
                    forceImmediate = forceImmediate,
                )
            },
            onTelemetry = { snapshot, code ->
                latestRateSnapshot = snapshot
                latestActiveCode = code
            },
            onLogWarning = { msg -> Log.w(TAG, msg) },
        )

        try {
            val completedTask = runner.run(currentTask)
            // Keep completed summary card persisted in Room & _progressState until user taps "Concluído"
            activeLoopTask = completedTask
            stopForeground(STOP_FOREGROUND_DETACH)
            stopSelf()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Cloning loop error", e)
            val errorTask = (activeLoopTask ?: currentTask).copy(
                status = CloneTaskStatus.ERROR,
                lastFailureReason = e.message ?: "falha na clonagem",
                updatedAt = System.currentTimeMillis(),
            )
            activeLoopTask = errorTask
            withContext(NonCancellable) {
                taskDao.update(errorTask)
                updateProgressState(
                    task = errorTask,
                    statusText = "Erro: ${e.message ?: "falha na clonagem"}",
                    floodWaitSeconds = null,
                    isPaused = true,
                    forceImmediate = true,
                )
            }
        } finally {
            releaseWakeLock()
        }
    }

    private fun updateProgressState(
        task: CloneTaskEntity,
        statusText: String,
        floodWaitSeconds: Int?,
        isPaused: Boolean,
        forceImmediate: Boolean = false,
    ) {
        val now = SystemClock.elapsedRealtime()
        val clonedDelta = if (lastDispatchedClonedCount >= 0) {
            (task.clonedCount - lastDispatchedClonedCount).coerceAtLeast(0)
        } else {
            PROGRESS_MESSAGE_STEP
        }
        if (!forceImmediate &&
            floodWaitSeconds == null &&
            !isPaused &&
            task.status == CloneTaskStatus.RUNNING &&
            (now - lastProgressDispatchMs) < PROGRESS_THROTTLE_MS &&
            clonedDelta < PROGRESS_MESSAGE_STEP
        ) {
            return
        }
        lastProgressDispatchMs = now
        lastDispatchedClonedCount = task.clonedCount

        _progressState.value = CloneProgressState(
            activeTask = task,
            statusMessage = statusText,
            floodWaitSeconds = floodWaitSeconds,
            messagesPerMinute = latestRateSnapshot.messagesPerMinute,
            messagesPerHour = latestRateSnapshot.messagesPerHour,
            etaSeconds = latestRateSnapshot.etaSeconds,
            activeCode = latestActiveCode,
        )
        notificationManager.notify(
            NOTIFICATION_ID,
            buildNotification(
                sourceTitle = task.sourceTitle,
                targetTitle = task.targetTitle,
                cloned = task.clonedCount,
                total = task.totalMessagesEstimate,
                statusText = statusText,
                isPaused = isPaused,
                isCompleted = task.status == CloneTaskStatus.COMPLETED,
            )
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Clonagem TeleClone Homunculus",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Progresso da clonagem de canais em segundo plano"
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(
        sourceTitle: String,
        targetTitle: String,
        cloned: Int,
        total: Int,
        statusText: String,
        isPaused: Boolean,
        isCompleted: Boolean,
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val progressLabel = if (total > 0) "$cloned / $total" else "$cloned mensagens"
        val title = if (sourceTitle.isNotBlank() && targetTitle.isNotBlank()) {
            if (isCompleted) "Clonagem Concluída: $sourceTitle \u2192 $targetTitle"
            else "Clonando: $sourceTitle \u2192 $targetTitle"
        } else {
            "TeleClone Homunculus"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText("$progressLabel - $statusText")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentIntent(openAppIntent)
            .setOnlyAlertOnce(true)
            .setOngoing(!isPaused && !isCompleted)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (!isCompleted) {
            val toggleActionIntent = PendingIntent.getService(
                this,
                1,
                Intent(this, CloneForegroundService::class.java).apply {
                    action = if (isPaused) ACTION_RESUME else ACTION_PAUSE
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(
                if (isPaused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause,
                if (isPaused) "Retomar" else "Pausar",
                toggleActionIntent,
            )
        }

        if (isCompleted) {
            builder.setProgress(100, 100, false)
        } else if (total > 0) {
            builder.setProgress(total, cloned.coerceAtMost(total), false)
        } else {
            builder.setProgress(0, 0, true)
        }

        return builder.build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        releaseWakeLock()
        cloneJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "CloneForegroundService"
        private const val CHANNEL_ID = "teleclone_sync_channel"
        private const val NOTIFICATION_ID = 1001
        private const val PROGRESS_THROTTLE_MS = 500L
        private const val PROGRESS_MESSAGE_STEP = 10

        const val ACTION_START = "com.teleclone.app.action.START_CLONE"
        const val ACTION_PAUSE = "com.teleclone.app.action.PAUSE_CLONE"
        const val ACTION_RESUME = "com.teleclone.app.action.RESUME_CLONE"
        const val ACTION_CANCEL = "com.teleclone.app.action.CANCEL_CLONE"
        const val ACTION_DISMISS_COMPLETED = "com.teleclone.app.action.DISMISS_COMPLETED_CLONE"

        const val EXTRA_SOURCE_CHAT_ID = "extra_source_chat_id"
        const val EXTRA_SOURCE_TITLE = "extra_source_title"
        const val EXTRA_TARGET_CHAT_ID = "extra_target_chat_id"
        const val EXTRA_TARGET_TITLE = "extra_target_title"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_IS_BATCH_MODE = "extra_is_batch_mode"
        const val EXTRA_BATCH_BLOCK_SIZE = "extra_batch_block_size"
        const val EXTRA_BATCH_JITTER_MIN_MS = "extra_batch_jitter_min_ms"
        const val EXTRA_BATCH_JITTER_MAX_MS = "extra_batch_jitter_max_ms"
        const val EXTRA_PRESERVE_ALBUM_INTEGRITY = "extra_preserve_album_integrity"
        const val EXTRA_PREFETCH_ENABLED = "extra_prefetch_enabled"
        const val EXTRA_GENERATE_CODE_INDEX = "extra_generate_code_index"
        const val EXTRA_SOURCE_TOPIC_ID = "extra_source_topic_id"
        const val EXTRA_SOURCE_TOPIC_TITLE = "extra_source_topic_title"
        const val EXTRA_TARGET_TOPIC_ID = "extra_target_topic_id"
        const val EXTRA_TARGET_TOPIC_TITLE = "extra_target_topic_title"

        private val _progressState = MutableStateFlow(CloneProgressState())
        val progressState: StateFlow<CloneProgressState> = _progressState.asStateFlow()

        fun startCloning(
            context: Context,
            sourceChatId: Long,
            sourceTitle: String,
            targetChatId: Long,
            targetTitle: String,
            isBatchMode: Boolean = false,
            batchBlockSize: Int = 1,
            batchJitterMinMs: Long = 2500L,
            batchJitterMaxMs: Long = 2500L,
            preserveAlbumIntegrity: Boolean = true,
            prefetchEnabled: Boolean = false,
            generateCodeIndex: Boolean = false,
            sourceTopicId: Long = 0L,
            sourceTopicTitle: String = "",
            targetTopicId: Long = 0L,
            targetTopicTitle: String = "",
        ) {
            val intent = Intent(context, CloneForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SOURCE_CHAT_ID, sourceChatId)
                putExtra(EXTRA_SOURCE_TITLE, sourceTitle)
                putExtra(EXTRA_TARGET_CHAT_ID, targetChatId)
                putExtra(EXTRA_TARGET_TITLE, targetTitle)
                putExtra(EXTRA_IS_BATCH_MODE, isBatchMode)
                putExtra(EXTRA_BATCH_BLOCK_SIZE, batchBlockSize)
                putExtra(EXTRA_BATCH_JITTER_MIN_MS, batchJitterMinMs)
                putExtra(EXTRA_BATCH_JITTER_MAX_MS, batchJitterMaxMs)
                putExtra(EXTRA_PRESERVE_ALBUM_INTEGRITY, preserveAlbumIntegrity)
                putExtra(EXTRA_PREFETCH_ENABLED, prefetchEnabled)
                putExtra(EXTRA_GENERATE_CODE_INDEX, generateCodeIndex)
                putExtra(EXTRA_SOURCE_TOPIC_ID, sourceTopicId)
                putExtra(EXTRA_SOURCE_TOPIC_TITLE, sourceTopicTitle)
                putExtra(EXTRA_TARGET_TOPIC_ID, targetTopicId)
                putExtra(EXTRA_TARGET_TOPIC_TITLE, targetTopicTitle)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun pauseCloning(context: Context) {
            val intent = Intent(context, CloneForegroundService::class.java).apply {
                action = ACTION_PAUSE
            }
            runCatching { context.startService(intent) }
        }

        fun resumeCloning(context: Context, taskId: Long) {
            val intent = Intent(context, CloneForegroundService::class.java).apply {
                action = ACTION_RESUME
                putExtra(EXTRA_TASK_ID, taskId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun cancelCloning(context: Context) {
            val intent = Intent(context, CloneForegroundService::class.java).apply {
                action = ACTION_CANCEL
            }
            runCatching { context.startService(intent) }
        }

        fun dismissCompleted(context: Context) {
            _progressState.value = CloneProgressState()
            val intent = Intent(context, CloneForegroundService::class.java).apply {
                action = ACTION_DISMISS_COMPLETED
            }
            runCatching { context.startService(intent) }
        }
    }
}
