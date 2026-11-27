package com.teleclone.app.data.telegram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortCodeGeneratorTest {

    @Test
    fun `generates deterministic #abc123 code without ambiguous l o 0 1 characters`() {
        val code1 = ShortCodeGenerator.generate(sourceChatId = -1001987654321L, topicId = 42L)
        val code2 = ShortCodeGenerator.generate(sourceChatId = -1001987654321L, topicId = 42L)
        val differentTopic = ShortCodeGenerator.generate(sourceChatId = -1001987654321L, topicId = 43L)

        assertEquals(code1, code2)
        assertNotEquals(code1, differentTopic)
        assertTrue("Expected #abc123 format, got $code1", Regex("^#[a-z]{3}[0-9]{3}$").matches(code1))

        val forbidden = setOf('l', 'o', '0', '1')
        assertFalse(code1.any { it in forbidden })
        assertFalse(differentTopic.any { it in forbidden })
    }

    @Test
    fun `consolidated index includes all entries and their short codes`() {
        val entries = listOf(
            IndexedBlockEntry(10L, "Módulo 1", "#kmp472", 25),
            IndexedBlockEntry(20L, "Módulo 2", "#zrw839", 40),
        )
        val indexText = ShortCodeGenerator.formatConsolidatedIndex(
            sourceTitle = "Canal Origem",
            entries = entries,
            totalDelivered = 65,
        )
        assertTrue(indexText.contains("#kmp472"))
        assertTrue(indexText.contains("#zrw839"))
        assertTrue(indexText.contains("Módulo 1"))
        assertTrue(indexText.contains("65"))
    }
}
