package com.zenkaigym.ui

import com.zenkaigym.data.entity.WeightEntry
import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.zenkaigym.data.AppDatabase
import com.zenkaigym.data.AppFlags
import com.zenkaigym.data.IntroPrefs
import com.zenkaigym.data.entity.Availability
import com.zenkaigym.data.entity.Goal
import com.zenkaigym.data.entity.SetLog
import com.zenkaigym.data.entity.Sex
import com.zenkaigym.data.entity.UserProfile
import com.zenkaigym.data.repo.ZenRepository
import com.zenkaigym.domain.AppLanguage
import com.zenkaigym.domain.I18n
import com.zenkaigym.domain.IntroGate
import com.zenkaigym.domain.RuleBasedEngine
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Ambiente isolado para testes de interface: banco em memória, preferências zeradas e idioma português.
 * Cria o [ZenViewModel] real, então os testes exercitam a tela junto com a lógica e o banco.
 */
class TestApp private constructor(private val context: Context) {
    // Consultas e escritas do Room num executor só deste ambiente. Ao fechar, as tarefas novas são ignoradas e as que
    // já estão rodando terminam antes do banco fechar. Sem shutdown: o Room ainda agenda tarefas depois, e um
    // executor desligado as recusaria com exceção. As threads morrem sozinhas depois de um segundo paradas.
    private val pool = ThreadPoolExecutor(4, 4, 1, TimeUnit.SECONDS, LinkedBlockingQueue()).apply { allowCoreThreadTimeOut(true) }
    private val running = AtomicInteger()
    @Volatile private var closing = false
    private val dbExecutor = Executor { task ->
        pool.execute {
            running.incrementAndGet()
            try { if (!closing) task.run() } finally { running.decrementAndGet() }
        }
    }
    val db: AppDatabase = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .allowMainThreadQueries()
        .setQueryExecutor(dbExecutor)
        .setTransactionExecutor(dbExecutor)
        .build()
    val repo = ZenRepository(db, RuleBasedEngine())
    val flags = AppFlags(context)
    val viewModel: ZenViewModel

    init {
        runBlocking { repo.ensureSeed() }
        viewModel = ZenViewModel(repo, IntroGate(IntroPrefs(context)), flags)
    }

    /** Perfil salvo + alimentos de exemplo, como depois do primeiro uso. */
    fun withProfile(): TestApp = apply {
        runBlocking {
            repo.saveProfile(
                UserProfile(heightCm = 178, weightKg = 82.5, age = 30, sex = Sex.MALE, goal = Goal.MAINTAIN),
                (1..7).map { Availability(it, it in setOf(1, 3, 5), "18:00", "19:00") }
            )
            repo.addFoodExamples()
        }
        flags.setupDone = true
    }

    /** Perfil com treino ativo nos 7 dias da semana: assim há sessão hoje, qualquer que seja o dia. */
    fun withWorkoutEveryDay(): TestApp = withProfile().apply {
        runBlocking {
            repo.saveAvailability((1..7).map { Availability(it, true, "18:00", "19:00") })
            repo.generateWorkoutProposal()
            repo.acceptWorkout(repo.proposedWorkout.first()!!.plan.id)
        }
    }

    /** Perfil com ficha ativa só no dia seguinte: hoje é descanso, qualquer que seja o dia. */
    fun withRestToday(): TestApp = withProfile().apply {
        val tomorrow = com.zenkaigym.util.dayOfWeekFromEpochDay(viewModel.clock.value.epochDay + 1)
        runBlocking {
            repo.saveAvailability((1..7).map { Availability(it, it == tomorrow, "18:00", "19:00") })
            repo.generateWorkoutProposal()
            repo.acceptWorkout(repo.proposedWorkout.first()!!.plan.id)
        }
    }

    /** Como se o app já fosse usado há [days] dias: um peso registrado naquele dia. */
    fun usedSince(days: Int): TestApp = apply {
        runBlocking { db.profileDao().insertWeight(WeightEntry(epochDay = viewModel.clock.value.epochDay - days, weightKg = 82.0)) }
    }

    /** Perfil com dieta ativa (a sugestão aceita): assim o Dojo mostra as refeições do dia. */
    fun withDiet(): TestApp = withProfile().apply {
        runBlocking {
            repo.ensureDietSuggestion()
            val proposal = checkNotNull(repo.proposedDiet.first()) { "ensureDietSuggestion não gerou uma dieta" }
            repo.acceptDiet(proposal.plan.id)
        }
    }

    /** Treino ativo + uma série de trabalho registrada hoje no primeiro exercício. Devolve o nome dele. */
    fun withLoggedSet(): TestApp = withWorkoutEveryDay().apply {
        runBlocking {
            val first = repo.exercises.first().first()
            loggedExerciseName = first.name
            repo.logSet(SetLog(epochDay = viewModel.clock.value.epochDay, exerciseId = first.id, setIndex = 1, reps = 10, weightKg = 20.0))
        }
    }

    /** Nome do exercício registrado por [withLoggedSet]. */
    var loggedExerciseName: String = ""
        private set

    /**
     * Fecha o banco sem deixar consulta pela metade: uma consulta atrasada (ex.: o Room reagindo à última gravação)
     * que encontra o banco fechado lança exceção numa corrotina de fundo e derruba o processo, levando junto o
     * resto da suíte. Primeiro param os fluxos do ViewModel, depois param as tarefas novas e termina o que já rodava.
     */
    fun close() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync { viewModel.viewModelScope.cancel() }
        closing = true
        val deadline = System.currentTimeMillis() + 5_000
        while (running.get() > 0 && System.currentTimeMillis() < deadline) Thread.sleep(10)
        db.close()
        I18n.select(AppLanguage.PT, "pt")
    }

    companion object {
        /** Cria o ambiente na thread principal (o ViewModel precisa dela) com as preferências limpas. */
        fun create(): TestApp {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            listOf("zenkaigym_intro", "zenkaigym_flags").forEach {
                context.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit()
            }
            I18n.select(AppLanguage.PT, "pt")
            var app: TestApp? = null
            InstrumentationRegistry.getInstrumentation().runOnMainSync { app = TestApp(context) }
            return app!!
        }
    }
}
