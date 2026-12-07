package com.teleclone.app.data.model

import androidx.compose.runtime.Immutable
import androidx.room.Entity

/**
 * Persistent checkpoint per `(sourceChatId, targetChatId, sourceTopicId)` pair.
 * `sourceTopicId == 0L` represents full-chat / all-topics cloning.
 */
@Immutable
@Entity(
    tableName = "clone_checkpoints",
    primaryKeys = ["sourceChatId", "targetChatId", "sourceTopicId"],
)
data class CloneCheckpointEntity(
    val sourceChatId: Long,
    val targetChatId: Long,
    val sourceTopicId: Long,
    val targetTopicId: Long = 0L,
    val lastClonedMessageId: Long = 0L,
    val totalClonedSoFar: Int = 0,
    val updatedAt: Long = 0L,
)
