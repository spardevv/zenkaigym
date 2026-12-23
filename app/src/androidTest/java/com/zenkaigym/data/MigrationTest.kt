package com.zenkaigym.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Cada versão nova do banco abre bancos e backups da anterior sem perder dados. */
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

    @Test
    fun v11ParaV12CriaONomeVazioEMantemOPerfil() {
        helper.createDatabase(name, 11).use { db ->
            db.execSQL("INSERT INTO user_profile (id, heightCm, weightKg, age, sex, goal, level, cardio, focus, equipment) VALUES (1, 175, 72.5, 30, 'MALE', 'MAINTAIN', 'INTERMEDIATE', 'NONE', 'BALANCED', 'GYM')")
        }
        helper.runMigrationsAndValidate(name, 12, true, AppDatabase.MIGRATION_11_12).use { db ->
            db.query("SELECT heightCm, name FROM user_profile WHERE id = 1").use { c ->
                c.moveToFirst()
                assertEquals(175, c.getInt(0))
                assertEquals(true, c.isNull(1))
            }
        }
    }

    @Test
    fun v13ParaV14CriaAsMedidasVazias() {
        helper.createDatabase(name, 13).use { db -> db.execSQL("INSERT INTO water_log (epochDay, ml) VALUES (20000, 2500)") }
        helper.runMigrationsAndValidate(name, 14, true, AppDatabase.MIGRATION_13_14).use { db ->
            db.query("SELECT ml FROM water_log").use { c -> c.moveToFirst(); assertEquals(2500, c.getInt(0)) }
            db.query("SELECT COUNT(*) FROM body_measure").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        }
    }

    @Test
    fun v12ParaV13CriaOHistoricoDeMetasVazio() {
        helper.createDatabase(name, 12).use { db ->
            db.execSQL("INSERT INTO water_log (epochDay, ml) VALUES (20000, 2500)")
        }
        helper.runMigrationsAndValidate(name, 13, true, AppDatabase.MIGRATION_12_13).use { db ->
            db.query("SELECT ml FROM water_log").use { c -> c.moveToFirst(); assertEquals(2500, c.getInt(0)) }
            db.query("SELECT COUNT(*) FROM goal_log").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        }
    }
}
