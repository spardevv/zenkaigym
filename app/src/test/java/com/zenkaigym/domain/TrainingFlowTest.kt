package com.zenkaigym.domain

import com.zenkaigym.data.entity.SetLog
import com.zenkaigym.domain.DojoWorkoutState.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingFlowTest {
    private fun log(ex: Long, i: Int) = SetLog(epochDay = 0, exerciseId = ex, setIndex = i, reps = 10, weightKg = 20.0)

    @Test fun contaSoSeriesDeTrabalhoDaFicha() {
        val logged = listOf(log(1, 1), log(1, 2), log(1, -1), log(2, 1), log(9, 1), log(1, 4))
        assertEquals(SetCount(done = 3, total = 5), setCount(listOf(1L to 3, 2L to 2), logged))
    }

    @Test fun estadoDoCartaoDoTreino() {
        val none = SetCount(0, 5); val some = SetCount(2, 5)
        assertEquals(NO_PLAN, TrainingFlow.dojoState(false, false, false, false, none))
        assertEquals(REST, TrainingFlow.dojoState(true, false, false, false, none))
        assertEquals(PENDING, TrainingFlow.dojoState(true, true, false, false, none))
        assertEquals(IN_PROGRESS, TrainingFlow.dojoState(true, true, false, false, some))
        assertEquals(DONE, TrainingFlow.dojoState(true, true, true, false, some))
        assertEquals(SKIPPED, TrainingFlow.dojoState(true, true, false, true, some))
    }

    @Test fun conclusaoAutomaticaSoNaTransicao() {
        assertTrue(TrainingFlow.shouldAutoComplete(SetCount(5, 5), loggedHere = true, done = false))
        assertFalse(TrainingFlow.shouldAutoComplete(SetCount(5, 5), loggedHere = true, done = true)) // depois de "Marcar como feito" ou "Concluir assim"
        assertFalse(TrainingFlow.shouldAutoComplete(SetCount(4, 5), loggedHere = true, done = false)) // ainda faltam séries
        assertFalse(TrainingFlow.shouldAutoComplete(SetCount(5, 5), loggedHere = false, done = false)) // reaberto já completo, ou depois de desfazer
        assertFalse(TrainingFlow.shouldAutoComplete(SetCount(0, 0), loggedHere = true, done = false)) // ficha sem séries
    }

    @Test fun botaoPrincipalDoRodape() {
        assertEquals(TrainPrimary.LOG_NEXT, TrainingFlow.primary(done = false, SetCount(3, 5)))
        assertEquals(TrainPrimary.FINISH, TrainingFlow.primary(false, SetCount(5, 5))) // desfez a conclusão com tudo registrado
        assertEquals(TrainPrimary.FINISH, TrainingFlow.primary(false, SetCount(0, 0)))
        assertEquals(TrainPrimary.SUMMARY, TrainingFlow.primary(true, SetCount(2, 5))) // aberto pelo "Treino feito"
    }

    private val plan = listOf(1L to 2, 2L to 2, 3L to 2, 4L to 2)
    private val firstTwo = setOf(1L to 1, 1L to 2, 2L to 1, 2L to 2)

    @Test fun proximaSerieSegueOExercicioAtual() {
        assertEquals(3L to 1, TrainingFlow.nextSet(plan, firstTwo, from = 1)) // terminou o 2: segue a ficha
        assertEquals(4L to 1, TrainingFlow.nextSet(plan, firstTwo, from = 3)) // pulou para o 4: fica nele
        assertEquals(4L to 2, TrainingFlow.nextSet(plan, firstTwo + (4L to 1), from = 3))
        assertEquals(3L to 1, TrainingFlow.nextSet(plan, firstTwo + (4L to 1) + (4L to 2), from = 3)) // volta ao que faltou
        assertEquals(2L to 2, TrainingFlow.nextSet(plan, setOf(1L to 1, 2L to 1), from = 1)) // o 1 incompleto não puxa de volta
        assertEquals(null, TrainingFlow.nextSet(listOf(1L to 1), setOf(1L to 1), from = 0))
        assertEquals(null, TrainingFlow.nextSet(emptyList(), emptySet(), from = 0))
    }

    @Test fun reabreNoExercicioDaUltimaSerieRegistrada() {
        assertEquals(0, TrainingFlow.lastExercise(plan, emptyList()))
        val logged = listOf(log(4, 1).copy(id = 9), log(1, 1).copy(id = 3), log(99, 1).copy(id = 12)) // 99 saiu da ficha
        assertEquals(3, TrainingFlow.lastExercise(plan, logged))
    }

    @Test fun perguntaAoSairSoComSeriesENaoConcluido() {
        assertFalse(TrainingFlow.askOnExit(SetCount(0, 5), done = false))
        assertTrue(TrainingFlow.askOnExit(SetCount(1, 5), done = false))
        assertFalse(TrainingFlow.askOnExit(SetCount(3, 5), done = true))
    }
}
