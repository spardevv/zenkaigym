package com.zenkaigym.ui.screens

import com.zenkaigym.ui.components.IconText
import com.zenkaigym.ui.components.ZenIcon
import com.zenkaigym.ui.components.ZenIcons
import androidx.compose.foundation.layout.Box
import com.zenkaigym.ui.components.ZenFixedHeader
import com.zenkaigym.ui.components.HeaderBar
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.heightIn
import com.zenkaigym.domain.DietMode
import com.zenkaigym.domain.tr
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.zenkaigym.ui.components.AccordionCard
import com.zenkaigym.ui.components.MoreButton
import com.zenkaigym.ui.components.SheetOption
import com.zenkaigym.ui.components.ZenSheet
import com.zenkaigym.ui.components.ZenTab
import com.zenkaigym.ui.components.ZenTabs
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.fillMaxSize
import com.zenkaigym.ui.components.ScrollHints
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkaigym.data.entity.DietPlanFull
import com.zenkaigym.data.entity.Food
import com.zenkaigym.data.entity.FoodCategory
import com.zenkaigym.data.entity.MealFull
import com.zenkaigym.data.entity.MealItemFull
import com.zenkaigym.data.entity.MealSlot
import com.zenkaigym.data.entity.MealType
import com.zenkaigym.data.entity.UserProfile
import com.zenkaigym.domain.CheatDay
import com.zenkaigym.domain.CheatMeal
import com.zenkaigym.domain.CheatRules
import com.zenkaigym.domain.DietPlanner
import com.zenkaigym.domain.Portions
import com.zenkaigym.util.WEEK_DAYS_LONG
import com.zenkaigym.util.WEEK_DAYS_SHORT
import com.zenkaigym.util.todayDayOfWeek
import androidx.compose.runtime.mutableStateMapOf
import com.zenkaigym.domain.MealSchedule
import com.zenkaigym.domain.NutritionTarget
import com.zenkaigym.domain.NutritionCalculator
import com.zenkaigym.ui.ZenViewModel
import com.zenkaigym.ui.components.FoodFormDialog
import com.zenkaigym.ui.components.ConfirmDialog
import com.zenkaigym.ui.components.PickRow
import com.zenkaigym.ui.components.SectionTitle
import com.zenkaigym.ui.components.StatPill
import com.zenkaigym.ui.components.Stepper
import com.zenkaigym.ui.components.TimeChip
import com.zenkaigym.ui.components.ZenButton
import com.zenkaigym.ui.components.ZenCard
import com.zenkaigym.ui.components.ZenChip
import com.zenkaigym.ui.components.ZenDialog
import com.zenkaigym.ui.components.ZenField
import com.zenkaigym.ui.components.ZenPage
import com.zenkaigym.ui.components.currentWindowLayout
import com.zenkaigym.ui.components.ZenTimePickerDialog
import com.zenkaigym.ui.components.accent
import com.zenkaigym.ui.components.shortLabel
import com.zenkaigym.ui.theme.Daidai
import com.zenkaigym.ui.theme.Aka
import com.zenkaigym.ui.theme.Ao
import com.zenkaigym.ui.theme.Ki
import com.zenkaigym.ui.theme.Midori
import com.zenkaigym.ui.theme.Sakura
import com.zenkaigym.ui.theme.Zen
import kotlin.math.roundToInt


/** Refeições de um dia; planos antigos (dia 0) valem para todos os dias. */
private fun DietPlanFull.mealsOf(day: Int) = meals.filter { it.meal.dayOfWeek == day || it.meal.dayOfWeek == 0 }

private fun MealFull.kcal(): Int =
    meal.cheatKcal ?: items.sumOf { it.food.kcalPer100 * it.item.grams / 100 }.roundToInt()

private fun MealFull.protein(): Int =
    if (meal.cheatKcal != null) 0 else items.sumOf { it.food.proteinPer100 * it.item.grams / 100 }.roundToInt()

@Composable
fun DietScreen(viewModel: ZenViewModel, onBack: () -> Unit) {
    val proposed by viewModel.proposedDiet.collectAsStateWithLifecycle()
    val active by viewModel.activeDiet.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val suggested by viewModel.suggestedTarget.collectAsStateWithLifecycle()
    val slots by viewModel.mealSlots.collectAsStateWithLifecycle()
    val foods by viewModel.foods.collectAsStateWithLifecycle()
    val recipes by viewModel.recipes.collectAsStateWithLifecycle()
    val done by viewModel.mealsDone.collectAsStateWithLifecycle()
    val skipped by viewModel.mealsSkipped.collectAsStateWithLifecycle()
    val clock by viewModel.clock.collectAsStateWithLifecycle()
    val shown = proposed ?: active
    val isProposal = proposed != null

    // Sem nenhum plano ainda, já deixa uma sugestão pronta: o usuário só revisa e aceita.
    LaunchedEffect(Unit) { viewModel.ensureDietSuggestion() }

    var editingId by remember { mutableStateOf<Long?>(null) }
    var addingTo by remember { mutableStateOf<Long?>(null) }
    // Saveable como a refeição aberta: girar a tela não volta para hoje deixando o estado do acordeão de outro dia.
    var day by rememberSaveable { mutableStateOf(todayDayOfWeek()) }
    var setup by remember { mutableStateOf(false) }
    var shopping by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    // Refeição aberta: null = ainda o padrão (a próxima de hoje ou a primeira); CLOSED = a pessoa fechou todas.
    // Trocar de dia volta ao padrão: fechar tudo na segunda não deixa a terça fechada.
    var openMealId by rememberSaveable { mutableStateOf<Long?>(null) }
    // Compra-se para o cardápio em uso; a proposta só entra se ainda não há um ativo.
    val shoppingPlan = active ?: shown

    ZenPage {
      Column(Modifier.fillMaxSize()) {
        ZenFixedHeader(
            tr("Dieta"), "食", accent = Midori, back = { HeaderBar(onBack) },
            actions = {
                if (shoppingPlan != null) {
                    ZenButton(
                        "", { shopping = true }, accent = Zen.p.card, small = true, leading = ZenIcons.Cart,
                        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = tr("Lista de compras") }
                    )
                    Spacer(Modifier.width(6.dp))
                }
                MoreButton({ menuOpen = true })
            },
            // Com o carrinho e o "…", o selo só cabe ao lado do título a partir desta largura.
            showSeal = shoppingPlan == null || currentWindowLayout.widthDp >= 400
        )
        ZenTabs(DietTab.entries.map { ZenTab(tr(it.pt), Midori) }, tabIndex, { tabIndex = it })
        Spacer(Modifier.height(10.dp))
        val tab = DietTab.entries[tabIndex.coerceIn(0, DietTab.entries.lastIndex)]
        Box(Modifier.weight(1f)) {
        if (tab == DietTab.FOODS) FoodsTab(viewModel)
        else if (tab == DietTab.RECIPES) RecipesTab(viewModel)
        else {
        val listState = rememberLazyListState()
        LaunchedEffect(tabIndex) { listState.scrollToItem(0) }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = currentWindowLayout.gutter, end = currentWindowLayout.gutter, top = 4.dp, bottom = currentWindowLayout.gutter),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (tab) {
                DietTab.MENU -> {
                    item(key = "plan") {
                        PlanCard(shown, isProposal, hasActive = active != null, slots = slots, viewModel = viewModel, onSetup = { setup = true })
                    }
                    if (shown != null) {
                        item(key = "days") { DayPicker(shown, day) { day = it; openMealId = null } }
                        item(key = "day-summary") { DaySummary(shown, day, slots) }
                        val meals = shown.mealsOf(day).sortedBy { it.meal.position }
                        // Hoje abre a próxima refeição; nos outros dias (ou sem próxima), a primeira.
                        val nextType = if (day == todayDayOfWeek())
                            MealSchedule.next(meals.map { it.meal.type }, slots, done + skipped, clock.minutes) else null
                        val defaultId = (meals.firstOrNull { it.meal.type == nextType } ?: meals.firstOrNull())?.meal?.id
                        val openId = when {
                            openMealId == CLOSED -> null
                            meals.any { it.meal.id == openMealId } -> openMealId
                            else -> defaultId
                        }
                        items(meals, key = { it.meal.id }) { meal ->
                            val cheat = meal.meal.cheatKcal
                            val time = MealSchedule.timeOf(meal.meal.type, slots).format()
                            // Ao trocar de dia ou mudar o número de refeições, os cartões deslizam para o lugar.
                            AccordionCard(
                                tr(meal.meal.name).uppercase(), "$time · ${tr("{0} kcal", cheat ?: meal.kcal())}",
                                expanded = meal.meal.id == openId,
                                onToggle = { openMealId = if (meal.meal.id == openId) CLOSED else meal.meal.id },
                                accent = if (cheat != null) Aka else null,
                                modifier = Modifier.animateItem()
                            ) {
                                MealItems(meal, onEdit = { editingId = it }, onAdd = { addingTo = meal.meal.id })
                            }
                        }
                    }
                }
                DietTab.TARGET -> {
                    profile?.let { p -> item(key = "target") { TargetCard(p, suggested, viewModel) } }
                    item(key = "schedule") { ScheduleCard(slots, viewModel) }
                }
                DietTab.FOODS, DietTab.RECIPES -> Unit
            }
        }
        ScrollHints(listState.canScrollBackward, listState.canScrollForward, Modifier.fillMaxSize())
        }
        }
      }
    }

    if (menuOpen) {
        ZenSheet(onDismiss = { menuOpen = false }, accent = Midori, title = tr("Dieta")) {
            SheetOption(tr("Novo cardápio…"), tr("Monta um cardápio novo para a semana."), { setup = true })
        }
    }

    if (shopping) {
        if (shoppingPlan == null) shopping = false
        else ShoppingListDialog(shoppingPlan, recipes) { shopping = false }
    }

    if (setup) {
        val goal = (profile?.targetKcal ?: suggested?.kcal) ?: shown?.plan?.kcal
        WeekSetupDialog(
            slots = slots, goalKcal = goal, initial = shown?.cheatDay(),
            onDismiss = { setup = false },
            onCreate = { mode, cheat, catalog -> viewModel.createWeek(mode, cheat, catalog); setup = false; tabIndex = DietTab.MENU.ordinal }
        )
    }

    // As janelas procuram o item/refeição no plano atual, então refletem cada alteração na hora.
    val items = shown?.meals?.flatMap { m -> m.items.map { m to it } }.orEmpty()
    editingId?.let { id ->
        val pair = items.firstOrNull { it.second.item.id == id }
        if (pair == null) editingId = null
        else FoodItemDialog(pair.first, pair.second, foods, viewModel) { editingId = null }
    }
    addingTo?.let { id ->
        val meal = shown?.meals?.firstOrNull { it.meal.id == id }
        if (meal == null) addingTo = null
        else AddFoodDialog(meal, foods, viewModel) { addingTo = null }
    }
}

// ---- Meta diária ----

@Composable
private fun TargetCard(profile: UserProfile, suggested: NutritionTarget?, viewModel: ZenViewModel) {
    val kcal = profile.targetKcal
    val protein = profile.targetProtein
    val accepted = if (kcal != null && protein != null) {
        NutritionTarget(kcal, protein, profile.targetCarbs ?: 0, profile.targetFat ?: 0)
    } else null
    val shown = accepted ?: suggested ?: return
    var editing by remember { mutableStateOf(false) }
    var kcalText by remember(shown) { mutableStateOf(shown.kcal.toString()) }
    var proteinText by remember(shown) { mutableStateOf(shown.protein.toString()) }
    var invalid by remember { mutableStateOf(false) }

    ZenCard(accent = Midori, entranceIndex = 0) {
        SectionTitle(if (accepted != null) tr("Sua meta diária") else tr("Meta sugerida"), accent = Midori)
        if (accepted == null) {
            Spacer(Modifier.height(4.dp))
            Text(tr("Calculada com seu corpo, objetivo e tempo de treino. Aceite ou ajuste."), color = Zen.p.muted)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatPill("kcal", "${shown.kcal}", Modifier.weight(1f), Aka)
            StatPill(tr("proteína"), "${shown.protein}g", Modifier.weight(1f), Ki)
            StatPill(tr("carbo"), "${shown.carbs}g", Modifier.weight(1f), Ao)
            StatPill(tr("gordura"), "${shown.fat}g", Modifier.weight(1f), Midori)
        }
        val minKcal = NutritionCalculator.minKcal(profile.sex)
        val kcalInView = if (editing) kcalText.trim().toIntOrNull() ?: shown.kcal else shown.kcal
        if (kcalInView <= minKcal) {
            Spacer(Modifier.height(8.dp))
            Text(tr("Abaixo de {0} kcal por dia, só com acompanhamento de nutricionista.", minKcal), color = Zen.p.muted)
        }
        Spacer(Modifier.height(12.dp))
        if (editing) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ZenField(tr("Calorias"), kcalText, { kcalText = it; invalid = false }, Modifier.weight(1f), KeyboardType.Number, imeAction = ImeAction.Next)
                ZenField(tr("Proteína (g)"), proteinText, { proteinText = it; invalid = false }, Modifier.weight(1f), KeyboardType.Number)
            }
            if (invalid) {
                Spacer(Modifier.height(6.dp))
                Text(tr("Use de 800 a 6000 kcal e de 20 a 500 g de proteína."), color = Aka, style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(10.dp))
            ZenButton(tr("Salvar minha meta"), {
                val k = kcalText.trim().toIntOrNull()
                val p = proteinText.trim().toIntOrNull()
                if (k != null && p != null && k in 800..6000 && p in 20..500) {
                    viewModel.acceptCustomTarget(k, p)
                    editing = false
                } else invalid = true
            }, accent = Midori, fill = true)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (accepted == null && suggested != null) ZenButton(tr("Aceitar"), { viewModel.acceptTarget(suggested) }, accent = Midori)
                ZenButton(tr("Ajustar"), { editing = true }, accent = Sakura)
                if (accepted != null && suggested != null && (suggested.kcal != accepted.kcal || suggested.protein != accepted.protein)) {
                    ZenButton(tr("Usar sugerida"), { viewModel.acceptTarget(suggested) }, accent = Zen.p.card)
                }
            }
        }
    }
}

// ---- Agenda de refeições ----

@Composable
internal fun ScheduleCard(slots: List<MealSlot>, viewModel: ZenViewModel) {
    var picker by remember { mutableStateOf<MealType?>(null) }
    ZenCard(accent = Midori, entranceIndex = 1) {
        SectionTitle(tr("Refeições por dia"), accent = Midori)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (MealSchedule.MIN_MEALS..MealSchedule.MAX_MEALS).forEach { n ->
                ZenChip("$n", slots.size == n, { viewModel.setMealCount(n) }, Modifier.weight(1f), accent = Midori)
            }
        }
        Spacer(Modifier.height(10.dp))
        slots.sortedBy { it.position }.forEach { slot ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(slot.type.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                TimeChip(MealSchedule.timeOf(slot.type, slots).format(), { picker = slot.type })
            }
        }
    }
    picker?.let { type ->
        ZenTimePickerDialog(
            title = type.label,
            initial = MealSchedule.timeOf(type, slots),
            onDismiss = { picker = null },
            onConfirm = { viewModel.setMealTime(type, it.format()); picker = null }
        )
    }
}

// ---- Plano ----

private fun DietPlanFull.cheatDay(): CheatDay? {
    val day = plan.cheatDay ?: return null
    val cheat = meals.filter { it.meal.dayOfWeek == day && it.meal.cheatKcal != null }
    if (cheat.isEmpty()) return null
    return CheatDay(day, cheat.map { CheatMeal(it.meal.type, it.meal.cheatKcal ?: 0) })
}

@Composable
private fun PlanCard(
    shown: DietPlanFull?,
    isProposal: Boolean,
    hasActive: Boolean,
    slots: List<MealSlot>,
    viewModel: ZenViewModel,
    onSetup: () -> Unit
) {
    if (shown == null) {
        ZenCard(accent = Midori, entranceIndex = 2) {
            SectionTitle(tr("Sem cardápio ainda"), accent = Midori)
            Spacer(Modifier.height(6.dp))
            Text(tr("Preencha o perfil e tenha alimentos cadastrados para montar o cardápio da semana."))
            Spacer(Modifier.height(12.dp))
            ZenButton(tr("Montar cardápio da semana"), onSetup, accent = Midori, fill = true)
        }
        return
    }
    val stale = shown.meals.map { it.meal.type }.toSet() != slots.map { it.type }.toSet()
    ZenCard(accent = Midori, entranceIndex = 2) {
        Text(if (isProposal) tr("CARDÁPIO DA SEMANA · REVISE E ACEITE") else tr("CARDÁPIO DA SEMANA ATIVO"), style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(4.dp))
        WeekTotals(shown)
        if (stale) {
            Spacer(Modifier.height(8.dp))
            Text(tr("Você mudou a quantidade de refeições. Monte um novo cardápio para aplicar."), color = Aka, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(10.dp))
        Text(tr("Escolha o dia abaixo. Toque num alimento para trocar, ajustar ou remover."), color = Zen.p.muted)
        Spacer(Modifier.height(10.dp))
        if (isProposal) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ZenButton(tr("Aceitar"), { viewModel.acceptDiet(shown.plan.id) }, Modifier.weight(1f), accent = Midori, fill = true)
                ZenButton(tr("Outra"), viewModel::generateDiet, Modifier.weight(1f), accent = Sakura, fill = true)
            }
            if (hasActive) {
                Spacer(Modifier.height(8.dp))
                ZenButton(tr("Manter a ativa"), viewModel::discardDiet, fill = true, accent = Zen.p.card, small = true)
            }
        }
    }
}

/** Média diária da semana contra a meta. */
@Composable
internal fun WeekTotals(plan: DietPlanFull) {
    val perDay = (1..7).map { d -> plan.mealsOf(d).sumOf { it.kcal() } }
    val avg = perDay.average().roundToInt()
    Text(tr("Semana: média de {0} kcal/dia · meta {1}", avg, plan.plan.kcal), style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun DayPicker(plan: DietPlanFull, day: Int, onSelect: (Int) -> Unit) {
    val cheatDay = plan.plan.cheatDay
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Zen.week.days.forEach { dow ->
                val label = WEEK_DAYS_SHORT[dow - 1]
                ZenChip(
                    label, day == dow, { onSelect(dow) }, Modifier.weight(1f), accent = if (dow == cheatDay) Aka else Midori,
                    compact = true, mark = if (dow == cheatDay) ZenIcons.Star else null
                )
            }
        }
        if (cheatDay != null) {
            IconText(
                tr("Dia do lixo: {0}", WEEK_DAYS_LONG[cheatDay - 1]), leading = ZenIcons.Star,
                color = Zen.p.muted, style = MaterialTheme.typography.labelSmall, iconSize = 12.dp
            )
        }
    }
}

/** Total do dia escolhido e quanto ele deveria somar (a compensação do dia do lixo muda a meta dos outros dias). */
@Composable
private fun DaySummary(plan: DietPlanFull, day: Int, slots: List<MealSlot>) {
    val meals = plan.mealsOf(day)
    val kcal = meals.sumOf { it.kcal() }
    val protein = meals.sumOf { it.protein() }
    val cheat = plan.cheatDay()
    val types = slots.map { it.type }
    val isCheatDay = cheat != null && day == cheat.dayOfWeek
    val dayGoal = if (cheat != null) CheatRules.dayTarget(plan.plan.kcal, types, cheat.meals, isCheatDay) else plan.plan.kcal
    ZenCard(accent = if (isCheatDay) Aka else Midori, entranceIndex = -1) {
        Text(WEEK_DAYS_LONG[day - 1].uppercase() + if (isCheatDay) tr(" · DIA DO LIXO") else "", style = MaterialTheme.typography.titleMedium)
        Text(tr("{0} kcal · {1} g proteína · meta do dia {2} kcal", kcal, protein, dayGoal), color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium)
        if (cheat != null && !isCheatDay) {
            val comp = CheatRules.compensationPerDay(plan.plan.kcal, types, cheat.meals)
            if (comp > 0) Text(tr("−{0} kcal para compensar o dia do lixo", comp), color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

// ---- Montagem do cardápio semanal ----

/** Escolhe como montar a semana (sugestão ou à mão) e, se quiser, o dia do lixo com suas refeições livres. */
@Composable
internal fun WeekSetupDialog(
    slots: List<MealSlot>,
    goalKcal: Int?,
    initial: CheatDay?,
    onDismiss: () -> Unit,
    onCreate: (mode: DietMode, cheat: CheatDay?, catalog: Boolean) -> Unit
) {
    val types = remember(slots) { slots.sortedBy { it.position }.map { it.type } }
    val goal = goalKcal ?: 2000
    val limit = CheatRules.limit(goal)
    var mode by remember { mutableStateOf(DietMode.SUGGESTED) }
    var catalog by remember { mutableStateOf(true) }
    val manual = mode == DietMode.MANUAL
    var useCheat by remember { mutableStateOf(initial != null) }
    var cheatDay by remember { mutableStateOf(initial?.dayOfWeek ?: 6) }
    val kcalByType = remember {
        mutableStateMapOf<MealType, Int>().apply { initial?.meals?.filter { it.type in types }?.forEach { put(it.type, it.kcal) } }
    }
    val chosen = types.filter { it in kcalByType }.map { CheatMeal(it, kcalByType.getValue(it)) }
    val total = chosen.sumOf { it.kcal }
    val comp = CheatRules.compensationPerDay(goal, types, chosen)

    ZenDialog(tr("Cardápio da semana"), onDismiss, accent = Midori, footer = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ZenButton(if (manual) tr("Criar em branco") else tr("Montar cardápio"), {
                val cheat = if (useCheat && chosen.isNotEmpty()) CheatDay(cheatDay, chosen) else null
                onCreate(mode, cheat, catalog)
            }, Modifier.weight(1f), accent = Midori, fill = true)
            ZenButton(tr("Cancelar"), onDismiss, Modifier.weight(1f), accent = Zen.p.card, fill = true)
        }
    }) {
        Text(tr("COMO MONTAR"), color = Zen.p.muted, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ZenChip(tr("Sugestão"), mode == DietMode.SUGGESTED, { mode = DietMode.SUGGESTED }, Modifier.weight(1f), accent = Midori, compact = true)
            ZenChip(tr("Com receitas"), mode == DietMode.RECIPES, { mode = DietMode.RECIPES }, Modifier.weight(1f), accent = Midori, compact = true)
            ZenChip(tr("À mão"), manual, { mode = DietMode.MANUAL }, Modifier.weight(1f), accent = Midori, compact = true)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            when (mode) {
                DietMode.MANUAL -> tr("Cria a semana em branco: você adiciona os alimentos de cada refeição.")
                DietMode.RECIPES -> tr("Almoço e jantar viram marmitas: uma receita com arroz ou macarrão e feijão. No café e nos lanches, uma receita com fruta.")
                DietMode.SUGGESTED -> tr("O app monta os sete dias variando os pratos com seus alimentos. Dá para ajustar depois.")
            },
            color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium
        )
        if (mode == DietMode.RECIPES) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ZenChip(tr("Minhas + catálogo"), catalog, { catalog = true }, Modifier.weight(1f), accent = Daidai, compact = true)
                ZenChip(tr("Só as minhas"), !catalog, { catalog = false }, Modifier.weight(1f), accent = Daidai, compact = true)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                if (catalog) tr("As receitas do catálogo entram nas suas, com os alimentos que faltarem.")
                else tr("Usa só as receitas que você já salvou."),
                color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(tr("DIA DO LIXO"), color = Zen.p.muted, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ZenChip(tr("Não"), !useCheat, { useCheat = false }, Modifier.weight(1f), accent = Midori, compact = true)
            ZenChip(tr("Sim"), useCheat, { useCheat = true }, Modifier.weight(1f), accent = Aka, compact = true)
        }
        if (useCheat) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Zen.week.days.forEach { dow ->
                    ZenChip(WEEK_DAYS_SHORT[dow - 1], cheatDay == dow, { cheatDay = dow }, Modifier.weight(1f), accent = Aka, compact = true)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(tr("REFEIÇÕES FORA DA DIETA"), color = Zen.p.muted, style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(4.dp))
            types.forEach { type ->
                val on = type in kcalByType
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    ZenChip(type.label, on, {
                        if (on) kcalByType.remove(type)
                        else {
                            val room = (limit - total).coerceAtLeast(0)
                            val suggestion = (goal * DietPlanner.shareOf(type, types) * 1.5 / 50).roundToInt() * 50
                            kcalByType[type] = suggestion.coerceAtMost(room / 10 * 10)
                        }
                    }, Modifier.weight(1f), accent = Aka, compact = true)
                }
                if (on) {
                    Stepper(
                        "${kcalByType.getValue(type)} kcal",
                        onMinus = { kcalByType[type] = (kcalByType.getValue(type) - 50).coerceAtLeast(0) },
                        onPlus = { if (total + 50 <= limit) kcalByType[type] = kcalByType.getValue(type) + 50 },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                tr("Livres: {0} de no máximo {1} kcal (sua meta diária).", total, limit),
                color = if (total >= limit) Aka else Zen.p.muted, style = MaterialTheme.typography.bodyMedium
            )
            if (chosen.isNotEmpty()) {
                Text(
                    if (comp > 0) tr("Os outros 6 dias perdem cerca de {0} kcal cada para compensar.", comp)
                    else tr("Sem compensação: as refeições livres não passam do que a dieta teria."),
                    color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

/** Conteúdo da refeição aberta na sanfona: toque numa linha abre a troca; "+ Adicionar" soma um alimento. */
@Composable
private fun MealItems(meal: MealFull, onEdit: (Long) -> Unit, onAdd: () -> Unit) {
    if (meal.meal.cheatKcal != null) {
        Spacer(Modifier.height(6.dp))
        Text(tr("Refeição livre · cerca de {0} kcal", meal.meal.cheatKcal), color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium)
        Text(tr("Fora da dieta: coma o que quiser, sem passar desse valor."), color = Zen.p.muted)
        return
    }
    Spacer(Modifier.height(6.dp))
    if (meal.items.isEmpty()) {
        Text(tr("Nenhum alimento ainda. Toque em + Adicionar."), color = Zen.p.muted)
    }
    meal.items.forEach { entry ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { onEdit(entry.item.id) }.padding(vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(tr(entry.food.name), style = MaterialTheme.typography.bodyLarge)
                Text("${Portions.text(entry.food, entry.item.grams)} · ${entry.food.category.label}", color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium)
            }
            ZenIcon(ZenIcons.Swap, size = 20.dp, color = Zen.p.muted)
        }
    }
    Spacer(Modifier.height(6.dp))
    ZenButton(tr("+ Adicionar"), onAdd, accent = Ao, small = true)
}

/** Abas internas da Dieta. */
private enum class DietTab(val pt: String) { MENU("Cardápio"), TARGET("Meta"), RECIPES("Receitas"), FOODS("Alimentos") }

private const val CLOSED = -1L

// ---- Janelas de troca ----

/** Ajustar quantidade, trocar por outro alimento (sugerido ou cadastrado na hora) ou remover. */
@Composable
private fun FoodItemDialog(meal: MealFull, entry: MealItemFull, foods: List<Food>, viewModel: ZenViewModel, onClose: () -> Unit) {
    val food = entry.food
    val grams = entry.item.grams
    var registering by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    var showRecipe by remember { mutableStateOf(false) }
    val recipes by viewModel.recipes.collectAsStateWithLifecycle()
    val recipe = recipes.firstOrNull { it.food.id == food.id }
    val alternatives = remember(foods, food.id, meal.meal.type) {
        DietPlanner.alternatives(foods, food.category, meal.meal.type, excludeId = food.id)
    }

    ZenDialog(tr(food.name), onClose, accent = food.category.accent(), footerReserve = 120, footer = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ZenButton(tr("+ Cadastrar outro"), { registering = true }, Modifier.weight(1f), accent = Ao, fill = true, small = true)
            ZenButton(tr("Remover"), { removing = true }, Modifier.weight(1f), accent = Aka, fill = true, small = true)
        }
        Spacer(Modifier.height(8.dp))
        ZenButton(tr("Fechar"), onClose, accent = Zen.p.card, fill = true, small = true)
    }) {
        val step = Portions.stepGrams(food)
        Stepper(
            Portions.text(food, grams),
            onMinus = { viewModel.setMealItemGrams(entry.item.id, grams - step) },
            onPlus = { viewModel.setMealItemGrams(entry.item.id, grams + step) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(4.dp))
        Text(
            tr("{0} kcal · {1} g proteína", (food.kcalPer100 * grams / 100).roundToInt(), (food.proteinPer100 * grams / 100).roundToInt()),
            color = Zen.p.muted
        )
        if (recipe != null) {
            Spacer(Modifier.height(8.dp))
            ZenButton(tr("Ver receita"), { showRecipe = true }, accent = Daidai, small = true)
        }
        Spacer(Modifier.height(14.dp))
        Text(tr("TROCAR POR ({0})", food.category.label.uppercase()), color = Zen.p.muted, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(4.dp))
        if (alternatives.isEmpty()) Text(tr("Nenhuma outra opção cadastrada."), color = Zen.p.muted)
        alternatives.forEach { alt ->
            val equivalent = DietPlanner.equivalentGrams(food, grams, alt)
            PickRow(tr(alt.name), tr("{0} kcal/100 g", alt.kcalPer100.toInt()), "≈ ${Portions.text(alt, equivalent)}", alt.category.accent()) {
                viewModel.replaceFood(entry.item.id, food, grams, alt)
                onClose()
            }
        }
    }

    if (showRecipe && recipe != null) {
        RecipeDetailDialog(recipe, viewModel, onEdit = { showRecipe = false }, onClose = { showRecipe = false })
    }
    if (removing) {
        ConfirmDialog(
            tr("Remover alimento?"), tr("{0} sai desta refeição.", tr(food.name)), tr("Remover"),
            onConfirm = { viewModel.removeMealItem(entry.item.id); removing = false; onClose() },
            onDismiss = { removing = false }
        )
    }

    if (registering) {
        FoodFormDialog(
            initial = null,
            fixedCategory = food.category,
            onDismiss = { registering = false },
            onSave = {
                viewModel.createFoodAndReplace(it, entry.item.id, food, grams)
                registering = false
                onClose()
            }
        )
    }
}

/** Escolhe um alimento (por categoria) para somar à refeição. */
@Composable
private fun AddFoodDialog(meal: MealFull, foods: List<Food>, viewModel: ZenViewModel, onClose: () -> Unit) {
    var category by remember { mutableStateOf(FoodCategory.PROTEIN) }
    var registering by remember { mutableStateOf(false) }
    val options = remember(foods, category, meal.meal.type) { DietPlanner.alternatives(foods, category, meal.meal.type) }

    ZenDialog(tr("Adicionar · {0}", tr(meal.meal.name)), onClose, accent = category.accent(), footer = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ZenButton(tr("+ Cadastrar novo"), { registering = true }, Modifier.weight(1f), accent = Ao, fill = true, small = true)
            ZenButton(tr("Fechar"), onClose, Modifier.weight(1f), accent = Zen.p.card, fill = true, small = true)
        }
    }) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FoodCategory.entries.forEach {
                ZenChip(it.shortLabel(), category == it, { category = it }, Modifier.weight(1f), accent = it.accent(), compact = true)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (options.isEmpty()) Text(tr("Nenhum alimento nesta categoria."), color = Zen.p.muted)
        options.forEach { food ->
            PickRow(tr(food.name), tr("{0} kcal/100 g", food.kcalPer100.toInt()), Portions.text(food, DietPlanner.defaultGrams(food)), food.category.accent()) {
                viewModel.addFoodToMeal(meal.meal.id, food)
                onClose()
            }
        }
    }

    if (registering) {
        FoodFormDialog(
            initial = null,
            fixedCategory = category,
            onDismiss = { registering = false },
            onSave = {
                viewModel.createFoodAndAdd(it, meal.meal.id)
                registering = false
                onClose()
            }
        )
    }
}
