package com.zenkaigym.domain

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextFormatTest {
    @After fun reset() = I18n.select(AppLanguage.PT)

    @Test
    fun decimal_segueOIdiomaDoApp_naoODoAparelho() {
        I18n.select(AppLanguage.PT)
        assertEquals("78,0", decimal(78.0))
        assertEquals("2,75", decimal(2.75, 2))
        I18n.select(AppLanguage.EN)
        assertEquals("78.0", decimal(78.0))
        I18n.select(AppLanguage.JA)
        assertEquals("2.75", decimal(2.75, 2))
    }

    @Test
    fun decimal_semZerosSobrandoQuandoPedido() {
        I18n.select(AppLanguage.PT)
        assertEquals("78", decimal(78.0, trim = true))
        assertEquals("2,5", decimal(2.5, 2, trim = true))
        assertEquals("100", decimal(100.0, 2, trim = true))
    }

    @Test
    fun agua_usaAVirgulaEmPortugues() {
        I18n.select(AppLanguage.PT)
        assertEquals("2,75 L", Water.label(2750))
        I18n.select(AppLanguage.EN)
        assertEquals("2.75 L", Water.label(2750))
    }

    @Test
    fun plural_umSoTemTextoProprio() {
        assertEquals("1 treino", plural(1, "1 treino", "1 treinos"))
        assertEquals("0 treinos", plural(0, "1 treino", "0 treinos"))
        assertEquals("2 treinos", plural(2, "1 treino", "2 treinos"))
    }

    @Test
    fun busca_ignoraAcentoMaiusculaEOrdemDasPalavras() {
        assertTrue(TextSearch.matches("feijao", "Feijão carioca cozido"))
        assertTrue(TextSearch.matches("  cozido FEIJÃO ", "Feijão carioca cozido"))
        assertTrue(TextSearch.matches("", "Arroz"))
        assertFalse(TextSearch.matches("feijao preto", "Feijão carioca cozido"))
    }

    @Test
    fun peso_soAceitaDe30A300() {
        assertEquals(72.5, ProfileValidator.weight("72,5")!!, 0.0)
        assertEquals(30.0, ProfileValidator.weight("30")!!, 0.0)
        listOf("", "abc", "7", "725", "-80").forEach { assertEquals(it, null, ProfileValidator.weight(it)) }
    }
}
