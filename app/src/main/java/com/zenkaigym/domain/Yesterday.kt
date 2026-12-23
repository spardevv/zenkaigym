package com.zenkaigym.domain

import com.zenkaigym.data.entity.DietPlanFull
import com.zenkaigym.data.entity.MealCheck
import com.zenkaigym.data.entity.MealFull
import com.zenkaigym.data.entity.MealSlot
import com.zenkaigym.data.entity.WorkoutDayFull
import com.zenkaigym.data.entity.WorkoutLog
import com.zenkaigym.util.dayOfWeekFromEpochDay
import kotlin.math.roundToInt

/** Refeição de ontem: [done] = true feita, false não realizada, null sem marca. */
data class YesterdayMeal(val meal: MealFull, val done: Boolean?) {
    /** Calorias planejadas: é o que fica gravado ao marcar como feita um dia depois. */
    val kcal: Int get() = DayAdjust.adjustedKcal(meal, DayAdjustment.NONE).roundToInt()
}

/** O que dava para marcar ontem e ficou (ou não) marcado. [session] null = descanso; [workout] como em [YesterdayMeal]. */
data class Yesterday(val epochDay: Long, val session: WorkoutDayFull?, val workout: Boolean?, val meals: List<YesterdayMeal>) {
    /** Descanso e sem dieta: não há o que marcar. */
    val isEmpty: Boolean get() = session == null && meals.isEmpty()

    companion object {
        /** [logs] são os treinos marcados desde o início da semana de ontem; [checks], as refeições de ontem. */
        fun of(
            today: Long, sessions: List<WorkoutDayFull>, logs: List<WorkoutLog>, weekStart: WeekStart,
            override: WorkoutWeek.Override?, free: WorkoutWeek.Override?,
            diet: DietPlanFull?, slots: List<MealSlot>, checks: List<MealCheck>
        ): Yesterday {
            val day = today - 1
            val dow = dayOfWeekFromEpochDay(day)
            val marks = checks.associateBy { it.type }
            return Yesterday(
                epochDay = day,
                session = WorkoutWeek.assign(sessions, day, weekStart, logs, override, free).session,
                workout = logs.firstOrNull { it.epochDay == day }?.finished,
                meals = diet?.meals.orEmpty()
                    .filter { it.meal.dayOfWeek == dow || it.meal.dayOfWeek == 0 }
                    .sortedBy { MealSchedule.timeOf(it.meal.type, slots).totalMinutes }
                    .map { YesterdayMeal(it, marks[it.meal.type]?.skipped?.not()) }
            )
        }
    }
}
