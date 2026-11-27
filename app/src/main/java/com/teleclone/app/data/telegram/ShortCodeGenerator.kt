package com.teleclone.app.data.telegram

import java.security.MessageDigest

data class IndexedBlockEntry(
    val topicId: Long,
    val title: String,
    val code: String,
    val messageCount: Int,
)

/**
 * Generates deterministic short codes (#abc123) from `sourceChatId:topicId`,
 * omitting visually ambiguous characters (`l`, `o`, `0`, `1`).
 */
object ShortCodeGenerator {

    const val LETTERS = "abcdefghijkmnpqrstuvwxyz" // 24 letters (no 'l', 'o')
    const val DIGITS = "23456789" // 8 digits (no '0', '1')

    fun generate(sourceChatId: Long, topicId: Long): String {
        val seed = "$sourceChatId:$topicId"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(seed.toByteArray(Charsets.UTF_8))

        val c1 = LETTERS[(digest[0].toInt() and 0xFF) % LETTERS.length]
        val c2 = LETTERS[(digest[1].toInt() and 0xFF) % LETTERS.length]
        val c3 = LETTERS[(digest[2].toInt() and 0xFF) % LETTERS.length]
        val d1 = DIGITS[(digest[3].toInt() and 0xFF) % DIGITS.length]
        val d2 = DIGITS[(digest[4].toInt() and 0xFF) % DIGITS.length]
        val d3 = DIGITS[(digest[5].toInt() and 0xFF) % DIGITS.length]

        return "#$c1$c2$c3$d1$d2$d3"
    }

    fun formatBlockHeader(code: String, blockTitle: String): String {
        val cleanTitle = blockTitle.ifBlank { "Canal Principal" }
        return buildString {
            appendLine("◈ HOMUNCULUS INDEX ◈")
            appendLine("📂 Bloco: $cleanTitle")
            appendLine("🔖 Código: $code")
            append("━━━━━━━━━━━━━━━━━━")
        }
    }

    fun formatConsolidatedIndex(
        sourceTitle: String,
        entries: List<IndexedBlockEntry>,
        totalDelivered: Int,
    ): String {
        return buildString {
            appendLine("◈ ÍNDICE DE CLONAGEM HOMUNCULUS ◈")
            appendLine("📡 Origem: $sourceTitle")
            appendLine("📦 Entregues: $totalDelivered mensagens")
            appendLine("━━━━━━━━━━━━━━━━━━")
            entries.forEach { entry ->
                appendLine("• ${entry.code} — ${entry.title} (${entry.messageCount} itens)")
            }
            appendLine("━━━━━━━━━━━━━━━━━━")
            append("🔍 Use a lupa do Telegram com qualquer #código acima.")
        }
    }

    fun formatSummaryLine(entries: List<IndexedBlockEntry>): String {
        if (entries.isEmpty()) return ""
        return entries.joinToString(" | ") { "${it.code}:${it.title}" }
    }
}
