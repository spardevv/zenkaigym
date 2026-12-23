package com.zenkaigym.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeekStripTest {
    // 2026-11-23 é segunda-feira
    private val monday = LocalDate.of(2026, 11, 23).toEpochDay()

    @Test fun ordemSegueOInicioDaSemana() {
        val days = WeekStrip.days(WeekStart.SUNDAY, monday + 2, List(7) { false }, emptySet(), since = monday - 30)
        assertEquals(listOf(7, 1, 2, 3, 4, 5, 6), days.map { it.dayOfWeek })
        assertEquals(3, days.indexOfFirst { it.today })
    }

    @Test fun diaPlanejadoQuePassouSemTreinoFicaPerdido() {
        val days = WeekStrip.days(WeekStart.MONDAY, monday + 2, List(7) { false }, setOf(1, 3, 5), since = monday - 30)
        assertEquals(listOf(true, false, false, false, false, false, false), days.map { it.missed })
    }

    @Test fun diaAntesDeComecarAUsarOAppNaoFicaPerdido() {
        // Começou na quarta: segunda não conta como falta; a sexta seguinte, se passar, conta.
        val wednesday = WeekStrip.days(WeekStart.MONDAY, monday + 2, List(7) { false }, setOf(1, 3, 5), since = monday + 2)
        assertTrue(wednesday.none { it.missed })
        val saturday = WeekStrip.days(WeekStart.MONDAY, monday + 5, List(7) { false }, setOf(1, 3, 5), since = monday + 2)
        assertEquals(listOf(3, 5), saturday.filter { it.missed }.map { it.dayOfWeek })
    }

    @Test fun diaComTreinoNaoContaComoPerdido() {
        val days = WeekStrip.days(WeekStart.MONDAY, monday + 2, listOf(true, false, true, false, false, false, false), setOf(1, 3), since = monday - 30)
        assertEquals(listOf(true, false, true, false, false, false, false), days.map { it.done })
        assertTrue(days.none { it.missed })
    }

    @Test fun semanaSemDadosNaoMarcaNada() {
        val days = WeekStrip.days(WeekStart.MONDAY, monday, emptyList(), emptySet(), since = monday - 30)
        assertEquals(7, days.size)
        assertTrue(days.none { it.done || it.missed })
    }

    private val names = listOf("Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado", "Domingo")

    @Test fun leitorDeTelaDizFeitosPerdidosEHoje() {
        val days = WeekStrip.days(WeekStart.MONDAY, monday + 2, listOf(true, false, true, false, false, false, false), setOf(1, 2, 3), since = monday - 30)
        assertEquals(listOf("Feitos: Segunda, Quarta", "Perdidos: Terça", "Hoje: Quarta"), WeekStrip.spokenDays(days, names))
    }

    @Test fun leitorDeTelaPulaGruposVazios() {
        val days = WeekStrip.days(WeekStart.SUNDAY, monday, emptyList(), emptySet(), since = monday - 30)
        assertEquals(listOf("Hoje: Segunda"), WeekStrip.spokenDays(days, names))
    }
}
