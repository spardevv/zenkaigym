package com.zenkaigym.domain

import com.zenkaigym.data.entity.Exercise
import com.zenkaigym.data.entity.Food
import com.zenkaigym.data.entity.MealType
import com.zenkaigym.data.entity.UserProfile

/**
 * Ponto único de geração de sugestões. A v1 usa regras locais ([RuleBasedEngine]);
 * uma implementação com IA (ex.: Gemini free tier) pode ser plugada depois, com
 * fallback para as regras quando estiver offline.
 */
interface SuggestionEngine {
    suspend fun nutritionTarget(profile: UserProfile, weeklyMinutes: Int): NutritionTarget
    suspend fun workoutPlan(request: WorkoutRequest, catalog: List<Exercise>): PlannedWorkout
    suspend fun weeklyDietPlan(
        target: NutritionTarget, foods: List<Food>, mealTypes: List<MealType>, cheat: CheatDay?,
        recipes: List<RecipePick> = emptyList()
    ): WeeklySuggestion
}

class RuleBasedEngine : SuggestionEngine {
    override suspend fun nutritionTarget(profile: UserProfile, weeklyMinutes: Int) =
        NutritionCalculator.suggest(
            profile.sex, profile.weightKg, profile.heightCm, profile.age, profile.goal, weeklyMinutes
        )

    override suspend fun workoutPlan(request: WorkoutRequest, catalog: List<Exercise>) =
        WorkoutPlanner.plan(request, catalog)

    override suspend fun weeklyDietPlan(
        target: NutritionTarget, foods: List<Food>, mealTypes: List<MealType>, cheat: CheatDay?, recipes: List<RecipePick>
    ) = WeeklyDietPlanner.plan(target, foods, mealTypes, cheat, recipes)
}
