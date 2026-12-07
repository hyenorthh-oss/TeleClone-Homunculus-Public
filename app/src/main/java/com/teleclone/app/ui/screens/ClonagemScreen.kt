package com.teleclone.app.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.teleclone.app.data.model.BatchModeConfig
import com.teleclone.app.data.model.BatchModeValidator
import com.teleclone.app.data.model.BatchValidationResult
import com.teleclone.app.data.model.CloneCheckpointEntity
import com.teleclone.app.data.model.CloneProgressState
import com.teleclone.app.data.model.CloneTaskEntity
import com.teleclone.app.data.model.CloneTaskStatus
import com.teleclone.app.data.model.HomunculusVariant
import com.teleclone.app.data.model.TelegramChatItem
import com.teleclone.app.data.model.TopicSelectionState
import com.teleclone.app.data.telegram.ForumTopicDescriptor
import com.teleclone.app.data.telegram.RateMeter
import com.teleclone.app.ui.homunculus.AlchemicalCard
import com.teleclone.app.ui.homunculus.HomunculusHeader
import com.teleclone.app.ui.homunculus.HomunculusVariantTogglePill
import com.teleclone.app.ui.homunculus.RainbowStatusBox
import com.teleclone.app.ui.homunculus.TopWhiteFlame
import com.teleclone.app.ui.homunculus.alchemicalCardBorder
import com.teleclone.app.ui.theme.LocalHomunculusPalette
import java.util.Locale

private enum class SelectionMode {
    SOURCE,
    TARGET,
}

@Composable
fun ClonagemScreen(
    chats: List<TelegramChatItem>,
    isLoading: Boolean,
    errorMessage: String?,
    serviceProgress: CloneProgressState,
    activeDbTask: CloneTaskEntity?,
    selectedSourceId: Long?,
    selectedTargetId: Long?,
    topicState: TopicSelectionState,
    activeCheckpoint: CloneCheckpointEntity?,
    batchConfig: BatchModeConfig,
    batchValidation: BatchValidationResult,
    generateCodeIndex: Boolean,
    reportExportMessage: String?,
    variant: HomunculusVariant,
    onToggleVariant: () -> Unit,
    onSelectSource: (Long) -> Unit,
    onSelectTarget: (Long) -> Unit,
    onSelectSourceTopic: (Long) -> Unit,
    onSelectTargetTopic: (Long) -> Unit,
    onRetrySourceTopics: () -> Unit,
    onRetryTargetTopics: () -> Unit,
    onClearCheckpoint: () -> Unit,
    onToggleBatchMode: () -> Unit,
    onBatchBlockSizeChange: (String) -> Unit,
    onBatchJitterMinChange: (String) -> Unit,
    onBatchJitterMaxChange: (String) -> Unit,
    onBatchAutoPauseChange: (Boolean) -> Unit,
    onBatchVariableJitterChange: (Boolean) -> Unit,
    onBatchPreserveAlbumChange: (Boolean) -> Unit,
    onBatchRiskAcceptedChange: (Boolean) -> Unit,
    onBatchPrefetchChange: (Boolean) -> Unit,
    onGenerateCodeIndexChange: (Boolean) -> Unit,
    onRefreshChats: () -> Unit,
    onStartCloning: (Context, TelegramChatItem, TelegramChatItem) -> Unit,
    onPauseCloning: (Context) -> Unit,
    onResumeCloning: (Context, Long) -> Unit,
    onCancelCloning: (Context) -> Unit,
    onAcknowledgeCompleted: (Context) -> Unit,
    onSaveReport: (Context, CloneTaskEntity) -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalHomunculusPalette.current

    var selectionMode by rememberSaveable { mutableStateOf(SelectionMode.SOURCE) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val selectedSource by remember(chats, selectedSourceId) {
        derivedStateOf { selectedSourceId?.let { id -> chats.firstOrNull { it.id == id } } }
    }
    val selectedTarget by remember(chats, selectedTargetId) {
        derivedStateOf { selectedTargetId?.let { id -> chats.firstOrNull { it.id == id } } }
    }

    val displayedTask by remember(serviceProgress, activeDbTask) {
        derivedStateOf { serviceProgress.activeTask ?: activeDbTask }
    }
    val isTaskBlocking by remember {
        derivedStateOf {
            val task = displayedTask
            task != null && (CloneTaskStatus.isActiveOrRunning(task.status) ||
                task.status == CloneTaskStatus.COMPLETED)
        }
    }

    val visibleChats by remember(chats, selectionMode, searchQuery) {
        derivedStateOf {
            val byPermission = if (selectionMode == SelectionMode.TARGET) {
                chats.filter { it.canSendMessages }
            } else {
                chats
            }
            val query = searchQuery.trim()
            if (query.isEmpty()) {
                byPermission
            } else {
                byPermission.filter { it.title.contains(query, ignoreCase = true) }
            }
        }
    }

    val canStart by remember(batchConfig, batchValidation) {
        derivedStateOf {
            val src = selectedSource
            val tgt = selectedTarget
            val hasValidPair = src != null && tgt != null && src.id != tgt.id
            BatchModeValidator.canStartCloning(
                hasValidSourceAndTarget = hasValidPair,
                isTaskRunning = isTaskBlocking,
                config = batchConfig,
                validation = batchValidation,
            )
        }
    }

    val modeIconRotation by animateFloatAsState(
        targetValue = if (batchConfig.isBatchMode) 180f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "TrocarModoIconRotation",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
    ) {
        TopWhiteFlame()

        // Animated Alchemical Header + Quick Variant Pill + Refresh
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            HomunculusHeader(
                compact = true,
                showGratitude = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(6.dp))
            HomunculusVariantTogglePill(
                variant = variant,
                onToggle = onToggleVariant,
            )
            IconButton(onClick = onRefreshChats) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Atualizar canais",
                    tint = palette.textSecondary,
                )
            }
        }

        // Section Title + "Trocar Modo" pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Nova Clonagem",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (batchConfig.isBatchMode) palette.accentContainer else palette.surfaceCard)
                    .border(
                        width = 1.dp,
                        color = if (batchConfig.isBatchMode) palette.accentPrimary else palette.borderSubtle,
                        shape = RoundedCornerShape(50),
                    )
                    .clickable(onClick = onToggleBatchMode)
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sync,
                    contentDescription = "Trocar Modo",
                    tint = palette.accentPrimary,
                    modifier = Modifier
                        .size(16.dp)
                        .rotate(modeIconRotation),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (batchConfig.isBatchMode) "Modo Lote" else "Trocar Modo",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accentPrimary,
                    maxLines = 1,
                )
            }
        }

        // Unified 60fps virtualized LazyColumn for both Standard and Batch modes
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 8.dp),
        ) {
            val currentTask = displayedTask
            if (currentTask != null && currentTask.status != CloneTaskStatus.ARCHIVED) {
                item(key = "active_clone_panel", contentType = "panel") {
                    ActiveOrCompletedPanel(
                        task = currentTask,
                        progressState = serviceProgress,
                        reportExportMessage = reportExportMessage,
                        onPauseResume = {
                            if (CloneTaskStatus.isActiveOrRunning(currentTask.status)) {
                                onPauseCloning(context)
                            } else {
                                onResumeCloning(context, currentTask.id)
                            }
                        },
                        onCancel = { onCancelCloning(context) },
                        onAcknowledgeCompleted = { onAcknowledgeCompleted(context) },
                        onSaveReport = { onSaveReport(context, currentTask) },
                    )
                }
            } else {
                item(key = "idle_neon_status", contentType = "status_strip") {
                    IdleRainbowStatusPanel(
                        selectedSource = selectedSource,
                        selectedTarget = selectedTarget,
                        topicState = topicState,
                        isLoading = isLoading,
                    )
                }
            }

            if (batchConfig.isBatchMode) {
                item(key = "batch_risk_banner", contentType = "risk_banner") {
                    BatchRiskBannerCard()
                }
                item(key = "batch_config_card", contentType = "batch_config") {
                    BatchBlockJitterCard(
                        config = batchConfig,
                        validation = batchValidation,
                        onBlockSizeChange = onBatchBlockSizeChange,
                        onJitterMinChange = onBatchJitterMinChange,
                        onJitterMaxChange = onBatchJitterMaxChange,
                    )
                }
                item(key = "batch_protections_card", contentType = "batch_protections") {
                    BatchProtectionsCard(
                        config = batchConfig,
                        generateCodeIndex = generateCodeIndex,
                        onAutoPauseChange = onBatchAutoPauseChange,
                        onVariableJitterChange = onBatchVariableJitterChange,
                        onPreserveAlbumChange = onBatchPreserveAlbumChange,
                        onPrefetchChange = onBatchPrefetchChange,
                        onGenerateCodeIndexChange = onGenerateCodeIndexChange,
                        onRiskAcceptedChange = onBatchRiskAcceptedChange,
                    )
                }
            }

            item(key = "source_target_selector", contentType = "selector") {
                SourceTargetSelectorRow(
                    selectionMode = selectionMode,
                    onSelectMode = { selectionMode = it },
                )
            }

            if (selectedSource != null || selectedTarget != null) {
                item(key = "selected_confirmation", contentType = "confirmation") {
                    SelectedChatsConfirmationCard(
                        selectedSource = selectedSource,
                        selectedTarget = selectedTarget,
                        topicState = topicState,
                    )
                }
            }

            // Forum topic selectors (Source and Target)
            if (selectedSource?.isForum == true || selectedTarget?.isForum == true) {
                item(key = "forum_topics_selector", contentType = "topic_selector") {
                    ForumTopicsSelectorCard(
                        selectedSource = selectedSource,
                        selectedTarget = selectedTarget,
                        topicState = topicState,
                        onSelectSourceTopic = onSelectSourceTopic,
                        onSelectTargetTopic = onSelectTargetTopic,
                        onRetrySourceTopics = onRetrySourceTopics,
                        onRetryTargetTopics = onRetryTargetTopics,
                    )
                }
            }

            // Saved checkpoint banner for (sourceChatId, targetChatId, sourceTopicId)
            val cp = activeCheckpoint
            if (!isTaskBlocking && cp != null && cp.lastClonedMessageId > 0L) {
                item(key = "checkpoint_resume_banner", contentType = "checkpoint_banner") {
                    CheckpointBannerCard(
                        checkpoint = cp,
                        onClearCheckpoint = onClearCheckpoint,
                    )
                }
            }

            if (!batchConfig.isBatchMode) {
                item(key = "code_index_toggle", contentType = "toggle_row") {
                    CodeIndexOptionRow(
                        enabled = generateCodeIndex,
                        onToggle = onGenerateCodeIndexChange,
                    )
                }
            }

            item(key = "chat_search_field", contentType = "search") {
                ChatSearchField(
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                )
            }

            chatListItems(
                chats = chats,
                visibleChats = visibleChats,
                isLoading = isLoading,
                errorMessage = errorMessage,
                selectionMode = selectionMode,
                selectedSourceId = selectedSourceId,
                selectedTargetId = selectedTargetId,
                onRefreshChats = onRefreshChats,
                onChatClick = { item ->
                    if (selectionMode == SelectionMode.SOURCE) {
                        onSelectSource(item.id)
                    } else {
                        onSelectTarget(item.id)
                    }
                },
            )
        }

        val ctaColor = palette.accentDeep

        Button(
            onClick = {
                val src = selectedSource
                val tgt = selectedTarget
                if (src != null && tgt != null && src.id != tgt.id) {
                    onStartCloning(context, src, tgt)
                }
            },
            enabled = canStart,
            colors = ButtonDefaults.buttonColors(
                containerColor = ctaColor,
                disabledContainerColor = palette.surfaceElevated,
                contentColor = palette.onAccent,
                disabledContentColor = palette.textSecondary,
            ),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .height(50.dp),
        ) {
            Text(
                text = when {
                    displayedTask?.status == CloneTaskStatus.COMPLETED -> "Clique em Concluído acima"
                    isTaskBlocking -> "Clonagem em andamento"
                    activeCheckpoint != null && activeCheckpoint.lastClonedMessageId > 0L ->
                        "Retomar do Checkpoint"
                    else -> "Começar Clonagem"
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (canStart) palette.onAccent else palette.textSecondary,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
private fun IdleRainbowStatusPanel(
    selectedSource: TelegramChatItem?,
    selectedTarget: TelegramChatItem?,
    topicState: TopicSelectionState,
    isLoading: Boolean,
) {
    val topicSuffix = if (selectedSource?.isForum == true && topicState.selectedSourceTopicId > 0L) {
        " [${topicState.selectedSourceTopicTitle}]"
    } else {
        ""
    }
    val statusSummary = when {
        isLoading -> "SINCRONIZANDO CANAIS VIA MTPROTO..."
        selectedSource != null && selectedTarget != null && selectedSource.id == selectedTarget.id ->
            "SELECIONE ORIGEM E DESTINO DIFERENTES"
        selectedSource != null && selectedTarget != null ->
            "PRONTO: ${selectedSource.title}$topicSuffix -> ${selectedTarget.title}"
        selectedSource != null ->
            "ORIGEM DEFINIDA • ESCOLHA O DESTINO"
        selectedTarget != null ->
            "DESTINO DEFINIDO • ESCOLHA A ORIGEM"
        else -> "MTPROTO CONECTADO • SELECIONE ORIGEM E DESTINO"
    }

    RainbowStatusBox(
        statusText = statusSummary,
        showFire = selectedSource != null && selectedTarget != null && selectedSource.id != selectedTarget.id,
        fireAlpha = 0.28f,
        textStyle = MaterialTheme.typography.labelLarge,
    )
}

@Composable
private fun ForumTopicsSelectorCard(
    selectedSource: TelegramChatItem?,
    selectedTarget: TelegramChatItem?,
    topicState: TopicSelectionState,
    onSelectSourceTopic: (Long) -> Unit,
    onSelectTargetTopic: (Long) -> Unit,
    onRetrySourceTopics: () -> Unit,
    onRetryTargetTopics: () -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    AlchemicalCard(
        cornerRadius = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(220)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Forum,
                    contentDescription = null,
                    tint = palette.accentPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Tópicos de Fórum",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textPrimary,
                )
            }

            AnimatedVisibility(
                visible = selectedSource?.isForum == true,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Tópico de Origem",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textSecondary,
                    )
                    when {
                        topicState.isLoadingSourceTopics -> {
                            TopicLoadingRow("Carregando tópicos da origem...")
                        }
                        !topicState.sourceTopicsError.isNullOrBlank() -> {
                            TopicErrorRow(
                                message = topicState.sourceTopicsError,
                                onRetry = onRetrySourceTopics,
                            )
                        }
                        else -> {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 2.dp),
                            ) {
                                item(key = "src_all_topics", contentType = "topic_chip") {
                                    TopicChip(
                                        label = "Todos os tópicos",
                                        selected = topicState.selectedSourceTopicId == ForumTopicDescriptor.ALL_TOPICS_ID,
                                        accentDotColor = null,
                                        onClick = { onSelectSourceTopic(ForumTopicDescriptor.ALL_TOPICS_ID) },
                                    )
                                }
                                items(
                                    items = topicState.sourceTopics,
                                    key = { "src_topic_${it.threadId}" },
                                    contentType = { "topic_chip" },
                                ) { topic ->
                                    val dotColor = if (topic.iconColor != 0) Color(topic.iconColor or 0xFF000000.toInt()) else null
                                    TopicChip(
                                        label = topic.name.ifBlank { "Tópico #${topic.threadId}" },
                                        selected = topicState.selectedSourceTopicId == topic.threadId,
                                        accentDotColor = dotColor,
                                        onClick = { onSelectSourceTopic(topic.threadId) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = selectedTarget?.isForum == true,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Destino no Fórum",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textSecondary,
                    )
                    when {
                        topicState.isLoadingTargetTopics -> {
                            TopicLoadingRow("Carregando tópicos do destino...")
                        }
                        !topicState.targetTopicsError.isNullOrBlank() -> {
                            TopicErrorRow(
                                message = topicState.targetTopicsError,
                                onRetry = onRetryTargetTopics,
                            )
                        }
                        else -> {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 2.dp),
                            ) {
                                item(key = "tgt_auto_mirror", contentType = "target_topic_chip") {
                                    TopicChip(
                                        label = "Espelhar tópicos",
                                        selected = topicState.selectedTargetTopicId == ForumTopicDescriptor.TARGET_AUTO_MIRROR_ID,
                                        accentDotColor = null,
                                        onClick = { onSelectTargetTopic(ForumTopicDescriptor.TARGET_AUTO_MIRROR_ID) },
                                    )
                                }
                                item(key = "tgt_general_chat", contentType = "target_topic_chip") {
                                    TopicChip(
                                        label = "Chat Geral",
                                        selected = topicState.selectedTargetTopicId == ForumTopicDescriptor.TARGET_GENERAL_CHAT_ID,
                                        accentDotColor = null,
                                        onClick = { onSelectTargetTopic(ForumTopicDescriptor.TARGET_GENERAL_CHAT_ID) },
                                    )
                                }
                                items(
                                    items = topicState.targetTopics,
                                    key = { "tgt_topic_${it.threadId}" },
                                    contentType = { "target_topic_chip" },
                                ) { topic ->
                                    val dotColor = if (topic.iconColor != 0) Color(topic.iconColor or 0xFF000000.toInt()) else null
                                    TopicChip(
                                        label = topic.name.ifBlank { "Tópico #${topic.threadId}" },
                                        selected = topicState.selectedTargetTopicId == topic.threadId,
                                        accentDotColor = dotColor,
                                        onClick = { onSelectTargetTopic(topic.threadId) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (selectedTarget != null && !selectedTarget.isForum) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Destino padrão: Chat Geral (sem tópicos)",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun TopicChip(
    label: String,
    selected: Boolean,
    accentDotColor: Color?,
    onClick: () -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) palette.accentContainer else palette.surfaceElevated)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) palette.accentPrimary else palette.borderSubtle,
                shape = RoundedCornerShape(50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (accentDotColor != null) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accentDotColor),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) palette.accentPrimary else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TopicLoadingRow(label: String) {
    val palette = LocalHomunculusPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 4.dp),
    ) {
        CircularProgressIndicator(
            color = palette.accentPrimary,
            strokeWidth = 2.dp,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
    }
}

@Composable
private fun TopicErrorRow(
    message: String,
    onRetry: () -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = palette.danger,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = palette.danger,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(onClick = onRetry) {
            Text(
                text = "Tentar novamente",
                style = MaterialTheme.typography.labelLarge,
                color = palette.accentPrimary,
            )
        }
    }
}

@Composable
private fun CheckpointBannerCard(
    checkpoint: CloneCheckpointEntity,
    onClearCheckpoint: () -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    AlchemicalCard(
        borderColor = palette.statusSuccess.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.BookmarkAdded,
                    contentDescription = null,
                    tint = palette.statusSuccess,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Checkpoint ativo (msg #${checkpoint.lastClonedMessageId})",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${checkpoint.totalClonedSoFar} enviadas • retomará sem duplicar",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            TextButton(onClick = onClearCheckpoint) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = palette.accentPrimary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Zerar",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accentPrimary,
                )
            }
        }
    }
}

@Composable
private fun CodeIndexOptionRow(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) palette.accentContainer else palette.surfaceCard.copy(alpha = 0.94f))
            .border(
                width = 1.dp,
                color = if (enabled) palette.accentPrimary else palette.borderSubtle,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable { onToggle(!enabled) }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = Icons.Rounded.Tag,
                contentDescription = null,
                tint = palette.accentPrimary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Gerar índice com códigos (#abc123)",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accentPrimary,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.surfaceElevated,
                uncheckedBorderColor = palette.borderSubtle,
            ),
        )
    }
}

@Composable
private fun ActiveOrCompletedPanel(
    task: CloneTaskEntity,
    progressState: CloneProgressState,
    reportExportMessage: String?,
    onPauseResume: () -> Unit,
    onCancel: () -> Unit,
    onAcknowledgeCompleted: () -> Unit,
    onSaveReport: () -> Unit,
) {
    Box(modifier = Modifier.animateContentSize(animationSpec = tween(220))) {
        if (task.status == CloneTaskStatus.COMPLETED) {
            CompletedSummaryPanel(
                task = task,
                reportExportMessage = reportExportMessage,
                onAcknowledgeCompleted = onAcknowledgeCompleted,
                onSaveReport = onSaveReport,
            )
        } else {
            ActiveClonePanel(
                task = task,
                progressState = progressState,
                statusText = progressState.statusMessage.ifBlank {
                    when (task.status) {
                        CloneTaskStatus.SCANNING -> "Preparando tópicos e retomada por checkpoint..."
                        CloneTaskStatus.VERIFYING -> "Verificando integridade e repescando faltantes..."
                        CloneTaskStatus.PAUSED -> "Clonagem pausada"
                        CloneTaskStatus.ERROR -> task.lastFailureReason.ifBlank { "Erro durante a clonagem" }
                        else -> "Sincronizando em lotes paginados..."
                    }
                },
                isFloodWait = progressState.floodWaitSeconds != null,
                onPauseResume = onPauseResume,
                onCancel = onCancel,
            )
        }
    }
}

@Composable
private fun CompletedSummaryPanel(
    task: CloneTaskEntity,
    reportExportMessage: String?,
    onAcknowledgeCompleted: () -> Unit,
    onSaveReport: () -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    val totalInOrigin = task.totalFound + task.filteredSkippedCount

    RainbowStatusBox(
        statusText = "Clonagem Concluída! • ${task.clonedCount} entregues",
        showFire = false,
        borderColor = palette.statusBoxSuccess,
        textStyle = MaterialTheme.typography.titleMedium,
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = palette.statusBoxSuccess,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = task.sourceTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.statusBoxTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = palette.statusNeonAccent,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = task.targetTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.statusBoxTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        LinearProgressIndicator(
            progress = { 1f },
            color = palette.statusBoxSuccess,
            trackColor = palette.statusBoxSurface,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
        )

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.statusBoxSurface)
                .border(1.dp, palette.statusBoxBorder.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            SummaryMetricRow("Total processado na origem", totalInOrigin.toString(), palette.statusBoxTextPrimary)
            SummaryMetricRow("Entregues e confirmados", task.clonedCount.toString(), palette.statusBoxSuccess)
            SummaryMetricRow("Ignorados por filtro", task.filteredSkippedCount.toString(), palette.statusBoxTextSecondary)
            SummaryMetricRow(
                "Falhas/Bloqueados permanentes",
                task.failedPermanentCount.toString(),
                if (task.failedPermanentCount > 0) palette.statusBoxDanger else palette.statusBoxTextSecondary,
            )
            if (task.sourceTopicId > 0L) {
                SummaryMetricRow(
                    "Tópico de origem",
                    task.sourceTopicTitle.ifBlank { "#${task.sourceTopicId}" },
                    palette.statusNeonAccent,
                )
            } else if (task.topicCount > 0) {
                SummaryMetricRow("Tópicos mapeados", task.topicCount.toString(), palette.statusNeonAccent)
            }
            if (task.generatedCodesSummary.isNotBlank()) {
                SummaryMetricRow(
                    "Índice fixado (#códigos)",
                    if (task.pinnedIndexMessageId > 0L) "Fixado" else "Gerado",
                    palette.statusNeonAccent,
                )
            }
            if (task.failedPermanentCount > 0 && task.lastFailureReason.isNotBlank()) {
                HorizontalDivider(
                    color = palette.statusBoxBorder.copy(alpha = 0.3f),
                    modifier = Modifier.padding(vertical = 2.dp),
                )
                Text(
                    text = "Motivo principal: ${task.lastFailureReason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.statusBoxWarning,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (!reportExportMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = reportExportMessage,
                style = MaterialTheme.typography.bodySmall,
                color = palette.statusBoxSuccess,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onSaveReport,
                border = BorderStroke(1.dp, palette.statusNeonAccent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = null,
                    tint = palette.statusNeonAccent,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Salvar Relatório (.txt)",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.statusNeonAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Button(
                onClick = onAcknowledgeCompleted,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.statusNeonAccent,
                    contentColor = Color(0xFF050505),
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(0.85f)
                    .height(46.dp),
            ) {
                Text(
                    text = "Concluído",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFF050505),
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

@Composable
private fun SummaryMetricRow(
    label: String,
    value: String,
    valueColor: Color,
) {
    val palette = LocalHomunculusPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.statusBoxTextSecondary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = valueColor,
        )
    }
}

@Composable
private fun SourceTargetSelectorRow(
    selectionMode: SelectionMode,
    onSelectMode: (SelectionMode) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ModeSelectorCard(
            modifier = Modifier.weight(1f),
            title = "ORIGEM",
            subtitle = "De onde copiar",
            icon = Icons.Rounded.Download,
            isActive = selectionMode == SelectionMode.SOURCE,
            onClick = { onSelectMode(SelectionMode.SOURCE) },
        )
        ModeSelectorCard(
            modifier = Modifier.weight(1f),
            title = "DESTINO",
            subtitle = "Para onde enviar",
            icon = Icons.Rounded.Upload,
            isActive = selectionMode == SelectionMode.TARGET,
            onClick = { onSelectMode(SelectionMode.TARGET) },
        )
    }
}

@Composable
private fun SelectedChatsConfirmationCard(
    selectedSource: TelegramChatItem?,
    selectedTarget: TelegramChatItem?,
    topicState: TopicSelectionState,
) {
    if (selectedSource == null && selectedTarget == null) return
    AlchemicalCard(
        cornerRadius = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(180)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            selectedSource?.let { src ->
                val suffix = if (src.isForum) {
                    if (topicState.selectedSourceTopicId > 0L) " • ${topicState.selectedSourceTopicTitle}" else " • Todos os tópicos"
                } else {
                    ""
                }
                SelectionConfirmationRow(
                    label = "${src.title}$suffix",
                    role = "ORIGEM",
                )
            }
            selectedTarget?.let { tgt ->
                val suffix = if (tgt.isForum) {
                    when {
                        topicState.selectedTargetTopicId == ForumTopicDescriptor.TARGET_GENERAL_CHAT_ID -> " • Chat Geral"
                        topicState.selectedTargetTopicId > 0L -> " • ${topicState.selectedTargetTopicTitle}"
                        else -> " • Espelhar tópicos"
                    }
                } else {
                    ""
                }
                SelectionConfirmationRow(
                    label = "${tgt.title}$suffix",
                    role = "DESTINO",
                )
            }
        }
    }
}

@Composable
private fun ChatSearchField(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchChange,
        placeholder = { Text("Buscar canal ou grupo...", color = palette.textSecondary) },
        leadingIcon = {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textSecondary)
        },
        trailingIcon = {
            if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Limpar", tint = palette.textSecondary)
                }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            cursorColor = palette.accentPrimary,
            focusedBorderColor = palette.accentPrimary,
            unfocusedBorderColor = palette.borderSubtle,
            focusedContainerColor = palette.surfaceElevated.copy(alpha = 0.94f),
            unfocusedContainerColor = palette.surfaceElevated.copy(alpha = 0.94f),
        ),
        shape = RoundedCornerShape(12.dp),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun LazyListScope.chatListItems(
    chats: List<TelegramChatItem>,
    visibleChats: List<TelegramChatItem>,
    isLoading: Boolean,
    errorMessage: String?,
    selectionMode: SelectionMode,
    selectedSourceId: Long?,
    selectedTargetId: Long?,
    onRefreshChats: () -> Unit,
    onChatClick: (TelegramChatItem) -> Unit,
) {
    when {
        isLoading && chats.isEmpty() -> {
            item(key = "chats_loading_state", contentType = "state") {
                val palette = LocalHomunculusPalette.current
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = palette.accentPrimary)
                }
            }
        }
        !errorMessage.isNullOrBlank() && chats.isEmpty() -> {
            item(key = "chats_error_state", contentType = "state") {
                val palette = LocalHomunculusPalette.current
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.danger,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(onClick = onRefreshChats) {
                        Text("Tentar novamente", color = palette.textPrimary)
                    }
                }
            }
        }
        visibleChats.isEmpty() -> {
            item(key = "chats_empty_state", contentType = "state") {
                val palette = LocalHomunculusPalette.current
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (selectionMode == SelectionMode.TARGET) {
                            "Nenhum canal ou grupo com permissão de envio"
                        } else {
                            "Nenhum chat encontrado"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                }
            }
        }
        else -> {
            items(
                items = visibleChats,
                key = { "chat_item_${it.id}" },
                contentType = { "chat_row" },
            ) { item ->
                val isSelected = if (selectionMode == SelectionMode.SOURCE) {
                    selectedSourceId == item.id
                } else {
                    selectedTargetId == item.id
                }
                VisualChatRow(
                    item = item,
                    isSelected = isSelected,
                    onClick = { onChatClick(item) },
                )
            }
        }
    }
}

@Composable
private fun BatchRiskBannerCard() {
    val palette = LocalHomunculusPalette.current
    AlchemicalCard(
        borderColor = palette.statusWarning.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = palette.statusWarning,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Atenção: O envio em grandes blocos aumenta o risco de FloodWait longo, PeerFlood ou restrição temporária na conta. Recomendado apenas para contas secundárias.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary,
            )
        }
    }
}

@Composable
private fun BatchBlockJitterCard(
    config: BatchModeConfig,
    validation: BatchValidationResult,
    onBlockSizeChange: (String) -> Unit,
    onJitterMinChange: (String) -> Unit,
    onJitterMaxChange: (String) -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        cursorColor = palette.accentPrimary,
        focusedBorderColor = palette.accentPrimary,
        unfocusedBorderColor = palette.borderSubtle,
        focusedContainerColor = palette.surfaceElevated,
        unfocusedContainerColor = palette.surfaceElevated,
        focusedLabelColor = palette.accentPrimary,
        unfocusedLabelColor = palette.textSecondary,
        errorBorderColor = palette.danger,
        errorLabelColor = palette.danger,
    )

    AlchemicalCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = palette.accentPrimary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Modo Lote Avançado",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textPrimary,
                )
            }

            OutlinedTextField(
                value = config.blockSizeText,
                onValueChange = onBlockSizeChange,
                label = { Text("Mensagens por bloco") },
                placeholder = { Text("Ex: 250", color = palette.textSecondary) },
                isError = !validation.isBlockSizeValid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (validation.blockSizeError != null) {
                Text(
                    text = validation.blockSizeError,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.danger,
                )
            }

            Text(
                text = "Intervalo Jitter (s)",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = config.jitterMinText,
                    onValueChange = onJitterMinChange,
                    label = { Text("Mínimo (s)") },
                    placeholder = { Text("5", color = palette.textSecondary) },
                    isError = !validation.isJitterMinValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = config.jitterMaxText,
                    onValueChange = onJitterMaxChange,
                    label = { Text("Máximo (s)") },
                    placeholder = { Text("8", color = palette.textSecondary) },
                    isError = !validation.isJitterMaxValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            if (validation.jitterError != null) {
                Text(
                    text = validation.jitterError,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.danger,
                )
            }
        }
    }
}

@Composable
private fun BatchProtectionsCard(
    config: BatchModeConfig,
    generateCodeIndex: Boolean,
    onAutoPauseChange: (Boolean) -> Unit,
    onVariableJitterChange: (Boolean) -> Unit,
    onPreserveAlbumChange: (Boolean) -> Unit,
    onPrefetchChange: (Boolean) -> Unit,
    onGenerateCodeIndexChange: (Boolean) -> Unit,
    onRiskAcceptedChange: (Boolean) -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    AlchemicalCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = palette.accentPrimary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Proteções e Otimizações",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textPrimary,
                )
            }

            BatchProtectionSwitchRow(
                title = "Pausa automática em FloodWait (429)",
                subtitle = "Aguarda automaticamente o tempo exigido pelo Telegram se houver limite de taxa.",
                checked = config.autoPauseFloodWait,
                onCheckedChange = onAutoPauseChange,
            )

            BatchProtectionSwitchRow(
                title = "Atraso aleatório variável (Jitter)",
                subtitle = "Sorteia um intervalo diferente dentro da faixa [min, max] após cada bloco enviado.",
                checked = config.variableJitterEnabled,
                onCheckedChange = onVariableJitterChange,
            )

            BatchProtectionSwitchRow(
                title = "Preservar integridade de álbuns (mediaAlbumId)",
                subtitle = "Ajusta a fronteira do bloco para nunca partir um álbum ao meio.",
                checked = config.preserveAlbumIntegrity,
                onCheckedChange = onPreserveAlbumChange,
            )

            BatchProtectionSwitchRow(
                title = "Leitura antecipada (Prefetch)",
                subtitle = "Prepara e valida o próximo lote em paralelo no Dispatchers.IO durante a pausa Jitter.",
                checked = config.prefetchEnabled,
                onCheckedChange = onPrefetchChange,
            )

            BatchProtectionSwitchRow(
                title = "Gerar índice com códigos (#abc123)",
                subtitle = "Publica cabeçalhos #código em cada bloco/tópico e fixa um índice ao concluir.",
                checked = generateCodeIndex,
                onCheckedChange = onGenerateCodeIndexChange,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceElevated)
                    .border(
                        width = 1.dp,
                        color = if (config.riskAccepted) palette.accentPrimary else palette.borderSubtle,
                        shape = RoundedCornerShape(12.dp),
                    )
                    .clickable { onRiskAcceptedChange(!config.riskAccepted) }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = config.riskAccepted,
                    onCheckedChange = onRiskAcceptedChange,
                    colors = CheckboxDefaults.colors(
                        checkedColor = palette.accentPrimary,
                        uncheckedColor = palette.textSecondary,
                        checkmarkColor = palette.onAccent,
                    ),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ciência de risco",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "Entendo os riscos de limitação na conta e assumo a responsabilidade pelo envio em lote.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun BatchProtectionSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accentPrimary,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.surfaceElevated,
                uncheckedBorderColor = palette.borderSubtle,
            ),
        )
    }
}

@Composable
private fun ModeSelectorCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    icon: ImageVector,
    isActive: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    val bgColor = if (isActive) palette.accentContainer else palette.surfaceCard.copy(alpha = 0.96f)
    val borderColor = if (isActive) palette.accentPrimary else palette.borderSubtle
    val shape = RoundedCornerShape(8.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .alchemicalCardBorder(
                borderColor = borderColor,
                cornerColor = palette.cornerFillet,
                cornerRadius = 8.dp,
                borderWidth = 1.dp,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isActive) palette.accentPrimary else palette.textSecondary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = palette.textPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SelectionConfirmationRow(
    label: String,
    role: String,
) {
    val palette = LocalHomunculusPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = palette.statusSuccess,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "$role: $label",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun VisualChatRow(
    item: TelegramChatItem,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    val bgColor = if (isSelected) palette.accentContainer else palette.surfaceCard.copy(alpha = 0.96f)
    val borderColor = if (isSelected) palette.accentPrimary else palette.borderSubtle
    val shape = RoundedCornerShape(8.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgColor)
            .alchemicalCardBorder(
                borderColor = borderColor,
                cornerColor = palette.cornerFillet,
                cornerRadius = 8.dp,
                borderWidth = 1.dp,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val avatarPath = item.avatarLocalPath?.takeIf { it.isNotBlank() }
        if (avatarPath != null) {
            AsyncImage(
                model = avatarPath,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.borderSubtle, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = item.title.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.accentPrimary,
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.isForum) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.accentContainer)
                            .border(1.dp, palette.accentPrimary.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forum,
                            contentDescription = null,
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(11.dp),
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "FÓRUM",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accentPrimary,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            val subtitleText = when {
                item.memberCount > 2 -> "${item.memberCount} membros"
                item.isChannel -> "Canal"
                else -> "Conversa"
            }
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Selecionado",
                tint = palette.accentPrimary,
                modifier = Modifier.size(24.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, palette.borderSubtle, CircleShape),
            )
        }
    }
}

@Composable
private fun ActiveClonePanel(
    task: CloneTaskEntity,
    progressState: CloneProgressState,
    statusText: String,
    isFloodWait: Boolean,
    onPauseResume: () -> Unit,
    onCancel: () -> Unit,
) {
    val palette = LocalHomunculusPalette.current
    val isActive = CloneTaskStatus.isActiveOrRunning(task.status)
    val isScanning = task.status == CloneTaskStatus.SCANNING
    val progress by remember(task.clonedCount, task.totalMessagesEstimate) {
        derivedStateOf {
            if (task.totalMessagesEstimate > 0) {
                (task.clonedCount.toFloat() / task.totalMessagesEstimate.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
        }
    }

    val rateMinText = String.format(Locale.US, "%.1f", progressState.messagesPerMinute)
    val rateHrText = String.format(Locale.US, "%.0f", progressState.messagesPerHour)
    val etaText = RateMeter.formatEta(progressState.etaSeconds)

    RainbowStatusBox(
        statusText = statusText,
        showFire = isActive,
        fireAlpha = 0.58f,
        borderColor = if (isFloodWait) palette.statusBoxWarning else palette.statusBoxBorder,
        textStyle = MaterialTheme.typography.labelLarge,
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = task.sourceTitle,
                style = MaterialTheme.typography.titleMedium,
                color = palette.statusBoxTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = palette.statusNeonAccent,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = task.targetTitle,
                style = MaterialTheme.typography.titleMedium,
                color = palette.statusBoxTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }

        if (task.sourceTopicId > 0L) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "Tópico: ${task.sourceTopicTitle.ifBlank { "#${task.sourceTopicId}" }}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.statusNeonAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (task.totalFound > 0) {
            Spacer(modifier = Modifier.height(4.dp))
            val breakdown = buildString {
                append("${task.videoCount} vídeos • ${task.photoCount} fotos • ${task.otherCount} outros")
                if (task.topicCount > 0) append(" • ${task.topicCount} tópicos")
            }
            Text(
                text = breakdown,
                style = MaterialTheme.typography.bodySmall,
                color = palette.statusBoxTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (!isScanning && task.totalMessagesEstimate > 0) {
            LinearProgressIndicator(
                progress = { progress },
                color = palette.statusNeonAccent,
                trackColor = palette.statusBoxSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )
        } else {
            LinearProgressIndicator(
                color = palette.statusNeonAccent,
                trackColor = palette.statusBoxSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val counterLabel = when {
                isScanning -> "Preparando"
                task.totalMessagesEstimate > 0 -> "${task.clonedCount} / ${task.totalMessagesEstimate} msgs"
                else -> "${task.clonedCount} msgs"
            }
            Text(
                text = counterLabel,
                style = MaterialTheme.typography.labelLarge,
                color = palette.statusBoxTextPrimary,
            )
            Text(
                text = "$rateMinText msg/min • $rateHrText msg/h • ETA: $etaText",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.statusNeonAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        progressState.activeCode?.let { code ->
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Código ativo: $code",
                style = MaterialTheme.typography.bodySmall,
                color = palette.statusBoxTextSecondary,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onPauseResume,
                colors = ButtonDefaults.buttonColors(containerColor = palette.statusBoxSurface),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
            ) {
                Icon(
                    imageVector = if (isActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = palette.statusBoxTextPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isActive) "Pausar" else "Retomar",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.statusBoxTextPrimary,
                )
            }

            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, palette.statusBoxDanger),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = palette.statusBoxDanger,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Cancelar",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.statusBoxDanger,
                )
            }
        }
    }
}
