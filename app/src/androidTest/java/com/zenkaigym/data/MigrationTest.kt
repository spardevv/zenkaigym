package com.zenkaigym.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A v11 (receitas) abre bancos e backups da v10 sem perder dados. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val name = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun v10ParaV11CriaReceitasEMantemAlimentosECardapio() {
        helper.createDatabase(name, 10).use { db ->
            db.execSQL("INSERT INTO food (id, name, category, kcalPer100, proteinPer100, carbsPer100, fatPer100) VALUES (1, 'Torta de frango fit', 'PROTEIN', 198.0, 17.5, 9.8, 9.7)")
            db.execSQL("INSERT INTO diet_plan (id, status, kcal, protein, carbs, fat, createdAt) VALUES (1, 'ACTIVE', 3300, 180, 450, 80, 0)")
            db.execSQL("INSERT INTO meal (id, planId, name, position, type, dayOfWeek) VALUES (1, 1, 'Café da manhã', 0, 'BREAKFAST', 1)")
            db.execSQL("INSERT INTO meal_item (id, mealId, foodId, grams) VALUES (1, 1, 1, 360)")
        }
        helper.runMigrationsAndValidate(name, 11, true, AppDatabase.MIGRATION_10_11).use { db ->
            db.query("SELECT grams FROM meal_item WHERE foodId = 1").use { c -> c.moveToFirst(); assertEquals(360, c.getInt(0)) }
            db.query("SELECT COUNT(*) FROM recipe").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
            db.execSQL("INSERT INTO recipe (foodId, yieldGrams, steps, storage, mealTypes, catalogKey) VALUES (1, 1440, '', '', 'BREAKFAST', 'torta_frango')")
            db.execSQL("INSERT INTO recipe_ingredient (recipeId, foodId, grams) VALUES (1, 1, 100)")
            db.query("SELECT COUNT(*) FROM recipe_ingredient").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
        }
    }
}
