package com.teleclone.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.teleclone.app.ui.homunculus.BottomAlchemicalStrip
import com.teleclone.app.ui.homunculus.MangaBackdrop
import com.teleclone.app.ui.theme.LocalHomunculusPalette

private data class BottomNavTab(
    val index: Int,
    val label: String,
    val icon: ImageVector,
)

@Composable
fun MainScaffold(viewModel: MainViewModel) {
    val palette = LocalHomunculusPalette.current

    // Default initial tab: Clonagem (index 1)
    var selectedTab by rememberSaveable { mutableIntStateOf(1) }

    val chats by viewModel.chats.collectAsState()
    val isLoadingChats by viewModel.isLoadingChats.collectAsState()
    val chatsError by viewModel.chatsError.collectAsState()
    val serviceProgress by viewModel.serviceProgress.collectAsState()
    val activeDbTask by viewModel.activeDbTask.collectAsState()
    val userProfile by viewModel.userProfile.collectAsState()
    val totalClonedMessages by viewModel.totalClonedMessages.collectAsState()
    val cloneSettings by viewModel.cloneSettings.collectAsState()
    val appearance by viewModel.homunculusAppearance.collectAsState()
    val cacheSizeMb by viewModel.cacheSizeMb.collectAsState()
    val batchModeConfig by viewModel.batchModeConfig.collectAsState()
    val batchValidation by viewModel.batchValidation.collectAsState()
    val selectedSourceId by viewModel.selectedSourceId.collectAsState()
    val selectedTargetId by viewModel.selectedTargetId.collectAsState()
    val topicSelectionState by viewModel.topicSelectionState.collectAsState()
    val activeCheckpoint by viewModel.selectedPairCheckpoint.collectAsState()
    val reportExportMessage by viewModel.reportExportMessage.collectAsState()

    val tabs = remember {
        listOf(
            BottomNavTab(0, "Perfil", Icons.Rounded.Person),
            BottomNavTab(1, "Clonagem", Icons.Rounded.Sync),
            BottomNavTab(2, "Configurações", Icons.Rounded.Settings),
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MangaBackdrop(
            backdropMode = appearance.backdropMode,
            initialSlotIndex = 1,
        )

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surfaceCard.copy(alpha = 0.96f))
                        .navigationBarsPadding(),
                ) {
                    BottomAlchemicalStrip()
                    HorizontalDivider(thickness = 1.dp, color = palette.borderSubtle)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        tabs.forEach { tab ->
                            val isSelected = selectedTab == tab.index
                            val tint = if (isSelected) palette.accentPrimary else palette.textSecondary
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(64.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        selectedTab = tab.index
                                        if (tab.index == 0) {
                                            viewModel.refreshUserProfile()
                                        } else if (tab.index == 2) {
                                            viewModel.refreshCacheSize()
                                        }
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(26.dp)
                                        .height(2.5.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(if (isSelected) palette.accentPrimary else Color.Transparent),
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = tint,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tint,
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                when (selectedTab) {
                    0 -> PerfilScreen(
                        userProfile = userProfile,
                        totalClonedMessages = totalClonedMessages,
                        variant = appearance.variant,
                        onToggleVariant = { viewModel.toggleHomunculusVariant() },
                        onLogout = { viewModel.logout() },
                    )
                    1 -> ClonagemScreen(
                        chats = chats,
                        isLoading = isLoadingChats,
                        errorMessage = chatsError,
                        serviceProgress = serviceProgress,
                        activeDbTask = activeDbTask,
                        selectedSourceId = selectedSourceId,
                        selectedTargetId = selectedTargetId,
                        topicState = topicSelectionState,
                        activeCheckpoint = activeCheckpoint,
                        batchConfig = batchModeConfig,
                        batchValidation = batchValidation,
                        generateCodeIndex = cloneSettings.generateCodeIndex,
                        reportExportMessage = reportExportMessage,
                        variant = appearance.variant,
                        onToggleVariant = viewModel::toggleHomunculusVariant,
                        onSelectSource = viewModel::selectSourceChat,
                        onSelectTarget = viewModel::selectTargetChat,
                        onSelectSourceTopic = viewModel::selectSourceTopic,
                        onSelectTargetTopic = viewModel::selectTargetTopic,
                        onRetrySourceTopics = viewModel::retryLoadSourceTopics,
                        onRetryTargetTopics = viewModel::retryLoadTargetTopics,
                        onClearCheckpoint = viewModel::clearSelectedCheckpoint,
                        onToggleBatchMode = viewModel::toggleBatchMode,
                        onBatchBlockSizeChange = viewModel::updateBatchBlockSize,
                        onBatchJitterMinChange = viewModel::updateBatchJitterMin,
                        onBatchJitterMaxChange = viewModel::updateBatchJitterMax,
                        onBatchAutoPauseChange = viewModel::updateBatchAutoPauseFloodWait,
                        onBatchVariableJitterChange = viewModel::updateBatchVariableJitter,
                        onBatchPreserveAlbumChange = viewModel::updateBatchPreserveAlbumIntegrity,
                        onBatchRiskAcceptedChange = viewModel::updateBatchRiskAccepted,
                        onBatchPrefetchChange = viewModel::updateBatchPrefetchEnabled,
                        onGenerateCodeIndexChange = viewModel::updateGenerateCodeIndex,
                        onRefreshChats = remember(viewModel) { { viewModel.refreshChats(forceRefresh = true) } },
                        onStartCloning = viewModel::startCloning,
                        onPauseCloning = viewModel::pauseCloning,
                        onResumeCloning = viewModel::resumeCloning,
                        onCancelCloning = viewModel::cancelCloning,
                        onAcknowledgeCompleted = viewModel::acknowledgeCompletedTask,
                        onSaveReport = viewModel::saveExecutionReport,
                    )
                    2 -> ConfiguracoesScreen(
                        settings = cloneSettings,
                        appearance = appearance,
                        cacheSizeMb = cacheSizeMb,
                        onSelectVariant = { viewModel.setHomunculusVariant(it) },
                        onSelectBackdrop = { viewModel.setHomunculusBackdrop(it) },
                        onDelayChange = { viewModel.updateDelaySeconds(it) },
                        onIncludeTextChange = { viewModel.updateIncludeText(it) },
                        onIncludePhotosChange = { viewModel.updateIncludePhotos(it) },
                        onIncludeVideosChange = { viewModel.updateIncludeVideos(it) },
                        onIncludeAudioChange = { viewModel.updateIncludeAudio(it) },
                        onIncludeDocumentsChange = { viewModel.updateIncludeDocuments(it) },
                        onStripMentionsChange = { viewModel.updateStripMentionsAndLinks(it) },
                        onSignatureChange = { viewModel.updateCustomSignature(it) },
                        onGenerateCodeIndexChange = { viewModel.updateGenerateCodeIndex(it) },
                        onClearCache = { viewModel.clearCache() },
                    )
                }
            }
        }
    }
}
