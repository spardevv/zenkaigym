package com.zenkaigym.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zenkaigym.data.entity.Availability
import com.zenkaigym.data.entity.Food
import com.zenkaigym.data.entity.FoodCategory
import com.zenkaigym.data.entity.Goal
import com.zenkaigym.data.entity.MealType
import com.zenkaigym.data.entity.PlanStatus
import com.zenkaigym.data.entity.Sex
import com.zenkaigym.data.entity.UserProfile
import com.zenkaigym.data.repo.ZenRepository
import com.zenkaigym.domain.DietMode
import com.zenkaigym.domain.RuleBasedEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecipeRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: ZenRepository

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = ZenRepository(db, RuleBasedEngine())
        runBlocking {
            repo.ensureSeed()
            repo.saveProfile(
                UserProfile(heightCm = 185, weightKg = 95.0, age = 26, sex = Sex.MALE, goal = Goal.GAIN),
                (1..7).map { Availability(it, it <= 5, "06:30", "07:15") }
            )
            repo.addFoodExamples()
        }
    }

    @After
    fun tearDown() = db.close()

    private suspend fun food(name: String) = db.foodDao().getFoods().first { it.name == name }

    @Test
    fun salvarReceitaCriaOAlimentoComMacrosDoPesoPronto() = runBlocking {
        val egg = food("Ovo cozido")
        val oats = food("Aveia em flocos")
        val id = repo.saveRecipe(
            ZenRepository.RecipeDraft(
                name = "Panqueca", category = FoodCategory.CARB, unitLabel = "unidade", unitGrams = 100.0, yieldGrams = 100,
                steps = "Bata\nFrite", storage = "Geladeira", mealTypes = setOf(MealType.BREAKFAST),
                ingredients = listOf(egg.id to 100, oats.id to 40)
            )
        )
        val r = db.recipeDao().getRecipe(id)!!
        // 100 g de ovo (155 kcal) + 40 g de aveia (157,6 kcal) prontos em 100 g.
        assertEquals(312.6, r.food.kcalPer100, 0.05)
        assertEquals(2, r.ingredients.size)
        assertEquals("unidade", r.food.unitLabel)
    }

    @Test
    fun editarIngredienteRecalculaEApagarIngredienteTambem() = runBlocking {
        val egg = food("Ovo cozido")
        val oats = food("Aveia em flocos")
        val id = repo.saveRecipe(
            ZenRepository.RecipeDraft(
                name = "Panqueca", category = FoodCategory.CARB, unitLabel = null, unitGrams = null, yieldGrams = 200,
                steps = "", storage = "", mealTypes = setOf(MealType.BREAKFAST), ingredients = listOf(egg.id to 100, oats.id to 100)
            )
        )
        repo.saveFood(oats.copy(kcalPer100 = 0.0))
        assertEquals(77.5, db.recipeDao().getRecipe(id)!!.food.kcalPer100, 0.05)
        repo.deleteFood(egg.id)
        val r = db.recipeDao().getRecipe(id)!!
        assertEquals(1, r.ingredients.size)
        assertEquals(0.0, r.food.kcalPer100, 0.05)
    }

    @Test
    fun receitaDoCatalogoCriaIngredientesFaltantesEReaproveitaAlimentoDeMesmoNome() = runBlocking {
        // Quem já tinha o "alimento-receita" (ex.: importado de um backup) continua com o mesmo id.
        val oldId = db.foodDao().insert(Food(name = "Torta de frango fit", category = FoodCategory.PROTEIN, kcalPer100 = 1.0, proteinPer100 = 1.0, carbsPer100 = 1.0, fatPer100 = 1.0))
        val entry = RecipeCatalog.all.first { it.key == "torta_frango" }
        val id = repo.installCatalogRecipe(entry)
        val r = db.recipeDao().getRecipe(id)!!
        assertEquals(oldId, r.food.id)
        assertTrue(r.food.kcalPer100 > 100)
        assertEquals("fatia", r.food.unitLabel)
        val names = db.foodDao().getFoods().map { it.name }
        listOf("Muçarela", "Requeijão cremoso", "Leite integral", "Cebola", "Óleo", "Molho de tomate").forEach {
            assertEquals(it, 1, names.count { n -> n == it })
        }
        // Instalar de novo não duplica.
        assertEquals(id, repo.installCatalogRecipe(entry))
        assertEquals(1, db.recipeDao().getRecipes().size)
    }

    @Test
    fun cardapioComReceitasUsaCatalogoEApagarReceitaTiraDoCardapio() = runBlocking {
        repo.setMealCount(3)
        assertNull(repo.generateDietProposal(ZenRepository.WeekRequest(DietMode.RECIPES, null, catalog = true)))
        val recipes = db.recipeDao().getRecipes()
        assertEquals(RecipeCatalog.all.size, recipes.size)
        val plan = repo.proposedDiet.first()!!
        val recipeFoods = recipes.associateBy { it.food.id }
        val used = plan.meals.flatMap { it.items }.filter { it.food.id in recipeFoods }
        assertTrue("sem receitas no cardápio", used.isNotEmpty())

        val victim = recipeFoods.getValue(used.first().food.id)
        repo.deleteRecipe(victim.recipe.id)
        val after = repo.proposedDiet.first()!!
        assertTrue(after.meals.flatMap { it.items }.none { it.food.id == victim.food.id })
        assertEquals(PlanStatus.PROPOSED, after.plan.status)
    }

    /** Receita própria com ingrediente próprio, dieta ativa e um alimento próprio que ninguém usa. */
    private suspend fun minhaReceitaEDietaAtiva() {
        fun own(name: String) = Food(name = name, category = FoodCategory.CARB, kcalPer100 = 100.0, proteinPer100 = 5.0, carbsPer100 = 15.0, fatPer100 = 2.0)
        val flour = db.foodDao().insert(own("Farinha da vó"))
        repo.saveRecipe(
            ZenRepository.RecipeDraft(
                name = "Pão da vó", category = FoodCategory.CARB, unitLabel = null, unitGrams = null, yieldGrams = 500,
                steps = "", storage = "", mealTypes = emptySet(), ingredients = listOf(flour to 400)
            )
        )
        assertNull(repo.generateDietProposal())
        repo.acceptDiet(repo.proposedDiet.first()!!.plan.id)
        // Só depois da dieta pronta: antes, a sugestão poderia colocá-lo no cardápio.
        val unused = db.foodDao().insert(own("Comida à toa"))
        assertTrue(activeItems().none { it.foodId == unused })
    }

    private suspend fun activeItems() = repo.activeDiet.first()!!.meals.flatMap { m -> m.items.map { it.item } }.toSet()

    private suspend fun assertRecipeIntact() {
        val recipe = db.recipeDao().getRecipes().single()
        assertEquals("Pão da vó", recipe.food.name)
        assertEquals(listOf("Farinha da vó"), recipe.ingredients.map { it.food.name })
    }

    @Test
    fun refazerSugestaoPreservaReceitasEDietaAtiva() = runBlocking {
        minhaReceitaEDietaAtiva()
        val before = activeItems()
        repo.resetFoodsToSuggestion()
        assertRecipeIntact()
        assertEquals(before, activeItems())
        val names = db.foodDao().getFoods().map { it.name }
        assertTrue("Comida à toa" !in names)
        assertEquals("alimento repetido", names.size, names.distinct().size)
        assertTrue(names.containsAll(FoodExamples.all().map { it.name }))
        assertTrue(repo.proposedDiet.first() != null)
    }

    @Test
    fun removerAlimentosSoTiraOsQueNinguemUsa() = runBlocking {
        minhaReceitaEDietaAtiva()
        val before = activeItems()
        repo.deleteUnusedFoods()
        assertRecipeIntact()
        assertEquals(before, activeItems())
        val recipe = db.recipeDao().getRecipes().single()
        val used = before.map { it.foodId } + recipe.food.id + recipe.ingredients.map { it.food.id }
        assertEquals(used.toSet(), db.foodDao().getFoods().map { it.id }.toSet())
    }

    @Test
    fun sugestaoNormalNaoUsaReceitas() = runBlocking {
        repo.installCatalog()
        assertNull(repo.generateDietProposal(ZenRepository.WeekRequest(DietMode.SUGGESTED)))
        val recipeFoods = db.recipeDao().getRecipes().map { it.food.id }.toSet()
        val plan = repo.proposedDiet.first()!!
        assertTrue(plan.meals.flatMap { it.items }.none { it.food.id in recipeFoods })
    }
}
