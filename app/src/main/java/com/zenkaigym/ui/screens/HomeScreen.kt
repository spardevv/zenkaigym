package com.zenkaigym.ui.screens

import androidx.compose.ui.graphics.Color
import com.zenkaigym.data.Backup
import androidx.compose.ui.platform.LocalContext
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import com.zenkaigym.domain.setsText
import com.zenkaigym.domain.exercisesText
import com.zenkaigym.ui.theme.Daidai
import com.zenkaigym.domain.NameValidator
import com.zenkaigym.ui.components.ZenDialog
import com.zenkaigym.ui.components.IconText
import com.zenkaigym.ui.components.ZenIcons
import com.zenkaigym.ui.components.ZenFixedHeader
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import com.zenkaigym.domain.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkaigym.data.entity.DietPlanFull
import com.zenkaigym.data.entity.MealExtra
import com.zenkaigym.data.entity.MealFull
import com.zenkaigym.data.entity.WorkoutDayFull
import com.zenkaigym.domain.DayAdjust
import com.zenkaigym.domain.DayAdjustment
import com.zenkaigym.domain.WeekDietBalance
import com.zenkaigym.domain.WeekStrip
import com.zenkaigym.domain.WorkoutPlanner
import com.zenkaigym.domain.WorkoutSwaps
import com.zenkaigym.domain.WorkoutWeek
import com.zenkaigym.data.entity.Goal
import kotlin.math.roundToInt
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zenkaigym.data.entity.MealSlot
import com.zenkaigym.data.entity.MealType
import com.zenkaigym.data.entity.WorkoutPlanFull
import com.zenkaigym.domain.MealSchedule
import com.zenkaigym.util.dayOfWeekFromEpochDay
import com.zenkaigym.domain.TimeWindow
import com.zenkaigym.domain.windowsByDay
import com.zenkaigym.ui.ZenViewModel
import com.zenkaigym.ui.components.KanjiBadge
import com.zenkaigym.ui.components.SectionTitle
import com.zenkaigym.ui.components.ZenButton
import com.zenkaigym.ui.components.ZenCard
import com.zenkaigym.ui.components.ZenChip
import com.zenkaigym.ui.components.ZenPage
import com.zenkaigym.ui.components.ZenProgressBar
import com.zenkaigym.domain.Water
import androidx.compose.foundation.layout.width
import com.zenkaigym.ui.components.currentWindowLayout
import com.zenkaigym.ui.nav.Routes
import com.zenkaigym.ui.theme.Aka
import com.zenkaigym.ui.theme.Ao
import com.zenkaigym.ui.theme.Ki
import com.zenkaigym.ui.theme.Midori
import com.zenkaigym.ui.theme.Zen
import com.zenkaigym.data.entity.SetLog
import com.zenkaigym.domain.DojoWorkoutState
import com.zenkaigym.domain.TrainingFlow
import com.zenkaigym.domain.distinctByKanji
import com.zenkaigym.domain.kanji
import com.zenkaigym.domain.setCount
import com.zenkaigym.ui.components.MoreButton
import com.zenkaigym.ui.components.color
import com.zenkaigym.util.WEEK_DAYS_SHORT
import com.zenkaigym.util.todayDayOfWeek

/**
 * Dojo: resumo do dia numa tela só, sem rolagem — o treino de hoje e a próxima refeição, cada um com
 * o essencial e um toque para marcar. A rolagem existe apenas como rede de segurança (letra muito grande
 * ou celular deitado) e nunca aparece quando o conteúdo cabe.
 */
@Composable
fun HomeScreen(viewModel: ZenViewModel, onNavigate: (String) -> Unit, showMenuSeal: Boolean) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val workout by viewModel.activeWorkout.collectAsStateWithLifecycle()
    val diet by viewModel.activeDiet.collectAsStateWithLifecycle()
    val availability by viewModel.availability.collectAsStateWithLifecycle()
    val slots by viewModel.mealSlots.collectAsStateWithLifecycle()
    val done by viewModel.mealsDone.collectAsStateWithLifecycle()
    val clock by viewModel.clock.collectAsStateWithLifecycle()
    val workoutDone by viewModel.workoutDone.collectAsStateWithLifecycle()
    val workoutSkipped by viewModel.workoutSkipped.collectAsStateWithLifecycle()
    val assignment by viewModel.todayWorkout.collectAsStateWithLifecycle()
    val skipped by viewModel.mealsSkipped.collectAsStateWithLifecycle()
    val recorded by viewModel.mealsRecorded.collectAsStateWithLifecycle()
    val weekChecks by viewModel.weekChecks.collectAsStateWithLifecycle()
    val weekExtras by viewModel.weekExtras.collectAsStateWithLifecycle()
    val weekLogs by viewModel.weekWorkoutLogs.collectAsStateWithLifecycle()
    val weekStart by viewModel.weekStart.collectAsStateWithLifecycle()
    val swaps by viewModel.swapsToday.collectAsStateWithLifecycle()
    val setsToday by viewModel.setsToday.collectAsStateWithLifecycle()
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val extras by viewModel.extrasToday.collectAsStateWithLifecycle()
    val foods by viewModel.foods.collectAsStateWithLifecycle()
    val stats by viewModel.progressStats.collectAsStateWithLifecycle()
    val dow = todayDayOfWeek()
    var addingExtra by remember { mutableStateOf<MealFull?>(null) }
    var changingWorkout by remember { mutableStateOf(false) }
    val swapped by viewModel.workoutSwapped.collectAsStateWithLifecycle()
    val water by viewModel.waterToday.collectAsStateWithLifecycle()
    val waterGoal by viewModel.waterGoal.collectAsStateWithLifecycle()
    val namePromptDismissed by viewModel.namePromptDismissed.collectAsStateWithLifecycle()
    // Quem já usava o app antes de existir o nome é perguntado uma vez, num cartão que dá para dispensar.
    val askName = profile?.let { it.name == null } == true && !namePromptDismissed
    var editingName by remember { mutableStateOf(false) }
    val backupDue by viewModel.backupDue.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) viewModel.exportData(context, uri)
    }
    val yesterday by viewModel.yesterday.collectAsStateWithLifecycle()
    var markingYesterday by remember { mutableStateOf(false) }
    // Só aparece quando ontem tinha o que marcar.
    val openYesterday: (() -> Unit)? = if (yesterday?.isEmpty == false) ({ markingYesterday = true }) else null

    // Se o conteúdo não couber (celular mais baixo, barra de 3 botões, letra maior), o Dojo se compacta uma vez:
    // tira os kanji dos músculos e aperta os espaços. A rolagem continua só como último recurso.
    val scroll = rememberScrollState()
    val layout = currentWindowLayout
    // Um convite por vez: primeiro o nome, depois o backup.
    val askBackup = !askName && backupDue && profile != null
    var tight by remember(layout, askName, askBackup) { mutableStateOf(false) }
    // Espera a tela assentar (o título do treino se ajusta depois da primeira medida): se a sobra some nesse meio-tempo,
    // o efeito é cancelado e nada muda.
    LaunchedEffect(scroll.maxValue) {
        if (scroll.maxValue > 0) {
            delay(150)
            tight = true
        }
    }

    ZenPage {
      Column(Modifier.fillMaxSize()) {
        ZenFixedHeader(
            tr("Dojo"), "道",
            // A saudação ocupa o lugar do "Hoje": o Dojo não ganha nenhuma linha a mais.
            subtitle = profile?.name?.let { tr("Bom treino, {0} · {1}", it, WEEK_DAYS_SHORT[dow - 1]) }
                ?: tr("Hoje · {0}", WEEK_DAYS_SHORT[dow - 1]),
            trailing = if (showMenuSeal) ({ MenuSeal { onNavigate(Routes.MENU) } }) else ({})
        )
        Column(
            Modifier.weight(1f).verticalScroll(scroll)
                .padding(start = layout.gutter, end = layout.gutter, top = 4.dp, bottom = if (tight) 8.dp else layout.gutter),
            verticalArrangement = Arrangement.spacedBy(if (tight) 6.dp else 8.dp)
        ) {
            if (profile == null) {
                ZenCard(accent = Aka) {
                    Text(tr("COMECE SUA JORNADA"), style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(6.dp))
                    Text(tr("Informe seus dados. O app sugere treino e dieta — você decide o que aceitar."))
                    Spacer(Modifier.height(12.dp))
                    ZenButton(tr("Criar perfil"), { onNavigate(Routes.PROFILE) }, fill = true)
                }
            } else {
                val windows = remember(availability) { availability.windowsByDay() }
                val window = windows[dow]
                // Saldo da semana: o que passou ou faltou nos dias anteriores e o gasto de treinos pulados.
                val goal = profile?.goal ?: Goal.MAINTAIN
                val weight = profile?.weightKg ?: 70.0
                val minutesOf = { d: Int -> windows[d]?.durationMinutes ?: WorkoutPlanner.DEFAULT_MINUTES }
                val balance = remember(diet, clock.epochDay, weekStart, goal, weekChecks, weekExtras, weekLogs, windows, weight) {
                    WeekDietBalance.compute(
                        diet, clock.epochDay, weekStart, goal, weekChecks, weekExtras,
                        WeekDietBalance.skippedBurn(weekLogs, clock.epochDay, weight, minutesOf)
                    )
                }
                // Treino de hoje pulado: quem quer ganhar massa mantém a meta; os outros comem um pouco menos.
                val todayBurn = if (workoutSkipped && goal != Goal.GAIN) WeekDietBalance.workoutBurnKcal(weight, minutesOf(dow)) else 0
                val todayCard: @Composable () -> Unit = {
                    TodayWorkout(
                        workout, assignment, window, onNavigate, workoutDone, workoutSkipped, setsToday,
                        onTrain = viewModel::startTraining, onSkip = viewModel::setWorkoutSkipped,
                        onDone = viewModel::setWorkoutDone,
                        onChange = { changingWorkout = true },
                        onRest = viewModel::cancelFreeWorkout, onYesterday = openYesterday,
                        compact = tight
                    ) { day ->
                        // O treino de hoje já aparece com as trocas feitas só para hoje.
                        WorkoutSwaps.apply(day, swaps, exercises, goal)
                    }
                }
                val mealCard: @Composable () -> Unit = {
                    NextMeal(
                        diet, slots, done, skipped, recorded, extras, clock.minutes, dayOfWeekFromEpochDay(clock.epochDay), onNavigate,
                        goal = goal, dayDelta = balance.todayKcal - todayBurn.toDouble(), weekSurplus = balance.surplusKcal,
                        onDone = viewModel::setMealDone, onSkip = viewModel::setMealSkipped,
                        onAddExtra = { addingExtra = it },
                        onRemoveExtra = viewModel::removeExtra,
                        onYesterday = openYesterday
                    )
                }
                val waterCard: @Composable () -> Unit = {
                    WaterCard(water, waterGoal, onAdd = { viewModel.addWater(Water.GLASS_ML) }, onUndo = { viewModel.addWater(-Water.GLASS_ML) })
                }
                if (askName) NamePrompt(onAnswer = { editingName = true }, onDismiss = viewModel::dismissNamePrompt)
                if (askBackup) BackupPrompt(onExport = { exportLauncher.launch(Backup.suggestedName()) }, onDismiss = viewModel::snoozeBackupReminder)
                // Água no topo; em telas largas, treino e refeição ficam lado a lado embaixo dela.
                waterCard()
                if (currentWindowLayout.twoColumns) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(Modifier.weight(1f)) { todayCard() }
                        Column(Modifier.weight(1f)) { mealCard() }
                    }
                } else {
                    todayCard()
                    mealCard()
                }
                // Faixa da semana: sem cartão, largura total. Sem estatísticas (carregando) mostra os quadrados vazios.
                val stripDays = remember(weekStart, clock.epochDay, stats, windows) {
                    WeekStrip.days(weekStart, clock.epochDay, stats?.weekDots.orEmpty(), windows.keys, since = stats?.firstDay ?: clock.epochDay)
                }
                DojoWeekStrip(
                    stripDays, sessions = stats?.weekSessions ?: 0, planned = stats?.plannedPerWeek ?: windows.size,
                    level = stats?.level, onClick = { onNavigate(Routes.PROGRESS) }
                )
            }
        }
      }
    }

    if (markingYesterday) yesterday?.let {
        YesterdaySheet(
            it, onDismiss = { markingYesterday = false },
            onWorkout = viewModel::markYesterdayWorkout, onMeal = viewModel::markYesterdayMeal
        )
    }

    if (changingWorkout && workout != null) {
        val plan = workout!!
        // Num dia de descanso a sessão escolhida é um treino livre, à parte da semana.
        val free = assignment.free || assignment.session == null
        ChangeWorkoutDialog(
            plan = plan,
            current = assignment.session?.day?.id,
            free = free,
            swapped = if (free) assignment.free else swapped,
            preview = { dayId ->
                // Como ficam os próximos dias de treino da semana se hoje for esta sessão.
                val override = WorkoutWeek.Override(clock.epochDay, dayId)
                plan.days
                    .map { weekStart.weekStartOf(clock.epochDay) + weekStart.position(it.day.dayOfWeek) }
                    .distinct().sorted().filter { it > clock.epochDay }
                    .map { date ->
                        val s = WorkoutWeek.assign(plan.days, date, weekStart, weekLogs, override).session
                        WEEK_DAYS_SHORT[dayOfWeekFromEpochDay(date) - 1] + ": " + (s?.let { tr(it.day.name) } ?: "—")
                    }
            },
            onConfirm = { if (free) viewModel.trainOnRestDay(it) else viewModel.chooseTodayWorkout(it); changingWorkout = false },
            onRestore = { if (free) viewModel.cancelFreeWorkout() else viewModel.clearTodayWorkoutSwap(); changingWorkout = false },
            onDismiss = { changingWorkout = false }
        )
    }

    if (editingName) NameDialog(onDismiss = { editingName = false }) { viewModel.saveName(it); editingName = false }

    addingExtra?.let { meal ->
        AddExtraDialog(
            mealName = tr(meal.meal.name),
            type = meal.meal.type,
            foods = foods,
            onFood = { food, grams -> viewModel.addFoodExtra(meal.meal.type, food, grams); addingExtra = null },
            onFree = { name, kcal, protein -> viewModel.addFreeExtra(meal.meal.type, name, kcal, protein); addingExtra = null },
            onDismiss = { addingExtra = null }
        )
    }
}

/** Convite discreto para informar o nome. */
@Composable
private fun NamePrompt(onAnswer: () -> Unit, onDismiss: () -> Unit) =
    Prompt(tr("Como quer ser chamado?"), tr("Informar nome"), Daidai, onAnswer, onDismiss)

/** Lembrete de backup: os dados só existem neste aparelho. */
@Composable
private fun BackupPrompt(onExport: () -> Unit, onDismiss: () -> Unit) =
    Prompt(tr("Guarde um backup dos seus dados"), tr("Exportar"), Ao, onExport, onDismiss)

/** Convite do topo do Dojo: uma pergunta, a ação e "Agora não". */
@Composable
private fun Prompt(title: String, action: String, accent: Color, onAnswer: () -> Unit, onDismiss: () -> Unit) {
    ZenCard(accent = accent) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ZenButton(action, onAnswer, Modifier.weight(1f), accent = accent, fill = true, small = true)
            ZenButton(tr("Agora não"), onDismiss, accent = Zen.p.card, small = true)
        }
    }
}

@Composable
private fun NameDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    ZenDialog(tr("Como quer ser chamado?"), onDismiss, accent = Daidai) {
        NameField(name, { name = it })
        Spacer(Modifier.height(12.dp))
        ZenButton(tr("Salvar"), { onSave(name) }, accent = Daidai, fill = true, enabled = NameValidator.clean(name) != null)
    }
}

@Composable
private fun TodayWorkout(
    workout: WorkoutPlanFull?,
    assignment: WorkoutWeek.Assignment,
    window: TimeWindow?,
    onNavigate: (String) -> Unit,
    done: Boolean,
    skipped: Boolean,
    logged: List<SetLog>,
    onTrain: () -> Unit,
    onSkip: (Boolean) -> Unit,
    onDone: (Boolean) -> Unit,
    onChange: () -> Unit,
    onRest: () -> Unit,
    onYesterday: (() -> Unit)?,
    compact: Boolean,
    withSwaps: (WorkoutDayFull) -> WorkoutDayFull
) {
    val compactHeight = compact || currentWindowLayout.heightDp < 700
    var menuOpen by remember { mutableStateOf(false) }
    ZenCard(accent = Aka, entranceIndex = 1) {
        val today = assignment.session?.let(withSwaps)
        when {
            workout == null -> {
                SectionTitle(tr("Treino de hoje"), accent = Aka)
                Spacer(Modifier.height(8.dp))
                Text(tr("Você ainda não tem uma ficha ativa."))
                Spacer(Modifier.height(8.dp))
                ZenButton(tr("Ver treino"), { onNavigate(Routes.WORKOUT) }, accent = Aka, fill = true, small = true)
            }
            today == null -> {
                SectionTitle(tr("Treino de hoje"), accent = Aka)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    KanjiBadge("休", color = Aka, size = 40.dp)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(tr("DESCANSO"), style = MaterialTheme.typography.titleMedium)
                        Text(tr("Hoje o corpo cresce. Hidrate-se e durma bem."), color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(8.dp))
                ZenButton(tr("Treinar mesmo assim"), onChange, Modifier.fillMaxWidth(), accent = Zen.p.card, fill = true, small = true)
            }
            else -> {
                val items = today.items.sortedBy { it.item.position }
                val count = setCount(today.items.map { it.exercise.id to it.item.sets }, logged)
                val state = TrainingFlow.dojoState(true, true, done, skipped, count)
                val title = tr("Treino de hoje")
                val time = window?.let { "${it.format()} · ${it.durationLabel()}" }
                // Título e horário numa linha só; sem espaço para os dois, o horário (sem a duração) abre o resumo
                // em vez de quebrar o título em duas linhas.
                var rowWidth by remember { mutableStateOf(0) }
                val timeBeside = time != null && fitsBeside(title, time, rowWidth)
                Row(Modifier.fillMaxWidth().onSizeChanged { rowWidth = it.width }, verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle(title, Modifier.weight(1f), accent = Aka)
                    if (timeBeside) {
                        Text(time!!, Modifier.padding(start = 8.dp), color = Zen.p.muted, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(tr(today.day.name).uppercase(), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // Resumo: quantos exercícios e séries (e de que dia foi remarcado, se for o caso).
                val summary = (if (window != null && !timeBeside) window.format() + " · " else "") +
                    exercisesText(items.size) + " · " + setsText(items.sumOf { it.item.sets }) +
                    when {
                        assignment.free -> " · " + tr("Treino livre")
                        assignment.moved -> " · " + tr("Remarcado de {0}", WEEK_DAYS_SHORT[today.day.dayOfWeek - 1])
                        else -> ""
                    }
                Text(summary, color = Zen.p.muted, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!compactHeight) {
                    // Os grupos musculares do treino, em kanji; o treino completo fica na aba Treino e no modo treino.
                    val groups = items.map { it.exercise.group }.distinctByKanji()
                    if (groups.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            groups.forEach { KanjiBadge(it.kanji(), color = it.color(), size = 30.dp) }
                        }
                    }
                }
                if (assignment.dropped.isNotEmpty()) {
                    Text(
                        tr("Não cabe nesta semana: {0}.", assignment.dropped.joinToString(", ") { tr(it.day.name) }),
                        color = Zen.p.muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (state == DojoWorkoutState.IN_PROGRESS) {
                    Text(
                        tr("Em andamento · {0}/{1}", count.done, count.total),
                        color = Zen.p.muted, style = MaterialTheme.typography.labelLarge, maxLines = 1
                    )
                    Spacer(Modifier.height(4.dp))
                    ZenProgressBar(count.done.toFloat() / count.total.coerceAtLeast(1), Ki, height = 8.dp)
                    Spacer(Modifier.height(8.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    when (state) {
                        DojoWorkoutState.DONE ->
                            ZenButton(tr("TREINO FEITO"), onTrain, Modifier.weight(1f), accent = Midori, fill = true, trailing = ZenIcons.Check)
                        DojoWorkoutState.SKIPPED -> {
                            IconText(
                                tr("NÃO REALIZADO"), Modifier.weight(1f), trailing = ZenIcons.Close,
                                color = Zen.p.muted, style = MaterialTheme.typography.labelLarge
                            )
                            ZenButton(tr("Desfazer"), { onSkip(false) }, accent = Zen.p.card, small = true)
                        }
                        DojoWorkoutState.IN_PROGRESS -> ZenButton(tr("Continuar"), onTrain, Modifier.weight(1f), accent = Aka, fill = true)
                        else -> ZenButton(tr("Treinar agora"), onTrain, Modifier.weight(1f), accent = Aka, fill = true)
                    }
                    MoreButton({ menuOpen = true }, description = tr("Mais opções do treino"))
                }
                if (menuOpen) {
                    WorkoutSheet(
                        state, tr(today.day.name), window?.format(),
                        onDismiss = { menuOpen = false },
                        onMarkDone = { onDone(true) },
                        onUndoDone = { onDone(false) },
                        onSkip = { onSkip(true) },
                        onChange = onChange,
                        free = assignment.free, onRest = onRest, onYesterday = onYesterday
                    )
                }
            }
        }
    }
}

@Composable
private fun NextMeal(
    diet: DietPlanFull?,
    slots: List<MealSlot>,
    done: Set<MealType>,
    skipped: Set<MealType>,
    recorded: Map<MealType, Int>,
    extras: List<MealExtra>,
    nowMinutes: Int,
    today: Int,
    onNavigate: (String) -> Unit,
    goal: Goal,
    dayDelta: Double,
    weekSurplus: Int,
    onDone: (MealType, Boolean, Int?) -> Unit,
    onSkip: (MealType, Boolean) -> Unit,
    onAddExtra: (MealFull) -> Unit,
    onRemoveExtra: (Long) -> Unit,
    onYesterday: (() -> Unit)?
) {
    ZenCard(accent = Aka, entranceIndex = 2) {
        if (diet == null) {
            SectionTitle(tr("Próxima refeição"), accent = Aka)
            Spacer(Modifier.height(8.dp))
            Text(tr("Você ainda não tem uma dieta ativa."))
            Spacer(Modifier.height(8.dp))
            ZenButton(tr("Ver dieta"), { onNavigate(Routes.DIET) }, accent = Aka, fill = true, small = true)
            return@ZenCard
        }
        val meals = diet.meals.filter { it.meal.dayOfWeek == today || it.meal.dayOfWeek == 0 }.sortedBy { MealSchedule.timeOf(it.meal.type, slots).totalMinutes }
        // Para saber qual é a próxima, refeição não realizada conta como passada.
        val nextType = MealSchedule.next(meals.map { it.meal.type }, slots, done + skipped, nowMinutes)
        // Sempre abre (e volta, após marcar) na próxima refeição; deslizar mostra as outras do dia.
        val target = meals.indexOfFirst { it.meal.type == nextType }.takeIf { it >= 0 }
            ?: meals.indexOfFirst { it.meal.type !in done && it.meal.type !in skipped }.takeIf { it >= 0 }
            ?: 0
        var menuMeal by remember { mutableStateOf<MealFull?>(null) }
        val pager = rememberPagerState(initialPage = target) { meals.size }
        LaunchedEffect(nextType, meals.size) {
            if (meals.isNotEmpty()) pager.animateScrollToPage(target.coerceIn(0, meals.lastIndex))
        }

        if (meals.isEmpty()) {
            SectionTitle(tr("Próxima refeição"), accent = Aka)
            Spacer(Modifier.height(8.dp))
            Text(tr("A dieta ativa está sem refeições."), color = Zen.p.muted)
            return@ZenCard
        }
        // O título acompanha a refeição que está à vista ao deslizar.
        val nextIndex = meals.indexOfFirst { it.meal.type == nextType }
        val shownIndex = pager.currentPage.coerceIn(0, meals.lastIndex)
        val shownMeal = meals[shownIndex]
        SectionTitle(
            when {
                shownMeal.meal.type in done -> tr("Refeição realizada")
                shownMeal.meal.type in skipped -> tr("Refeição não realizada")
                shownMeal.meal.type == nextType -> tr("Próxima refeição")
                nextIndex >= 0 && shownIndex > nextIndex -> tr("Futuras refeições")
                else -> tr("Refeição pendente")
            },
            accent = Aka
        )
        // Pratos fora do cardápio, refeições puladas e o saldo da semana reajustam as refeições que faltam (o cardápio não muda).
        val adjustment = remember(meals, done, extras, skipped, recorded, goal, dayDelta) {
            DayAdjust.compute(meals, done, extras, skipped, recorded, goal, dayDelta)
        }
        // Ajuste do dia e saldo da semana juntos, numa linha só.
        if (adjustment != DayAdjustment.NONE || weekSurplus != 0) {
            Text(
                tr("Hoje {0} kcal · semana {1} kcal", signed(adjustment.deltaKcal), signed(weekSurplus)),
                color = Zen.p.muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(8.dp))
        HorizontalPager(pager, Modifier.fillMaxWidth(), pageSpacing = 16.dp, verticalAlignment = Alignment.Top) { index ->
            val meal = meals[index]
            val isDone = meal.meal.type in done
            val isSkipped = meal.meal.type in skipped
            val tag = when {
                meal.meal.type == nextType -> tr("PRÓXIMA")
                isDone -> tr("FEITA")
                isSkipped -> tr("NÃO REALIZADA")
                else -> null
            }
            val tagIcon = when {
                meal.meal.type == nextType -> null
                isDone -> ZenIcons.Check
                isSkipped -> ZenIcons.Close
                else -> null
            }
            Column(Modifier.fillMaxWidth()) {
                val cheatKcal = meal.meal.cheatKcal
                // Cabeçalho: situação e nome à esquerda; horário e calorias (já com o ajuste do dia) à direita.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        if (tag != null) IconText(tag, trailing = tagIcon, color = Zen.p.muted, style = MaterialTheme.typography.labelSmall, iconSize = 12.dp)
                        Text(tr(meal.meal.name).uppercase(), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(MealSchedule.timeOf(meal.meal.type, slots).format(), style = MaterialTheme.typography.headlineSmall)
                        if (cheatKcal == null) {
                            Text(
                                tr("{0} kcal", DayAdjust.adjustedKcal(meal, adjustment).roundToInt()),
                                color = Zen.p.muted, style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                val mealExtras = extras.filter { it.type == meal.meal.type }
                // Com um prato extra e sem marcar como feita, o extra tomou o lugar da refeição: o planejado fica esmaecido.
                val replaced = (mealExtras.isNotEmpty() && !isDone) || isSkipped
                if (cheatKcal != null) {
                    Text(tr("Refeição livre · cerca de {0} kcal", cheatKcal), color = Zen.p.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else {
                    // Resumo do prato: os primeiros alimentos.
                    val names = meal.items.take(3).map { tr(it.food.name) }
                    val more = meal.items.size - names.size
                    Text(
                        names.joinToString(" · ") + if (more > 0) "  +$more" else "",
                        color = if (replaced) Zen.p.muted else Zen.p.ink,
                        style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (mealExtras.isNotEmpty()) {
                    // Pratos de fora: o primeiro fica à mostra (toque para remover) e o resto vira contagem.
                    val first = mealExtras.first()
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 40.dp).clickable(role = Role.Button) { onRemoveExtra(first.id) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "+ " + tr(first.name) + if (mealExtras.size > 1) "  · " + tr("mais {0}", mealExtras.size - 1) else "",
                            Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium
                        )
                        IconText(
                            tr("{0} kcal", mealExtras.sumOf { it.kcal }), trailing = ZenIcons.Close,
                            color = Zen.p.muted, style = MaterialTheme.typography.labelLarge, iconSize = 14.dp
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                // Uma fileira só: o botão principal (marcar ou desfazer) e o ⋯ com as ações secundárias.
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isDone) {
                        ZenButton(tr("Desfazer"), { onDone(meal.meal.type, false, null) }, Modifier.weight(1f), accent = Zen.p.card, fill = true)
                    } else if (isSkipped) {
                        ZenButton(tr("Desfazer"), { onSkip(meal.meal.type, false) }, Modifier.weight(1f), accent = Zen.p.card, fill = true)
                    } else {
                        // Grava as calorias que a refeição tem agora (com o ajuste do dia) para o saldo da semana.
                        ZenButton(
                            tr("Feito"), { onDone(meal.meal.type, true, DayAdjust.adjustedKcal(meal, adjustment).roundToInt()) },
                            Modifier.weight(1f), accent = Midori, fill = true, trailing = ZenIcons.Check
                        )
                    }
                    MoreButton({ menuMeal = meal }, description = tr("Mais opções da refeição"))
                }
            }
        }
        menuMeal?.let { meal ->
            val type = meal.meal.type
            MealSheet(
                title = tr(meal.meal.name),
                subtitle = MealSchedule.timeOf(type, slots).format() + " · " +
                    (meal.meal.cheatKcal?.let { tr("{0} kcal", it) } ?: tr("{0} kcal", DayAdjust.adjustedKcal(meal, adjustment).roundToInt())),
                canSkip = type !in done && type !in skipped,
                onDismiss = { menuMeal = null },
                onOther = { onAddExtra(meal) },
                onSkip = { onSkip(type, true) },
                onMenu = { onNavigate(Routes.DIET) },
                onYesterday = onYesterday
            )
        }

        // Linha do dia: verde = feita; toque para ir até aquela refeição (também serve de guia ao deslizar).
        val scope = rememberCoroutineScope()
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                tr("HOJE · {0}/{1}", done.count { t -> meals.any { it.meal.type == t } }, meals.size).replace(" · ", "\n"),
                Modifier.padding(end = 4.dp), color = Zen.p.muted, style = MaterialTheme.typography.labelSmall, maxLines = 2
            )
            meals.forEachIndexed { index, meal ->
                val isDone = meal.meal.type in done
                val isSkipped = meal.meal.type in skipped
                ZenChip(
                    MealSchedule.timeOf(meal.meal.type, slots).format(),
                    isDone,
                    { scope.launch { pager.animateScrollToPage(index) } },
                    Modifier.weight(1f), accent = Midori, compact = true,
                    // Com muitas refeições os chips ficam estreitos demais para o ícone.
                    mark = if (meals.size > 4) null else if (isSkipped) ZenIcons.Close else if (isDone) ZenIcons.Check else null,
                    // A da vez ganha a borda cheia; as outras, a fina.
                    border = if (meal.meal.type == nextType) Zen.look.border else Zen.look.thinBorder
                )
            }
        }
    }
}

/**
 * Água do dia numa faixa só: kanji, total / meta, barra e os botões de um copo (desfazer e +250 ml).
 * Fica baixa de propósito para o Dojo continuar cabendo na tela sem rolagem.
 */
@Composable
private fun WaterCard(ml: Int, goal: Int, onAdd: () -> Unit, onUndo: () -> Unit) {
    val reached = ml >= goal
    ZenCard(accent = Ao, entranceIndex = 0) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            KanjiBadge("水", color = if (reached) Midori else Ao, size = 34.dp)
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(
                    tr("ÁGUA · {0} / {1}", Water.label(ml), Water.label(goal)),
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                ZenProgressBar(Water.fraction(ml, goal), if (reached) Midori else Ao, height = 8.dp)
            }
            if (ml > 0) {
                ZenButton("−", onUndo, accent = Zen.p.card, small = true)
                Spacer(Modifier.width(6.dp))
            }
            ZenButton(tr("+{0} ml", Water.GLASS_ML), onAdd, accent = Ao, small = true)
        }
    }
}

/**
 * Se [title] (como o SectionTitle desenha) e [time] cabem lado a lado em [widthPx]. Antes de a linha ser
 * medida pela primeira vez, supõe que sim.
 */
@Composable
private fun fitsBeside(title: String, time: String, widthPx: Int): Boolean {
    val measurer = rememberTextMeasurer()
    val titleStyle = MaterialTheme.typography.headlineSmall
    val timeStyle = MaterialTheme.typography.labelLarge
    val density = LocalDensity.current
    return remember(title, time, widthPx, titleStyle, timeStyle, density) {
        if (widthPx <= 0) return@remember true
        val t = measurer.measure(title.uppercase(), titleStyle, maxLines = 1, softWrap = false).size.width
        val w = measurer.measure(time, timeStyle, maxLines = 1, softWrap = false).size.width
        // Marcador do título (até 14 dp) e seu espaço (8 dp), mais o espaço antes do horário (8 dp).
        t + w + with(density) { 30.dp.roundToPx() } <= widthPx
    }
}

/** Número com sinal: +120 / −180. */
private fun signed(value: Int): String = if (value > 0) "+$value" else if (value < 0) "−${-value}" else "0"

/** Selo 道 que abre o menu, com o rótulo "Menu" embaixo; um nó só para o leitor de tela. */
@Composable
private fun MenuSeal(onClick: () -> Unit) {
    val description = tr("Abrir menu")
    Column(
        Modifier
            .semantics(mergeDescendants = true) { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        KanjiBadge("道", color = Aka, size = 56.dp)
        Text(tr("Menu").uppercase(), style = MaterialTheme.typography.labelSmall, color = Zen.p.muted)
    }
}
