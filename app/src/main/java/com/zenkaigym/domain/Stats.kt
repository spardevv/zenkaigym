package com.zenkaigym.domain

import kotlin.math.roundToInt

/** Aderência da dieta: fração das refeições feitas por dia, do mais antigo para hoje. */
data class DietProgress(
    val daily: List<Float>,
    val averagePercent: Int,
    /** Dias seguidos com todas as refeições feitas. */
    val streak: Int
) {
    val hasData: Boolean get() = daily.any { it > 0f }
}

/** Regras puras dos gráficos de progresso (sem banco, para testar). Semanas começam no dia escolhido em Ajustes. */
object Stats {
    const val WEEKS = 8
    const val DIET_DAYS = 14

    /** Soma os valores por semana de calendário; índice 0 = mais antiga, último = semana atual (até hoje). */
    fun weekly(values: Map<Long, Double>, today: Long, weeks: Int = WEEKS, weekStart: WeekStart = WeekStart.MONDAY): List<Double> {
        val out = DoubleArray(weeks)
        val current = weekStart.weekStartOf(today)
        values.forEach { (day, value) ->
            if (day > today) return@forEach
            val back = (current - weekStart.weekStartOf(day)) / 7
            if (back in 0 until weeks) out[weeks - 1 - back.toInt()] += value
        }
        return out.toList()
    }

    /** Dias seguidos em que [hit] vale, contando de hoje (ou de ontem, se hoje ainda não conta). */
    fun streak(today: Long, hit: (Long) -> Boolean): Int {
        var day = if (hit(today)) today else today - 1
        var count = 0
        while (hit(day)) {
            count++
            day--
        }
        return count
    }

    /** Fração das refeições do dia que foram feitas; zero se o dia não tinha refeições. */
    fun mealFraction(done: Int, mealsPerDay: Int): Float = if (mealsPerDay <= 0) 0f else (done.toFloat() / mealsPerDay).coerceIn(0f, 1f)

    /** [mealsOn] = quantas refeições o usuário tinha em cada dia. */
    fun diet(donePerDay: Map<Long, Int>, mealsOn: (Long) -> Int, today: Long, days: Int = DIET_DAYS): DietProgress {
        fun fraction(day: Long) = mealFraction(donePerDay[day] ?: 0, mealsOn(day))
        val daily = List(days) { i -> fraction(today - (days - 1 - i)) }
        return DietProgress(
            daily = daily,
            averagePercent = (daily.average() * 100).roundToInt(),
            streak = streak(today) { fraction(it) >= 1f }
        )
    }
}
