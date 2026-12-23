package com.zenkaigym.data.repo

import com.zenkaigym.domain.BackupSettings
import com.zenkaigym.data.entity.BodyPart
import com.zenkaigym.data.entity.BodyMeasure
import com.zenkaigym.domain.RepLadder
import com.zenkaigym.domain.NameValidator
import com.zenkaigym.domain.tr
import com.zenkaigym.domain.windowsByDay
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.room.withTransaction
import com.zenkaigym.data.AppDatabase
import com.zenkaigym.data.Backup
import com.zenkaigym.data.ExerciseCatalog
import com.zenkaigym.data.FoodExamples
import com.zenkaigym.data.CatalogRecipe
import com.zenkaigym.data.RecipeCatalog
import com.zenkaigym.data.entity.Availability
import com.zenkaigym.data.entity.DietPlan
import com.zenkaigym.data.entity.ExerciseKind
import com.zenkaigym.data.entity.Food
import com.zenkaigym.data.entity.Goal
import com.zenkaigym.data.entity.GoalLog
import com.zenkaigym.data.entity.FoodCategory
import com.zenkaigym.data.entity.Recipe
import com.zenkaigym.data.entity.RecipeFull
import com.zenkaigym.data.entity.RecipeIngredient
import com.zenkaigym.data.entity.Exercise
import com.zenkaigym.data.entity.Meal
import com.zenkaigym.data.entity.MealCheck
import com.zenkaigym.data.entity.MealExtra
import com.zenkaigym.data.entity.MealItem
import com.zenkaigym.data.entity.MealType
import com.zenkaigym.data.entity.MuscleGroup
import com.zenkaigym.data.entity.PlanStatus
import com.zenkaigym.data.entity.UserProfile
import com.zenkaigym.data.entity.WaterLog
import com.zenkaigym.data.entity.WeightEntry
import com.zenkaigym.domain.Water
import com.zenkaigym.data.entity.WorkoutDay
import com.zenkaigym.data.entity.SetLog
import com.zenkaigym.data.entity.WorkoutItem
import com.zenkaigym.data.entity.WorkoutLog
import com.zenkaigym.data.entity.WorkoutPlan
import com.zenkaigym.data.entity.WorkoutSwap
import com.zenkaigym.domain.CheatDay
import com.zenkaigym.domain.CheatMeal
import com.zenkaigym.domain.DietMode
import com.zenkaigym.domain.RecipeMath
import com.zenkaigym.domain.MealSchedule
import com.zenkaigym.domain.WeeklyDietPlanner
import com.zenkaigym.domain.WeeklySuggestion
import com.zenkaigym.domain.NutritionCalculator
import com.zenkaigym.domain.NutritionTarget
import com.zenkaigym.domain.SuggestionEngine
import com.zenkaigym.domain.TimeWindow
import com.zenkaigym.domain.WeekStart
import com.zenkaigym.domain.WorkoutPlanner
import com.zenkaigym.domain.WorkoutRequest
import com.zenkaigym.util.todayEpochDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first

class ZenRepository(
    private val db: AppDatabase,
    private val engine: SuggestionEngine
) {
    /** Primeiro dia da semana (Ajustes); define a ordem dos dias ao montar a ficha. */
    var weekStart: WeekStart = WeekStart.MONDAY

    private val profileDao = db.profileDao()
    private val foodDao = db.foodDao()
    private val workoutDao = db.workoutDao()
    private val dietDao = db.dietDao()
    private val recipeDao = db.recipeDao()

    val profile = profileDao.observeProfile()
    val weights = profileDao.observeWeights()
    val measures = profileDao.observeMeasures()
    val availability = profileDao.observeAvailability()
    val goals = profileDao.observeGoals()
    val foods = foodDao.observeFoods()
    val recipes = recipeDao.observeRecipes()
    val exercises = workoutDao.observeExercises()
    val loggedExercises = workoutDao.observeLoggedExercises()
    fun setsOf(exerciseId: Long) = workoutDao.observeSetsOf(exerciseId)
    val mealSlots = dietDao.observeSlots()
    fun mealChecks(epochDay: Long) = dietDao.observeChecks(epochDay)
    val proposedWorkout = workoutDao.observeByStatus(PlanStatus.PROPOSED)
    val activeWorkout = workoutDao.observeByStatus(PlanStatus.ACTIVE)
    val proposedDiet = dietDao.observeByStatus(PlanStatus.PROPOSED)
    val activeDiet = dietDao.observeByStatus(PlanStatus.ACTIVE)

    /** Dados iniciais: exercícios, agenda de refeições padrão e (uma única vez) alimentos de exemplo. */
    suspend fun ensureSeed(seedFoods: Boolean = false) {
        if (workoutDao.exerciseCount() == 0) {
            workoutDao.insertExercises(ExerciseCatalog.all())
        } else {
            // Quem já usa o app recebe os exercícios que entraram no catálogo depois (por nome, sem tocar nos existentes).
            val known = workoutDao.exercises().map { it.name.lowercase() }.toSet()
            val missing = ExerciseCatalog.all().filter { it.name.lowercase() !in known }
            if (missing.isNotEmpty()) workoutDao.insertExercises(missing)
        }
        if (dietDao.getSlots().isEmpty()) dietDao.insertSlots(MealSchedule.build(4))
        if (seedFoods && foodDao.getFoods().isEmpty()) foodDao.insertAll(FoodExamples.all())
        // Trocas valem só no próprio dia; os extras ficam até o fim da semana para o saldo semanal da dieta.
        workoutDao.pruneSwapsBefore(todayEpochDay())
        dietDao.pruneExtrasBefore(weekStart.weekStartOf(todayEpochDay()))
        recordGoals()
    }

    /**
     * Anota as metas atuais se mudaram: elas valem de hoje em diante e o histórico continua medido pelas antigas.
     * O primeiro registro vale desde sempre (dia 0). Chamar depois de mudar agenda, refeições ou peso.
     */
    private suspend fun recordGoals() {
        val profile = profileDao.getProfile() ?: return
        val latest = profileDao.latestGoal()
        val now = GoalLog(
            epochDay = if (latest == null) 0 else todayEpochDay(),
            workoutsPerWeek = profileDao.getAvailability().windowsByDay().size,
            mealsPerDay = dietDao.getSlots().size,
            waterMl = Water.goalMl(profile.weightKg)
        )
        if (latest == null || latest.copy(epochDay = now.epochDay) != now) profileDao.upsertGoal(now)
    }

    // ---- Progresso (gráficos do perfil) ----

    val allSets = workoutDao.observeAllSets()

    /**
     * Troca os dados atuais pelos do backup em [source], com o banco aberto (sem reiniciar o app).
     * Depois completa o catálogo de exercícios e a agenda, caso o backup seja de uma versão antiga.
     */
    suspend fun importBackup(context: Context, source: Uri): Backup.ImportResult {
        val result = withContext(Dispatchers.IO) {
            runCatching { Backup.import(context, db, source) }
                .onFailure { Log.e("ZenRepository", "Falha ao importar backup", it) }
                .getOrDefault(Backup.ImportResult.INVALID)
        }
        if (result == Backup.ImportResult.OK) ensureSeed()
        return result
    }

    /** Grava o backup (.zip com o banco, as planilhas [sheets] e os ajustes [settings]) em [target]. */
    suspend fun exportBackup(context: Context, target: Uri, sheets: Map<String, String>, settings: BackupSettings) =
        withContext(Dispatchers.IO) { Backup.export(context, db, target, sheets, settings) }

    /** Ajustes guardados no backup; vazio nos arquivos de versões antigas. */
    suspend fun backupSettings(context: Context, source: Uri): BackupSettings =
        withContext(Dispatchers.IO) { runCatching { Backup.settings(context, source) }.getOrDefault(BackupSettings()) }

    suspend fun hasProfile(): Boolean = profileDao.getProfile() != null

    /** Apaga tudo o que o usuário registrou e recria só os dados iniciais (exercícios, agenda e alimentos). */
    suspend fun wipeAll() {
        withContext(Dispatchers.IO) { db.clearAllTables() }
        ensureSeed(seedFoods = true)
    }

    // ---- Perfil, peso e disponibilidade ----

    suspend fun saveProfile(profile: UserProfile, availability: List<Availability>? = null) {
        db.withTransaction {
            val old = profileDao.getProfile()
            profileDao.upsertProfile(
                profile.copy(
                    targetKcal = old?.targetKcal,
                    targetProtein = old?.targetProtein,
                    targetCarbs = old?.targetCarbs,
                    targetFat = old?.targetFat,
                    // O nome tem o próprio salvamento (saveName), para não remontar treino e dieta à toa.
                    name = if (old != null) old.name else profile.name
                )
            )
            if (old == null || old.weightKg != profile.weightKg) {
                profileDao.insertWeight(WeightEntry(epochDay = todayEpochDay(), weightKg = profile.weightKg))
            }
            if (availability != null) profileDao.upsertAvailability(availability)
            recordGoals()
        }
    }

    suspend fun saveName(raw: String?) {
        db.withTransaction {
            val current = profileDao.getProfile() ?: return@withTransaction
            profileDao.upsertProfile(current.copy(name = raw?.let(NameValidator::clean)))
        }
    }

    suspend fun saveAvailability(availability: List<Availability>) = db.withTransaction {
        profileDao.upsertAvailability(availability)
        recordGoals()
    }

    suspend fun addWeight(weightKg: Double) {
        db.withTransaction {
            val current = profileDao.getProfile() ?: return@withTransaction
            profileDao.upsertProfile(current.copy(weightKg = weightKg))
            profileDao.insertWeight(WeightEntry(epochDay = todayEpochDay(), weightKg = weightKg))
            recordGoals()
        }
    }

    suspend fun acceptTarget(target: NutritionTarget) {
        val current = profileDao.getProfile() ?: return
        profileDao.upsertProfile(
            current.copy(
                targetKcal = target.kcal, targetProtein = target.protein,
                targetCarbs = target.carbs, targetFat = target.fat
            )
        )
    }

    suspend fun suggestTarget(profile: UserProfile, availability: List<Availability>): NutritionTarget =
        engine.nutritionTarget(profile, NutritionCalculator.weeklyMinutes(availability))

    // ---- Reponderação automática ----
    // Quando o corpo, os dias de treino ou a meta mudam, o app recalcula a meta (se o usuário ainda usa a
    // sugerida) e monta novas sugestões de treino e dieta para revisão. O peso só recalcula a meta: com ficha
    // e dieta ativas, nenhuma sugestão nova aparece pedindo confirmação.

    private suspend fun <T> reweigh(refreshWorkout: Boolean = true, refreshDiet: Boolean = true, change: suspend () -> T): T {
        val oldProfile = profileDao.getProfile()
        val oldAvailability = profileDao.getAvailability()
        val oldTarget = oldProfile?.let { suggestTarget(it, oldAvailability) }
        val result = change()
        val profile = profileDao.getProfile() ?: return result
        val availability = profileDao.getAvailability()
        val target = suggestTarget(profile, availability)
        val kcal = profile.targetKcal
        val protein = profile.targetProtein
        val usesSuggested = oldProfile != null && kcal != null && protein != null &&
            NutritionCalculator.isSuggested(oldProfile, oldAvailability, kcal, protein)
        if (usesSuggested && target != oldTarget) acceptTarget(target)
        if (refreshWorkout && availability.any { it.available }) generateWorkoutProposal()
        if (refreshDiet) generateDietProposal()
        return result
    }

    suspend fun updateProfile(profile: UserProfile, availability: List<Availability>? = null) =
        reweigh { saveProfile(profile, availability) }

    /** Mudança de peso: treino e dieta ativos ficam como estão; sem um ativo, a sugestão é atualizada. */
    private suspend fun reweighKeepingActive(change: suspend () -> Unit) = reweigh(
        refreshWorkout = activeWorkout.first() == null, refreshDiet = activeDiet.first() == null, change = change
    )

    suspend fun registerWeight(kg: Double) = reweighKeepingActive { addWeight(kg) }

    /** Corrige um registro de peso. O perfil acompanha o registro mais recente. */
    suspend fun editWeight(id: Long, kg: Double) = reweighKeepingActive { changeWeight(id, kg) }

    /** Remove um registro de peso; o último que sobra não pode ser removido. */
    suspend fun removeWeight(id: Long) = reweighKeepingActive { changeWeight(id, null) }

    private suspend fun changeWeight(id: Long, kg: Double?) {
        db.withTransaction {
            if (kg == null) {
                if (profileDao.getWeights().size <= 1) return@withTransaction
                profileDao.deleteWeight(id)
            } else {
                profileDao.updateWeight(id, kg)
            }
            val newest = profileDao.getWeights().lastOrNull() ?: return@withTransaction
            val profile = profileDao.getProfile() ?: return@withTransaction
            if (profile.weightKg != newest.weightKg) profileDao.upsertProfile(profile.copy(weightKg = newest.weightKg))
            recordGoals()
        }
    }

    /** Salva a agenda de treino; só remonta treino e dieta se os dias disponíveis mudaram. Devolve true se remontou. */
    suspend fun updateAvailability(list: List<Availability>): Boolean {
        // Mudou o dia ou o horário (a duração define quanto treino cabe): remonta.
        fun key(l: List<Availability>) = l.filter { it.available }.map { Triple(it.dayOfWeek, it.startTime, it.endTime) }.toSet()
        val before = key(profileDao.getAvailability())
        val after = key(list)
        if (before == after) {
            saveAvailability(list)
            return false
        }
        reweigh { saveAvailability(list) }
        return true
    }

    /** Meta escolhida pelo usuário: refaz só a dieta. */
    suspend fun updateTarget(target: NutritionTarget) = reweigh(refreshWorkout = false) { acceptTarget(target) }

    suspend fun updateMealCount(count: Int) {
        setMealCount(count)
        generateDietProposal()
    }

    // ---- Alimentos ----

    suspend fun saveFood(food: Food) {
        db.withTransaction {
            if (food.id == 0L) foodDao.insert(food)
            else {
                foodDao.update(food)
                // Receitas que usam o alimento (e ele mesmo, se for uma receita) recalculam os macros.
                recalcRecipes(recipeDao.recipesUsing(food.id) + listOfNotNull(recipeIdOfFood(food.id)))
            }
        }
    }

    suspend fun deleteFood(id: Long) {
        db.withTransaction {
            val affected = recipeDao.recipesUsing(id)
            foodDao.delete(id)
            recalcRecipes(affected)
        }
    }

    // ---- Receitas ----

    /** O que o editor de receita entrega. [ingredients] = (alimento, gramas). */
    data class RecipeDraft(
        val recipeId: Long = 0,
        val name: String,
        val category: FoodCategory,
        val unitLabel: String?,
        val unitGrams: Double?,
        val yieldGrams: Int,
        val steps: String,
        val storage: String,
        val mealTypes: Set<MealType>,
        val ingredients: List<Pair<Long, Int>>,
        val catalogKey: String? = null,
        /** Alimento já cadastrado que passa a ser esta receita (o catálogo reaproveita um alimento com o mesmo nome). */
        val reuseFoodId: Long? = null
    )

    private suspend fun recipeIdOfFood(foodId: Long): Long? = recipeDao.getRecipes().firstOrNull { it.food.id == foodId }?.recipe?.id

    /** Salva a receita e o alimento que a representa, com os macros recalculados. Devolve o id da receita. */
    suspend fun saveRecipe(draft: RecipeDraft): Long = db.withTransaction {
        val foods = foodDao.getFoods().associateBy { it.id }
        val recipeFoods = recipeDao.getRecipes().map { it.food.id }.toSet()
        val existing = if (draft.recipeId != 0L) recipeDao.getRecipe(draft.recipeId) else null
        // Receita não entra como ingrediente de receita.
        val ingredients = draft.ingredients.filter { (id, g) -> id in foods && id !in recipeFoods && g > 0 }
        val base = existing?.food ?: draft.reuseFoodId?.let { foods[it] }
            ?: Food(name = draft.name, category = draft.category, kcalPer100 = 0.0, proteinPer100 = 0.0, carbsPer100 = 0.0, fatPer100 = 0.0)
        val food = RecipeMath.toFood(
            base.copy(name = draft.name.trim(), category = draft.category, unitLabel = draft.unitLabel, unitGrams = draft.unitGrams),
            ingredients.map { (id, g) -> foods.getValue(id) to g }, draft.yieldGrams
        )
        val foodId = if (food.id == 0L) foodDao.insert(food) else { foodDao.update(food); food.id }
        val recipe = Recipe(
            id = existing?.recipe?.id ?: 0, foodId = foodId, yieldGrams = draft.yieldGrams,
            steps = draft.steps.trim(), storage = draft.storage.trim(), mealTypes = RecipeMath.encodeMeals(draft.mealTypes),
            catalogKey = existing?.recipe?.catalogKey ?: draft.catalogKey
        )
        val id = if (recipe.id == 0L) recipeDao.insert(recipe) else { recipeDao.update(recipe); recipe.id }
        recipeDao.clearIngredients(id)
        recipeDao.insertIngredients(ingredients.map { (fid, g) -> RecipeIngredient(recipeId = id, foodId = fid, grams = g) })
        id
    }

    /** Apaga a receita, o alimento dela e os itens de cardápio que a usavam. */
    suspend fun deleteRecipe(recipeId: Long) {
        val recipe = recipeDao.getRecipe(recipeId) ?: return
        foodDao.delete(recipe.food.id)
    }

    private suspend fun recalcRecipes(ids: Collection<Long>) {
        ids.distinct().forEach { id ->
            val r = recipeDao.getRecipe(id) ?: return@forEach
            foodDao.update(RecipeMath.toFood(r.food, r.ingredients.map { it.food to it.ingredient.grams }, r.recipe.yieldGrams))
        }
    }

    /**
     * Põe uma receita do catálogo no banco: cria os ingredientes que faltam (pelo nome) e reaproveita um alimento
     * com o mesmo nome da receita, se houver. Não duplica: devolve a receita já instalada.
     */
    suspend fun installCatalogRecipe(entry: CatalogRecipe): Long = db.withTransaction {
        recipeDao.byCatalogKey(entry.key)?.let { return@withTransaction it.id }
        val recipeFoods = recipeDao.getRecipes().map { it.food.id }.toSet()
        val byName = foodDao.getFoods().filter { it.id !in recipeFoods }.associateBy { it.name }.toMutableMap()
        val ingredients = entry.ingredients.map { ing ->
            val food = byName[ing.food] ?: run {
                val ref = checkNotNull(RecipeCatalog.ingredient(ing.food)) { "Ingrediente sem cadastro: ${ing.food}" }
                ref.copy(id = foodDao.insert(ref)).also { byName[it.name] = it }
            }
            food.id to ing.grams
        }
        saveRecipe(
            RecipeDraft(
                name = entry.name, category = entry.category, unitLabel = entry.unit?.first, unitGrams = entry.unit?.second,
                yieldGrams = entry.yieldGrams, steps = entry.steps.joinToString("\n"), storage = entry.storage,
                mealTypes = entry.meals, ingredients = ingredients, catalogKey = entry.key,
                reuseFoodId = byName[entry.name]?.id
            )
        )
    }

    /** Instala as receitas do catálogo que ainda não estão no banco. */
    suspend fun installCatalog() {
        RecipeCatalog.all.forEach { installCatalogRecipe(it) }
    }

    /** Apaga os alimentos que nenhuma receita ou cardápio usa: o resto levaria junto receitas e itens da dieta. */
    suspend fun deleteUnusedFoods() = foodDao.deleteUnused()

    /**
     * Volta à lista sugerida e monta uma nova sugestão de dieta. Receitas, seus ingredientes e o que está
     * na dieta ficam como estão; os demais alimentos saem.
     */
    suspend fun resetFoodsToSuggestion() {
        db.withTransaction {
            foodDao.deleteUnused()
            val kept = foodDao.getFoods().map { it.name }.toSet()
            foodDao.insertAll(FoodExamples.all().filter { it.name !in kept })
        }
        generateDietProposal()
    }

    suspend fun addFoodExamples() = foodDao.insertAll(FoodExamples.all())

    // ---- Treino ----

    /** Retorna uma mensagem de erro, ou null se a sugestão foi gerada. */
    suspend fun generateWorkoutProposal(): String? {
        val profile = profileDao.getProfile() ?: return tr("Preencha seu perfil primeiro.")
        val availability = profileDao.getAvailability().filter { it.available }
        if (availability.isEmpty()) return tr("Marque ao menos um dia disponível no perfil.")
        // Cada dia entra com os minutos da sua janela de horário (sem janela, a duração padrão).
        val minutes = availability.associate {
            it.dayOfWeek to (TimeWindow.fromStored(it.startTime, it.endTime)?.durationMinutes ?: WorkoutPlanner.DEFAULT_MINUTES)
        }
        val request = WorkoutRequest(
            days = minutes, goal = profile.goal, level = profile.level, cardio = profile.cardio,
            focus = profile.focus, equipment = profile.equipment, weekStart = weekStart
        )
        val planned = engine.workoutPlan(request, workoutDao.exercises())
        db.withTransaction {
            workoutDao.deleteByStatus(PlanStatus.PROPOSED)
            val planId = workoutDao.insertPlan(
                WorkoutPlan(status = PlanStatus.PROPOSED, splitName = planned.splitName, createdAt = System.currentTimeMillis())
            )
            planned.days.forEach { day ->
                val dayId = workoutDao.insertDay(WorkoutDay(planId = planId, dayOfWeek = day.dayOfWeek, name = day.name))
                day.items.forEachIndexed { index, item ->
                    workoutDao.insertItem(
                        WorkoutItem(dayId = dayId, exerciseId = item.exerciseId, sets = item.sets, reps = item.reps, position = index)
                    )
                }
            }
        }
        return null
    }

    suspend fun acceptWorkout(planId: Long) {
        db.withTransaction {
            workoutDao.deleteByStatus(PlanStatus.ACTIVE)
            workoutDao.setStatus(planId, PlanStatus.ACTIVE)
        }
    }

    suspend fun discardWorkoutProposal() = workoutDao.deleteByStatus(PlanStatus.PROPOSED)

    suspend fun removeWorkoutItem(id: Long) = workoutDao.deleteItem(id)

    suspend fun setWorkoutSets(id: Long, sets: Int) = workoutDao.updateSets(id, sets.coerceIn(1, 10))

    /** Passa a faixa de repetições do item para a seguinte ([delta] > 0) ou a anterior. */
    suspend fun stepWorkoutReps(itemId: Long, delta: Int) {
        db.withTransaction {
            val item = workoutDao.item(itemId) ?: return@withTransaction
            val exercise = workoutDao.exercise(item.exerciseId) ?: return@withTransaction
            workoutDao.updateItem(item.copy(reps = RepLadder.step(exercise.kind, item.reps, delta)))
        }
    }

    /** Sobe ([delta] < 0) ou desce o exercício uma posição no dia. */
    suspend fun moveWorkoutItem(itemId: Long, delta: Int) {
        db.withTransaction {
            val item = workoutDao.item(itemId) ?: return@withTransaction
            val order = workoutDao.itemsOf(item.dayId).toMutableList()
            val from = order.indexOfFirst { it.id == itemId }
            val to = from + delta
            if (from < 0 || to !in order.indices) return@withTransaction
            order.add(to, order.removeAt(from))
            // Renumera o dia todo: exercícios removidos deixam buracos nas posições.
            order.forEachIndexed { i, it -> if (it.position != i) workoutDao.updateItem(it.copy(position = i)) }
        }
    }

    /** Troca o exercício de um item; se o tipo muda (ex.: abdominal por prancha), as repetições acompanham. */
    suspend fun replaceExercise(itemId: Long, exerciseId: Long) {
        db.withTransaction {
            val item = workoutDao.item(itemId) ?: return@withTransaction
            val from = workoutDao.exercise(item.exerciseId) ?: return@withTransaction
            val to = workoutDao.exercise(exerciseId) ?: return@withTransaction
            val planned = WorkoutPlanner.replacementItem(from, to, item.sets, item.reps, currentGoal())
            workoutDao.updateItem(item.copy(exerciseId = to.id, sets = planned.sets, reps = planned.reps))
        }
    }

    private suspend fun currentGoal() = profileDao.getProfile()?.goal ?: Goal.MAINTAIN

    suspend fun addWorkoutItem(dayId: Long, exerciseId: Long) {
        db.withTransaction {
            val exercise = workoutDao.exercise(exerciseId) ?: return@withTransaction
            val planned = WorkoutPlanner.defaultItem(exercise, currentGoal())
            val position = workoutDao.lastPosition(dayId) + 1
            workoutDao.insertItem(WorkoutItem(dayId = dayId, exerciseId = exerciseId, sets = planned.sets, reps = planned.reps, position = position))
        }
    }

    /** Cadastra um exercício próprio do usuário e devolve o id. */
    suspend fun addExercise(name: String, group: MuscleGroup): Long =
        workoutDao.insertExercise(
            Exercise(name = name.trim(), group = group, kind = if (group == MuscleGroup.CARDIO) ExerciseKind.CARDIO else ExerciseKind.ISOLATION)
        )

    /** Renomeia um exercício próprio. Devolve false se o nome estiver vazio ou já existir. */
    suspend fun renameExercise(id: Long, name: String): Boolean = db.withTransaction {
        val clean = name.trim()
        if (clean.isEmpty() || workoutDao.exerciseNameTaken(clean, id) > 0) return@withTransaction false
        workoutDao.renameExercise(id, clean)
        true
    }

    /** Exclui um exercício próprio com o histórico dele. Devolve false se ainda estiver numa ficha. */
    suspend fun deleteExercise(id: Long): Boolean = db.withTransaction {
        if (workoutDao.itemCountForExercise(id) > 0) return@withTransaction false
        workoutDao.deleteSwapsOfExercise(id)
        workoutDao.deleteSetsOfExercise(id)
        workoutDao.deleteExercise(id)
        true
    }

    /** Gera uma sugestão em silêncio quando o usuário ainda não tem nenhuma ficha. */
    suspend fun ensureWorkoutSuggestion() {
        if (workoutDao.planCount() == 0) generateWorkoutProposal()
    }

    // ---- Dieta ----

    /** Meta efetiva: a aceita pelo usuário ou, na falta dela, a sugerida. */
    private suspend fun effectiveTarget(profile: UserProfile): NutritionTarget {
        val kcal = profile.targetKcal
        val protein = profile.targetProtein
        if (kcal != null && protein != null) {
            val carbs = profile.targetCarbs ?: NutritionCalculator.fromKcalAndProtein(kcal, protein).carbs
            val fat = profile.targetFat ?: NutritionCalculator.fromKcalAndProtein(kcal, protein).fat
            return NutritionTarget(kcal, protein, carbs, fat)
        }
        return suggestTarget(profile, profileDao.getAvailability())
    }

    /**
     * Como montar o cardápio da semana: sugerido, com receitas ou em branco, com ou sem dia do lixo.
     * [catalog]: no modo com receitas, instala antes as receitas do catálogo que faltam.
     */
    data class WeekRequest(val mode: DietMode = DietMode.SUGGESTED, val cheat: CheatDay? = null, val catalog: Boolean = true)

    /** O plano mais recente foi montado com receitas? Remontar a dieta (ex.: mudou o nº de refeições) mantém o modo. */
    private suspend fun currentMode(): DietMode {
        val plan = dietDao.latestPlan() ?: return DietMode.SUGGESTED
        val recipeFoods = recipeDao.getRecipes().map { it.food.id }.toSet()
        if (recipeFoods.isEmpty()) return DietMode.SUGGESTED
        return if (dietDao.planFoodIds(plan.id).any { it in recipeFoods }) DietMode.RECIPES else DietMode.SUGGESTED
    }

    /** Dia do lixo do plano mais recente, para que remontar a dieta não o perca. */
    private suspend fun currentCheat(): CheatDay? {
        val plan = dietDao.latestPlan() ?: return null
        val day = plan.cheatDay ?: return null
        val meals = dietDao.cheatMeals(plan.id).filter { it.dayOfWeek == day }
        if (meals.isEmpty()) return null
        return CheatDay(day, meals.map { CheatMeal(it.type, it.cheatKcal ?: 0) })
    }

    /**
     * Monta o cardápio da semana (segunda a domingo). Sem [request], mantém o dia do lixo atual.
     * Retorna uma mensagem (erro ou aviso) ou null se tudo certo.
     */
    suspend fun generateDietProposal(request: WeekRequest? = null): String? {
        val profile = profileDao.getProfile() ?: return tr("Preencha seu perfil primeiro.")
        val mode = request?.mode ?: currentMode()
        if (mode == DietMode.RECIPES && request?.catalog == true) installCatalog()
        val allFoods = foodDao.getFoods()
        val recipes = recipeDao.getRecipes()
        val recipeFoods = recipes.map { it.food.id }.toSet()
        // Fora do modo com receitas, as receitas não entram na sugestão (ela usa só alimentos soltos).
        val foods = allFoods.filter { it.id !in recipeFoods }
        if (foods.isEmpty() && mode != DietMode.MANUAL) return tr("Cadastre seus alimentos primeiro.")
        val target = effectiveTarget(profile)
        val slots = dietDao.getSlots().ifEmpty { MealSchedule.build(4) }
        val types = slots.map { it.type }.distinct().sortedBy { it.ordinal }
        val cheat = if (request != null) request.cheat else currentCheat()
        val week: WeeklySuggestion = if (mode == DietMode.MANUAL) {
            WeeklyDietPlanner.blank(target, types, cheat)
        } else {
            val suggestion = if (mode == DietMode.RECIPES) {
                if (recipes.isEmpty()) return tr("Adicione receitas primeiro.")
                engine.weeklyDietPlan(target, allFoods, types, cheat, recipes.map(RecipeMath::pick))
            } else engine.weeklyDietPlan(target, foods, types, cheat)
            if (suggestion.days.all { day -> day.meals.all { it.items.isEmpty() } && day.cheat.isEmpty() }) {
                return suggestion.warnings.firstOrNull() ?: tr("Não foi possível montar a dieta.")
            }
            suggestion
        }
        val cheatDay = week.days.firstOrNull { it.cheat.isNotEmpty() }?.dayOfWeek
        db.withTransaction {
            dietDao.deleteByStatus(PlanStatus.PROPOSED)
            val planId = dietDao.insertPlan(
                DietPlan(
                    status = PlanStatus.PROPOSED, kcal = target.kcal, protein = target.protein,
                    carbs = target.carbs, fat = target.fat, createdAt = System.currentTimeMillis(), cheatDay = cheatDay
                )
            )
            week.days.forEach { day ->
                types.forEachIndexed { index, type ->
                    val cheatMeal = day.cheat.firstOrNull { it.type == type }
                    val planned = day.meals.firstOrNull { it.type == type }
                    if (cheatMeal != null) {
                        dietDao.insertMeal(
                            Meal(planId = planId, name = type.pt, position = index, type = type, dayOfWeek = day.dayOfWeek, cheatKcal = cheatMeal.kcal)
                        )
                    } else if (planned != null) {
                        val mealId = dietDao.insertMeal(
                            Meal(planId = planId, name = planned.name, position = index, type = type, dayOfWeek = day.dayOfWeek)
                        )
                        planned.items.forEach { dietDao.insertItem(MealItem(mealId = mealId, foodId = it.foodId, grams = it.grams)) }
                    }
                }
            }
        }
        return week.warnings.firstOrNull()
    }

    suspend fun acceptDiet(planId: Long) {
        db.withTransaction {
            dietDao.deleteByStatus(PlanStatus.ACTIVE)
            dietDao.setStatus(planId, PlanStatus.ACTIVE)
        }
    }

    suspend fun discardDietProposal() = dietDao.deleteByStatus(PlanStatus.PROPOSED)

    suspend fun removeMealItem(id: Long) = dietDao.deleteItem(id)

    suspend fun setMealItemGrams(id: Long, grams: Int) = dietDao.updateGrams(id, grams.coerceIn(5, 1000))

    suspend fun replaceMealItemFood(itemId: Long, foodId: Long, grams: Int) =
        dietDao.updateFood(itemId, foodId, grams.coerceIn(5, 1000))

    suspend fun addMealItem(mealId: Long, foodId: Long, grams: Int) {
        dietDao.insertItem(MealItem(mealId = mealId, foodId = foodId, grams = grams.coerceIn(5, 1000)))
    }

    /** Cadastra um alimento e devolve o id (para já usá-lo numa troca). */
    suspend fun addFood(food: Food): Long = foodDao.insert(food)

    suspend fun ensureDietSuggestion() {
        if (dietDao.planCount() == 0) generateDietProposal()
    }

    // ---- Agenda de refeições e check diário ----

    suspend fun setMealCount(count: Int) {
        db.withTransaction {
            val rebuilt = MealSchedule.build(count, dietDao.getSlots())
            dietDao.clearSlots()
            dietDao.insertSlots(rebuilt)
            recordGoals()
        }
    }

    suspend fun setMealTime(type: MealType, time: String) = dietDao.updateSlotTime(type, time)

    // ---- Registro de treino ----

    fun setsLogged(epochDay: Long) = workoutDao.observeSets(epochDay)
    fun workoutLog(epochDay: Long) = workoutDao.observeWorkoutLog(epochDay)

    suspend fun logSet(log: SetLog) = workoutDao.upsertSet(log)

    suspend fun unlogSet(epochDay: Long, exerciseId: Long, setIndex: Int) = workoutDao.deleteSet(epochDay, exerciseId, setIndex)

    /** Esforço (RIR) e nota de uma série já registrada. */
    suspend fun updateSetDetails(epochDay: Long, exerciseId: Long, setIndex: Int, rir: Int?, note: String?) =
        workoutDao.updateSetDetails(epochDay, exerciseId, setIndex, rir, note?.trim()?.takeIf { it.isNotEmpty() })

    suspend fun recentSets(exerciseId: Long, beforeDay: Long, sessions: Int) = workoutDao.recentSets(exerciseId, beforeDay, sessions)
    suspend fun bestWeight(exerciseId: Long, beforeDay: Long) = workoutDao.bestWeight(exerciseId, beforeDay)
    suspend fun bestReps(exerciseId: Long, beforeDay: Long) = workoutDao.bestReps(exerciseId, beforeDay)

    // ---- Medidas corporais ----

    suspend fun addMeasure(epochDay: Long, part: BodyPart, cm: Double) =
        profileDao.upsertMeasure(BodyMeasure(epochDay = epochDay, part = part, cm = cm))

    suspend fun editMeasure(id: Long, cm: Double) = profileDao.updateMeasure(id, cm)

    suspend fun removeMeasure(id: Long) = profileDao.deleteMeasure(id)

    // ---- Água ----

    fun water(epochDay: Long) = dietDao.observeWater(epochDay)
    fun waterFrom(from: Long) = dietDao.observeWaterFrom(from)

    /** Soma [deltaMl] à água do dia (negativo desfaz um copo) e devolve o novo total. */
    suspend fun addWater(epochDay: Long, deltaMl: Int): Int = db.withTransaction {
        val ml = Water.add(dietDao.getWater(epochDay)?.ml ?: 0, deltaMl)
        dietDao.upsertWater(WaterLog(epochDay, ml))
        ml
    }

    // ---- Exportação em CSV ----

    class ExportData(
        val sets: List<SetLog>, val exercises: List<Exercise>, val weights: List<WeightEntry>,
        val checks: List<MealCheck>, val water: List<WaterLog>, val recipes: List<RecipeFull> = emptyList(),
        val measures: List<BodyMeasure> = emptyList()
    )

    suspend fun exportData(): ExportData = ExportData(
        workoutDao.allSetsForExport(), workoutDao.exercises(), profileDao.getWeights(), dietDao.allChecks(), dietDao.allWater(),
        recipeDao.getRecipes(), profileDao.getMeasures()
    )

    suspend fun setWorkoutDone(epochDay: Long, done: Boolean) {
        if (done) workoutDao.upsertWorkoutLog(WorkoutLog(epochDay)) else workoutDao.deleteWorkoutLog(epochDay)
    }

    /** Treino do dia marcado como não realizado (ou a marca desfeita). */
    suspend fun setWorkoutSkipped(epochDay: Long, skipped: Boolean) {
        if (skipped) workoutDao.upsertWorkoutLog(WorkoutLog(epochDay, finished = false)) else workoutDao.deleteWorkoutLog(epochDay)
    }

    /** Treinos marcados (feitos ou não realizados) a partir de [from]. */
    fun workoutLogsFrom(from: Long) = workoutDao.observeWorkoutLogs(from)

    /** [kcal] são as calorias que a refeição teve de fato (já com o ajuste do dia). */
    suspend fun setMealDone(type: MealType, epochDay: Long, done: Boolean, kcal: Int? = null) {
        if (done) dietDao.upsertCheck(MealCheck(type, epochDay, skipped = false, kcal = kcal)) else dietDao.deleteCheck(type, epochDay)
    }

    suspend fun setMealSkipped(type: MealType, epochDay: Long, skipped: Boolean) {
        if (skipped) dietDao.upsertCheck(MealCheck(type, epochDay, skipped = true)) else dietDao.deleteCheck(type, epochDay)
    }

    /** Refeições marcadas e pratos extras de [from] em diante: base do saldo da semana. */
    fun checksFrom(from: Long) = dietDao.observeChecksFrom(from)
    fun extrasFrom(from: Long) = dietDao.observeExtrasFrom(from)

    // ---- Ajustes só do dia ----

    fun swaps(epochDay: Long) = workoutDao.observeSwaps(epochDay)

    /** Troca o exercício do item só em [epochDay]; voltar ao exercício da ficha desfaz a troca. */
    suspend fun swapExerciseForDay(epochDay: Long, itemId: Long, exerciseId: Long) {
        db.withTransaction {
            if (workoutDao.itemExercise(itemId) == exerciseId) workoutDao.deleteSwap(epochDay, itemId)
            else workoutDao.upsertSwap(WorkoutSwap(epochDay, itemId, exerciseId))
        }
    }

    fun extras(epochDay: Long) = dietDao.observeExtras(epochDay)

    suspend fun addExtra(extra: MealExtra) = dietDao.insertExtra(extra)

    suspend fun removeExtra(id: Long) = dietDao.deleteExtra(id)
}
