package com.zenkaigym.ui

import androidx.compose.ui.semantics.SemanticsProperties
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
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.onRoot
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

    /** Telas com este título no cabeçalho (o mesmo texto também aparece nos quadros do menu). */
    private fun screenCount(title: String) =
        rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading) and hasText(title)).fetchSemanticsNodes().size

    private fun waitForScreen(title: String) {
        rule.waitUntil(5_000) { screenCount(title) > 0 }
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
        waitForScreen("DIETA")
    }

    /** Posição do aviso [text] na tela, depois de ele assentar. */
    private fun noticeBounds(text: String): androidx.compose.ui.geometry.Rect {
        rule.mainClock.autoAdvance = false
        rule.waitUntil(5_000) { rule.mainClock.advanceTimeByFrame(); rule.onAllNodesWithTextCount(text) > 0 }
        rule.mainClock.advanceTimeBy(1_000)
        return rule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot
    }

    @Test fun avisoApareceNaParteDeBaixo() {
        start(setup = { withWorkoutEveryDay() })
        val height = rule.onRoot().fetchSemanticsNode().size.height
        app!!.viewModel.setWorkoutSkipped(true)
        val notice = noticeBounds("Anotado! A semana de treino foi reorganizada.")
        assertTrue("aviso em $notice, tela de $height", notice.top > height * 0.8f && notice.bottom <= height)
    }

    @Test fun avisoNoModoTreinoFicaAcimaDoRodape() {
        start(setup = { withWorkoutEveryDay().apply { viewModel.markRestPermissionAsked() } })
        val vm = app!!.viewModel
        rule.waitUntil(5_000) { vm.todayWorkout.value.session != null }
        rule.runOnUiThread { vm.startTraining() }
        waitForText("Registrar série 1")
        val height = rule.onRoot().fetchSemanticsNode().size.height
        val entry = vm.todayWorkout.value.session!!.items.first()
        vm.swapExerciseToday(entry.item.id, entry.exercise)
        val notice = noticeBounds("Trocado só por hoje: ${entry.exercise.name}.")
        val button = rule.onNodeWithText("Registrar série 1").fetchSemanticsNode().boundsInRoot
        assertTrue("aviso em $notice, botão em $button", notice.top > height / 2f && notice.bottom <= button.top)
    }

    @Test fun faixaDaSemanaAbreAEvolucao() {
        start()
        // O leitor de tela ouve o resumo da semana e o dia de hoje; a ação anunciada é abrir a Evolução.
        rule.onNode(hasClickLabel("Abrir evolução"))
            .assert(hasContentDescription("Semana · ", substring = true))
            .assert(hasContentDescription("Hoje: ", substring = true))
            .performClick()
        waitForScreen("EVOLUÇÃO")
    }

    private fun hasClickLabel(label: String) =
        SemanticsMatcher("ação de toque \"$label\"") { it.config.getOrNull(SemanticsActions.OnClick)?.label == label }

    @Test fun abreNoDojo() { start(); rule.onNodeWithContentDescription("Abrir menu").assertIsDisplayed() }

    @Test fun menuAbreCadaTela() {
        start()
        listOf("TREINO", "DIETA", "EVOLUÇÃO", "PERFIL", "AJUSTES").forEach { tile ->
            openMenu()
            rule.onNodeWithText(tile).performClick()
            waitForScreen(tile)
            rule.onNodeWithContentDescription("Ir para o Dojo").performClick()
            rule.waitUntil(5_000) { rule.onAllNodes(hasContentDescription("Abrir menu")).fetchSemanticsNodes().isNotEmpty() }
            rule.waitForIdle()
            rule.onNodeWithContentDescription("Abrir menu").assertIsDisplayed()
        }
    }

    @Test fun cabecalhoDasTelasOcupaUmaLinha() {
        start(); openMenu(); rule.onNodeWithText("TREINO").performClick(); waitForScreen("TREINO")
        val title = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading) and hasText("TREINO")).fetchSemanticsNode().boundsInRoot
        listOf("Voltar para o menu", "Ir para o Dojo", "Mais opções").forEach {
            val button = rule.onNodeWithContentDescription(it).fetchSemanticsNode().boundsInRoot
            assertTrue("$it em $button, título em $title", title.center.y in button.top..button.bottom)
        }
    }

    @Test fun telaAbertaVoltaParaOMenu() {
        start(); openMenu(); rule.onNodeWithText("TREINO").performClick(); waitForScreen("TREINO")
        rule.onNodeWithContentDescription("Voltar para o menu").performClick()
        waitForText("Para onde agora?")
        rule.waitUntil(5_000) { screenCount("TREINO") == 0 }
    }

    @Test fun subPaginaDosAjustesTambemLevaAoDojo() {
        start(); openMenu(); rule.onNodeWithText("AJUSTES").performClick(); waitForScreen("AJUSTES")
        rule.onNodeWithText("Sobre").performScrollTo().performClick()
        waitForText("Aviso de saúde".uppercase())
        rule.onNodeWithContentDescription("Ir para o Dojo").performClick()
        rule.waitUntil(5_000) { rule.onAllNodes(hasContentDescription("Abrir menu")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun cartaoDeNivelMostraOndeVoceEsta() {
        start(setup = { withLoggedSet() })
        openMenu(); rule.onNodeWithText("EVOLUÇÃO").performClick(); waitForScreen("EVOLUÇÃO")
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
        waitForScreen("PERFIL")
    }

    @Test fun voltarDeQualquerTelaLevaAoDojo() {
        start(); openMenu(); rule.onNodeWithText("TREINO").performClick(); waitForScreen("TREINO")
        Espresso.pressBack()
        rule.waitUntil(5_000) { screenCount("TREINO") == 0 }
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
        start(); openMenu(); rule.onNodeWithText("DIETA").performClick(); waitForScreen("DIETA")
        rule.onNodeWithText("Alimentos").performClick()
        rule.onNodeWithText("Alimentos").assertIsSelected()
        Espresso.pressBack()
        rule.waitUntil(5_000) { screenCount("DIETA") == 0 }
        rule.waitForIdle()
        openMenu(); rule.onNodeWithText("DIETA").performClick(); waitForScreen("DIETA")
        rule.onNodeWithText("Cardápio").assertIsSelected()
    }

    @Test fun celularDeitadoMostraTodasAsSeisEntradasDaColuna() {
        start(phoneLandscape = true)
        rule.onNodeWithText("AJUSTES").assertIsDisplayed()
    }

    @Test fun telaLargaMostraColunaSemSelo() {
        start(wide = true)
        assertEquals(0, rule.onAllNodes(hasContentDescription("Abrir menu")).fetchSemanticsNodes().size)
        rule.onNodeWithText("TREINO").performClick(); waitForScreen("TREINO")
        // Sem tela de menu não há para onde voltar além do Dojo.
        assertEquals(0, rule.onAllNodes(hasContentDescription("Voltar para o menu")).fetchSemanticsNodes().size)
        Espresso.pressBack()
        rule.waitUntil(5_000) { screenCount("TREINO") == 0 }
        assertEquals(0, screenCount("TREINO"))
    }
}
