package com.zenkaigym.ui.screens

import com.zenkaigym.ui.components.ZenIcon
import com.zenkaigym.ui.components.ZenIcons
import androidx.compose.foundation.layout.Box
import com.zenkaigym.ui.components.ZenFixedHeader
import com.zenkaigym.domain.tr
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkaigym.data.entity.Food
import com.zenkaigym.data.entity.FoodCategory
import com.zenkaigym.domain.Portions
import com.zenkaigym.ui.ZenViewModel
import com.zenkaigym.ui.components.ConfirmDialog
import com.zenkaigym.ui.components.FoodFormDialog
import com.zenkaigym.ui.components.KanjiBadge
import com.zenkaigym.ui.components.SectionTitle
import com.zenkaigym.ui.components.ZenButton
import com.zenkaigym.ui.components.ZenCard
import com.zenkaigym.ui.components.ZenDialog
import com.zenkaigym.ui.components.ZenHeader
import com.zenkaigym.ui.components.ZenPage
import com.zenkaigym.ui.components.currentWindowLayout
import com.zenkaigym.ui.components.accent
import com.zenkaigym.ui.components.fmt
import com.zenkaigym.ui.theme.Aka
import com.zenkaigym.ui.theme.Ao
import com.zenkaigym.ui.theme.Daidai
import com.zenkaigym.ui.theme.Ki
import com.zenkaigym.ui.theme.Midori
import com.zenkaigym.ui.theme.Sakura
import com.zenkaigym.ui.theme.Zen

private enum class FoodsAction { RESET, CLEAR }

/** Aba Alimentos da Dieta: seus alimentos, agrupados por categoria. Toque num alimento para editar ou excluir. */
@Composable
fun FoodsTab(viewModel: ZenViewModel) {
    val foods by viewModel.foods.collectAsStateWithLifecycle()
    val recipes by viewModel.recipes.collectAsStateWithLifecycle()
    val recipeByFood = remember(recipes) { recipes.associateBy { it.food.id } }
    var openRecipe by remember { mutableStateOf<Long?>(null) }
    var editRecipe by remember { mutableStateOf<Long?>(null) }
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Food?>(null) }
    var deleting by remember { mutableStateOf<Food?>(null) }
    var confirm by remember { mutableStateOf<FoodsAction?>(null) }
    val grouped = remember(foods) { FoodCategory.entries.map { cat -> cat to foods.filter { it.category == cat } }.filter { it.second.isNotEmpty() } }

    Box(Modifier.fillMaxSize()) {
        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = currentWindowLayout.gutter, end = currentWindowLayout.gutter, top = 4.dp, bottom = currentWindowLayout.gutter),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    ZenButton(tr("+ Novo alimento"), { creating = true }, accent = Ao, fill = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ZenButton(tr("Refazer sugestão"), { confirm = FoodsAction.RESET }, Modifier.weight(1f), accent = Sakura, fill = true, small = true)
                        if (foods.isNotEmpty()) {
                            ZenButton(tr("Remover tudo"), { confirm = FoodsAction.CLEAR }, Modifier.weight(1f), accent = Aka, fill = true, small = true)
                        }
                    }
                }
            }
            if (foods.isEmpty()) {
                item(key = "empty") {
                    ZenCard(entranceIndex = 1) {
                        Text(tr("Nenhum alimento cadastrado."), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(tr("Cadastre os seus ou comece com uma lista pronta (dá para editar depois)."), color = Zen.p.muted)
                        Spacer(Modifier.height(10.dp))
                        ZenButton(tr("Adicionar lista pronta"), viewModel::addFoodExamples, accent = Ao)
                    }
                }
            }
            grouped.forEach { (cat, items) ->
                item(key = "title-${cat.name}") { SectionTitle(cat.label, accent = cat.accent(), modifier = Modifier.padding(top = 4.dp)) }
                items(items, key = { it.id }) { food ->
                    // Alimento removido/adicionado: os vizinhos deslizam para ocupar o espaço.
                    val recipe = recipeByFood[food.id]
                    ZenCard(Modifier.animateItem().clickable { if (recipe != null) openRecipe = recipe.recipe.id else editing = food }, entranceIndex = -1) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            KanjiBadge(if (recipe != null) "料" else cat.kanji, color = if (recipe != null) Daidai else cat.accent(), size = 40.dp)
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(tr(food.name), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    tr("{0} kcal · P {1} · C {2} · G {3}", food.kcalPer100.fmt(), food.proteinPer100.fmt(), food.carbsPer100.fmt(), food.fatPer100.fmt()),
                                    color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium
                                )
                                Portions.unitGrams(food)?.let {
                                    Text(tr("1 {0} = {1} g", tr(food.unitLabel.orEmpty()), it.fmt()), color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            ZenIcon(ZenIcons.Edit, size = 20.dp, color = Zen.p.muted)
                        }
                    }
                }
            }
        }
        ScrollHints(listState.canScrollBackward, listState.canScrollForward, Modifier.fillMaxSize())
    }

    confirm?.let { action ->
        val reset = action == FoodsAction.RESET
        ZenDialog(if (reset) tr("Refazer sugestão?") else tr("Remover tudo?"), { confirm = null }, accent = if (reset) Sakura else Aka, footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ZenButton(if (reset) tr("Refazer") else tr("Remover"), {
                    if (reset) viewModel.resetFoods() else viewModel.deleteAllFoods()
                    confirm = null
                }, Modifier.weight(1f), accent = if (reset) Sakura else Aka, fill = true)
                ZenButton(tr("Cancelar"), { confirm = null }, Modifier.weight(1f), accent = Zen.p.card, fill = true)
            }
        }) {
            Text(
                if (reset) tr("Todos os seus alimentos serão apagados e trocados pela lista sugerida. A dieta será remontada.")
                else tr("Todos os alimentos serão apagados e as dietas perdem seus itens. Você pode cadastrar de novo ou refazer a sugestão."),
                color = Zen.p.muted
            )
        }
    }

    if (creating) {
        FoodFormDialog(
            initial = null,
            onDismiss = { creating = false },
            onSave = { viewModel.saveFood(it); creating = false }
        )
    }
    editing?.let { food ->
        FoodFormDialog(
            initial = food,
            onDismiss = { editing = null },
            onSave = { viewModel.saveFood(it); editing = null },
            onDelete = { deleting = food }
        )
    }
    openRecipe?.let { id ->
        val r = recipes.firstOrNull { it.recipe.id == id }
        if (r == null) openRecipe = null
        else RecipeDetailDialog(r, viewModel, onEdit = { editRecipe = id; openRecipe = null }, onClose = { openRecipe = null })
    }
    editRecipe?.let { id ->
        val r = recipes.firstOrNull { it.recipe.id == id }
        if (r == null) editRecipe = null
        else RecipeEditorDialog(r, foods, recipes, viewModel, onSaved = { openRecipe = it }, onClose = { editRecipe = null })
    }
    deleting?.let { food ->
        ConfirmDialog(
            tr("Excluir alimento?"), tr("{0} será apagado da sua lista de alimentos.", tr(food.name)), tr("Excluir"),
            onConfirm = { viewModel.deleteFood(food.id); deleting = null; editing = null },
            onDismiss = { deleting = null }
        )
    }
}
