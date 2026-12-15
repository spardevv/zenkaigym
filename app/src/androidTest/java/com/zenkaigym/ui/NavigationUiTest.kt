package com.zenkaigym.ui

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zenkaigym.ui.nav.AppNav
import com.zenkaigym.ui.theme.ZenkaigymTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationUiTest {
    @get:Rule val rule = createComposeRule()
    private var app: TestApp? = null

    @After fun tearDown() { app?.close() }

    /** Cria o ambiente e o app; com [wide] simula uma tela larga (coluna lateral no lugar do selo do menu). */
    private fun start(wide: Boolean = false, phoneLandscape: Boolean = false, setup: TestApp.() -> TestApp = { withProfile() }) {
        val a = TestApp.create().setup()
        app = a
        rule.setContent {
            ZenkaigymTheme(darkTheme = false) {
                if (phoneLandscape) {
                    // Celular deitado: configuração e área real de 914 x 411 dp.
                    val config = Configuration(LocalConfiguration.current).apply { screenWidthDp = 914; screenHeightDp = 411 }
                    CompositionLocalProvider(LocalConfiguration provides config) {
                        Box(Modifier.size(914.dp, 411.dp)) { AppNav(a.viewModel) }
                    }
                } else if (wide) {
                    val config = Configuration(LocalConfiguration.current).apply { screenWidthDp = 900; screenHeightDp = 700 }
                    CompositionLocalProvider(LocalConfiguration provides config) { AppNav(a.viewModel) }
                } else {
                    AppNav(a.viewModel)
                }
            }
        }
        rule.waitUntil(10_000) { a.viewModel.ready.value }
    }

    /** Espera a transição terminar: durante ela as duas telas existem e o mesmo texto pode aparecer duas vezes. */
    private fun waitForText(text: String) {
        rule.waitUntil(5_000) { rule.onAllNodesWithTextCount(text) > 0 }
        rule.waitForIdle()
    }

    private fun openMenu() {
        rule.onNodeWithContentDescription("Abrir menu").performClick()
        waitForText("Para onde agora?")
    }

    @Test fun verNoCardapioAbreADieta() {
        start(setup = { withDiet() })
        rule.waitUntil(10_000) { rule.onAllNodesWithTextCount("FEITO") > 0 }
        rule.onNodeWithContentDescription("Mais opções da refeição").performClick()
        rule.onNodeWithText("Ver no cardápio").performClick()
        waitForText("Meta, horários e refeições")
    }

    @Test fun faixaDaSemanaAbreAEvolucao() {
        start()
        // O leitor de tela ouve o resumo da semana e o dia de hoje; a ação anunciada é abrir a Evolução.
        rule.onNode(hasClickLabel("Abrir evolução"))
            .assert(hasContentDescription("Semana · ", substring = true))
            .assert(hasContentDescription("Hoje: ", substring = true))
            .performClick()
        waitForText("Treino, dieta, peso e conquistas")
    }

    private fun hasClickLabel(label: String) =
        SemanticsMatcher("ação de toque \"$label\"") { it.config.getOrNull(SemanticsActions.OnClick)?.label == label }

    @Test fun abreNoDojo() { start(); rule.onNodeWithContentDescription("Abrir menu").assertIsDisplayed() }

    @Test fun menuAbreCadaTela() {
        start()
        listOf(
            "TREINO" to "Dias, horários e ficha", "DIETA" to "Meta, horários e refeições",
            "EVOLUÇÃO" to "Treino, dieta, peso e conquistas", "PERFIL" to "Seus dados",
            "AJUSTES" to "Estilo, treino, dados e app"
        ).forEach { (tile, subtitle) ->
            openMenu()
            rule.onNodeWithText(tile).performClick()
            waitForText(subtitle)
            rule.onNodeWithContentDescription("Ir para o Dojo").performClick()
            rule.waitUntil(5_000) { rule.onAllNodes(hasContentDescription("Abrir menu")).fetchSemanticsNodes().isNotEmpty() }
            rule.waitForIdle()
            rule.onNodeWithContentDescription("Abrir menu").assertIsDisplayed()
        }
    }

    @Test fun telaAbertaVoltaParaOMenu() {
        start(); openMenu(); rule.onNodeWithText("TREINO").performClick(); waitForText("Dias, horários e ficha")
        rule.onNodeWithContentDescription("Voltar para o menu").performClick()
        waitForText("Para onde agora?")
        rule.waitUntil(5_000) { rule.onAllNodesWithTextCount("Dias, horários e ficha") == 0 }
    }

    @Test fun subPaginaDosAjustesTambemLevaAoDojo() {
        start(); openMenu(); rule.onNodeWithText("AJUSTES").performClick(); waitForText("Estilo, treino, dados e app")
        rule.onNodeWithText("Sobre").performScrollTo().performClick()
        waitForText("Aviso de saúde".uppercase())
        rule.onNodeWithContentDescription("Ir para o Dojo").performClick()
        rule.waitUntil(5_000) { rule.onAllNodes(hasContentDescription("Abrir menu")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun cartaoDeNivelMostraOndeVoceEsta() {
        start(setup = { withLoggedSet() })
        openMenu(); rule.onNodeWithText("EVOLUÇÃO").performClick(); waitForText("Treino, dieta, peso e conquistas")
        rule.onNodeWithText("NÍVEL ", substring = true).performClick()
        waitForText("VOCÊ ESTÁ NO")
        // Mostra também o título de cada grupo.
        rule.onNode(hasText("VOCÊ ESTÁ NO") and hasText("Core")).assertExists()
        rule.onNodeWithText("CONTINUAR").assertIsDisplayed().performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTextCount("VOCÊ ESTÁ NO") == 0 }
    }

    @Test fun menuSemDadosMostraMarcadores() {
        start(setup = { this })
        openMenu()
        rule.onNodeWithText("Sem ficha ainda").assertIsDisplayed()
        rule.onNodeWithText("Sem perfil ainda").assertIsDisplayed()
        rule.onNodeWithText("PERFIL").performClick()
        waitForText("Seus dados")
    }

    @Test fun voltarDeQualquerTelaLevaAoDojo() {
        start(); openMenu(); rule.onNodeWithText("TREINO").performClick(); waitForText("Dias, horários e ficha")
        Espresso.pressBack()
        rule.waitUntil(5_000) { rule.onAllNodesWithTextCount("Dias, horários e ficha") == 0 }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Abrir menu").assertIsDisplayed()
        assertEquals(0, rule.onAllNodesWithTextCount("Para onde agora?"))
    }

    @Test fun fecharMenuVoltaAoDojo() {
        start(); openMenu()
        rule.onNodeWithText("FECHAR").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTextCount("Para onde agora?") == 0 }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Abrir menu").assertIsDisplayed()
    }

    @Test fun dietaReabreNoCardapio() {
        // A aba escolhida não sobrevive à saída da tela: ao voltar à Dieta, abre de novo no Cardápio.
        start(); openMenu(); rule.onNodeWithText("DIETA").performClick(); waitForText("Meta, horários e refeições")
        rule.onNodeWithText("Alimentos").performClick()
        rule.onNodeWithText("Alimentos").assertIsSelected()
        Espresso.pressBack()
        rule.waitUntil(5_000) { rule.onAllNodesWithTextCount("Meta, horários e refeições") == 0 }
        rule.waitForIdle()
        openMenu(); rule.onNodeWithText("DIETA").performClick(); waitForText("Meta, horários e refeições")
        rule.onNodeWithText("Cardápio").assertIsSelected()
    }

    @Test fun celularDeitadoMostraTodasAsSeisEntradasDaColuna() {
        start(phoneLandscape = true)
        rule.onNodeWithText("AJUSTES").assertIsDisplayed()
    }

    @Test fun telaLargaMostraColunaSemSelo() {
        start(wide = true)
        assertEquals(0, rule.onAllNodes(hasContentDescription("Abrir menu")).fetchSemanticsNodes().size)
        rule.onNodeWithText("TREINO").performClick(); waitForText("Dias, horários e ficha")
        // Sem tela de menu não há para onde voltar além do Dojo.
        assertEquals(0, rule.onAllNodes(hasContentDescription("Voltar para o menu")).fetchSemanticsNodes().size)
        Espresso.pressBack()
        rule.waitUntil(5_000) { rule.onAllNodesWithTextCount("Dias, horários e ficha") == 0 }
        assertEquals(0, rule.onAllNodesWithTextCount("Dias, horários e ficha"))
    }
}
