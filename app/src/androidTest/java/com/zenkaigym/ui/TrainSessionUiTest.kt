package com.zenkaigym.ui

import androidx.compose.ui.test.hasSetTextAction
import com.zenkaigym.domain.LoadAdvice
import com.zenkaigym.domain.DoneSet
import com.zenkaigym.domain.Progression
import org.junit.Assert.assertEquals
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zenkaigym.data.entity.SetLog
import com.zenkaigym.data.entity.WorkoutDayFull
import com.zenkaigym.ui.screens.TrainSessionScreen
import com.zenkaigym.ui.theme.ZenkaigymTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrainSessionUiTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var app: TestApp
    private lateinit var day: WorkoutDayFull

    /** O descanso vive no processo: encerra para não correr no teste seguinte. */
    @After fun tearDown() { app.viewModel.stopRest(); app.close() }

    /**
     * Prepara o treino de hoje com todas as séries de trabalho registradas, menos as [left] últimas do primeiro
     * exercício que tenha séries suficientes (não depende de como o planejador montou o fim da sessão do dia).
     * Devolve o nº de séries desse exercício. O modo treino abre direto na página dele.
     */
    private fun prepare(left: Int, asked: Boolean = true): Int {
        app = TestApp.create().withWorkoutEveryDay()
        // Sem isto o modo treino oferece os avisos do descanso e a janela cobre o teste.
        if (asked) app.viewModel.markRestPermissionAsked()
        // Ainda sem conteúdo composto: coleta o fluxo direto até a sessão de hoje existir.
        day = runBlocking { withTimeout(10_000) { app.viewModel.todayWorkout.first { it.session != null } } }.session!!
        val epochDay = app.viewModel.clock.value.epochDay
        val ordered = day.items.sortedBy { it.item.position }
        val target = ordered.first { it.item.sets >= left }
        val all = ordered.flatMap { e -> (1..e.item.sets).map { e to it } }
        runBlocking {
            all.forEach { (e, i) ->
                // Histórico da semana passada: preenche as repetições do rascunho das séries que faltam.
                app.repo.logSet(SetLog(epochDay = epochDay - 7, exerciseId = e.exercise.id, setIndex = i, reps = 10, weightKg = 20.0))
                val pending = e === target && i > e.item.sets - left
                if (!pending) app.repo.logSet(SetLog(epochDay = epochDay, exerciseId = e.exercise.id, setIndex = i, reps = 10, weightKg = 20.0))
            }
        }
        return target.item.sets
    }

    private fun screen(): @Composable () -> Unit = {
        ZenkaigymTheme(darkTheme = false) { TrainSessionScreen(day, app.viewModel, onClose = {}) }
    }

    /** O ✓ só fica ativo quando o rascunho já tem repetições (vêm do histórico, carregado em segundo plano). */
    private fun waitUntilCanMark(label: String) = rule.waitUntil(5_000) {
        rule.onAllNodes(hasContentDescription(label) and isEnabled()).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun registrarUltimaSerieAbreAConclusaoEUndoVoltaAoTreino() {
        prepare(left = 1)
        rule.setContent(screen())
        rule.waitForIdle()
        rule.onNodeWithText("Registrar série", substring = true).performClick()
        rule.waitUntil(5_000) { app.viewModel.workoutDone.value }
        rule.onNodeWithText("Treino concluído").assertIsDisplayed()
        rule.onNodeWithText("Voltar ao Dojo".uppercase()).assertIsDisplayed()
        // O treino por trás da conclusão fica fora do alcance do TalkBack.
        rule.onAllNodesWithContentDescription("Desmarcar série", substring = true).assertCountEquals(0)

        rule.onNodeWithText("Desfazer conclusão".uppercase()).performClick()
        rule.waitUntil(5_000) { !app.viewModel.workoutDone.value }
        rule.onNodeWithText("CONCLUIR TREINO").assertIsDisplayed()
        // De volta ao alcance do TalkBack (a página vizinha também fica montada, então pode haver mais de um).
        assertTrue(rule.onAllNodesWithContentDescription("Desmarcar série 1").fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun doisToquesSeguidosNasDuasUltimasSeriesConcluem() {
        val sets = prepare(left = 2)
        rule.setContent(screen())
        val before = "Marcar série ${sets - 1} como feita"
        val last = "Marcar série $sets como feita"
        waitUntilCanMark(last)
        // Relógio parado: sem quadros, os dois toques usam a mesma tela, de antes de o banco devolver as séries.
        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription(before).performClick()
        rule.onNodeWithContentDescription(last).performClick()
        rule.mainClock.autoAdvance = true
        rule.waitUntil(5_000) { app.viewModel.workoutDone.value }
        // Com tudo feito, não sobra descanso correndo.
        rule.waitUntil(5_000) { app.viewModel.rest.value == null }
        rule.onNodeWithText("Treino concluído").assertIsDisplayed()
    }

    @Test fun tocarNaDicaDeCargaPreencheAsSeries() {
        app = TestApp.create().withWorkoutEveryDay()
        app.viewModel.markRestPermissionAsked()
        day = runBlocking { withTimeout(10_000) { app.viewModel.todayWorkout.first { it.session != null } } }.session!!
        // Semana passada, todas as séries no topo da faixa: a dica é subir a carga.
        val first = day.items.minByOrNull { it.item.position }!!
        val range = Progression.parseReps(first.item.reps)!!
        val sets = (1..first.item.sets).map { DoneSet(range.max, 20.0) }
        val up = Progression.advise(listOf(sets), first.item.reps, first.exercise.kind) as LoadAdvice.AddWeight
        runBlocking {
            sets.forEachIndexed { i, s ->
                app.repo.logSet(SetLog(epochDay = app.viewModel.clock.value.epochDay - 7, exerciseId = first.exercise.id, setIndex = i + 1, reps = s.reps, weightKg = s.weightKg))
            }
        }
        rule.setContent(screen())
        rule.waitUntil(5_000) { rule.onAllNodesWithTextCount("Suba!") > 0 }
        fun fieldsWith(text: String) = rule.onAllNodes(hasSetTextAction() and hasText(text)).fetchSemanticsNodes().size
        val target = Progression.kgText(up.toKg)
        assertTrue(fieldsWith(target) == 0)
        rule.onNodeWithText("Suba!").performClick()
        rule.waitUntil(5_000) { fieldsWith(target) == first.item.sets }
        assertTrue(app.viewModel.setsToday.value.isEmpty()) // só preenche: quem registra é o usuário
    }

    /** A permissão só é pedida depois de explicada, quando o primeiro descanso começa. */
    @Test fun primeiroDescansoExplicaANotificacaoAntesDePedir() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(context, "android.permission.POST_NOTIFICATIONS") ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        org.junit.Assume.assumeTrue(android.os.Build.VERSION.SDK_INT >= 33 && !granted)
        val sets = prepare(left = 2, asked = false)
        rule.setContent(screen())
        val first = "Marcar série ${sets - 1} como feita"
        waitUntilCanMark(first)
        rule.onAllNodes(hasText("AVISAR O FIM DO DESCANSO?")).assertCountEquals(0)
        // O cronômetro do descanso redesenha a tela sem parar: para o relógio, espera a janela e encerra o descanso.
        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription(first).performClick()
        rule.waitUntil(5_000) {
            rule.mainClock.advanceTimeByFrame()
            rule.onAllNodes(hasText("AVISAR O FIM DO DESCANSO?")).fetchSemanticsNodes().isNotEmpty()
        }
        app.viewModel.stopRest()
        rule.mainClock.autoAdvance = true
        rule.onNodeWithText("AGORA NÃO").performClick()
        rule.waitUntil(5_000) { rule.onAllNodes(hasText("AVISAR O FIM DO DESCANSO?")).fetchSemanticsNodes().isEmpty() }
        assertEquals(false, app.viewModel.shouldAskRestPermission())
    }

    /** Pulou para o 4º exercício: marcar séries nele não volta ao que ficou para trás, e o botão segue nele. */
    @Test fun treinarUmExercicioAdianteNaoVoltaParaOAnterior() {
        app = TestApp.create().withWorkoutEveryDay()
        app.viewModel.markRestPermissionAsked()
        day = runBlocking { withTimeout(10_000) { app.viewModel.todayWorkout.first { it.session != null } } }.session!!
        val epochDay = app.viewModel.clock.value.epochDay
        val ordered = day.items.sortedBy { it.item.position }
        val fourth = ordered[3]
        runBlocking {
            ordered.forEach { e ->
                (1..e.item.sets).forEach { i ->
                    app.repo.logSet(SetLog(epochDay = epochDay - 7, exerciseId = e.exercise.id, setIndex = i, reps = 10, weightKg = 20.0))
                }
            }
            // 1 e 2 completos; o 3 ficou para trás e o 4 já começou.
            ordered.take(2).forEach { e ->
                (1..e.item.sets).forEach { i ->
                    app.repo.logSet(SetLog(epochDay = epochDay, exerciseId = e.exercise.id, setIndex = i, reps = 10, weightKg = 20.0))
                }
            }
            app.repo.logSet(SetLog(epochDay = epochDay, exerciseId = fourth.exercise.id, setIndex = 1, reps = 10, weightKg = 20.0))
        }
        rule.setContent(screen())
        // Reabre no 4º e o botão oferece a 2ª série dele.
        rule.waitUntil(5_000) {
            rule.onAllNodes(hasText("Registrar série 2") and hasText(fourth.exercise.name, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Registrar série 2").performClick()
        rule.waitUntil(5_000) {
            app.viewModel.setsToday.value.any { it.exerciseId == fourth.exercise.id && it.setIndex == 2 }
        }
    }

    @Test fun desfazerDepoisDeConcluirUmTreinoJaFeitoNaoReabreAoGirarATela() {
        val sets = prepare(left = 1)
        // "Marcar como feito" no Dojo antes de terminar as séries.
        runBlocking { app.viewModel.setWorkoutDone(true); withTimeout(5_000) { app.viewModel.workoutDone.first { it } } }
        val restoration = StateRestorationTester(rule)
        restoration.setContent(screen())
        val last = "Marcar série $sets como feita"
        waitUntilCanMark(last)
        rule.onNodeWithContentDescription(last).performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithContentDescription(last).fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithText("Treino concluído").assertDoesNotExist()

        // Desfaz a conclusão e gira a tela: a conclusão não pode voltar sozinha.
        rule.runOnUiThread { app.viewModel.setWorkoutDone(false) }
        rule.waitUntil(5_000) { !app.viewModel.workoutDone.value }
        restoration.emulateSavedInstanceStateRestore()
        rule.waitForIdle()
        rule.onNodeWithText("Treino concluído").assertDoesNotExist()
        assertFalse(app.viewModel.workoutDone.value)
    }
}
