package com.zenkaigym.ui

import com.zenkaigym.data.entity.WorkoutPlanFull
import com.zenkaigym.data.entity.DietPlanFull
import com.zenkaigym.data.entity.BodyPart
import com.zenkaigym.data.entity.BodyMeasure
import com.zenkaigym.domain.Yesterday
import com.zenkaigym.domain.BackupSettings
import com.zenkaigym.domain.BackupReminder
import androidx.core.app.NotificationManagerCompat
import com.zenkaigym.domain.tr
import com.zenkaigym.domain.DietMode
import com.zenkaigym.data.ExerciseCatalog
import com.zenkaigym.data.CatalogRecipe
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import com.zenkaigym.domain.windowsByDay
import com.zenkaigym.domain.ProgressStats
import com.zenkaigym.domain.ProgressInput
import com.zenkaigym.domain.Progress
import com.zenkaigym.data.entity.Goal
import com.zenkaigym.data.entity.GoalLog
import com.zenkaigym.data.entity.MealSlot
import com.zenkaigym.data.entity.WeightEntry
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenkaigym.data.AppFlags
import com.zenkaigym.data.entity.Availability
import com.zenkaigym.data.entity.Exercise
import com.zenkaigym.data.entity.Food
import com.zenkaigym.data.entity.MealCheck
import com.zenkaigym.data.entity.MealExtra
import com.zenkaigym.data.entity.MealType
import com.zenkaigym.data.entity.MuscleGroup
import com.zenkaigym.data.entity.SetLog
import com.zenkaigym.data.entity.WorkoutLog
import com.zenkaigym.data.entity.WaterLog
import com.zenkaigym.data.entity.ExerciseKind
import com.zenkaigym.domain.Cardio
import com.zenkaigym.domain.Csv
import com.zenkaigym.domain.LevelUp
import com.zenkaigym.domain.TitleBoard
import com.zenkaigym.domain.TitleTiers
import com.zenkaigym.domain.TitleUp
import com.zenkaigym.domain.Water
import com.zenkaigym.domain.DaySummary
import com.zenkaigym.domain.WorkoutSummary
import com.zenkaigym.notify.RestTimer
import com.zenkaigym.domain.DoneSet
import com.zenkaigym.domain.Progression
import com.zenkaigym.data.entity.UserProfile
import com.zenkaigym.data.repo.ZenRepository
import com.zenkaigym.domain.AppLanguage
import com.zenkaigym.domain.AppStyle
import com.zenkaigym.domain.CheatDay
import com.zenkaigym.domain.DietPlanner
import com.zenkaigym.domain.I18n
import com.zenkaigym.domain.IntroGate
import com.zenkaigym.domain.NutritionCalculator
import com.zenkaigym.domain.NutritionTarget
import com.zenkaigym.domain.ThemeMode
import com.zenkaigym.domain.WeekStart
import com.zenkaigym.domain.WorkoutWeek
import com.zenkaigym.util.Clock
import com.zenkaigym.data.Backup
import com.zenkaigym.notify.ReminderScheduler
import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** O que se sabe de um exercício antes de hoje: a última vez, a melhor carga e as últimas sessões (da mais antiga à mais recente). */
data class ExerciseHistory(val last: List<DoneSet>, val bestKg: Double, val sessions: List<List<DoneSet>> = listOf(last))

@OptIn(ExperimentalCoroutinesApi::class)
class ZenViewModel(
    private val repo: ZenRepository,
    private val introGate: IntroGate,
    private val flags: AppFlags
) : ViewModel() {
    private val _showIntro = MutableStateFlow(introGate.shouldShow())
    val showIntro: StateFlow<Boolean> = _showIntro

    fun finishIntro() {
        introGate.markSeen()
        _showIntro.value = false
    }

    fun replayIntro() {
        _showIntro.value = true
    }

    // ---- Tema e configuração inicial ----

    private val _themeMode = MutableStateFlow(flags.themeMode)
    val themeMode: StateFlow<ThemeMode> = _themeMode

    fun setThemeMode(mode: ThemeMode) {
        flags.themeMode = mode
        _themeMode.value = mode
    }

    private val _style = MutableStateFlow(flags.style)
    val style: StateFlow<AppStyle> = _style

    fun setStyle(style: AppStyle) {
        flags.style = style
        _style.value = style
    }

    private val _weekStart = MutableStateFlow(flags.weekStart.also { repo.weekStart = it })
    val weekStart: StateFlow<WeekStart> = _weekStart

    fun setWeekStart(start: WeekStart) {
        flags.weekStart = start
        repo.weekStart = start
        _weekStart.value = start
    }

    private val _language = MutableStateFlow(flags.language)
    val language: StateFlow<AppLanguage> = _language

    fun setLanguage(choice: AppLanguage) {
        flags.language = choice
        _language.value = choice
        I18n.select(choice)
    }

    private val _showSetup = MutableStateFlow(!flags.setupDone)
    val showSetup: StateFlow<Boolean> = _showSetup

    /** Passo do treino na configuração inicial: salva perfil e agenda e monta as sugestões de treino e dieta. */
    fun saveSetupProfile(profile: UserProfile, availability: List<Availability>) = launchSafe {
        working(tr("Montando seu treino e sua dieta…")) {
            repo.updateProfile(profile, availability)
            repo.saveName(profile.name)
        }
    }

    /** Último passo: ativa a dieta revisada e abre o Dojo com treino e dieta já definidos. */
    fun acceptDietAndFinish(planId: Long) = launchSafe {
        repo.acceptDiet(planId)
        dismissNamePrompt()
        flags.setupDone = true
        _showSetup.value = false
        toast(tr("Tudo pronto! Seu treino e sua dieta já estão ativos."))
    }

    // ---- Carregamento inicial ----
    // Os fluxos principais ficam ativos enquanto o processo vive (o banco é pequeno), então a troca de
    // abas é instantânea. `ready` só vira true quando todos já entregaram o primeiro valor: a tela de
    // carregamento aparece apenas na abertura a frio, nunca ao voltar do segundo plano.

    private val pending = MutableStateFlow(0)

    private fun <T> Flow<T>.eager(initial: T): StateFlow<T> {
        pending.update { it + 1 }
        var first = true
        return onEach {
            if (first) {
                first = false
                pending.update { n -> n - 1 }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, initial)
    }

    val profile = repo.profile.eager(null)
    val weights = repo.weights.eager(emptyList())
    val availability = repo.availability.eager(emptyList())
    val foods = repo.foods.eager(emptyList())
    val recipes = repo.recipes.eager(emptyList())
    val exercises = repo.exercises.eager(emptyList())

    /** Histórico: exercícios com séries registradas e, de um deles, todo o registro. */
    val loggedExercises: StateFlow<List<Exercise>> =
        repo.loggedExercises.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setsOf(exerciseId: Long): Flow<List<SetLog>> = repo.setsOf(exerciseId)
    val mealSlots = repo.mealSlots.eager(emptyList())
    val proposedWorkout = repo.proposedWorkout.eager(null)
    val activeWorkout = repo.activeWorkout.eager(null)
    val proposedDiet = repo.proposedDiet.eager(null)
    val activeDiet = repo.activeDiet.eager(null)

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready

    /** Dia e hora atuais, renovados a cada 30 s enquanto alguma tela os observa. */
    val clock: StateFlow<Clock> = flow {
        while (true) {
            emit(Clock.now())
            delay(30_000)
        }
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Clock.now())

    /** Refeições marcadas hoje (feitas ou não realizadas). */
    val checksToday: StateFlow<List<MealCheck>> = clock.map { it.epochDay }.distinctUntilChanged()
        .flatMapLatest { repo.mealChecks(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Refeições já marcadas como feitas hoje. */
    val mealsDone: StateFlow<Set<MealType>> = checksToday
        .map { list -> list.filter { !it.skipped }.map { it.type }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** Refeições marcadas como não realizadas hoje. */
    val mealsSkipped: StateFlow<Set<MealType>> = checksToday
        .map { list -> list.filter { it.skipped }.map { it.type }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** Calorias gravadas nas refeições feitas hoje (já com o ajuste do dia). */
    val mealsRecorded: StateFlow<Map<MealType, Int>> = checksToday
        .map { list -> list.filter { !it.skipped && it.kcal != null }.associate { it.type to it.kcal!! } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Séries já registradas hoje. */
    val setsToday: StateFlow<List<SetLog>> = clock.map { it.epochDay }.distinctUntilChanged()
        .flatMapLatest { repo.setsLogged(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Exercícios trocados só para hoje (a ficha continua igual). */
    val swapsToday = clock.map { it.epochDay }.distinctUntilChanged()
        .flatMapLatest { repo.swaps(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Pratos comidos fora do cardápio hoje. */
    val extrasToday: StateFlow<List<MealExtra>> = clock.map { it.epochDay }.distinctUntilChanged()
        .flatMapLatest { repo.extras(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Treino de hoje marcado como não realizado. */
    val workoutSkipped: StateFlow<Boolean> = clock.map { it.epochDay }.distinctUntilChanged()
        .flatMapLatest { repo.workoutLog(it) }
        .map { it?.finished == false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Treino de hoje marcado como concluído. */
    val workoutDone: StateFlow<Boolean> = clock.map { it.epochDay }.distinctUntilChanged()
        .flatMapLatest { repo.workoutLog(it) }
        .map { it?.finished == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    // ---- Modo treino (tela cheia) ----
    // Fica salvo em AppFlags: ao desbloquear o celular ou reabrir o app, o treino de hoje continua na tela.

    private val trainingDay = MutableStateFlow(flags.trainingDay)

    /** Modo treino aberto hoje (vale só no mesmo dia: no dia seguinte o app volta ao normal). */
    val trainingActive: StateFlow<Boolean> = combine(trainingDay, clock) { day, now -> day == now.epochDay }
        .stateIn(viewModelScope, SharingStarted.Eagerly, flags.trainingDay == Clock.now().epochDay)

    fun startTraining() {
        val today = clock.value.epochDay
        flags.trainingDay = today
        trainingDay.value = today
    }

    fun stopTraining() {
        flags.trainingDay = -1L
        trainingDay.value = -1L
        stopRest()
    }

    /** Descanso fixo entre séries em segundos; 0 = automático. */
    private val _restPreset = MutableStateFlow(flags.restSeconds)
    val restPreset: StateFlow<Int> = _restPreset

    fun setRestPreset(seconds: Int) {
        flags.restSeconds = seconds
        _restPreset.value = seconds
    }

    private val _reminders = MutableStateFlow(flags.remindersEnabled)
    val reminders: StateFlow<Boolean> = _reminders

    fun setReminders(on: Boolean) {
        flags.remindersEnabled = on
        _reminders.value = on
    }

    private val _keepScreenOn = MutableStateFlow(flags.keepScreenOn)
    val keepScreenOn: StateFlow<Boolean> = _keepScreenOn

    fun toggleKeepScreenOn() = setKeepScreenOn(!_keepScreenOn.value)

    private fun setKeepScreenOn(value: Boolean) {
        flags.keepScreenOn = value
        _keepScreenOn.value = value
    }

    /** Descanso em andamento (vive no processo: segue na notificação com o app em segundo plano). */
    val rest: StateFlow<RestTimer.Rest?> = RestTimer.state

    fun startRest(seconds: Int) = RestTimer.start(seconds)

    fun addRest(seconds: Int = RestTimer.ADD_SECONDS) = RestTimer.add(seconds)

    fun stopRest() = RestTimer.stop()

    /** Pedir a permissão de notificações uma vez, quando o primeiro descanso começa (para o descanso aparecer fora do app). */
    fun shouldAskRestPermission(): Boolean = !flags.restPermissionAsked

    fun markRestPermissionAsked() {
        flags.restPermissionAsked = true
    }

    // ---- Lembretes de água ----

    private val _waterReminders = MutableStateFlow(flags.waterReminders)
    val waterReminders: StateFlow<Boolean> = _waterReminders

    fun setWaterReminders(on: Boolean) {
        flags.waterReminders = on
        _waterReminders.value = on
    }

    // ---- Água ----

    /** ml bebidos hoje. */
    val waterToday: StateFlow<Int> = clock.map { it.epochDay }.distinctUntilChanged()
        .flatMapLatest { repo.water(it) }
        .map { it?.ml ?: 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** Meta do dia pelo peso do perfil. */
    val waterGoal: StateFlow<Int> = profile.map { Water.goalMl(it?.weightKg) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Water.goalMl(null))

    fun addWater(deltaMl: Int) = launchSafe {
        val before = waterToday.value
        val after = repo.addWater(clock.value.epochDay, deltaMl)
        val goal = waterGoal.value
        if (before < goal && after >= goal) toast(tr("Meta de água batida! {0}", Water.label(after)))
    }

    // ---- Progresso (gráficos do perfil) ----

    private val today = clock.map { it.epochDay }.distinctUntilChanged()

    // ---- Semana corrente (reorganiza o treino e o saldo da dieta) ----

    private class SwapState(val week: Long, val override: WorkoutWeek.Override)

    private val _swap = MutableStateFlow(
        if (flags.swapWeek >= 0 && flags.swapDayId >= 0) SwapState(flags.swapWeek, WorkoutWeek.Override(flags.swapFrom, flags.swapDayId)) else null
    )

    /** Treino livre escolhido num dia de descanso (vale só naquele dia). */
    private val _free = MutableStateFlow(if (flags.freeDay >= 0) WorkoutWeek.Override(flags.freeDay, flags.freeDayId) else null)

    /** O que o usuário escolheu por cima da ficha: a troca da semana e o treino livre. */
    private class Choices(val swap: SwapState?, val free: WorkoutWeek.Override?) {
        /** A troca manual só vale na semana em que foi feita. */
        fun overrideOn(epochDay: Long, start: WeekStart) = swap?.takeIf { it.week == start.weekStartOf(epochDay) }?.override
    }

    private val choices = combine(_swap, _free) { swap, free -> Choices(swap, free) }

    private val weekFrom = combine(today, _weekStart) { day, start -> start.weekStartOf(day) }.distinctUntilChanged()

    /** Treinos marcados (feitos ou não realizados) desde o início da semana. */
    val weekWorkoutLogs: StateFlow<List<WorkoutLog>> = weekFrom.flatMapLatest { repo.workoutLogsFrom(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Qual sessão da ficha cai hoje, já reorganizada pelos treinos não realizados da semana. */
    val todayWorkout: StateFlow<WorkoutWeek.Assignment> =
        combine(activeWorkout, clock, _weekStart, weekWorkoutLogs, choices) { plan, now, start, logs, choice ->
            WorkoutWeek.assign(plan?.days.orEmpty(), now.epochDay, start, logs, choice.overrideOn(now.epochDay, start), choice.free)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, WorkoutWeek.Assignment.REST)

    /** Há troca manual do treino de hoje valendo nesta semana. */
    val workoutSwapped: StateFlow<Boolean> = combine(_swap, clock, _weekStart) { swap, now, start ->
        swap != null && swap.week == start.weekStartOf(now.epochDay)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Escolhe outra sessão da ficha para hoje; o resto da semana segue a sequência a partir dela. */
    fun chooseTodayWorkout(dayId: Long) {
        if (trainingActive.value) return
        val now = clock.value.epochDay
        val week = _weekStart.value.weekStartOf(now)
        val swap = SwapState(week, WorkoutWeek.Override(now, dayId))
        flags.swapWeek = week
        flags.swapFrom = now
        flags.swapDayId = dayId
        _swap.value = swap
        toast(tr("Treino de hoje trocado! A semana foi reorganizada."))
    }

    fun clearTodayWorkoutSwap() {
        if (trainingActive.value) return
        clearSwap()
    }

    /** Treina a sessão [dayId] num dia de descanso: vale só hoje e não mexe no resto da semana. */
    fun trainOnRestDay(dayId: Long) {
        if (trainingActive.value) return
        val now = clock.value.epochDay
        flags.freeDay = now
        flags.freeDayId = dayId
        _free.value = WorkoutWeek.Override(now, dayId)
        toast(tr("Treino livre pronto! A semana da ficha não muda."))
    }

    /** Desiste do treino livre: hoje volta a ser descanso (as séries já registradas ficam no histórico). */
    fun cancelFreeWorkout() {
        if (trainingActive.value) return
        clearFree()
    }

    private fun clearFree() {
        flags.freeDay = -1L
        flags.freeDayId = -1L
        _free.value = null
    }

    private fun clearSwap() {
        flags.swapWeek = -1L
        flags.swapFrom = -1L
        flags.swapDayId = -1L
        _swap.value = null
    }

    // ---- Ontem (marcar depois o que ficou sem marca) ----

    private class PlansNow(val workout: WorkoutPlanFull?, val diet: DietPlanFull?, val slots: List<MealSlot>, val weights: List<WeightEntry>)

    private val yesterdayLogs = combine(today, _weekStart) { day, start -> start.weekStartOf(day - 1) }.distinctUntilChanged()
        .flatMapLatest { repo.workoutLogsFrom(it) }
    private val yesterdayChecks = today.flatMapLatest { repo.mealChecks(it - 1) }

    /** Treino e refeições de ontem; null enquanto carrega ou para quem começou a usar o app hoje. */
    val yesterday: StateFlow<Yesterday?> = combine(
        combine(activeWorkout, activeDiet, mealSlots, weights) { w, d, s, k -> PlansNow(w, d, s, k) },
        yesterdayLogs, yesterdayChecks,
        combine(today, _weekStart) { day, start -> day to start },
        choices
    ) { plans, logs, checks, (day, start), choice ->
        if (plans.weights.none { it.epochDay < day } && logs.none { it.epochDay < day }) return@combine null
        Yesterday.of(
            day, plans.workout?.days.orEmpty(), logs, start, choice.overrideOn(day - 1, start), choice.free,
            plans.diet, plans.slots, checks
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Marca o treino de ontem: feito, não realizado ou, com null, sem marca. */
    fun markYesterdayWorkout(done: Boolean?) = launchSafe {
        val day = clock.value.epochDay - 1
        if (done == false) repo.setWorkoutSkipped(day, true) else repo.setWorkoutDone(day, done == true)
        if (done == false) toast(tr("Anotado! A semana de treino foi reorganizada."))
    }

    /** Marca uma refeição de ontem; a feita fica com as calorias planejadas ([kcal]). */
    fun markYesterdayMeal(type: MealType, done: Boolean?, kcal: Int) = launchSafe {
        val day = clock.value.epochDay - 1
        if (done == false) repo.setMealSkipped(type, day, true) else repo.setMealDone(type, day, done == true, kcal)
    }

    val weekChecks: StateFlow<List<MealCheck>> = weekFrom.flatMapLatest { repo.checksFrom(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val weekExtras: StateFlow<List<MealExtra>> = weekFrom.flatMapLatest { repo.extrasFrom(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ---- Evolução (nível, sequências, recordes e conquistas) ----

    private class StatsData(
        val sets: List<SetLog>, val logs: List<WorkoutLog>, val checks: List<MealCheck>, val weights: List<WeightEntry>, val water: List<WaterLog>
    )
    private class StatsMeta(val exercises: List<Exercise>, val profile: UserProfile?, val availability: List<Availability>, val slots: List<MealSlot>, val goals: List<GoalLog>)

    /** Tudo o que a tela de evolução e o nível do perfil mostram; recalculado quando algum registro muda. */
    val progressStats: StateFlow<ProgressStats?> = combine(
        combine(repo.allSets, repo.workoutLogsFrom(0L), repo.checksFrom(0L), repo.weights, repo.waterFrom(0L)) { s, l, c, w, h -> StatsData(s, l, c, w, h) },
        combine(exercises, profile, availability, mealSlots, repo.goals) { e, p, a, m, g -> StatsMeta(e, p, a, m, g) },
        combine(today, _weekStart) { day, start -> day to start }
    ) { data, meta, (day, start) ->
        run {
            Progress.compute(
                ProgressInput(
                    sets = data.sets, exercises = meta.exercises, workoutLogs = data.logs, checks = data.checks,
                    mealsPerDay = meta.slots.size, weights = data.weights, goal = meta.profile?.goal ?: Goal.MAINTAIN,
                    plannedPerWeek = meta.availability.windowsByDay().size, today = day, weekStart = start,
                    water = data.water, waterGoalMl = Water.goalMl(meta.profile?.weightKg),
                    secondaryOf = meta.exercises.associate { it.id to ExerciseCatalog.secondary(it) },
                    goals = meta.goals
                )
            )
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Resumo do treino de hoje para a tela de conclusão. */
    val todaySummary: StateFlow<DaySummary?> = combine(repo.allSets, exercises, today) { sets, ex, day ->
        WorkoutSummary.of(sets, day, ex.associate { it.id to it.name }, ex.associate { it.id to it.kind })
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // ---- Subida de nível (cena de comemoração) ----

    private val _levelUp = MutableStateFlow<LevelUp?>(null)
    /** Subida de nível ainda não comemorada; a cena aparece por cima de tudo até ser dispensada. */
    val levelUp: StateFlow<LevelUp?> = _levelUp

    /** Chamado com o nível atual sempre que a evolução é recalculada. */
    fun observeLevel(level: Int) {
        if (_importing.value) return // os dados estão sendo trocados: o nível do backup vira referência depois
        val seen = flags.lastLevelSeen
        val up = LevelUp.detect(seen, level)
        when {
            up != null -> _levelUp.value = up
            // Primeira vez, ou o nível caiu (dados apagados ou importados): só guarda a referência.
            seen < 1 || level < seen -> flags.lastLevelSeen = level
        }
    }

    private val _levelPreview = MutableStateFlow(false)
    /** Cena "você está no nível X", aberta pelo cartão de nível da Evolução. */
    val levelPreview: StateFlow<Boolean> = _levelPreview
    fun showLevel() { _levelPreview.value = true }
    fun hideLevel() { _levelPreview.value = false }

    fun dismissLevelUp() {
        _levelUp.value?.let { flags.lastLevelSeen = it.toLevel }
        _levelUp.value = null
    }

    // ---- Novo título ----

    private val _titleUp = MutableStateFlow<TitleUp?>(null)
    /** Títulos ainda não comemorados. */
    val titleUp: StateFlow<TitleUp?> = _titleUp
    private var titleTiers = emptyMap<String, Int>()

    /** Chamado com os títulos atuais sempre que a evolução é recalculada. */
    fun observeTitles(board: TitleBoard) {
        if (_importing.value) return
        titleTiers = TitleTiers.of(board)
        val up = TitleUp.detect(TitleTiers.decode(flags.titleTiersSeen), board)
        _titleUp.value = up
        // Sem subida (primeira vez, ou os dados diminuíram): só guarda a referência.
        if (up == null) flags.titleTiersSeen = TitleTiers.encode(titleTiers)
    }

    fun dismissTitleUp() {
        if (_titleUp.value != null) flags.titleTiersSeen = TitleTiers.encode(titleTiers)
        _titleUp.value = null
    }

    // ---- Apagar todos os dados ----

    /** Apaga perfil, fichas, dietas, alimentos e histórico; mantém só tema e idioma. Volta à configuração inicial. */
    fun wipeAllData() = launchSafe {
        stopTraining()
        working(tr("Apagando seus dados…")) { repo.wipeAll() }
        flags.lastLevelSeen = -1 // o nível recomeça: nada de comemorar o que já existia
        flags.titleTiersSeen = ""
        _titleUp.value = null
        _levelUp.value = null
        clearSwap()
        clearFree()
        setBackupDates(export = -1L, snoozed = -1L)
        flags.namePromptDismissed = false
        _namePromptDismissed.value = false
        flags.foodsSeeded = true // a lista inicial de alimentos já foi recriada
        flags.setupDone = false
        _showSetup.value = true
        toast(tr("Todos os dados foram apagados."))
    }

    // ---- Importar backup ----

    private val _importing = MutableStateFlow(false)
    /** Importação em andamento: o app mostra a tela "Importando…" no lugar das telas normais. */
    val importing: StateFlow<Boolean> = _importing

    /** Troca os dados pelos do backup em [uri] sem reiniciar o app; as telas se atualizam sozinhas ao terminar. */
    fun importData(context: Context, uri: Uri) {
        if (_importing.value) return
        val app = context.applicationContext
        _importing.value = true
        launchSafe {
            val started = System.currentTimeMillis()
            try {
                val result = repo.importBackup(app, uri)
                val remaining = MIN_IMPORT_MS - (System.currentTimeMillis() - started)
                if (remaining > 0) delay(remaining)
                when (result) {
                    Backup.ImportResult.OK -> {
                        stopTraining() // a ficha do modo treino aberto pode não existir mais
                        clearSwap()
                        clearFree()
                        val canNotify = NotificationManagerCompat.from(app).areNotificationsEnabled()
                        val settings = repo.backupSettings(app, uri)
                        applySettings(settings, canNotify)
                        // O arquivo acabou de ser lido: o lembrete de backup recomeça a contar daqui.
                        setBackupDates(snoozed = clock.value.epochDay)
                        flags.lastLevelSeen = -1 // o nível do backup vira a nova referência, sem comemoração
                        flags.titleTiersSeen = ""
                        _titleUp.value = null
                        _levelUp.value = null
                        flags.foodsSeeded = true
                        val hasProfile = repo.hasProfile()
                        flags.setupDone = hasProfile
                        _showSetup.value = !hasProfile
                        withContext(Dispatchers.IO) { runCatching { ReminderScheduler.rescheduleAll(app) } }
                        val muted = !canNotify && (settings.reminders == true || settings.waterReminders == true)
                        toast(if (muted) tr("Dados importados! Para receber os lembretes, ligue-os em Ajustes.") else tr("Dados importados!"))
                    }
                    Backup.ImportResult.TOO_NEW -> toast(tr("Esse backup é de uma versão mais nova do app. Atualize o Zenkaigym."))
                    Backup.ImportResult.INVALID -> toast(tr("Esse arquivo não é um backup do Zenkaigym."))
                }
            } finally {
                _importing.value = false
            }
        }
    }

    /** Ajustes deste aparelho que vão no backup. */
    private fun currentSettings() = BackupSettings(
        theme = _themeMode.value, style = _style.value, weekStart = _weekStart.value, language = _language.value,
        keepScreenOn = _keepScreenOn.value, restSeconds = _restPreset.value,
        reminders = _reminders.value, waterReminders = _waterReminders.value
    )

    /** Aplica os ajustes do backup; sem permissão para avisos ([canNotify]), os lembretes ficam desligados. */
    private fun applySettings(settings: BackupSettings, canNotify: Boolean) {
        settings.theme?.let(::setThemeMode)
        settings.style?.let(::setStyle)
        settings.weekStart?.let(::setWeekStart)
        settings.language?.let(::setLanguage)
        settings.keepScreenOn?.let(::setKeepScreenOn)
        settings.restSeconds?.let(::setRestPreset)
        settings.reminders?.let { setReminders(it && canNotify) }
        settings.waterReminders?.let { setWaterReminders(it && canNotify) }
    }

    private class BackupDates(val export: Long, val snoozed: Long)

    private val backupDates = MutableStateFlow(BackupDates(flags.lastExport, flags.backupSnoozed))

    private fun setBackupDates(export: Long = flags.lastExport, snoozed: Long = flags.backupSnoozed) {
        flags.lastExport = export
        flags.backupSnoozed = snoozed
        backupDates.value = BackupDates(export, snoozed)
    }

    /** Dia do último backup exportado neste aparelho; null = nunca. */
    val lastExport: StateFlow<Long?> = backupDates.map { dates -> dates.export.takeIf { it >= 0 } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, flags.lastExport.takeIf { it >= 0 })

    /** Faz tempo que não há backup: o Dojo mostra um convite que dá para dispensar. */
    val backupDue: StateFlow<Boolean> = combine(today, progressStats, backupDates) { day, stats, dates ->
        stats != null && BackupReminder.due(day, stats.firstDay, dates.export, dates.snoozed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun snoozeBackupReminder() = setBackupDates(snoozed = clock.value.epochDay)

    /** Meta sugerida a partir do perfil e dos dias de treino salvos. */
    val suggestedTarget: StateFlow<NutritionTarget?> =
        combine(repo.profile, repo.availability) { profile, availability ->
            profile?.let { repo.suggestTarget(it, availability) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages

    /** Texto do que está sendo salvo/recalculado agora; null quando ocioso. Alimenta o indicador de carregamento. */
    private val _busy = MutableStateFlow<String?>(null)
    val busy: StateFlow<String?> = _busy

    /** Falha numa operação em segundo plano vira aviso na tela em vez de derrubar o app. */
    private val failureHandler = CoroutineExceptionHandler { _, error ->
        Log.e("ZenViewModel", "Falha em operação em segundo plano", error)
        _busy.value = null
        toast(tr("Algo deu errado. Tente de novo."))
    }

    private fun launchSafe(block: suspend CoroutineScope.() -> Unit): Job =
        viewModelScope.launch(failureHandler, block = block)

    init {
        launchSafe {
            try {
                val started = System.currentTimeMillis()
                repo.ensureSeed(seedFoods = !flags.foodsSeeded)
                flags.foodsSeeded = true
                pending.first { it == 0 }
                // Quem já tinha perfil antes desta versão não precisa refazer a configuração inicial.
                if (profile.value != null && !flags.setupDone) {
                    flags.setupDone = true
                    _showSetup.value = false
                }
                val remaining = MIN_LOADING_MS - (System.currentTimeMillis() - started)
                if (remaining > 0) delay(remaining)
            } finally {
                _ready.value = true // mesmo com falha, não deixa o app preso na tela de carregamento
            }
        }
    }

    private fun toast(text: String?) {
        if (text != null) _messages.tryEmit(text)
    }


    /** Mostra o carregamento por um tempo mínimo, para o usuário perceber que algo aconteceu. */
    private suspend fun <T> working(label: String, block: suspend () -> T): T {
        val started = System.currentTimeMillis()
        _busy.value = label
        try {
            return block()
        } finally {
            val remaining = MIN_BUSY_MS - (System.currentTimeMillis() - started)
            if (remaining > 0) delay(remaining)
            _busy.value = null
        }
    }

    // ---- Perfil, peso e metas ----

    fun saveProfile(profile: UserProfile) = launchSafe {
        working(tr("Atualizando dieta e treino…")) { repo.updateProfile(profile) }
        toast(tr("Perfil salvo! Dieta e treino foram reponderados — revise as sugestões."))
    }

    /** Salva só o nome (vazio apaga), sem remontar treino e dieta. */
    fun saveName(name: String) = launchSafe {
        repo.saveName(name)
        dismissNamePrompt()
        toast(tr("Nome salvo."))
    }

    private val _namePromptDismissed = MutableStateFlow(flags.namePromptDismissed)
    val namePromptDismissed: StateFlow<Boolean> = _namePromptDismissed

    fun dismissNamePrompt() {
        flags.namePromptDismissed = true
        _namePromptDismissed.value = true
    }

    fun saveAvailability(list: List<Availability>) = launchSafe {
        val changed = working(tr("Salvando agenda…")) { repo.updateAvailability(list) }
        toast(if (changed) tr("Agenda salva! Treino e dieta reponderados — revise as sugestões.") else tr("Agenda salva."))
    }

    fun addWeight(kg: Double) = launchSafe {
        working(tr("Registrando peso…")) { repo.registerWeight(kg) }
        toast(tr("Peso registrado!"))
    }

    fun editWeight(id: Long, kg: Double) = launchSafe {
        working(tr("Registrando peso…")) { repo.editWeight(id, kg) }
        toast(tr("Peso corrigido!"))
    }

    fun removeWeight(id: Long) = launchSafe {
        working(tr("Registrando peso…")) { repo.removeWeight(id) }
        toast(tr("Registro removido."))
    }

    // ---- Medidas corporais ----

    val measures: StateFlow<List<BodyMeasure>> = repo.measures.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addMeasure(part: BodyPart, cm: Double) = launchSafe {
        repo.addMeasure(clock.value.epochDay, part, cm)
        toast(tr("Medida registrada!"))
    }

    fun editMeasure(id: Long, cm: Double) = launchSafe {
        repo.editMeasure(id, cm)
        toast(tr("Medida corrigida!"))
    }

    fun removeMeasure(id: Long) = launchSafe {
        repo.removeMeasure(id)
        toast(tr("Registro removido."))
    }

    fun acceptTarget(target: NutritionTarget) = launchSafe {
        working(tr("Aplicando meta…")) { repo.updateTarget(target) }
        toast(tr("Meta salva! A dieta foi ajustada a ela."))
    }

    fun acceptCustomTarget(kcal: Int, protein: Int) =
        acceptTarget(NutritionCalculator.fromKcalAndProtein(kcal, protein))

    // ---- Alimentos ----

    fun saveFood(food: Food) = launchSafe {
        working(tr("Salvando alimento…")) { repo.saveFood(food) }
        toast(tr("Alimento salvo."))
    }
    // ---- Receitas ----

    /** Salva a receita; [onSaved] recebe o id (para abrir o detalhe dela). */
    fun saveRecipe(draft: ZenRepository.RecipeDraft, onSaved: (Long) -> Unit = {}) = launchSafe {
        val id = working(tr("Salvando receita…")) { repo.saveRecipe(draft) }
        toast(tr("Receita salva."))
        onSaved(id)
    }
    fun deleteRecipe(recipeId: Long) = launchSafe {
        working(tr("Removendo receita…")) { repo.deleteRecipe(recipeId) }
        toast(tr("Receita removida."))
    }
    /** Põe a receita do catálogo nas suas (criando os alimentos que faltam); [onDone] recebe o id da receita. */
    fun addCatalogRecipe(entry: CatalogRecipe, onDone: (Long) -> Unit = {}) = launchSafe {
        val id = working(tr("Adicionando receita…")) { repo.installCatalogRecipe(entry) }
        toast(tr("Receita adicionada às suas."))
        onDone(id)
    }
    /** Coloca [grams] da receita (alimento [foodId]) na refeição [mealId] do cardápio. */
    fun addRecipeToMeal(mealId: Long, foodId: Long, grams: Int) = launchSafe {
        repo.addMealItem(mealId, foodId, grams)
        toast(tr("Receita adicionada à refeição."))
    }

    fun deleteFood(id: Long) = launchSafe {
        working(tr("Removendo alimento…")) { repo.deleteFood(id) }
        toast(tr("Alimento removido."))
    }
    fun deleteUnusedFoods() = launchSafe {
        working(tr("Removendo alimentos…")) { repo.deleteUnusedFoods() }
        toast(tr("Alimentos sem uso removidos."))
    }
    fun resetFoods() = launchSafe {
        working(tr("Refazendo lista e dieta…")) { repo.resetFoodsToSuggestion() }
        toast(tr("Lista sugerida restaurada! Revise a nova dieta."))
    }
    fun addFoodExamples() = launchSafe {
        working(tr("Adicionando alimentos…")) { repo.addFoodExamples() }
        toast(tr("Lista pronta adicionada."))
    }

    // ---- Treino ----

    fun generateWorkout() = launchSafe {
        toast(working(tr("Montando treino…")) { repo.generateWorkoutProposal() } ?: tr("Nova sugestão de treino pronta."))
    }
    fun ensureWorkoutSuggestion() = launchSafe { repo.ensureWorkoutSuggestion() }
    fun acceptWorkout(planId: Long) = launchSafe {
        repo.acceptWorkout(planId)
        clearSwap()
        clearFree()
        toast(tr("Ficha de treino ativada!"))
    }
    fun discardWorkout() = launchSafe { repo.discardWorkoutProposal() }
    fun removeWorkoutItem(id: Long) = launchSafe { repo.removeWorkoutItem(id) }
    fun setWorkoutSets(id: Long, sets: Int) = launchSafe { repo.setWorkoutSets(id, sets) }
    fun stepWorkoutReps(id: Long, delta: Int) = launchSafe { repo.stepWorkoutReps(id, delta) }
    fun moveWorkoutItem(id: Long, delta: Int) = launchSafe { repo.moveWorkoutItem(id, delta) }
    fun replaceExercise(itemId: Long, exercise: Exercise) = launchSafe { repo.replaceExercise(itemId, exercise.id) }
    fun addWorkoutItem(dayId: Long, exercise: Exercise) = launchSafe { repo.addWorkoutItem(dayId, exercise.id) }

    /** Últimas sessões e melhor carga anteriores a hoje, para pré-preencher e aconselhar a progressão. */
    suspend fun history(exerciseId: Long): ExerciseHistory {
        val today = clock.value.epochDay
        val sessions = repo.recentSets(exerciseId, today, HISTORY_SESSIONS)
            .groupBy { it.epochDay }.toSortedMap().values
            .map { day -> day.sortedBy { it.setIndex }.map { DoneSet(it.reps, it.weightKg, it.rir) } }
        return ExerciseHistory(
            last = sessions.lastOrNull().orEmpty(),
            bestKg = repo.bestWeight(exerciseId, today),
            sessions = sessions
        )
    }

    /**
     * Registra uma série de hoje. Aquecimento ([warmup]) não vira recorde. No cardio ([reps] = minutos)
     * as calorias são estimadas pelo MET da atividade e o peso do perfil.
     */
    fun logSet(
        exercise: Exercise, setIndex: Int, reps: Int, weightKg: Double,
        rir: Int? = null, note: String? = null, warmup: Boolean = false, distanceKm: Double? = null
    ) = launchSafe {
        val today = clock.value.epochDay
        val best = repo.bestWeight(exercise.id, today)
        val bestReps = repo.bestReps(exercise.id, today)
        val cardio = exercise.kind == ExerciseKind.CARDIO
        val kcal = if (cardio) Cardio.kcal(exercise.name, profile.value?.weightKg ?: 70.0, reps, distanceKm) else null
        repo.logSet(
            SetLog(
                epochDay = today, exerciseId = exercise.id, setIndex = setIndex, reps = reps, weightKg = weightKg,
                rir = rir, note = note?.trim()?.takeIf { it.isNotEmpty() }, warmup = warmup,
                distanceKm = distanceKm?.takeIf { cardio && it > 0 }, kcal = kcal
            )
        )
        if (warmup) return@launchSafe
        when {
            Progression.isPersonalRecord(weightKg, best) && best > 0 -> toast(tr("Novo recorde! {0}", Progression.kgText(weightKg) + " kg"))
            !cardio && Progression.isRepRecord(reps, weightKg, best, bestReps) ->
                toast(tr("Novo recorde! {0}", if (exercise.kind == ExerciseKind.HOLD) tr("{0} s", reps) else tr("{0} reps", reps)))
        }
    }

    /** Esforço (RIR) e nota de uma série já registrada hoje. */
    fun updateSetDetails(exerciseId: Long, setIndex: Int, rir: Int?, note: String?) = launchSafe {
        repo.updateSetDetails(clock.value.epochDay, exerciseId, setIndex, rir, note)
    }

    // ---- Exportação ----

    /**
     * Grava no local escolhido o backup completo: um .zip com o banco (o que a importação lê) e
     * planilhas CSV de séries, peso, refeições e água para abrir no Excel.
     */
    fun exportData(context: Context, target: Uri) = launchSafe {
        val app = context.applicationContext
        val ok = working(tr("Exportando dados…")) {
            runCatching {
                val data = withContext(Dispatchers.IO) { repo.exportData() }
                val sheets = mapOf(
                    "series.csv" to Csv.sets(data.sets, data.exercises),
                    "peso.csv" to Csv.weights(data.weights),
                    "refeicoes.csv" to Csv.meals(data.checks),
                    "agua.csv" to Csv.water(data.water),
                    "receitas.csv" to Csv.recipes(data.recipes),
                    "medidas.csv" to Csv.measures(data.measures)
                )
                repo.exportBackup(app, target, sheets, currentSettings())
            }.onFailure { Log.e("ZenViewModel", "Falha ao exportar", it) }.isSuccess
        }
        if (ok) setBackupDates(export = clock.value.epochDay)
        toast(if (ok) tr("Backup salvo!") else tr("Não foi possível salvar o backup."))
    }

    fun unlogSet(exerciseId: Long, setIndex: Int) = launchSafe {
        repo.unlogSet(clock.value.epochDay, exerciseId, setIndex)
    }

    fun setWorkoutDone(done: Boolean) = launchSafe {
        repo.setWorkoutDone(clock.value.epochDay, done)
        if (done) {
            stopTraining() // também zera o descanso
            toast(tr("Treino concluído! Bom trabalho."))
        }
    }

    /** Conclui o treino de hoje sem fechar o modo treino (a tela de conclusão aparece dentro dele) e sem aviso. */
    fun completeWorkout() = launchSafe {
        repo.setWorkoutDone(clock.value.epochDay, true)
        stopRest()
    }

    /** Marca o treino de hoje como não realizado: a sessão passa para o próximo dia de treino. */
    fun setWorkoutSkipped(skipped: Boolean) = launchSafe {
        repo.setWorkoutSkipped(clock.value.epochDay, skipped)
        if (skipped) toast(tr("Anotado! A semana de treino foi reorganizada."))
    }

    fun renameExercise(id: Long, name: String) = launchSafe {
        toast(if (repo.renameExercise(id, name)) tr("Exercício renomeado.") else tr("Esse nome já existe ou está vazio."))
    }

    fun deleteExercise(id: Long) = launchSafe {
        toast(if (repo.deleteExercise(id)) tr("Exercício excluído.") else tr("Esse exercício está numa ficha. Tire-o da ficha primeiro."))
    }

    fun createExerciseAndReplace(name: String, group: MuscleGroup, itemId: Long) = launchSafe {
        repo.replaceExercise(itemId, repo.addExercise(name, group))
    }

    /** Troca o exercício só no treino de hoje; escolher o da ficha desfaz a troca. */
    fun swapExerciseToday(itemId: Long, exercise: Exercise) = launchSafe {
        repo.swapExerciseForDay(clock.value.epochDay, itemId, exercise.id)
        toast(tr("Trocado só por hoje: {0}.", tr(exercise.name)))
    }

    fun createExerciseAndSwapToday(name: String, group: MuscleGroup, itemId: Long) = launchSafe {
        repo.swapExerciseForDay(clock.value.epochDay, itemId, repo.addExercise(name, group))
        toast(tr("Trocado só por hoje: {0}.", name))
    }

    fun createExerciseAndAdd(name: String, group: MuscleGroup, dayId: Long) = launchSafe {
        repo.addWorkoutItem(dayId, repo.addExercise(name, group))
    }

    // ---- Dieta ----

    fun generateDiet() = launchSafe {
        toast(working(tr("Montando dieta…")) { repo.generateDietProposal() } ?: tr("Nova sugestão de dieta pronta."))
    }
    /** Cria o cardápio da semana (sugerido, com receitas ou em branco), com o dia do lixo escolhido (se houver). */
    fun createWeek(mode: DietMode, cheat: CheatDay?, catalog: Boolean = true) = launchSafe {
        val manual = mode == DietMode.MANUAL
        val label = if (manual) tr("Preparando cardápio…") else tr("Montando cardápio da semana…")
        val error = working(label) { repo.generateDietProposal(ZenRepository.WeekRequest(mode, cheat, catalog)) }
        toast(error ?: if (manual) tr("Cardápio em branco pronto — adicione os alimentos de cada dia.") else tr("Cardápio da semana pronto — revise e aceite."))
    }
    fun ensureDietSuggestion() = launchSafe { repo.ensureDietSuggestion() }
    fun acceptDiet(planId: Long) = launchSafe {
        repo.acceptDiet(planId)
        toast(tr("Dieta ativada!"))
    }
    fun discardDiet() = launchSafe { repo.discardDietProposal() }
    fun removeMealItem(id: Long) = launchSafe { repo.removeMealItem(id) }
    fun setMealItemGrams(id: Long, grams: Int) = launchSafe { repo.setMealItemGrams(id, grams) }

    /** Troca o alimento mantendo o equivalente em proteína (ou calorias) do item atual. */
    fun replaceFood(itemId: Long, old: Food, oldGrams: Int, new: Food) = launchSafe {
        repo.replaceMealItemFood(itemId, new.id, DietPlanner.equivalentGrams(old, oldGrams, new))
    }

    fun addFoodToMeal(mealId: Long, food: Food) = launchSafe {
        repo.addMealItem(mealId, food.id, DietPlanner.defaultGrams(food))
    }

    fun createFoodAndReplace(food: Food, itemId: Long, old: Food, oldGrams: Int) = launchSafe {
        val id = repo.addFood(food)
        repo.replaceMealItemFood(itemId, id, DietPlanner.equivalentGrams(old, oldGrams, food))
    }

    fun createFoodAndAdd(food: Food, mealId: Long) = launchSafe {
        val id = repo.addFood(food)
        repo.addMealItem(mealId, id, DietPlanner.defaultGrams(food))
    }

    // ---- Pratos extras do dia ----

    /** Registra um alimento da lista comido na refeição [type] hoje. */
    fun addFoodExtra(type: MealType, food: Food, grams: Int) = launchSafe {
        repo.addExtra(
            MealExtra(
                epochDay = clock.value.epochDay, type = type, foodId = food.id, grams = grams, name = food.name,
                kcal = (food.kcalPer100 * grams / 100).roundToInt(), protein = (food.proteinPer100 * grams / 100).roundToInt()
            )
        )
        toast(tr("Anotado! As próximas refeições de hoje foram ajustadas."))
    }

    /** Registra um prato livre (nome e valores estimados) comido na refeição [type] hoje. */
    fun addFreeExtra(type: MealType, name: String, kcal: Int, protein: Int) = launchSafe {
        repo.addExtra(MealExtra(epochDay = clock.value.epochDay, type = type, name = name.trim(), kcal = kcal, protein = protein))
        toast(tr("Anotado! As próximas refeições de hoje foram ajustadas."))
    }

    fun removeExtra(id: Long) = launchSafe { repo.removeExtra(id) }

    // ---- Agenda de refeições ----

    fun setMealCount(count: Int) = launchSafe {
        working(tr("Ajustando refeições…")) { repo.updateMealCount(count) }
        toast(tr("{0} refeições por dia. Dieta reponderada — revise a sugestão.", count))
    }
    fun setMealTime(type: MealType, time: String) = launchSafe {
        repo.setMealTime(type, time)
        toast(tr("Horário de {0} salvo: {1}.", type.label.lowercase(), time))
    }
    /** Marca a refeição como feita; [kcal] são as calorias que ela teve de fato (com o ajuste do dia). */
    fun setMealDone(type: MealType, done: Boolean, kcal: Int? = null) = launchSafe {
        repo.setMealDone(type, clock.value.epochDay, done, kcal)
    }

    fun setMealSkipped(type: MealType, skipped: Boolean) = launchSafe {
        repo.setMealSkipped(type, clock.value.epochDay, skipped)
        if (skipped) toast(tr("Anotado! O resto do dia e da semana foi reajustado."))
    }

    private companion object {
        /** Sessões lidas para o conselho de carga (estagnação pede mais de 3). */
        const val HISTORY_SESSIONS = 6
        const val MIN_LOADING_MS = 600L
        const val MIN_BUSY_MS = 450L
        /** A tela "Importando…" fica visível ao menos este tempo, para não piscar em backups pequenos. */
        const val MIN_IMPORT_MS = 1_200L
    }
}
