package com.teleclone.app.data.model

import androidx.compose.runtime.Immutable
import com.teleclone.app.data.telegram.ForumTopicDescriptor

@Immutable
data class TopicSelectionState(
    val sourceIsForum: Boolean = false,
    val sourceTopics: List<ForumTopicDescriptor> = emptyList(),
    val isLoadingSourceTopics: Boolean = false,
    val sourceTopicsError: String? = null,
    val selectedSourceTopicId: Long = ForumTopicDescriptor.ALL_TOPICS_ID,
    val targetIsForum: Boolean = false,
    val targetTopics: List<ForumTopicDescriptor> = emptyList(),
    val isLoadingTargetTopics: Boolean = false,
    val targetTopicsError: String? = null,
    val selectedTargetTopicId: Long = ForumTopicDescriptor.TARGET_AUTO_MIRROR_ID,
) {
    val selectedSourceTopicTitle: String
        get() = if (selectedSourceTopicId <= 0L) {
            ""
        } else {
            sourceTopics.firstOrNull { it.threadId == selectedSourceTopicId }?.name
                ?: "Tópico #$selectedSourceTopicId"
        }

    val selectedTargetTopicTitle: String
        get() = when {
            selectedTargetTopicId == ForumTopicDescriptor.TARGET_GENERAL_CHAT_ID -> "Chat Geral"
            selectedTargetTopicId > 0L ->
                targetTopics.firstOrNull { it.threadId == selectedTargetTopicId }?.name
                    ?: "Tópico #$selectedTargetTopicId"
            else -> ""
        }
}
