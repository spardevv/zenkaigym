package com.zenkaigym.domain

import com.zenkaigym.data.entity.Availability
import com.zenkaigym.data.entity.Goal
import com.zenkaigym.data.entity.Sex
import com.zenkaigym.data.entity.UserProfile
import kotlin.math.roundToInt

data class NutritionTarget(val kcal: Int, val protein: Int, val carbs: Int, val fat: Int)

object NutritionCalculator {
    private const val FAT_SHARE = 0.25

    /** Acima deste IMC, o peso a mais entra só em parte ([EXCESS_WEIGHT_SHARE]) na conta da proteína. */
    private const val PROTEIN_BMI_LIMIT = 30.0
    private const val EXCESS_WEIGHT_SHARE = 0.25

    /** Menor meta que o app sugere por dia. O usuário pode escolher menos, com um aviso na tela. */
    fun minKcal(sex: Sex): Int = if (sex == Sex.MALE) 1500 else 1200

    /** Taxa metabólica basal — Mifflin-St Jeor. */
    fun bmr(sex: Sex, weightKg: Double, heightCm: Int, age: Int): Double =
        10 * weightKg + 6.25 * heightCm - 5 * age + if (sex == Sex.MALE) 5 else -161

    /** Minutos de treino na semana → fator de atividade; entre dois pontos, o valor cresce em linha reta. */
    private val activityPoints = listOf(0 to 1.2, 90 to 1.375, 210 to 1.55, 420 to 1.725)

    /** Teto por dia: uma janela larga na agenda não é treino o tempo todo. */
    private const val MAX_MINUTES_PER_DAY = 120

    /** O nível de atividade vem do tempo de treino na semana, não só do número de dias. */
    fun activityFactor(weeklyMinutes: Int): Double {
        val after = activityPoints.indexOfFirst { it.first >= weeklyMinutes }
        if (after < 0) return activityPoints.last().second
        if (after == 0) return activityPoints.first().second
        val (m0, f0) = activityPoints[after - 1]
        val (m1, f1) = activityPoints[after]
        return f0 + (f1 - f0) * (weeklyMinutes - m0) / (m1 - m0)
    }

    /** Minutos de treino por semana que contam na meta. */
    fun weeklyMinutes(availability: List<Availability>): Int = availability.filter { it.available }.sumOf {
        (it.timeWindow()?.durationMinutes ?: WorkoutPlanner.DEFAULT_MINUTES).coerceAtMost(MAX_MINUTES_PER_DAY)
    }

    /** Se a meta [kcal]/[protein] é a que alguma versão do app sugeriu para esse perfil (e não uma escolhida à mão). */
    fun isSuggested(profile: UserProfile, availability: List<Availability>, kcal: Int, protein: Int): Boolean {
        val now = suggest(profile.sex, profile.weightKg, profile.heightCm, profile.age, profile.goal, weeklyMinutes(availability))
        return (now.kcal == kcal && now.protein == protein) || (kcal to protein) == suggestionUntil163(profile, availability.count { it.available })
    }

    /**
     * Calorias e proteína como o app sugeria até a v1.6.3 (atividade só pelos dias, sem piso nem ajuste de IMC).
     * Só para reconhecer quem ainda usa aquela sugestão: a meta dessa pessoa continua acompanhando o peso.
     */
    private fun suggestionUntil163(profile: UserProfile, trainingDays: Int): Pair<Int, Int> {
        val activity = when {
            trainingDays <= 0 -> 1.2
            trainingDays <= 2 -> 1.375
            trainingDays <= 4 -> 1.55
            else -> 1.725
        }
        val kcal = bmr(profile.sex, profile.weightKg, profile.heightCm, profile.age) * activity * goalFactor(profile.goal)
        return (kcal / 10).roundToInt() * 10 to (profile.weightKg * proteinPerKg(profile.goal)).roundToInt()
    }

    private fun goalFactor(goal: Goal) = when (goal) { Goal.LOSE -> 0.80; Goal.MAINTAIN -> 1.0; Goal.GAIN -> 1.10 }

    private fun proteinPerKg(goal: Goal) = when (goal) { Goal.LOSE -> 2.0; Goal.MAINTAIN -> 1.6; Goal.GAIN -> 1.8 }

    fun suggest(
        sex: Sex,
        weightKg: Double,
        heightCm: Int,
        age: Int,
        goal: Goal,
        weeklyMinutes: Int
    ): NutritionTarget {
        val tdee = bmr(sex, weightKg, heightCm, age) * activityFactor(weeklyMinutes)
        val adjusted = tdee * goalFactor(goal)
        val kcal = ((adjusted / 10).roundToInt() * 10).coerceAtLeast(minKcal(sex))
        val protein = (proteinWeight(weightKg, heightCm) * proteinPerKg(goal)).roundToInt()
        return fromKcalAndProtein(kcal, protein)
    }

    /** Peso usado na conta da proteína: o próprio peso até o IMC limite e, dali em diante, só parte do excesso. */
    private fun proteinWeight(weightKg: Double, heightCm: Int): Double {
        val limit = PROTEIN_BMI_LIMIT * (heightCm / 100.0) * (heightCm / 100.0)
        return if (weightKg <= limit) weightKg else limit + (weightKg - limit) * EXCESS_WEIGHT_SHARE
    }

    /** Completa a meta: gordura = 25% das calorias e carboidrato = o que sobrar. */
    fun fromKcalAndProtein(kcal: Int, protein: Int): NutritionTarget {
        val fat = (kcal * FAT_SHARE / 9).roundToInt()
        val carbs = ((kcal - protein * 4 - fat * 9) / 4.0).roundToInt().coerceAtLeast(0)
        return NutritionTarget(kcal, protein, carbs, fat)
    }
}
