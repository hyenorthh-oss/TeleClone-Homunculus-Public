package com.teleclone.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.teleclone.app.data.model.CloneCheckpointEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CloneCheckpointDao {

    @Query(
        "SELECT * FROM clone_checkpoints " +
            "WHERE sourceChatId = :sourceChatId AND targetChatId = :targetChatId AND sourceTopicId = :sourceTopicId " +
            "LIMIT 1"
    )
    suspend fun getCheckpoint(
        sourceChatId: Long,
        targetChatId: Long,
        sourceTopicId: Long,
    ): CloneCheckpointEntity?

    @Query(
        "SELECT * FROM clone_checkpoints " +
            "WHERE sourceChatId = :sourceChatId AND targetChatId = :targetChatId AND sourceTopicId = :sourceTopicId " +
            "LIMIT 1"
    )
    fun observeCheckpoint(
        sourceChatId: Long,
        targetChatId: Long,
        sourceTopicId: Long,
    ): Flow<CloneCheckpointEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckpoint(checkpoint: CloneCheckpointEntity)

    @Query(
        "DELETE FROM clone_checkpoints " +
            "WHERE sourceChatId = :sourceChatId AND targetChatId = :targetChatId AND sourceTopicId = :sourceTopicId"
    )
    suspend fun clearCheckpoint(
        sourceChatId: Long,
        targetChatId: Long,
        sourceTopicId: Long,
    )
}
