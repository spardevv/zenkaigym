package com.zenkaigym.ui.screens

import com.zenkaigym.domain.plural
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkaigym.data.CatalogRecipe
import com.zenkaigym.data.RecipeCatalog
import com.zenkaigym.data.entity.DietPlanFull
import com.zenkaigym.data.entity.Food
import com.zenkaigym.data.entity.FoodCategory
import com.zenkaigym.data.entity.MealType
import com.zenkaigym.data.entity.RecipeFull
import com.zenkaigym.data.repo.ZenRepository
import com.zenkaigym.domain.DietPlanner
import com.zenkaigym.domain.Macros
import com.zenkaigym.domain.Portions
import com.zenkaigym.domain.RecipeMath
import com.zenkaigym.domain.tr
import com.zenkaigym.ui.ZenViewModel
import com.zenkaigym.ui.components.ConfirmDialog
import com.zenkaigym.ui.components.KanjiBadge
import com.zenkaigym.ui.components.PickRow
import com.zenkaigym.ui.components.ScrollHints
import com.zenkaigym.ui.components.SectionTitle
import com.zenkaigym.ui.components.Stepper
import com.zenkaigym.ui.components.ZenButton
import com.zenkaigym.ui.components.ZenCard
import com.zenkaigym.ui.components.ZenChip
import com.zenkaigym.ui.components.ZenDialog
import com.zenkaigym.ui.components.ZenField
import com.zenkaigym.ui.components.accent
import com.zenkaigym.ui.components.currentWindowLayout
import com.zenkaigym.ui.components.fmt
import com.zenkaigym.ui.components.shortLabel
import com.zenkaigym.ui.theme.Aka
import com.zenkaigym.ui.theme.Ao
import com.zenkaigym.ui.theme.Daidai
import com.zenkaigym.ui.theme.Midori
import com.zenkaigym.ui.theme.Zen
import com.zenkaigym.util.WEEK_DAYS_SHORT
import com.zenkaigym.util.todayDayOfWeek
import kotlin.math.roundToInt

/** Filtro de refeição da aba Receitas. */
private enum class RecipeFilter(val pt: String, val types: Set<MealType>) {
    ALL("Todas", MealType.entries.toSet()),
    BREAKFAST("Café", setOf(MealType.BREAKFAST)),
    MAIN("Marmita", setOf(MealType.LUNCH, MealType.DINNER)),
    SNACK("Lanche", setOf(MealType.SNACK_AM, MealType.SNACK_PM)),
    SUPPER("Ceia", setOf(MealType.SUPPER))
}

private const val RECIPE_KANJI = "料"

/** Porção de referência para mostrar macros: uma unidade, ou 100 g se a receita não tem unidade. */
private fun portionGrams(food: Food): Int = (Portions.unitGrams(food) ?: 100.0).roundToInt()

private fun macrosLine(m: Macros) =
    tr("{0} kcal · P {1} · C {2} · G {3}", m.kcal.roundToInt(), m.protein.roundToInt(), m.carbs.roundToInt(), m.fat.roundToInt())

private fun mealsText(types: Set<MealType>) = types.sortedBy { it.ordinal }.joinToString(" · ") { it.label }

/**
 * Aba Receitas da Dieta: as suas (com ficha técnica e macros calculados) e o catálogo de receitas fit do app.
 * Adicionar uma do catálogo cria os alimentos que faltam; as receitas entram no cardápio à mão ou no "Com receitas".
 */
@Composable
fun RecipesTab(viewModel: ZenViewModel) {
    val recipes by viewModel.recipes.collectAsStateWithLifecycle()
    val foods by viewModel.foods.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(RecipeFilter.ALL) }
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editing by remember { mutableStateOf<RecipeFull?>(null) }
    var creating by remember { mutableStateOf(false) }
    var catalogOpen by remember { mutableStateOf<CatalogRecipe?>(null) }

    val mine = recipes.filter { r -> RecipeMath.decodeMeals(r.recipe.mealTypes).any { it in filter.types } || filter == RecipeFilter.ALL }
    val installed = recipes.mapNotNull { it.recipe.catalogKey }.toSet()
    val catalog = RecipeCatalog.all.filter { it.key !in installed && it.meals.any { t -> t in filter.types } }
    val foodNames = remember(foods) { foods.map { it.name }.toSet() }

    Box(Modifier.fillMaxSize()) {
        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = currentWindowLayout.gutter, end = currentWindowLayout.gutter, top = 4.dp, bottom = currentWindowLayout.gutter),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ZenButton(tr("+ Nova receita"), { creating = true }, accent = Daidai, fill = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        RecipeFilter.entries.forEach {
                            ZenChip(tr(it.pt), filter == it, { filter = it }, Modifier.weight(1f), accent = Daidai, compact = true)
                        }
                    }
                }
            }
            item(key = "mine-title") { SectionTitle(tr("Minhas receitas"), accent = Daidai, modifier = Modifier.padding(top = 4.dp)) }
            if (mine.isEmpty()) {
                item(key = "mine-empty") {
                    ZenCard(entranceIndex = -1) {
                        Text(tr("Nenhuma receita ainda."), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(tr("Crie a sua com os seus alimentos ou adicione uma do catálogo abaixo. No cardápio \"Com receitas\", o app usa as suas e as do catálogo."), color = Zen.p.muted)
                    }
                }
            }
            items(mine, key = { "r-${it.recipe.id}" }) { r ->
                RecipeCard(
                    name = tr(r.food.name),
                    detail = macrosLine(Macros.of(r.food, portionGrams(r.food).toDouble())) + " · " + portionLabel(r.food),
                    meals = mealsText(RecipeMath.decodeMeals(r.recipe.mealTypes)),
                    badge = null,
                    modifier = Modifier.animateItem(),
                    onClick = { openId = r.recipe.id }
                )
            }
            if (catalog.isNotEmpty()) {
                item(key = "catalog-title") { SectionTitle(tr("Catálogo"), accent = Midori, modifier = Modifier.padding(top = 8.dp)) }
                items(catalog, key = { "c-${it.key}" }) { c ->
                    val missing = c.ingredients.count { it.food !in foodNames }
                    val preview = catalogPreview(c, foods)
                    RecipeCard(
                        name = tr(c.name),
                        detail = macrosLine(preview) + " · " + catalogPortionLabel(c),
                        meals = mealsText(c.meals),
                        badge = if (missing > 0) plural(missing, tr("falta 1 alimento"), tr("faltam {0} alimentos", missing)) else tr("você tem tudo"),
                        modifier = Modifier.animateItem(),
                        onClick = { catalogOpen = c }
                    )
                }
            }
        }
        ScrollHints(listState.canScrollBackward, listState.canScrollForward, Modifier.fillMaxSize())
    }

    openId?.let { id ->
        val r = recipes.firstOrNull { it.recipe.id == id }
        if (r == null) openId = null
        else RecipeDetailDialog(r, viewModel, onEdit = { editing = r; openId = null }, onClose = { openId = null })
    }
    catalogOpen?.let { c ->
        CatalogRecipeDialog(c, foods, onAdd = {
            viewModel.addCatalogRecipe(c) { id -> openId = id }
            catalogOpen = null
        }, onClose = { catalogOpen = null })
    }
    if (creating) RecipeEditorDialog(null, foods, recipes, viewModel, onSaved = { openId = it }, onClose = { creating = false })
    editing?.let { r -> RecipeEditorDialog(r, foods, recipes, viewModel, onSaved = { openId = it }, onClose = { editing = null }) }
}

private fun portionLabel(food: Food): String =
    Portions.unitGrams(food)?.let { tr("1 {0} ({1} g)", tr(food.unitLabel.orEmpty()), it.fmt()) } ?: tr("100 g")

private fun catalogPortionLabel(c: CatalogRecipe): String =
    c.unit?.let { tr("1 {0} ({1} g)", tr(it.first), it.second.fmt()) } ?: tr("100 g")

/** Macros de uma porção da receita do catálogo, com os alimentos do usuário (ou os de referência, se faltarem). */
private fun catalogPreview(c: CatalogRecipe, foods: List<Food>): Macros {
    val byName = foods.associateBy { it.name }
    val ingredients = c.ingredients.mapNotNull { ing -> (byName[ing.food] ?: RecipeCatalog.ingredient(ing.food))?.let { it to ing.grams } }
    return RecipeMath.per100(ingredients, c.yieldGrams).times((c.unit?.second ?: 100.0) / 100.0)
}

@Composable
private fun RecipeCard(name: String, detail: String, meals: String, badge: String?, modifier: Modifier, onClick: () -> Unit) {
    ZenCard(modifier, entranceIndex = -1, onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            KanjiBadge(RECIPE_KANJI, color = Daidai, size = 40.dp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(name, style = MaterialTheme.typography.bodyLarge)
                Text(detail, color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium)
                Text(meals, color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium)
                badge?.let { Text(it, color = Daidai, style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Spacer(Modifier.height(12.dp))
    Text(text.uppercase(), color = Zen.p.muted, style = MaterialTheme.typography.labelSmall)
    Spacer(Modifier.height(4.dp))
}

/** Passos numerados e o "guardar e esquentar" (textos do catálogo aparecem traduzidos). */
@Composable
private fun StepsAndStorage(steps: List<String>, storage: String) {
    if (steps.isNotEmpty()) {
        Label(tr("Modo de preparo"))
        steps.forEachIndexed { i, step ->
            Row(Modifier.padding(vertical = 2.dp)) {
                Text("${i + 1}.", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(24.dp))
                Text(tr(step), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    if (storage.isNotBlank()) {
        Label(tr("Guardar e esquentar"))
        Text(tr(storage), style = MaterialTheme.typography.bodyMedium)
    }
}

/** Ficha da receita salva: macros, ingredientes, preparo e ações. */
@Composable
internal fun RecipeDetailDialog(recipe: RecipeFull, viewModel: ZenViewModel, onEdit: () -> Unit, onClose: () -> Unit) {
    val food = recipe.food
    var deleting by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    ZenDialog(tr(food.name), onClose, accent = Daidai, footerReserve = 140, footer = {
        ZenButton(tr("Pôr no cardápio"), { adding = true }, accent = Midori, fill = true, small = true)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ZenButton(tr("Editar"), onEdit, Modifier.weight(1f), accent = Daidai, fill = true, small = true)
            ZenButton(tr("Apagar"), { deleting = true }, Modifier.weight(1f), accent = Aka, fill = true, small = true)
            ZenButton(tr("Fechar"), onClose, Modifier.weight(1f), accent = Zen.p.card, fill = true, small = true)
        }
    }) {
        val portion = portionGrams(food)
        Text(tr("Porção: {0}", portionLabel(food)), style = MaterialTheme.typography.titleMedium)
        Text(macrosLine(Macros.of(food, portion.toDouble())), color = Zen.p.muted)
        val portions = RecipeMath.portions(food, recipe.recipe.yieldGrams)
        Text(
            plural(
                portions,
                tr("Rende {0} g (1 porção) · 100 g: {1} kcal", recipe.recipe.yieldGrams, food.kcalPer100.roundToInt()),
                tr("Rende {0} g ({1} porções) · 100 g: {2} kcal", recipe.recipe.yieldGrams, portions, food.kcalPer100.roundToInt())
            ),
            color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium
        )
        val meals = RecipeMath.decodeMeals(recipe.recipe.mealTypes)
        if (meals.isNotEmpty()) Text(mealsText(meals), color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium)
        Label(tr("Ingredientes"))
        recipe.ingredients.forEach { ing ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text(tr(ing.food.name), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(Portions.text(ing.food, ing.ingredient.grams), color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        StepsAndStorage(RecipeMath.steps(recipe.recipe.steps), recipe.recipe.storage)
    }
    if (deleting) {
        ConfirmDialog(
            tr("Apagar receita?"), tr("{0} sai das suas receitas e das refeições do cardápio que a usam.", tr(food.name)), tr("Apagar"),
            onConfirm = { viewModel.deleteRecipe(recipe.recipe.id); deleting = false; onClose() },
            onDismiss = { deleting = false }
        )
    }
    if (adding) AddRecipeToMealDialog(food, viewModel, RecipeMath.decodeMeals(recipe.recipe.mealTypes)) { adding = false }
}

/** Escolhe o dia, a refeição e a porção para colocar a receita no cardápio atual. */
@Composable
private fun AddRecipeToMealDialog(food: Food, viewModel: ZenViewModel, preferred: Set<MealType>, onClose: () -> Unit) {
    val proposed by viewModel.proposedDiet.collectAsStateWithLifecycle()
    val active by viewModel.activeDiet.collectAsStateWithLifecycle()
    val plan: DietPlanFull? = proposed ?: active
    var day by remember { mutableStateOf(todayDayOfWeek()) }
    val step = Portions.stepGrams(food)
    var grams by remember { mutableStateOf(Portions.snap(food, portionGrams(food))) }
    val meals = plan?.meals.orEmpty().filter { (it.meal.dayOfWeek == day || it.meal.dayOfWeek == 0) && it.meal.cheatKcal == null }
        .sortedBy { it.meal.position }

    ZenDialog(tr("Pôr no cardápio"), onClose, accent = Midori, footer = {
        ZenButton(tr("Fechar"), onClose, accent = Zen.p.card, fill = true, small = true)
    }) {
        if (plan == null) {
            Text(tr("Monte um cardápio primeiro, na aba Cardápio."), color = Zen.p.muted)
            return@ZenDialog
        }
        Stepper(
            Portions.text(food, grams),
            onMinus = { grams = (grams - step).coerceAtLeast(step) },
            onPlus = { grams = (grams + step).coerceAtMost(1000) },
            modifier = Modifier.fillMaxWidth()
        )
        Text(macrosLine(Macros.of(food, grams.toDouble())), color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Zen.week.days.forEach { dow ->
                ZenChip(WEEK_DAYS_SHORT[dow - 1], day == dow, { day = dow }, Modifier.weight(1f), accent = Midori, compact = true)
            }
        }
        Spacer(Modifier.height(8.dp))
        meals.sortedByDescending { it.meal.type in preferred }.forEach { meal ->
            PickRow(tr(meal.meal.name), if (meal.meal.type in preferred) tr("combina com esta receita") else null, null, Midori) {
                viewModel.addRecipeToMeal(meal.meal.id, food.id, grams)
                onClose()
            }
        }
    }
}

/** Receita do catálogo antes de entrar nas suas: o que ela leva, o que falta e como fazer. */
@Composable
private fun CatalogRecipeDialog(c: CatalogRecipe, foods: List<Food>, onAdd: () -> Unit, onClose: () -> Unit) {
    val names = foods.map { it.name }.toSet()
    ZenDialog(tr(c.name), onClose, accent = Midori, footer = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ZenButton(tr("Adicionar às minhas"), onAdd, Modifier.weight(1f), accent = Midori, fill = true, small = true)
            ZenButton(tr("Fechar"), onClose, Modifier.weight(1f), accent = Zen.p.card, fill = true, small = true)
        }
    }) {
        Text(tr("Porção: {0}", catalogPortionLabel(c)), style = MaterialTheme.typography.titleMedium)
        Text(macrosLine(catalogPreview(c, foods)), color = Zen.p.muted)
        Text(mealsText(c.meals), color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium)
        Label(tr("Ingredientes (lote de {0} g pronto)", c.yieldGrams))
        c.ingredients.forEach { ing ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text(tr(ing.food), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text("${ing.grams} g", color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium)
            }
            if (ing.food !in names) Text(tr("novo na sua lista de alimentos"), color = Daidai, style = MaterialTheme.typography.labelLarge)
        }
        StepsAndStorage(c.steps, c.storage)
    }
}

/** Criar ou editar receita: ingredientes dos seus alimentos, peso pronto, porção, refeições, preparo. */
@Composable
internal fun RecipeEditorDialog(
    initial: RecipeFull?,
    foods: List<Food>,
    recipes: List<RecipeFull>,
    viewModel: ZenViewModel,
    onSaved: (Long) -> Unit,
    onClose: () -> Unit
) {
    val recipeFoods = remember(recipes) { recipes.map { it.food.id }.toSet() }
    val byId = remember(foods) { foods.associateBy { it.id } }
    var name by remember { mutableStateOf(initial?.food?.name ?: "") }
    var category by remember { mutableStateOf(initial?.food?.category ?: FoodCategory.PROTEIN) }
    var unitLabel by remember { mutableStateOf(initial?.food?.unitLabel ?: "") }
    var unitGrams by remember { mutableStateOf(initial?.food?.unitGrams?.fmt() ?: "") }
    var yieldText by remember { mutableStateOf(initial?.recipe?.yieldGrams?.toString() ?: "") }
    var steps by remember { mutableStateOf(initial?.recipe?.steps ?: "") }
    var storage by remember { mutableStateOf(initial?.recipe?.storage ?: "") }
    val meals = remember { mutableStateListOf<MealType>().apply { addAll(initial?.let { RecipeMath.decodeMeals(it.recipe.mealTypes) } ?: setOf(MealType.LUNCH, MealType.DINNER)) } }
    val items = remember { mutableStateListOf<Pair<Long, Int>>().apply { initial?.ingredients?.forEach { add(it.food.id to it.ingredient.grams) } } }
    var picking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val ingredients = items.mapNotNull { (id, g) -> byId[id]?.let { it to g } }
    val sum = ingredients.sumOf { it.second }
    val yieldGrams = yieldText.trim().toIntOrNull() ?: sum
    val per100 = RecipeMath.per100(ingredients, yieldGrams)

    ZenDialog(
        if (initial == null) tr("Nova receita") else tr("Editar receita"), onClose, accent = Daidai,
        footerReserve = 90 + if (error != null) 36 else 0,
        footer = {
            error?.let {
                Text(it, color = Aka, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ZenButton(tr("Salvar"), {
                    val unit = Portions.parseUnit(unitLabel, unitGrams)
                    error = when {
                        name.isBlank() -> tr("Dê um nome à receita.")
                        ingredients.isEmpty() -> tr("Adicione ao menos um ingrediente.")
                        yieldGrams !in 50..20000 -> tr("Peso pronto inválido (50–20000 g).")
                        meals.isEmpty() -> tr("Escolha ao menos uma refeição.")
                        unit is Portions.UnitInput.Invalid -> unit.message
                        else -> null
                    }
                    if (error == null && unit is Portions.UnitInput.Valid) {
                        viewModel.saveRecipe(
                            ZenRepository.RecipeDraft(
                                recipeId = initial?.recipe?.id ?: 0, name = name, category = category,
                                unitLabel = unit.label, unitGrams = unit.grams, yieldGrams = yieldGrams,
                                steps = steps, storage = storage, mealTypes = meals.toSet(), ingredients = items.toList()
                            ),
                            onSaved
                        )
                        onClose()
                    }
                }, Modifier.weight(1f), accent = Daidai, fill = true)
                ZenButton(tr("Cancelar"), onClose, Modifier.weight(1f), accent = Zen.p.card, fill = true)
            }
        }
    ) {
        ZenField(tr("Nome"), name, { name = it }, placeholder = tr("ex.: Frango cremoso"))
        Label(tr("Tipo"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(FoodCategory.PROTEIN, FoodCategory.CARB).forEach {
                ZenChip(it.shortLabel(), category == it, { category = it }, Modifier.weight(1f), accent = it.accent(), compact = true)
            }
        }
        Label(tr("Refeições"))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            MealType.entries.forEach { type ->
                val on = type in meals
                ZenChip(tr(shortMeal(type)), on, { if (on) meals.remove(type) else meals.add(type) }, Modifier.weight(1f), accent = Daidai, compact = true)
            }
        }
        Label(tr("Ingredientes"))
        if (items.isEmpty()) Text(tr("Nenhum ingrediente ainda."), color = Zen.p.muted)
        items.forEachIndexed { index, (id, g) ->
            val f = byId[id] ?: return@forEachIndexed
            Text(tr(f.name), style = MaterialTheme.typography.bodyLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Stepper(
                    "$g g",
                    onMinus = { items[index] = id to (g - 10).coerceAtLeast(5) },
                    onPlus = { items[index] = id to (g + 10).coerceAtMost(5000) },
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                ZenButton(tr("Tirar"), { items.removeAt(index) }, accent = Aka, small = true)
            }
        }
        Spacer(Modifier.height(6.dp))
        ZenButton(tr("+ Ingrediente"), { picking = true }, accent = Ao, small = true)
        Label(tr("Rendimento"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ZenField(tr("Peso pronto (g)"), yieldText, { yieldText = it }, Modifier.weight(1f), KeyboardType.Number, placeholder = "$sum")
        }
        Text(tr("Pese a panela pronta (sem a panela). Vazio = soma dos ingredientes ({0} g).", sum), color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ZenField(tr("Unidade"), unitLabel, { unitLabel = it }, Modifier.weight(1f), placeholder = tr("ex.: fatia, pote"))
            ZenField(tr("Peso (g)"), unitGrams, { unitGrams = it }, Modifier.weight(1f), KeyboardType.Decimal, placeholder = tr("ex.: 180"))
        }
        Spacer(Modifier.height(6.dp))
        Text(tr("100 g: {0}", macrosLine(per100)), style = MaterialTheme.typography.labelLarge)
        Label(tr("Modo de preparo"))
        ZenField(tr("Um passo por linha"), steps, { steps = it }, singleLine = false, minLines = 4)
        Spacer(Modifier.height(6.dp))
        ZenField(tr("Guardar e esquentar"), storage, { storage = it }, singleLine = false, minLines = 2)
    }

    if (picking) {
        IngredientPicker(foods.filter { it.id !in recipeFoods && (initial == null || it.id != initial.food.id) }, onPick = { f ->
            items.add(f.id to DietPlanner.defaultGrams(f))
            picking = false
        }, onClose = { picking = false })
    }
}

private fun shortMeal(type: MealType) = when (type) {
    MealType.BREAKFAST -> "Café"
    MealType.SNACK_AM -> "L. manhã"
    MealType.LUNCH -> "Almoço"
    MealType.SNACK_PM -> "L. tarde"
    MealType.DINNER -> "Jantar"
    MealType.SUPPER -> "Ceia"
}

@Composable
private fun IngredientPicker(foods: List<Food>, onPick: (Food) -> Unit, onClose: () -> Unit) {
    var category by remember { mutableStateOf(FoodCategory.PROTEIN) }
    val options = foods.filter { it.category == category }.sortedBy { tr(it.name).lowercase() }
    ZenDialog(tr("Escolher ingrediente"), onClose, accent = category.accent(), footer = {
        ZenButton(tr("Fechar"), onClose, accent = Zen.p.card, fill = true, small = true)
    }) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FoodCategory.entries.forEach {
                ZenChip(it.shortLabel(), category == it, { category = it }, Modifier.weight(1f), accent = it.accent(), compact = true)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (options.isEmpty()) Text(tr("Nenhum alimento nesta categoria."), color = Zen.p.muted)
        options.forEach { f ->
            PickRow(tr(f.name), tr("{0} kcal/100 g", f.kcalPer100.toInt()), null, f.category.accent()) { onPick(f) }
        }
    }
}
