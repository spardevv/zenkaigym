package com.zenkaigym.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zenkaigym.ui.screens.DietScreen
import com.zenkaigym.ui.theme.ZenkaigymTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DietUiTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var app: TestApp

    @After fun tearDown() { app.close() }

    private fun start() {
        app = TestApp.create().withDiet()
        rule.setContent { ZenkaigymTheme(darkTheme = false) { DietScreen(app.viewModel, onBack = {}) } }
        rule.waitUntil(10_000) { rule.onAllNodesWithText("+ ADICIONAR").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun estado(valor: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, valor)

    @Test fun abasDaDieta() {
        start()
        listOf("Cardápio", "Meta", "Receitas", "Alimentos").forEach { rule.onNodeWithText(it).assertExists() }
    }

    @Test fun carrinhoAbreListaDeCompras() {
        start()
        rule.onNodeWithContentDescription("Lista de compras").performClick()
        // O título da janela é maiúsculo; o cartão do cabeçalho só tem a descrição.
        rule.waitUntil(5_000) { rule.onAllNodesWithText("LISTA DE COMPRAS").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("LISTA DE COMPRAS").assertIsDisplayed()
    }

    @Test fun novoCardapioFicaNoMenuDoCabecalho() {
        start()
        rule.onNodeWithContentDescription("Mais opções").performClick()
        rule.onNodeWithText("Novo cardápio…").assertIsDisplayed()
    }

    @Test fun alimentosVirouAba() {
        start()
        rule.onNodeWithText("Alimentos").performClick()
        rule.onNodeWithText("+ NOVO ALIMENTO").assertIsDisplayed()
    }

    private fun openFoods() {
        start()
        rule.onNodeWithText("Alimentos").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("+ NOVO ALIMENTO").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun buscaFiltraOsAlimentos() {
        openFoods()
        rule.onNode(hasSetTextAction()).performTextReplacement("feijao")
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Feijão", substring = true).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithText("Arroz", substring = true).assertCountEquals(0)
        rule.onNode(hasSetTextAction()).performTextReplacement("zzz")
        rule.onNodeWithText("Nada encontrado para “zzz”.").assertIsDisplayed()
    }

    @Test fun acoesQueApagamAlimentosFicamNoMenu() {
        openFoods()
        rule.onAllNodesWithText("REFAZER SUGESTÃO").assertCountEquals(0)
        rule.onNodeWithContentDescription("Mais opções dos alimentos").performClick()
        rule.onNodeWithText("Remover sem uso").assertIsDisplayed()
        rule.onNodeWithText("Refazer sugestão").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("REFAZER SUGESTÃO?").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun metaForaDoLimiteAvisa() {
        start()
        rule.onNodeWithText("Meta").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("AJUSTAR").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("AJUSTAR").performClick()
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("99")
        rule.onNodeWithText("SALVAR MINHA META").performClick()
        rule.onNodeWithText("Use de 800 a 6000 kcal e de 20 a 500 g de proteína.").assertExists()
    }

    @Test fun metaAbaixoDoMinimoMostraOAviso() {
        start()
        val aviso = "Abaixo de 1500 kcal por dia, só com acompanhamento de nutricionista."
        rule.onNodeWithText("Meta").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("AJUSTAR").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText(aviso).assertDoesNotExist()
        rule.onNodeWithText("AJUSTAR").performClick()
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("1300")
        rule.onNodeWithText(aviso).assertExists()
    }

    /** Estado ("Aberto"/"Fechado") de cada cabeçalho de refeição, na ordem da tela. */
    private fun estados() = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription))
        .fetchSemanticsNodes().map { it.config[SemanticsProperties.StateDescription] }

    @Test fun soUmaRefeicaoAbertaPorVez() {
        start()
        val antes = estados()
        assertEquals(1, antes.count { it == "Aberto" })
        // Abrir outra refeição fecha a que estava aberta: continua uma só, mas em outro lugar.
        rule.onAllNodes(estado("Fechado")).onFirst().performClick()
        rule.waitForIdle()
        val depois = estados()
        assertEquals(1, depois.count { it == "Aberto" })
        assertNotEquals(antes, depois)
    }

    @Test fun receitaDoCatalogoEntraNasMinhasEAbreAFicha() {
        start()
        rule.onNodeWithText("Receitas").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("+ NOVA RECEITA").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Nenhuma receita ainda.").assertExists()
        // A primeira receita do catálogo aparece logo abaixo das suas, sem rolar.
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Carne de panela de acém").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Carne de panela de acém").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("ADICIONAR ÀS MINHAS").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("ADICIONAR ÀS MINHAS").performClick()
        // Depois de adicionar, a ficha da receita abre com o botão de pôr no cardápio.
        rule.waitUntil(10_000) { rule.onAllNodesWithText("PÔR NO CARDÁPIO").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(1, app.db.recipeDao().let { kotlinx.coroutines.runBlocking { it.getRecipes() } }.size)
    }
}
