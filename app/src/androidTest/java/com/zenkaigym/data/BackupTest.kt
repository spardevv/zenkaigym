package com.zenkaigym.data

import android.net.Uri
import androidx.core.app.NotificationManagerCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zenkaigym.data.entity.BodyMeasure
import com.zenkaigym.data.entity.BodyPart
import com.zenkaigym.data.entity.Goal
import com.zenkaigym.data.entity.Sex
import com.zenkaigym.data.entity.UserProfile
import com.zenkaigym.domain.AppStyle
import com.zenkaigym.domain.BackupSettings
import com.zenkaigym.domain.WeekStart
import com.zenkaigym.ui.TestApp
import java.io.File
import java.util.zip.ZipFile
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Exporta de um banco em arquivo só deste teste (nunca o do app) e confere o que volta na importação. */
@RunWith(AndroidJUnit4::class)
class BackupTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "backup-test.db"
    private val file = File(context.cacheDir, "backup-test.zip")
    private lateinit var db: AppDatabase
    private val settings = BackupSettings(style = AppStyle.KAWAII, weekStart = WeekStart.SUNDAY, restSeconds = 90, keepScreenOn = false, reminders = true)

    @Before fun setUp() {
        context.deleteDatabase(name)
        db = AppDatabase.open(context, name)
        runBlocking {
            db.profileDao().upsertProfile(UserProfile(heightCm = 170, weightKg = 70.0, age = 30, sex = Sex.FEMALE, goal = Goal.MAINTAIN))
            db.profileDao().upsertMeasure(BodyMeasure(epochDay = 20000, part = BodyPart.WAIST, cm = 84.5))
        }
        Backup.export(context, db, Uri.fromFile(file), mapOf("medidas.csv" to "x"), settings)
    }

    @After fun tearDown() {
        db.close()
        context.deleteDatabase(name)
        file.delete()
    }

    @Test fun medidasEAjustesVoltamDoArquivo() {
        runBlocking { db.profileDao().deleteMeasure(db.profileDao().getMeasures().single().id) }
        assertEquals(Backup.ImportResult.OK, Backup.import(context, db, Uri.fromFile(file)))
        assertEquals(84.5, runBlocking { db.profileDao().getMeasures().single().cm }, 0.0)
        assertEquals(settings, Backup.settings(context, Uri.fromFile(file)))
    }

    @Test fun bancoSoltoDasVersoesAntigasNaoTrazAjustes() {
        val old = File(context.cacheDir, "backup-test.db")
        ZipFile(file).use { zip -> zip.getInputStream(zip.getEntry(Backup.DB_ENTRY)).use { i -> old.outputStream().use { i.copyTo(it) } } }
        assertEquals(BackupSettings(), Backup.settings(context, Uri.fromFile(old)))
        old.delete()
    }

    @Test fun importarNoAppAplicaOsAjustes() {
        val app = TestApp.create().withProfile()
        try {
            app.viewModel.importData(context, Uri.fromFile(file))
            val deadline = System.currentTimeMillis() + 10_000
            while (app.viewModel.importing.value && System.currentTimeMillis() < deadline) Thread.sleep(50)
            assertEquals(AppStyle.KAWAII, app.viewModel.style.value)
            assertEquals(WeekStart.SUNDAY, app.viewModel.weekStart.value)
            assertEquals(90, app.viewModel.restPreset.value)
            assertEquals(false, app.viewModel.keepScreenOn.value)
            // Sem permissão para avisos, o lembrete não fica "ligado" sem funcionar.
            assertEquals(NotificationManagerCompat.from(context).areNotificationsEnabled(), app.viewModel.reminders.value)
            assertTrue(app.flags.backupSnoozed > 0)
        } finally {
            app.close()
        }
    }
}
