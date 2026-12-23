package com.zenkaigym.data.dao

import com.zenkaigym.data.entity.BodyMeasure
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.zenkaigym.data.entity.Availability
import com.zenkaigym.data.entity.DietPlan
import com.zenkaigym.data.entity.DietPlanFull
import com.zenkaigym.data.entity.Exercise
import com.zenkaigym.data.entity.Food
import com.zenkaigym.data.entity.GoalLog
import com.zenkaigym.data.entity.Meal
import com.zenkaigym.data.entity.MealCheck
import com.zenkaigym.data.entity.MealExtra
import com.zenkaigym.data.entity.MealItem
import com.zenkaigym.data.entity.MealSlot
import com.zenkaigym.data.entity.PlanStatus
import com.zenkaigym.data.entity.Recipe
import com.zenkaigym.data.entity.RecipeFull
import com.zenkaigym.data.entity.RecipeIngredient
import com.zenkaigym.data.entity.SetLog
import com.zenkaigym.data.entity.UserProfile
import com.zenkaigym.data.entity.WaterLog
import com.zenkaigym.data.entity.WeightEntry
import com.zenkaigym.data.entity.WorkoutDay
import com.zenkaigym.data.entity.WorkoutItem
import com.zenkaigym.data.entity.WorkoutLog
import com.zenkaigym.data.entity.WorkoutPlan
import com.zenkaigym.data.entity.WorkoutPlanFull
import com.zenkaigym.data.entity.WorkoutSwap
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfile?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfile(): UserProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfile)

    @Query("SELECT * FROM weight_entry ORDER BY epochDay ASC, id ASC")
    fun observeWeights(): Flow<List<WeightEntry>>

    @Insert
    suspend fun insertWeight(entry: WeightEntry)

    @Query("SELECT * FROM weight_entry ORDER BY epochDay ASC, id ASC")
    suspend fun getWeights(): List<WeightEntry>

    @Query("UPDATE weight_entry SET weightKg = :weightKg WHERE id = :id")
    suspend fun updateWeight(id: Long, weightKg: Double)

    @Query("DELETE FROM weight_entry WHERE id = :id")
    suspend fun deleteWeight(id: Long)

    @Query("SELECT * FROM availability ORDER BY dayOfWeek")
    fun observeAvailability(): Flow<List<Availability>>

    @Query("SELECT * FROM availability ORDER BY dayOfWeek")
    suspend fun getAvailability(): List<Availability>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAvailability(list: List<Availability>)

    // ---- Medidas corporais ----

    @Query("SELECT * FROM body_measure ORDER BY epochDay, id")
    fun observeMeasures(): Flow<List<BodyMeasure>>

    @Query("SELECT * FROM body_measure ORDER BY epochDay, id")
    suspend fun getMeasures(): List<BodyMeasure>

    /** Medir a mesma parte de novo no mesmo dia substitui a medida. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeasure(measure: BodyMeasure)

    @Query("UPDATE body_measure SET cm = :cm WHERE id = :id")
    suspend fun updateMeasure(id: Long, cm: Double)

    @Query("DELETE FROM body_measure WHERE id = :id")
    suspend fun deleteMeasure(id: Long)

    // ---- Metas por data ----

    @Query("SELECT * FROM goal_log ORDER BY epochDay")
    fun observeGoals(): Flow<List<GoalLog>>

    @Query("SELECT * FROM goal_log ORDER BY epochDay DESC LIMIT 1")
    suspend fun latestGoal(): GoalLog?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: GoalLog)
}

@Dao
interface FoodDao {
    @Query("SELECT * FROM food ORDER BY category, name")
    fun observeFoods(): Flow<List<Food>>

    @Query("SELECT * FROM food")
    suspend fun getFoods(): List<Food>

    @Insert
    suspend fun insert(food: Food): Long

    @Insert
    suspend fun insertAll(foods: List<Food>)

    @Update
    suspend fun update(food: Food)

    @Query("DELETE FROM food WHERE id = :id")
    suspend fun delete(id: Long)

    /** Apaga os alimentos que não estão em nenhuma receita (como prato ou ingrediente) nem em cardápio. */
    @Query(
        "DELETE FROM food WHERE id NOT IN (SELECT foodId FROM recipe) " +
            "AND id NOT IN (SELECT foodId FROM recipe_ingredient) AND id NOT IN (SELECT foodId FROM meal_item)"
    )
    suspend fun deleteUnused()
}

@Dao
interface WorkoutDao {
    @Query("SELECT COUNT(*) FROM exercise")
    suspend fun exerciseCount(): Int

    @Query("SELECT * FROM exercise ORDER BY id")
    suspend fun exercises(): List<Exercise>

    @Query("SELECT * FROM exercise ORDER BY `group`, name")
    fun observeExercises(): Flow<List<Exercise>>

    @Insert
    suspend fun insertExercises(list: List<Exercise>)

    @Insert
    suspend fun insertExercise(exercise: Exercise): Long

    @Query("UPDATE exercise SET name = :name WHERE id = :id")
    suspend fun renameExercise(id: Long, name: String)

    @Query("SELECT COUNT(*) FROM exercise WHERE LOWER(name) = LOWER(:name) AND id != :id")
    suspend fun exerciseNameTaken(name: String, id: Long): Int

    @Query("SELECT COUNT(*) FROM workout_item WHERE exerciseId = :id")
    suspend fun itemCountForExercise(id: Long): Int

    @Query("DELETE FROM workout_swap WHERE exerciseId = :id")
    suspend fun deleteSwapsOfExercise(id: Long)

    @Query("DELETE FROM set_log WHERE exerciseId = :id")
    suspend fun deleteSetsOfExercise(id: Long)

    @Query("DELETE FROM exercise WHERE id = :id")
    suspend fun deleteExercise(id: Long)

    @Query("SELECT COUNT(*) FROM workout_plan")
    suspend fun planCount(): Int

    @Query("SELECT COALESCE(MAX(position), -1) FROM workout_item WHERE dayId = :dayId")
    suspend fun lastPosition(dayId: Long): Int

    @Query("SELECT * FROM workout_item WHERE id = :id")
    suspend fun item(id: Long): WorkoutItem?

    @Query("SELECT * FROM workout_item WHERE dayId = :dayId ORDER BY position, id")
    suspend fun itemsOf(dayId: Long): List<WorkoutItem>

    @Update
    suspend fun updateItem(item: WorkoutItem)

    @Query("SELECT * FROM exercise WHERE id = :id")
    suspend fun exercise(id: Long): Exercise?

    @Insert
    suspend fun insertPlan(plan: WorkoutPlan): Long

    @Insert
    suspend fun insertDay(day: WorkoutDay): Long

    @Insert
    suspend fun insertItem(item: WorkoutItem): Long

    @Transaction
    @Query("SELECT * FROM workout_plan WHERE status = :status ORDER BY id DESC LIMIT 1")
    fun observeByStatus(status: PlanStatus): Flow<WorkoutPlanFull?>

    @Query("DELETE FROM workout_plan WHERE status = :status")
    suspend fun deleteByStatus(status: PlanStatus)

    @Query("UPDATE workout_plan SET status = :status WHERE id = :id")
    suspend fun setStatus(id: Long, status: PlanStatus)

    @Query("DELETE FROM workout_item WHERE id = :id")
    suspend fun deleteItem(id: Long)

    @Query("UPDATE workout_item SET sets = :sets WHERE id = :id")
    suspend fun updateSets(id: Long, sets: Int)

    // ---- Registro de treino ----

    @Query("SELECT * FROM set_log WHERE epochDay = :epochDay")
    fun observeSets(epochDay: Long): Flow<List<SetLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSet(log: SetLog)

    @Query("DELETE FROM set_log WHERE epochDay = :epochDay AND exerciseId = :exerciseId AND setIndex = :setIndex")
    suspend fun deleteSet(epochDay: Long, exerciseId: Long, setIndex: Int)

    @Query("SELECT COALESCE(MAX(reps), 0) FROM set_log WHERE exerciseId = :exerciseId AND warmup = 0 AND epochDay < :beforeDay")
    suspend fun bestReps(exerciseId: Long, beforeDay: Long): Int

    @Query("SELECT COALESCE(MAX(weightKg), 0) FROM set_log WHERE exerciseId = :exerciseId AND warmup = 0 AND epochDay < :beforeDay")
    suspend fun bestWeight(exerciseId: Long, beforeDay: Long): Double

    /** Séries de trabalho das últimas [sessions] vezes em que o exercício foi feito antes de [beforeDay]. */
    @Query(
        "SELECT * FROM set_log WHERE exerciseId = :exerciseId AND warmup = 0 AND epochDay IN " +
            "(SELECT DISTINCT epochDay FROM set_log WHERE exerciseId = :exerciseId AND warmup = 0 AND epochDay < :beforeDay " +
            "ORDER BY epochDay DESC LIMIT :sessions) ORDER BY epochDay, setIndex"
    )
    suspend fun recentSets(exerciseId: Long, beforeDay: Long, sessions: Int): List<SetLog>

    @Query("UPDATE set_log SET rir = :rir, note = :note WHERE epochDay = :epochDay AND exerciseId = :exerciseId AND setIndex = :setIndex")
    suspend fun updateSetDetails(epochDay: Long, exerciseId: Long, setIndex: Int, rir: Int?, note: String?)

    /** Todas as séries, inclusive aquecimentos (exportação em CSV). */
    @Query("SELECT * FROM set_log ORDER BY epochDay, exerciseId, setIndex")
    suspend fun allSetsForExport(): List<SetLog>

    /** Exercícios que já têm alguma série registrada. */
    @Query("SELECT * FROM exercise WHERE id IN (SELECT DISTINCT exerciseId FROM set_log) ORDER BY name")
    fun observeLoggedExercises(): Flow<List<Exercise>>

    /** Todas as séries já feitas do exercício, das mais antigas às mais recentes. */
    @Query("SELECT * FROM set_log WHERE exerciseId = :exerciseId AND warmup = 0 ORDER BY epochDay, setIndex")
    fun observeSetsOf(exerciseId: Long): Flow<List<SetLog>>

    @Query("SELECT * FROM workout_log WHERE epochDay = :epochDay")
    fun observeWorkoutLog(epochDay: Long): Flow<WorkoutLog?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkoutLog(log: WorkoutLog)

    @Query("DELETE FROM workout_log WHERE epochDay = :epochDay")
    suspend fun deleteWorkoutLog(epochDay: Long)

    /** Todas as séries de trabalho já registradas: base das estatísticas de evolução (o banco é pequeno). */
    @Query("SELECT * FROM set_log WHERE warmup = 0")
    fun observeAllSets(): Flow<List<SetLog>>

    /** Treinos marcados (feitos ou não realizados) a partir de [from]: reorganizam a semana. */
    @Query("SELECT * FROM workout_log WHERE epochDay >= :from")
    fun observeWorkoutLogs(from: Long): Flow<List<WorkoutLog>>

    // ---- Trocas de exercício só do dia ----

    @Query("SELECT * FROM workout_swap WHERE epochDay = :epochDay")
    fun observeSwaps(epochDay: Long): Flow<List<WorkoutSwap>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSwap(swap: WorkoutSwap)

    @Query("DELETE FROM workout_swap WHERE epochDay = :epochDay AND itemId = :itemId")
    suspend fun deleteSwap(epochDay: Long, itemId: Long)

    @Query("SELECT exerciseId FROM workout_item WHERE id = :id")
    suspend fun itemExercise(id: Long): Long?

    @Query("DELETE FROM workout_swap WHERE epochDay < :epochDay")
    suspend fun pruneSwapsBefore(epochDay: Long)
}

@Dao
interface DietDao {
    @Insert
    suspend fun insertPlan(plan: DietPlan): Long

    @Insert
    suspend fun insertMeal(meal: Meal): Long

    @Insert
    suspend fun insertItem(item: MealItem): Long

    @Transaction
    @Query("SELECT * FROM diet_plan WHERE status = :status ORDER BY id DESC LIMIT 1")
    fun observeByStatus(status: PlanStatus): Flow<DietPlanFull?>

    @Query("DELETE FROM diet_plan WHERE status = :status")
    suspend fun deleteByStatus(status: PlanStatus)

    @Query("UPDATE diet_plan SET status = :status WHERE id = :id")
    suspend fun setStatus(id: Long, status: PlanStatus)

    @Query("DELETE FROM meal_item WHERE id = :id")
    suspend fun deleteItem(id: Long)

    @Query("UPDATE meal_item SET grams = :grams WHERE id = :id")
    suspend fun updateGrams(id: Long, grams: Int)

    @Query("UPDATE meal_item SET foodId = :foodId, grams = :grams WHERE id = :id")
    suspend fun updateFood(id: Long, foodId: Long, grams: Int)

    @Query("SELECT COUNT(*) FROM diet_plan")
    suspend fun planCount(): Int

    @Query("SELECT * FROM diet_plan ORDER BY id DESC LIMIT 1")
    suspend fun latestPlan(): DietPlan?

    @Query("SELECT DISTINCT meal_item.foodId FROM meal_item JOIN meal ON meal.id = meal_item.mealId WHERE meal.planId = :planId")
    suspend fun planFoodIds(planId: Long): List<Long>

    @Query("SELECT * FROM meal WHERE planId = :planId AND cheatKcal IS NOT NULL")
    suspend fun cheatMeals(planId: Long): List<Meal>

    // ---- Agenda de refeições e checagem diária ----

    @Query("SELECT * FROM meal_slot ORDER BY position")
    fun observeSlots(): Flow<List<MealSlot>>

    @Query("SELECT * FROM meal_slot ORDER BY position")
    suspend fun getSlots(): List<MealSlot>

    @Query("DELETE FROM meal_slot")
    suspend fun clearSlots()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSlots(list: List<MealSlot>)

    @Query("UPDATE meal_slot SET time = :time WHERE type = :type")
    suspend fun updateSlotTime(type: com.zenkaigym.data.entity.MealType, time: String)

    @Query("SELECT * FROM meal_check WHERE epochDay = :epochDay")
    fun observeChecks(epochDay: Long): Flow<List<MealCheck>>

    /** Feita e não realizada são exclusivas: marcar uma substitui a outra. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheck(check: MealCheck)

    /** Refeições marcadas (feitas ou não realizadas) a partir de [from], para o saldo da semana. */
    @Query("SELECT * FROM meal_check WHERE epochDay >= :from")
    fun observeChecksFrom(from: Long): Flow<List<MealCheck>>

    @Query("DELETE FROM meal_check WHERE type = :type AND epochDay = :epochDay")
    suspend fun deleteCheck(type: com.zenkaigym.data.entity.MealType, epochDay: Long)

    // ---- Pratos extras (fora do cardápio) ----

    @Query("SELECT * FROM meal_extra WHERE epochDay = :epochDay ORDER BY id")
    fun observeExtras(epochDay: Long): Flow<List<MealExtra>>

    @Query("SELECT * FROM meal_extra WHERE epochDay >= :from ORDER BY id")
    fun observeExtrasFrom(from: Long): Flow<List<MealExtra>>

    @Insert
    suspend fun insertExtra(extra: MealExtra): Long

    @Query("DELETE FROM meal_extra WHERE id = :id")
    suspend fun deleteExtra(id: Long)

    @Query("DELETE FROM meal_extra WHERE epochDay < :epochDay")
    suspend fun pruneExtrasBefore(epochDay: Long)

    // ---- Água ----

    @Query("SELECT * FROM water_log WHERE epochDay = :epochDay")
    fun observeWater(epochDay: Long): Flow<WaterLog?>

    @Query("SELECT * FROM water_log WHERE epochDay = :epochDay")
    suspend fun getWater(epochDay: Long): WaterLog?

    @Query("SELECT * FROM water_log WHERE epochDay >= :from ORDER BY epochDay")
    fun observeWaterFrom(from: Long): Flow<List<WaterLog>>

    @Query("SELECT * FROM water_log ORDER BY epochDay")
    suspend fun allWater(): List<WaterLog>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWater(log: WaterLog)

    /** Todas as refeições marcadas (exportação em CSV). */
    @Query("SELECT * FROM meal_check ORDER BY epochDay")
    suspend fun allChecks(): List<MealCheck>
}

@Dao
interface RecipeDao {
    @Transaction
    @Query("SELECT recipe.* FROM recipe JOIN food ON food.id = recipe.foodId ORDER BY food.name")
    fun observeRecipes(): Flow<List<RecipeFull>>

    @Transaction
    @Query("SELECT recipe.* FROM recipe JOIN food ON food.id = recipe.foodId ORDER BY food.name")
    suspend fun getRecipes(): List<RecipeFull>

    @Transaction
    @Query("SELECT * FROM recipe WHERE id = :id")
    suspend fun getRecipe(id: Long): RecipeFull?

    @Query("SELECT * FROM recipe WHERE catalogKey = :key LIMIT 1")
    suspend fun byCatalogKey(key: String): Recipe?

    /** Receitas que usam o alimento [foodId] como ingrediente. */
    @Query("SELECT DISTINCT recipeId FROM recipe_ingredient WHERE foodId = :foodId")
    suspend fun recipesUsing(foodId: Long): List<Long>

    @Insert
    suspend fun insert(recipe: Recipe): Long

    @Update
    suspend fun update(recipe: Recipe)

    @Insert
    suspend fun insertIngredients(list: List<RecipeIngredient>)

    @Query("DELETE FROM recipe_ingredient WHERE recipeId = :recipeId")
    suspend fun clearIngredients(recipeId: Long)
}
