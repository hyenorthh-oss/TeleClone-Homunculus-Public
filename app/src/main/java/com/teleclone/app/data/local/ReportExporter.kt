package com.teleclone.app.data.local

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.teleclone.app.data.model.CloneTaskEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ReportExportResult(
    val fileName: String,
    val displayPath: String,
)

object ReportExporter {

    fun buildReportText(
        task: CloneTaskEntity,
        exportedAtMs: Long = System.currentTimeMillis(),
    ): String {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val timestamp = dateFormat.format(Date(exportedAtMs))
        val totalOrigin = task.totalFound + task.filteredSkippedCount

        return buildString {
            appendLine("====================================================")
            appendLine("  TELECLONE HOMUNCULUS V7 — RELATÓRIO FINAL")
            appendLine("====================================================")
            appendLine("Gerado em        : $timestamp")
            appendLine("ID da Tarefa     : ${task.id}")
            appendLine("Status           : ${task.status}")
            appendLine("Origem           : ${task.sourceTitle} (${task.sourceChatId})")
            if (task.sourceTopicId > 0L) {
                val topicName = task.sourceTopicTitle.ifBlank { "Tópico #${task.sourceTopicId}" }
                appendLine("Tópico Origem    : $topicName (${task.sourceTopicId})")
            }
            appendLine("Destino          : ${task.targetTitle} (${task.targetChatId})")
            if (task.targetTopicId != 0L) {
                val targetName = task.targetTopicTitle.ifBlank {
                    if (task.targetTopicId < 0L) "Chat Geral" else "Tópico #${task.targetTopicId}"
                }
                appendLine("Tópico Destino   : $targetName (${task.targetTopicId})")
            }
            appendLine("Modo de Envio    : ${if (task.isBatchMode) "Modo Lote (bloco=${task.batchBlockSize}, jitter=${task.batchJitterMinMs}..${task.batchJitterMaxMs}ms, prefetch=${task.prefetchEnabled})" else "Modo Padrão"}")
            appendLine("----------------------------------------------------")
            appendLine("ESTATÍSTICAS")
            appendLine("----------------------------------------------------")
            appendLine("Total na origem  : $totalOrigin")
            appendLine("Elegíveis        : ${task.totalFound}")
            appendLine("  - Vídeos       : ${task.videoCount}")
            appendLine("  - Fotos        : ${task.photoCount}")
            appendLine("  - Outros       : ${task.otherCount}")
            appendLine("Entregues (OK)   : ${task.clonedCount}")
            appendLine("Ignorados/Filtro : ${task.filteredSkippedCount}")
            appendLine("Falhas Perman.   : ${task.failedPermanentCount}")
            appendLine("Tópicos Mapeados : ${task.topicCount}")
            appendLine("----------------------------------------------------")
            appendLine("ÍNDICE DE CÓDIGOS (#abc123)")
            appendLine("----------------------------------------------------")
            if (task.generatedCodesSummary.isNotBlank()) {
                task.generatedCodesSummary.split(" | ").forEach { item ->
                    appendLine("  • $item")
                }
                if (task.pinnedIndexMessageId > 0L) {
                    appendLine("Mensagem-índice fixada ID: ${task.pinnedIndexMessageId}")
                }
            } else {
                appendLine("  (Não habilitado ou sem códigos gerados nesta execução)")
            }
            if (task.lastFailureReason.isNotBlank()) {
                appendLine("----------------------------------------------------")
                appendLine("ERROS / OBSERVAÇÕES")
                appendLine("----------------------------------------------------")
                appendLine("Último motivo: ${task.lastFailureReason}")
            }
            appendLine("====================================================")
        }
    }

    fun saveToDownloads(
        context: Context,
        task: CloneTaskEntity,
        nowMs: Long = System.currentTimeMillis(),
    ): Result<ReportExportResult> {
        return runCatching {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(nowMs))
            val fileName = "TeleClone_Homunculus_${task.id}_$stamp.txt"
            val content = buildReportText(task, nowMs)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Não foi possível criar arquivo em Downloads")

                resolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("Falha ao gravar relatório em Downloads")

                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)

                ReportExportResult(
                    fileName = fileName,
                    displayPath = "/sdcard/Download/$fileName",
                )
            } else {
                @Suppress("DEPRECATION")
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!downloadsDir.exists()) downloadsDir.mkdirs()
                val outFile = File(downloadsDir, fileName)
                outFile.writeText(content, Charsets.UTF_8)
                ReportExportResult(
                    fileName = fileName,
                    displayPath = outFile.absolutePath,
                )
            }
        }
    }
}
