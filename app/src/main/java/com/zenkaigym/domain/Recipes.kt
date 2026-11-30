package com.zenkaigym.domain

import com.zenkaigym.data.entity.Food
import com.zenkaigym.data.entity.FoodCategory
import com.zenkaigym.data.entity.MealType
import com.zenkaigym.data.entity.RecipeFull
import kotlin.math.roundToInt

/** Calorias e macros (g) de uma quantidade de comida. */
data class Macros(val kcal: Double, val protein: Double, val carbs: Double, val fat: Double) {
    operator fun plus(o: Macros) = Macros(kcal + o.kcal, protein + o.protein, carbs + o.carbs, fat + o.fat)
    fun times(f: Double) = Macros(kcal * f, protein * f, carbs * f, fat * f)

    companion object {
        val ZERO = Macros(0.0, 0.0, 0.0, 0.0)
        fun of(food: Food, grams: Double) = Macros(
            food.kcalPer100 * grams / 100, food.proteinPer100 * grams / 100,
            food.carbsPer100 * grams / 100, food.fatPer100 * grams / 100
        )
    }
}

/**
 * Receita reduzida ao que o cardápio "Com receitas" precisa: o alimento, as refeições, se já traz legumes
 * e se já traz arroz/macarrão (aí não ganha outro acompanhamento).
 */
data class RecipePick(val foodId: Long, val mealTypes: Set<MealType>, val hasVegetables: Boolean, val hasStaple: Boolean = false)

/** Ingrediente expandido de uma receita servida (para a lista de compras). */
data class ExpandedIngredient(val food: Food, val grams: Double)

object RecipeMath {
    /** Soma dos ingredientes ([food] e gramas). */
    fun totals(ingredients: List<Pair<Food, Int>>): Macros =
        ingredients.fold(Macros.ZERO) { acc, (food, g) -> acc + Macros.of(food, g.toDouble()) }

    /** Macros por 100 g da receita pronta: o total dos ingredientes espalhado pelo peso pronto. */
    fun per100(ingredients: List<Pair<Food, Int>>, yieldGrams: Int): Macros =
        if (yieldGrams <= 0) Macros.ZERO else totals(ingredients).times(100.0 / yieldGrams)

    /** O alimento que representa a receita no cardápio, com os macros por 100 g recalculados (1 casa decimal). */
    fun toFood(base: Food, ingredients: List<Pair<Food, Int>>, yieldGrams: Int): Food {
        val m = per100(ingredients, yieldGrams)
        return base.copy(
            kcalPer100 = round1(m.kcal), proteinPer100 = round1(m.protein),
            carbsPer100 = round1(m.carbs), fatPer100 = round1(m.fat)
        )
    }

    /** Ingredientes de [grams] da receita pronta, na proporção do peso pronto. */
    fun expand(recipe: RecipeFull, grams: Int): List<ExpandedIngredient> {
        val y = recipe.recipe.yieldGrams
        if (y <= 0) return emptyList()
        return recipe.ingredients.map { ExpandedIngredient(it.food, it.ingredient.grams.toDouble() * grams / y) }
    }

    /**
     * Lista de compras: cada item que é receita vira os ingredientes dela, na proporção servida
     * (comprar "2 fatias de torta" é comprar ovos, aveia, frango...). Os demais itens ficam como estão.
     */
    fun expandEntries(entries: List<ShoppingEntry>, recipesByFood: Map<Long, RecipeFull>): List<ShoppingEntry> =
        entries.flatMap { e ->
            val recipe = recipesByFood[e.food.id] ?: return@flatMap listOf(e)
            expand(recipe, e.grams).map { ShoppingEntry(e.dayOfWeek, it.food, it.grams.roundToInt().coerceAtLeast(1)) }
        }

    /** Quantas porções (pela unidade do alimento, ou de 100 g) a receita rende. */
    fun portions(food: Food, yieldGrams: Int): Int {
        val unit = Portions.unitGrams(food) ?: 100.0
        return (yieldGrams / unit).roundToInt().coerceAtLeast(1)
    }

    fun encodeMeals(types: Collection<MealType>): String = types.sortedBy { it.ordinal }.joinToString(",") { it.name }

    fun decodeMeals(text: String): Set<MealType> =
        text.split(',').mapNotNull { name -> MealType.entries.firstOrNull { it.name == name.trim() } }.toSet()

    fun pick(recipe: RecipeFull) = pick(recipe.food.id, decodeMeals(recipe.recipe.mealTypes), recipe.ingredients.map { it.food })

    fun pick(foodId: Long, mealTypes: Set<MealType>, ingredients: List<Food>) = RecipePick(
        foodId, mealTypes,
        hasVegetables = ingredients.any { it.category == FoodCategory.VEGETABLE || it.category == FoodCategory.SALAD },
        hasStaple = ingredients.any { DietPlanner.isStaple(it) }
    )

    /** Passos do modo de preparo, sem linhas vazias. */
    fun steps(text: String): List<String> = text.lines().map { it.trim() }.filter { it.isNotEmpty() }

    private fun round1(v: Double) = (v * 10).roundToInt() / 10.0
}
