package com.zenkaigym.ui

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zenkaigym.ui.screens.SetupScreen
import com.zenkaigym.ui.theme.ZenkaigymTheme
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SetupUiTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var app: TestApp

    @Before fun setUp() { app = TestApp.create() }

    /** [alturaDp] limita a altura da tela (como com o teclado aberto): a etapa precisa rolar. */
    private fun start(alturaDp: Int? = null) {
        rule.setContent {
            ZenkaigymTheme(darkTheme = false) {
                Box(if (alturaDp != null) Modifier.height(alturaDp.dp) else Modifier) { SetupScreen(app.viewModel) }
            }
        }
    }

    @After fun tearDown() = app.close()

    private fun fill(height: String, weight: String, age: String) {
        val fields = rule.onAllNodes(hasSetTextAction())
        // O primeiro campo é o nome, que é opcional.
        fields[1].performTextInput(height)
        fields[2].performTextInput(weight)
        fields[3].performTextInput(age)
    }

    @Test fun camposVaziosMostramErroDeAltura() {
        start()
        rule.onNodeWithText("CONTINUAR").performClick()
        rule.onNodeWithText("Altura inválida (100–250 cm).").assertIsDisplayed()
        assertTrue(app.viewModel.showSetup.value)
    }

    @Test fun pesoInvalidoMostraErroDePeso() {
        start()
        fill("175", "5", "30")
        rule.onNodeWithText("CONTINUAR").performClick()
        // Com o teclado aberto a mensagem pode ficar abaixo da dobra: rola até ela, como a pessoa faria.
        rule.onNodeWithText("Peso inválido (30–300 kg).").performScrollTo().assertIsDisplayed()
        assertTrue(app.viewModel.showSetup.value)
    }

    @Test fun dadosValidosAvancamParaOTreino() {
        start()
        fill("175", "72,5", "30")
        rule.onNodeWithText("CONTINUAR").performClick()
        rule.onNodeWithText("DIAS E HORÁRIOS").assertIsDisplayed()
        // Ainda não terminou: o Dojo só abre depois de aceitar treino e dieta.
        assertTrue(app.viewModel.showSetup.value)
    }

    @Test fun montarOTreinoSalvaOPerfilEPreparaASugestao() {
        start()
        fill("175", "72,5", "30")
        rule.onNodeWithText("CONTINUAR").performClick()
        rule.onNodeWithText("MONTAR MEU TREINO").performClick()
        rule.waitUntil(10_000) { runBlocking { app.repo.profile.first() } != null }
        val profile = runBlocking { app.repo.profile.first() }
        assertEquals(175, profile?.heightCm)
        assertEquals(72.5, profile?.weightKg ?: 0.0, 0.0)
        assertEquals(null, profile?.name)
        assertTrue(app.viewModel.showSetup.value)
    }

    @Test fun nomeInformadoEGuardadoNoPerfil() {
        start()
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("  Ana  ")
        fill("175", "72,5", "30")
        rule.onNodeWithText("CONTINUAR").performClick()
        rule.onNodeWithText("MONTAR MEU TREINO").performClick()
        rule.waitUntil(10_000) { runBlocking { app.repo.profile.first()?.name } != null }
        assertEquals("Ana", runBlocking { app.repo.profile.first() }?.name)
    }

    @Test fun umBotaoSoAceitaOTreinoESegueParaADieta() {
        start()
        fill("175", "72,5", "30")
        rule.onNodeWithText("CONTINUAR").performClick()
        rule.onNodeWithText("MONTAR MEU TREINO").performClick()
        rule.waitUntil(10_000) { app.viewModel.proposedWorkout.value != null && app.viewModel.busy.value == null }
        rule.onAllNodesWithText("ACEITAR TREINO").assertCountEquals(0)
        rule.onNodeWithText("ACEITAR E CONTINUAR").assertIsDisplayed().performClick()
        rule.waitUntil(10_000) { app.viewModel.activeWorkout.value != null }
        // Na dieta, aceitar também fica no rodapé: à vista sem rolar.
        rule.waitUntil(10_000) { rule.onAllNodesWithText("ACEITAR DIETA E IR PARA O DOJO").fetchSemanticsNodes().isNotEmpty() }
        rule.waitForIdle()
        rule.onNodeWithText("ACEITAR DIETA E IR PARA O DOJO").assertIsDisplayed()
    }

    @Test fun etapaSeguinteAbreNoTopoMesmoComAAnteriorRolada() {
        start(alturaDp = 420)
        fill("175", "72,5", "30")
        // O espaço do teclado conta a janela inteira, não a caixa de 420 dp: fechado, a etapa fica à vista.
        Espresso.closeSoftKeyboard()
        // Rola a primeira etapa até o fim; a segunda tem de abrir no topo, com o título à vista.
        rule.onNode(hasScrollAction()).performTouchInput { swipeUp() }
        rule.onNodeWithText("CONTINUAR").performClick()
        rule.onNodeWithText("DIAS E HORÁRIOS").assertIsDisplayed()
    }
}
