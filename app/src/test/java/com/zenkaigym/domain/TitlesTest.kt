package com.zenkaigym.domain

import com.zenkaigym.data.entity.MuscleGroup
import com.zenkaigym.data.entity.SetLog
import com.zenkaigym.data.entity.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TitlesTest {
    private fun set(ex: Long, index: Int = 0, day: Long = 1L) = SetLog(epochDay = day, exerciseId = ex, setIndex = index, reps = 10, weightKg = 40.0)

    private val bench = 1L
    private val bike = 2L
    private val squat = 3L
    private val groupOf = mapOf(bench to MuscleGroup.CHEST, bike to MuscleGroup.CARDIO, squat to MuscleGroup.QUADS)
    private val secondaryOf = mapOf(
        bench to listOf(MuscleGroup.TRICEPS, MuscleGroup.SHOULDERS_FRONT),
        squat to listOf(MuscleGroup.GLUTES, MuscleGroup.LOWER_BACK)
    )

    private fun points(sets: List<SetLog>, records: List<RecordEntry> = emptyList()) =
        TitlePoints.compute(sets, groupOf, secondaryOf, records)

    @Test
    fun familias_cobremTodosOsMusculosMenosCardio() {
        MuscleGroup.entries.forEach {
            if (it == MuscleGroup.CARDIO) assertNull(it.family()) else assertTrue(it.family() in MuscleFamily.entries)
        }
        assertEquals(6, MuscleFamily.entries.size)
    }

    @Test
    fun serie_valeUmNoPrincipalEMeioNosSecundarios() {
        val p = points(listOf(set(bench, 0), set(bench, 1)))
        assertEquals(2.0, p.getValue(MuscleFamily.CHEST), 0.001)
        assertEquals(1.0, p.getValue(MuscleFamily.ARMS), 0.001)
        assertEquals(1.0, p.getValue(MuscleFamily.SHOULDERS), 0.001)
        assertEquals(0.0, p.getValue(MuscleFamily.LEGS), 0.001)
        assertEquals(6, p.size)
    }

    @Test
    fun secundarioDaMesmaFamiliaNaoSomaDeNovo() {
        val p = points(listOf(set(squat)))
        assertEquals(1.0, p.getValue(MuscleFamily.LEGS), 0.001) // glúteos são perna
        assertEquals(0.5, p.getValue(MuscleFamily.BACK), 0.001)
    }

    @Test
    fun cardioNaoPontua() {
        assertEquals(0.0, points(listOf(set(bike))).values.sum(), 0.001)
    }

    @Test
    fun recorde_daCincoAoGrupoPrincipal() {
        val p = points(emptyList(), listOf(RecordEntry(bench, "Supino", 50.0, 40.0, 1L)))
        assertEquals(5.0, p.getValue(MuscleFamily.CHEST), 0.001)
        assertEquals(0.0, p.getValue(MuscleFamily.ARMS), 0.001)
    }

    @Test
    fun principal_eAMediaDasSeisFamilias() {
        val points = MuscleFamily.entries.associateWith { 0.0 } + (MuscleFamily.CHEST to 60.0) + (MuscleFamily.LEGS to 180.0)
        val board = Titles.board(points)
        assertEquals(40.0, board.main.points, 0.001)
        assertEquals(2, board.main.tier)
        assertEquals(2, board.groups.getValue(MuscleFamily.CHEST).tier)
        assertEquals(3, board.groups.getValue(MuscleFamily.LEGS).tier)
        assertEquals(0, board.groups.getValue(MuscleFamily.CORE).tier)
    }

    @Test
    fun degraus_mudamNosLimiares() {
        val limits = listOf(0, 10, 40, 100, 200, 350, 550, 800, 1200)
        limits.forEachIndexed { tier, min -> assertEquals(tier, Titles.tierOf(min.toDouble())) }
        assertEquals(0, Titles.tierOf(9.5))
        assertEquals(3, Titles.tierOf(199.9))
        assertEquals(8, Titles.tierOf(99_999.0))
    }

    @Test
    fun progresso_ateOProximoDegrau() {
        val info = Titles.info(70.0) // degrau 2: de 40 a 100
        assertEquals(40, info.floor)
        assertEquals(100, info.next)
        assertEquals(0.5f, info.fraction, 0.001f)
        val last = Titles.info(1500.0)
        assertNull(last.next)
        assertEquals(1f, last.fraction, 0.001f)
    }

    @Test
    fun nomes_mudamPorEstiloESexo() {
        assertEquals("Guerreiro Rei", Titles.name(AppStyle.SHONEN, 4, Sex.MALE))
        assertEquals("Guerreira Rainha", Titles.name(AppStyle.SHONEN, 4, Sex.FEMALE))
        assertEquals("Príncipe da Fofura", Titles.name(AppStyle.KAWAII, 4, Sex.MALE))
        assertEquals("Princesa da Fofura", Titles.name(AppStyle.KAWAII, 4, Sex.FEMALE))
        assertEquals("Overlord", Titles.name(AppStyle.ISEKAI, 5, Sex.FEMALE))
    }

    @Test
    fun nomes_saoUnicosDentroDeCadaEstilo() {
        AppStyle.entries.forEach { style ->
            Sex.entries.forEach { sex ->
                val names = (0..Titles.MAX_TIER).map { Titles.name(style, it, sex) }
                assertEquals(names.size, names.toSet().size)
            }
        }
    }

    @Test
    fun nomes_temTraducao() {
        AppStyle.entries.forEach { style ->
            Sex.entries.forEach { sex ->
                (0..Titles.MAX_TIER).map { Titles.name(style, it, sex) }.forEach {
                    assertTrue("sem tradução EN: $it", it in Translations.en)
                    assertTrue("sem tradução JA: $it", it in Translations.ja)
                }
            }
        }
        MuscleFamily.entries.forEach { assertTrue("sem tradução: ${it.pt}", it.pt in Translations.en && it.pt in Translations.ja) }
        assertNotEquals("", Titles.kanji(0))
    }

    // ---- Novo título ----

    private fun board(chest: Double, legs: Double = 0.0) =
        Titles.board(MuscleFamily.entries.associateWith { 0.0 } + (MuscleFamily.CHEST to chest) + (MuscleFamily.LEGS to legs))

    @Test
    fun novoTitulo_semReferenciaNaoComemora() {
        assertNull(TitleUp.detect(TitleTiers.decode(""), board(500.0)))
    }

    @Test
    fun novoTitulo_detectaGrupoEPrincipal() {
        val seen = TitleTiers.of(board(5.0))
        val up = TitleUp.detect(seen, board(60.0))!!
        assertEquals(listOf(TitleChange(MuscleFamily.CHEST, 0, 2)), up.groups)
        assertEquals(TitleChange(null, 0, 1), up.main) // média 10
    }

    @Test
    fun novoTitulo_quedaNaoComemora() {
        assertNull(TitleUp.detect(TitleTiers.of(board(60.0)), board(5.0)))
    }

    @Test
    fun referencia_idaEVolta() {
        val tiers = TitleTiers.of(board(60.0, 250.0))
        assertEquals(tiers, TitleTiers.decode(TitleTiers.encode(tiers)))
        assertTrue(TitleTiers.decode("lixo,:,CHEST:x").isEmpty())
    }
}
