package com.zenkaigym.domain

import com.zenkaigym.data.FoodExamples
import com.zenkaigym.data.RecipeCatalog
import com.zenkaigym.data.entity.Food
import com.zenkaigym.data.entity.FoodCategory
import com.zenkaigym.data.entity.MealType
import com.zenkaigym.data.entity.Recipe
import com.zenkaigym.data.entity.RecipeFull
import com.zenkaigym.data.entity.RecipeIngredient
import com.zenkaigym.data.entity.RecipeIngredientFull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class RecipesTest {
    private val egg = Food(1, "Ovo", FoodCategory.PROTEIN, 155.0, 13.0, 1.1, 11.0, "ovo", 50.0)
    private val oats = Food(2, "Aveia", FoodCategory.CARB, 394.0, 13.9, 66.6, 8.5)
    private val banana = Food(3, "Banana", FoodCategory.FRUIT, 98.0, 1.3, 26.0, 0.1, "unidade", 70.0)

    @After
    fun backToPortuguese() = I18n.select(AppLanguage.PT)

    private fun recipeOf(food: Food, yieldGrams: Int, vararg ingredients: Pair<Food, Int>) = RecipeFull(
        Recipe(id = food.id, foodId = food.id, yieldGrams = yieldGrams),
        food,
        ingredients.map { (f, g) -> RecipeIngredientFull(RecipeIngredient(recipeId = food.id, foodId = f.id, grams = g), f) }
    )

    // ---- Cálculo ----

    @Test
    fun macrosPor100gUsamOPesoProntoENaoASoma() {
        val ingredients = listOf(egg to 100, oats to 40, banana to 140)
        val total = RecipeMath.totals(ingredients)
        assertEquals(155 + 157.6 + 137.2, total.kcal, 0.01)
        // A panqueca perde água no fogo: 280 g de ingredientes viram 250 g prontos, então cada 100 g tem mais calorias.
        val per100 = RecipeMath.per100(ingredients, 250)
        assertEquals(total.kcal * 100 / 250, per100.kcal, 0.01)
        assertEquals(total.protein * 100 / 250, per100.protein, 0.01)
    }

    @Test
    fun alimentoDaReceitaGuardaMacrosComUmaCasa() {
        val base = Food(10, "Panqueca", FoodCategory.CARB, 0.0, 0.0, 0.0, 0.0, "unidade", 250.0)
        val food = RecipeMath.toFood(base, listOf(egg to 100, oats to 40, banana to 140), 250)
        assertEquals(179.9, food.kcalPer100, 0.001)
        assertEquals(10, food.id)
        assertEquals("unidade", food.unitLabel)
        assertEquals(1, RecipeMath.portions(food, 250))
    }

    @Test
    fun expandirReceitaServidaDaOsIngredientesProporcionais() {
        val pancake = Food(10, "Panqueca", FoodCategory.CARB, 180.0, 8.0, 25.0, 4.0)
        val recipe = recipeOf(pancake, 250, egg to 100, banana to 140)
        val half = RecipeMath.expand(recipe, 125)
        assertEquals(listOf(50.0, 70.0), half.map { it.grams })
    }

    @Test
    fun listaDeComprasAbreReceitasNosIngredientes() {
        val pancake = Food(10, "Panqueca", FoodCategory.CARB, 180.0, 8.0, 25.0, 4.0)
        val recipes = mapOf(10L to recipeOf(pancake, 250, egg to 100, oats to 40))
        val entries = listOf(ShoppingEntry(1, pancake, 250), ShoppingEntry(2, pancake, 125), ShoppingEntry(1, banana, 70))
        val list = ShoppingPlanner.build(RecipeMath.expandEntries(entries, recipes), startDow = 1, days = 7)
        val grams = list.groups.flatMap { it.second }.associate { it.food.name to it.grams }
        assertEquals(150, grams["Ovo"])
        assertEquals(60, grams["Aveia"])
        assertEquals(70, grams["Banana"])
        assertTrue("a receita não aparece como item", "Panqueca" !in grams)
    }

    @Test
    fun refeicoesVaoEVoltamDoTexto() {
        val types = setOf(MealType.DINNER, MealType.LUNCH)
        assertEquals("LUNCH,DINNER", RecipeMath.encodeMeals(types))
        assertEquals(types, RecipeMath.decodeMeals("LUNCH,DINNER"))
        assertEquals(setOf(MealType.LUNCH), RecipeMath.decodeMeals("LUNCH,XYZ"))
        assertEquals(listOf("Bata", "Asse"), RecipeMath.steps("Bata\n\n  Asse  \n"))
    }

    // ---- Catálogo ----

    @Test
    fun catalogoTemChavesUnicasEIngredientesConhecidos() {
        val keys = RecipeCatalog.all.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        assertEquals(18, RecipeCatalog.all.size)
        RecipeCatalog.all.forEach { r ->
            r.ingredients.forEach { assertNotNull("${r.key}: ${it.food}", RecipeCatalog.ingredient(it.food)) }
            assertTrue(r.key, r.meals.isNotEmpty() && r.steps.isNotEmpty() && r.storage.isNotBlank())
        }
        // Ingredientes extras não repetem nomes da lista pronta (o app procura pelo nome).
        val example = FoodExamples.all().map { it.name }.toSet()
        assertTrue(RecipeCatalog.extraIngredients.none { it.name in example })
    }

    @Test
    fun receitasDoCatalogoSaoFitEPlausiveis() {
        RecipeCatalog.all.forEach { r ->
            val ingredients = r.ingredients.map { RecipeCatalog.ingredient(it.food)!! to it.grams }
            val per100 = RecipeMath.per100(ingredients, r.yieldGrams)
            assertTrue("${r.key}: ${per100.kcal} kcal/100 g", per100.kcal in 80.0..300.0)
            // Proteína responde por ao menos 15% das calorias (receitas fit).
            assertTrue("${r.key}: proteína baixa", per100.protein * 4 / per100.kcal >= 0.15)
            // O peso pronto fica perto da soma dos ingredientes: some água no forno, entra caldo na panela.
            val sum = r.ingredients.sumOf { it.grams }
            assertTrue(r.key, r.yieldGrams in (sum * 0.75).toInt()..(sum * 1.15).toInt())
        }
    }

    @Test
    fun textosDoCatalogoTemTraducao() {
        val texts = RecipeCatalog.all.flatMap { r -> listOf(r.name, r.storage) + r.steps + r.ingredients.map { it.food } + listOfNotNull(r.unit?.first) }
        val missing = texts.distinct().filter { it !in Translations.en || it !in Translations.ja }
        assertTrue("Sem tradução:\n" + missing.joinToString("\n"), missing.isEmpty())
    }

    // ---- Cardápio "Com receitas" ----

    /** Lista pronta + ingredientes extras + as receitas do catálogo como alimentos (ids sequenciais, como no Room). */
    private class Kitchen {
        val foods = mutableListOf<Food>()
        val picks = mutableListOf<RecipePick>()

        init {
            (FoodExamples.all() + RecipeCatalog.extraIngredients).forEach { foods += it.copy(id = foods.size + 1L) }
            val byName = foods.associateBy { it.name }
            RecipeCatalog.all.forEach { r ->
                val ings = r.ingredients.map { byName.getValue(it.food) to it.grams }
                val base = Food(foods.size + 1L, r.name, r.category, 0.0, 0.0, 0.0, 0.0, r.unit?.first, r.unit?.second)
                val food = RecipeMath.toFood(base, ings, r.yieldGrams)
                foods += food
                picks += RecipeMath.pick(food.id, r.meals, ings.map { it.first })
            }
        }
        val byId get() = foods.associateBy { it.id }
    }

    private val target = NutritionCalculator.fromKcalAndProtein(3300, 180)
    private val three = listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER)

    @Test
    fun almocoEJantarSaoReceitaComArrozOuMacarraoEFeijao() {
        val k = Kitchen()
        val byId = k.byId
        val recipeIds = k.picks.map { it.foodId }.toSet()
        val week = WeeklyDietPlanner.plan(target, k.foods, three, null, k.picks)
        week.days.forEach { day ->
            day.meals.filter { it.type == MealType.LUNCH || it.type == MealType.DINNER }.forEach { meal ->
                val foods = meal.items.map { byId.getValue(it.foodId) }
                assertEquals("${day.dayOfWeek} ${meal.type}: uma receita", 1, foods.count { it.id in recipeIds })
                assertTrue("${meal.type}: sem feijão", foods.any { DietPlanner.isLegume(it) })
                val pick = k.picks.first { p -> foods.any { it.id == p.foodId } }
                val sides = foods.count { it.category == FoodCategory.CARB && !DietPlanner.isLegume(it) && it.id !in recipeIds }
                // Receita com arroz/macarrão (arroz de forno) não ganha outro; as demais ganham um.
                assertEquals("${meal.type}: acompanhamento", if (pick.hasStaple) 0 else 1, sides)
            }
            val breakfast = day.meals.first { it.type == MealType.BREAKFAST }.items.map { byId.getValue(it.foodId) }
            assertTrue("café sem receita", breakfast.any { it.id in recipeIds })
        }
    }

    @Test
    fun cardapioComReceitasFechaAsCaloriasEVaria() {
        val k = Kitchen()
        val byId = k.byId
        val recipeIds = k.picks.map { it.foodId }.toSet()
        val week = WeeklyDietPlanner.plan(target, k.foods, three, null, k.picks)
        week.days.forEach { day ->
            val kcal = day.meals.flatMap { it.items }.sumOf { byId.getValue(it.foodId).kcalPer100 * it.grams / 100 }
            val detail = day.meals.joinToString(" | ") { m -> m.type.name + ": " + m.items.joinToString { byId.getValue(it.foodId).name + " " + it.grams } }
            assertTrue("dia ${day.dayOfWeek}: $kcal kcal -> $detail", abs(kcal - 3300) / 3300 < 0.05)
            day.meals.flatMap { it.items }.forEach { assertTrue("${it.grams} g", it.grams in 5..1000) }
        }
        val used = week.days.flatMap { d -> d.meals.flatMap { it.items } }.map { it.foodId }.filter { it in recipeIds }.toSet()
        assertTrue("só ${used.size} receitas na semana", used.size >= 8)
    }

    @Test
    fun cafeComReceitaNaoDobraAReceitaEUsaUmCarboidrato() {
        // Com 3.300 kcal em 3 refeições o café tem ~1.000 kcal: a receita fica com uns 3/4 e um pão ou aveia completa.
        val k = Kitchen()
        val byId = k.byId
        val recipeIds = k.picks.map { it.foodId }.toSet()
        val week = WeeklyDietPlanner.plan(target, k.foods, three, null, k.picks)
        week.days.forEach { day ->
            val items = day.meals.first { it.type == MealType.BREAKFAST }.items
            val total = items.sumOf { byId.getValue(it.foodId).kcalPer100 * it.grams / 100 }
            val recipeItem = items.first { it.foodId in recipeIds }
            val recipe = byId.getValue(recipeItem.foodId)
            val recipeKcal = recipe.kcalPer100 * recipeItem.grams / 100
            assertTrue("dia ${day.dayOfWeek}: ${recipe.name} ${recipeItem.grams} g é ${(recipeKcal / total * 100).toInt()}% do café", recipeKcal / total <= 0.85)
            val unit = Portions.unitGrams(recipe)
            if (unit != null && unit >= 300) assertTrue("${recipe.name}: ${recipeItem.grams} g", recipeItem.grams <= unit)
            assertTrue("dia ${day.dayOfWeek}: café sem carboidrato", items.any { byId.getValue(it.foodId).category == FoodCategory.CARB && it.foodId !in recipeIds })
        }
    }

    @Test
    fun semReceitaParaARefeicaoUsaAlimentosSoltosEAvisa() {
        val k = Kitchen()
        val onlyLunch = k.picks.filter { MealType.LUNCH in it.mealTypes }.map { it.copy(mealTypes = setOf(MealType.LUNCH)) }
        val plan = DietPlanner.plan(target, k.foods, three, recipes = onlyLunch)
        val breakfast = plan.meals.first { it.type == MealType.BREAKFAST }
        assertTrue(breakfast.items.isNotEmpty())
        assertTrue(breakfast.items.none { id -> onlyLunch.any { it.foodId == id.foodId } })
        assertTrue(plan.warnings.any { "café" in it.lowercase() })
    }

    @Test
    fun sugestaoNormalNaoMudaComReceitasCadastradasForaDaLista() {
        // O repositório entrega à sugestão normal só os alimentos soltos; com a mesma lista, o resultado é o de sempre.
        val examples = FoodExamples.all().mapIndexed { i, f -> f.copy(id = i + 1L) }
        val a = DietPlanner.plan(target, examples, three)
        val b = DietPlanner.plan(target, examples, three, recipes = emptyList())
        assertEquals(a, b)
    }
}
