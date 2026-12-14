package com.zenkaigym.domain

import com.zenkaigym.data.entity.MuscleGroup
import com.zenkaigym.data.entity.SetLog
import com.zenkaigym.data.entity.Sex

// ---- Famílias musculares ----------------------------------------------------------------------------------

/** As seis famílias que ganham título próprio (as mesmas dos kanji do app); cardio fica fora. */
enum class MuscleFamily(val kanji: String, val pt: String) {
    CHEST("胸", "Peito"),
    BACK("背", "Costas"),
    LEGS("脚", "Pernas"),
    SHOULDERS("肩", "Ombros"),
    ARMS("腕", "Braços"),
    CORE("腹", "Core");

    val label: String get() = tr(pt)
}

fun MuscleGroup.family(): MuscleFamily? = when (this) {
    MuscleGroup.CHEST -> MuscleFamily.CHEST
    MuscleGroup.LATS, MuscleGroup.MID_BACK, MuscleGroup.TRAPS, MuscleGroup.LOWER_BACK -> MuscleFamily.BACK
    MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, MuscleGroup.ADDUCTORS, MuscleGroup.CALVES -> MuscleFamily.LEGS
    MuscleGroup.SHOULDERS_FRONT, MuscleGroup.SHOULDERS_SIDE, MuscleGroup.SHOULDERS_REAR -> MuscleFamily.SHOULDERS
    MuscleGroup.BICEPS, MuscleGroup.TRICEPS, MuscleGroup.FOREARMS -> MuscleFamily.ARMS
    MuscleGroup.ABS, MuscleGroup.OBLIQUES -> MuscleFamily.CORE
    MuscleGroup.CARDIO -> null
}

// ---- Pontos -----------------------------------------------------------------------------------------------

/**
 * Pontos de cada família: série registrada vale [SET] no músculo principal e [SECONDARY] nas outras
 * famílias que o exercício também trabalha; recorde de carga vale [RECORD] no principal.
 */
object TitlePoints {
    const val SET = 1.0
    const val SECONDARY = 0.5
    const val RECORD = 5.0

    fun compute(
        sets: List<SetLog>,
        groupOf: Map<Long, MuscleGroup>,
        secondaryOf: Map<Long, List<MuscleGroup>>,
        records: List<RecordEntry>
    ): Map<MuscleFamily, Double> {
        val points = MuscleFamily.entries.associateWith { 0.0 }.toMutableMap()
        fun add(family: MuscleFamily, value: Double) {
            points[family] = points.getValue(family) + value
        }
        sets.forEach { set ->
            val main = groupOf[set.exerciseId]?.family() ?: return@forEach
            add(main, SET)
            secondaryOf[set.exerciseId].orEmpty().mapNotNull { it.family() }.toSet()
                .filter { it != main }.forEach { add(it, SECONDARY) }
        }
        records.forEach { record -> groupOf[record.exerciseId]?.family()?.let { add(it, RECORD) } }
        return points
    }
}

// ---- Títulos ----------------------------------------------------------------------------------------------

/** Onde está um grupo (ou o título principal): degrau, pontos e a faixa até o próximo. */
data class TitleInfo(val tier: Int, val points: Double, val floor: Int, val next: Int?) {
    val fraction: Float get() =
        if (next == null) 1f else ((points - floor) / (next - floor)).toFloat().coerceIn(0f, 1f)
}

/** Título principal (média das famílias) e o de cada família. */
data class TitleBoard(val main: TitleInfo, val groups: Map<MuscleFamily, TitleInfo>)

object Titles {
    /** Pontos mínimos de cada degrau. */
    private val THRESHOLDS = listOf(0, 10, 40, 100, 200, 350, 550, 800, 1200)
    val MAX_TIER = THRESHOLDS.lastIndex

    private val KANJI = listOf("初", "歩", "進", "鋭", "王", "伝", "神", "極", "超")

    fun kanji(tier: Int): String = KANJI[tier.coerceIn(0, MAX_TIER)]

    fun tierOf(points: Double): Int = THRESHOLDS.indexOfLast { points >= it }.coerceAtLeast(0)

    fun info(points: Double): TitleInfo {
        val tier = tierOf(points)
        return TitleInfo(tier, points, THRESHOLDS[tier], THRESHOLDS.getOrNull(tier + 1))
    }

    fun board(points: Map<MuscleFamily, Double>): TitleBoard {
        val groups = MuscleFamily.entries.associateWith { info(points[it] ?: 0.0) }
        return TitleBoard(info(groups.values.sumOf { it.points } / groups.size), groups)
    }

    /** Título em português (chave de tr()), no tema do estilo e na forma do sexo informado no perfil. */
    fun name(style: AppStyle, tier: Int, sex: Sex): String {
        val names = when (style) {
            AppStyle.SHONEN -> SHONEN
            AppStyle.KAWAII -> KAWAII
            AppStyle.ISEKAI -> ISEKAI
        }
        val (male, female) = names[tier.coerceIn(0, MAX_TIER)]
        return if (sex == Sex.FEMALE) female else male
    }

    private fun same(name: String) = name to name

    private val SHONEN = listOf(
        same("Aspirante"),
        "Guerreiro Novato" to "Guerreira Novata",
        "Guerreiro Bestial" to "Guerreira Bestial",
        "Guerreiro de Elite" to "Guerreira de Elite",
        "Guerreiro Rei" to "Guerreira Rainha",
        "Guerreiro Lendário" to "Guerreira Lendária",
        "Guerreiro Divino" to "Guerreira Divina",
        "Guerreiro Supremo" to "Guerreira Suprema",
        "Guerreiro Além dos Limites" to "Guerreira Além dos Limites"
    )

    private val KAWAII = listOf(
        same("Bolinha de Algodão"),
        "Fofo" to "Fofa",
        "Super Fofo" to "Super Fofa",
        "Mega Fofo" to "Mega Fofa",
        "Príncipe da Fofura" to "Princesa da Fofura",
        "Rei da Fofura" to "Rainha da Fofura",
        "Deus da Fofura" to "Deusa da Fofura",
        same("Fofura Encarnada"),
        same("Fofura Absoluta")
    )

    private val ISEKAI = listOf(
        same("NPC"),
        same("Iniciante"),
        "Honrado" to "Honrada",
        same("Beta Tester"),
        same("Hacker"),
        same("Overlord"),
        same("Cheater"),
        same("Game Breaker"),
        same("Mestre do Jogo (GM)")
    )
}

// ---- Novo título ------------------------------------------------------------------------------------------

/** Subida de degrau de um título; [family] nula é o título principal. */
data class TitleChange(val family: MuscleFamily?, val fromTier: Int, val toTier: Int)

/** Degraus já comemorados, guardados como texto ("main:2,CHEST:3"). */
object TitleTiers {
    private const val MAIN = "main"

    fun of(board: TitleBoard): Map<String, Int> =
        mapOf(MAIN to board.main.tier) + board.groups.entries.associate { it.key.name to it.value.tier }

    fun encode(tiers: Map<String, Int>): String = tiers.entries.joinToString(",") { "${it.key}:${it.value}" }

    fun decode(text: String): Map<String, Int> = text.split(",").mapNotNull { part ->
        val key = part.substringBefore(":")
        val tier = part.substringAfter(":", "").toIntOrNull()
        if (key.isEmpty() || tier == null) null else key to tier
    }.toMap()

    internal fun main(tiers: Map<String, Int>): Int = tiers[MAIN] ?: 0
}

/** Títulos que subiram desde a última comemoração. */
data class TitleUp(val main: TitleChange?, val groups: List<TitleChange>) {
    companion object {
        /** null sem referência (primeira vez) ou quando nada subiu. */
        fun detect(seen: Map<String, Int>, board: TitleBoard): TitleUp? {
            if (seen.isEmpty()) return null
            val seenMain = TitleTiers.main(seen)
            val main = if (board.main.tier > seenMain) TitleChange(null, seenMain, board.main.tier) else null
            val groups = MuscleFamily.entries.mapNotNull { family ->
                val from = seen[family.name] ?: 0
                val to = board.groups.getValue(family).tier
                if (to > from) TitleChange(family, from, to) else null
            }
            return if (main == null && groups.isEmpty()) null else TitleUp(main, groups)
        }
    }
}
