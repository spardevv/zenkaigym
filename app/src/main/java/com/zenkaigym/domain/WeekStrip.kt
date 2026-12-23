package com.zenkaigym.domain

import com.zenkaigym.util.dayOfWeekFromEpochDay

/** Um dia da faixa da semana do Dojo. [dayOfWeek]: 1 = segunda ... 7 = domingo. */
data class WeekStripDay(val dayOfWeek: Int, val done: Boolean, val today: Boolean, val missed: Boolean)

object WeekStrip {
    /**
     * Os 7 dias da semana de [today], na ordem de [start].
     * [weekDots] é o `ProgressStats.weekDots` (índice i = início da semana + i); vazio conta como sem treino.
     * [plannedDays] são os dias com horário planejado; perdido = planejado, antes de hoje e sem treino,
     * desde que o usuário já usasse o app ([since] = primeiro dia com registro).
     */
    fun days(start: WeekStart, today: Long, weekDots: List<Boolean>, plannedDays: Set<Int>, since: Long): List<WeekStripDay> {
        val first = start.weekStartOf(today)
        val todayPosition = start.position(dayOfWeekFromEpochDay(today))
        return start.days.mapIndexed { index, dayOfWeek ->
            val done = weekDots.getOrElse(index) { false }
            WeekStripDay(
                dayOfWeek = dayOfWeek,
                done = done,
                today = index == todayPosition,
                missed = dayOfWeek in plannedDays && index < todayPosition && first + index >= since && !done,
            )
        }
    }

    /**
     * O que os quadradinhos mostram, em frases para o leitor de tela: "Feitos: Segunda, Quarta", "Perdidos: Terça",
     * "Hoje: Quarta". Grupos vazios ficam de fora. [names] = nomes de segunda (índice 0) a domingo.
     */
    fun spokenDays(days: List<WeekStripDay>, names: List<String>): List<String> {
        fun named(pick: (WeekStripDay) -> Boolean) = days.filter(pick).joinToString(", ") { names[it.dayOfWeek - 1] }
        val done = named { it.done }
        val missed = named { it.missed }
        val today = named { it.today }
        return listOfNotNull(
            done.takeIf { it.isNotEmpty() }?.let { tr("Feitos: {0}", it) },
            missed.takeIf { it.isNotEmpty() }?.let { tr("Perdidos: {0}", it) },
            today.takeIf { it.isNotEmpty() }?.let { tr("Hoje: {0}", it) },
        )
    }
}
