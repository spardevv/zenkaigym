package com.zenkaigym.domain

import com.zenkaigym.data.entity.ExerciseKind.CARDIO
import com.zenkaigym.data.entity.ExerciseKind.COMPOUND
import com.zenkaigym.data.entity.ExerciseKind.HOLD
import com.zenkaigym.data.entity.ExerciseKind.ISOLATION
import org.junit.Assert.assertEquals
import org.junit.Test

class RepLadderTest {
    @Test
    fun forca_sobeEDesceDeFaixa() {
        assertEquals("10-12", RepLadder.step(COMPOUND, "8-12", +1))
        assertEquals("6-10", RepLadder.step(COMPOUND, "8-12", -1))
        assertEquals("15-20", RepLadder.step(ISOLATION, "12-15", +1))
    }

    @Test
    fun faixaForaDaLista_vaiParaAVizinha() {
        assertEquals("8-12", RepLadder.step(COMPOUND, "8-10", +1))
        assertEquals("6-10", RepLadder.step(COMPOUND, "8-10", -1))
        assertEquals("10-15", RepLadder.step(ISOLATION, "12", +1))
    }

    @Test
    fun pranchaECardio_usamSegundosEMinutos() {
        assertEquals("45-60s", RepLadder.step(HOLD, "30-45s", +1))
        assertEquals("15min", RepLadder.step(CARDIO, "10min", +1))
        assertEquals("5min", RepLadder.step(CARDIO, "8min", -1))
    }

    @Test
    fun nasPontas_naoMuda() {
        assertEquals("3-5", RepLadder.step(COMPOUND, "3-5", -1))
        assertEquals("20-30", RepLadder.step(ISOLATION, "20-30", +1))
        assertEquals("60min", RepLadder.step(CARDIO, "60min", +1))
    }

    @Test
    fun textoSemNumero_voltaParaUmaFaixaValida() {
        assertEquals("8-12", RepLadder.step(COMPOUND, "até a falha", +1))
    }

    @Test
    fun todaFaixaEEntendidaPelaProgressao() {
        listOf(COMPOUND, HOLD, CARDIO).forEach { kind ->
            RepLadder.of(kind).forEach { assertEquals(it, true, Progression.parseReps(it) != null) }
        }
    }
}
