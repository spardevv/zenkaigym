package com.zenkaigym.domain

import com.zenkaigym.data.entity.GoalLog

/**
 * Metas que valiam em cada dia. De [today] em diante vale a meta atual ([current]); antes, a do último registro
 * até aquele dia. Sem registro nenhum, vale a atual para tudo.
 */
class GoalHistory(log: List<GoalLog>, private val current: GoalLog, private val today: Long) {
    private val sorted = log.sortedBy { it.epochDay }

    fun on(day: Long): GoalLog =
        if (day >= today) current else sorted.lastOrNull { it.epochDay <= day } ?: sorted.firstOrNull() ?: current

    /**
     * Meta cobrada na semana que começa em [weekFirst]: a menor que valeu nela (sem contar dias sem meta).
     * Quem aumenta a meta no meio da semana só é cobrado por ela na semana seguinte.
     */
    fun inWeek(weekFirst: Long, goal: (GoalLog) -> Int): Int =
        (weekFirst..minOf(weekFirst + 6, maxOf(today, weekFirst))).map { goal(on(it)) }.filter { it > 0 }.minOrNull() ?: 0
}
