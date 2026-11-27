package com.teleclone.app.ui.screens

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.runtime.Composable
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
import com.teleclone.app.data.model.CloneProgressState
import com.teleclone.app.data.model.CloneTaskEntity
import com.teleclone.app.data.model.CloneTaskStatus
import com.teleclone.app.data.model.HomunculusVariant
import com.teleclone.app.data.model.TelegramChatItem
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
    batchConfig: BatchModeConfig,
    batchValidation: BatchValidationResult,
    generateCodeIndex: Boolean,
    reportExportMessage: String?,
    variant: HomunculusVariant,
    onToggleVariant: () -> Unit,
    onSelectSource: (Long) -> Unit,
    onSelectTarget: (Long) -> Unit,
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

    val selectedSource = remember(chats, selectedSourceId) {
        selectedSourceId?.let { id -> chats.firstOrNull { it.id == id } }
    }
    val selectedTarget = remember(chats, selectedTargetId) {
        selectedTargetId?.let { id -> chats.firstOrNull { it.id == id } }
    }

    val displayedTask = serviceProgress.activeTask ?: activeDbTask
    val isTaskBlocking = displayedTask != null &&
        (CloneTaskStatus.isActiveOrRunning(displayedTask.status) ||
            displayedTask.status == CloneTaskStatus.COMPLETED)

    val visibleChats = remember(chats, selectionMode, searchQuery) {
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

        if (!batchConfig.isBatchMode) {
            // ==================== MODO PADRÃO ====================
            if (displayedTask != null && displayedTask.status != CloneTaskStatus.ARCHIVED) {
                ActiveOrCompletedPanel(
                    task = displayedTask,
                    progressState = serviceProgress,
                    reportExportMessage = reportExportMessage,
                    onPauseResume = {
                        if (CloneTaskStatus.isActiveOrRunning(displayedTask.status)) {
                            onPauseCloning(context)
                        } else {
                            onResumeCloning(context, displayedTask.id)
                        }
                    },
                    onCancel = { onCancelCloning(context) },
                    onAcknowledgeCompleted = { onAcknowledgeCompleted(context) },
                    onSaveReport = { onSaveReport(context, displayedTask) },
                )
                Spacer(modifier = Modifier.height(10.dp))
            } else {
                IdleRainbowStatusPanel(
                    selectedSource = selectedSource,
                    selectedTarget = selectedTarget,
                    isLoading = isLoading,
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            SourceTargetSelectorRow(
                selectionMode = selectionMode,
                onSelectMode = { selectionMode = it },
            )

            SelectedChatsConfirmationCard(
                selectedSource = selectedSource,
                selectedTarget = selectedTarget,
            )

            Spacer(modifier = Modifier.height(8.dp))

            CodeIndexOptionRow(
                enabled = generateCodeIndex,
                onToggle = onGenerateCodeIndexChange,
            )

            Spacer(modifier = Modifier.height(8.dp))

            ChatSearchField(
                searchQuery = searchQuery,
                onSearchChange = { searchQuery = it },
            )

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                ChatListContent(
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
        } else {
            // ==================== MODO LOTE AVANÇADO ====================
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                if (displayedTask != null && displayedTask.status != CloneTaskStatus.ARCHIVED) {
                    item(key = "active_clone_panel", contentType = "panel") {
                        ActiveOrCompletedPanel(
                            task = displayedTask,
                            progressState = serviceProgress,
                            reportExportMessage = reportExportMessage,
                            onPauseResume = {
                                if (CloneTaskStatus.isActiveOrRunning(displayedTask.status)) {
                                    onPauseCloning(context)
                                } else {
                                    onResumeCloning(context, displayedTask.id)
                                }
                            },
                            onCancel = { onCancelCloning(context) },
                            onAcknowledgeCompleted = { onAcknowledgeCompleted(context) },
                            onSaveReport = { onSaveReport(context, displayedTask) },
                        )
                    }
                } else {
                    item(key = "idle_neon_status", contentType = "status_strip") {
                        IdleRainbowStatusPanel(
                            selectedSource = selectedSource,
                            selectedTarget = selectedTarget,
                            isLoading = isLoading,
                        )
                    }
                }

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

                item(key = "batch_source_target_selector", contentType = "selector") {
                    SourceTargetSelectorRow(
                        selectionMode = selectionMode,
                        onSelectMode = { selectionMode = it },
                    )
                }

                if (selectedSource != null || selectedTarget != null) {
                    item(key = "batch_selected_confirmation", contentType = "confirmation") {
                        SelectedChatsConfirmationCard(
                            selectedSource = selectedSource,
                            selectedTarget = selectedTarget,
                            addTopSpacer = false,
                        )
                    }
                }

                item(key = "batch_search_field", contentType = "search") {
                    ChatSearchField(
                        searchQuery = searchQuery,
                        onSearchChange = { searchQuery = it },
                    )
                }

                batchChatListItems(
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
        }

        // Fixed full-width CTA button above bottom navigation bar
        val hasValidPair = selectedSource != null &&
            selectedTarget != null &&
            selectedSource.id != selectedTarget.id

        val canStart = BatchModeValidator.canStartCloning(
            hasValidSourceAndTarget = hasValidPair,
            isTaskRunning = isTaskBlocking,
            config = batchConfig,
            validation = batchValidation,
        )

        val ctaColor = palette.accentDeep

        // Solid clean CTA button with zero overlapping corner fillets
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
                    else -> "Começar Clonagem"
                },
                style = MaterialTheme.typography.labelLarge,
                color = palette.onAccent,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
private fun IdleRainbowStatusPanel(
    selectedSource: TelegramChatItem?,
    selectedTarget: TelegramChatItem?,
    isLoading: Boolean,
) {
    val statusSummary = when {
        isLoading -> "SINCRONIZANDO CANAIS VIA MTPROTO..."
        selectedSource != null && selectedTarget != null && selectedSource.id == selectedTarget.id ->
            "SELECIONE ORIGEM E DESTINO DIFERENTES"
        selectedSource != null && selectedTarget != null ->
            "PRONTO: ${selectedSource.title} \u2192 ${selectedTarget.title}"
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
                    CloneTaskStatus.SCANNING -> "Contabilizando arquivos e tópicos do canal de origem..."
                    CloneTaskStatus.VERIFYING -> "Verificando integridade e repescando faltantes..."
                    CloneTaskStatus.PAUSED -> "Clonagem pausada"
                    CloneTaskStatus.ERROR -> task.lastFailureReason.ifBlank { "Erro durante a clonagem" }
                    else -> "Sincronizando..."
                }
            },
            isFloodWait = progressState.floodWaitSeconds != null,
            onPauseResume = onPauseResume,
            onCancel = onCancel,
        )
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
            SummaryMetricRow("Total contabilizado na origem", totalInOrigin.toString(), palette.statusBoxTextPrimary)
            SummaryMetricRow("Entregues e confirmados", task.clonedCount.toString(), palette.statusBoxSuccess)
            SummaryMetricRow("Ignorados por filtro", task.filteredSkippedCount.toString(), palette.statusBoxTextSecondary)
            SummaryMetricRow(
                "Falhas/Bloqueados permanentes",
                task.failedPermanentCount.toString(),
                if (task.failedPermanentCount > 0) palette.statusBoxDanger else palette.statusBoxTextSecondary,
            )
            if (task.topicCount > 0) {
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
    addTopSpacer: Boolean = true,
) {
    val palette = LocalHomunculusPalette.current
    if (selectedSource == null && selectedTarget == null) return
    if (addTopSpacer) {
        Spacer(modifier = Modifier.height(10.dp))
    }
    AlchemicalCard(
        cornerRadius = 8.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            selectedSource?.let { src ->
                SelectionConfirmationRow(
                    label = "${src.title} (Selecionado)",
                    role = "ORIGEM",
                )
            }
            selectedTarget?.let { tgt ->
                SelectionConfirmationRow(
                    label = "${tgt.title} (Selecionado)",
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
        placeholder = { Text("Buscar...", color = palette.textSecondary) },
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

@Composable
private fun ChatListContent(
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
    val palette = LocalHomunculusPalette.current
    when {
        isLoading && chats.isEmpty() -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.accentPrimary)
            }
        }
        !errorMessage.isNullOrBlank() && chats.isEmpty() -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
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
        visibleChats.isEmpty() -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
        else -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                items(
                    items = visibleChats,
                    key = { it.id },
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
}

private fun LazyListScope.batchChatListItems(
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
            item(key = "batch_chats_loading", contentType = "state") {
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
            item(key = "batch_chats_error", contentType = "state") {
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
            item(key = "batch_chats_empty", contentType = "state") {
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
                key = { "batch_chat_${it.id}" },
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
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
    val progress = if (task.totalMessagesEstimate > 0) {
        (task.clonedCount.toFloat() / task.totalMessagesEstimate.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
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
                isScanning -> "Pré-scan"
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
