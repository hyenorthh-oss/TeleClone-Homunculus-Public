package com.teleclone.app.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class CloneProgressState(
    val activeTask: CloneTaskEntity? = null,
    val statusMessage: String = "",
    val floodWaitSeconds: Int? = null,
    val messagesPerMinute: Double = 0.0,
    val messagesPerHour: Double = 0.0,
    val etaSeconds: Long? = null,
    val activeCode: String? = null,
)
