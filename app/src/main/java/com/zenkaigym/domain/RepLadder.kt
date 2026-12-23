package com.zenkaigym.domain

import com.zenkaigym.data.entity.ExerciseKind

/** Faixas de repetições que a ficha oferece, da mais pesada à mais leve; segundos na prancha e minutos no cardio. */
object RepLadder {
    private val strength = listOf("3-5", "4-6", "5-8", "6-10", "8-12", "10-12", "10-15", "12-15", "15-20", "20-30")
    private val hold = listOf("15-20s", "20-30s", "30-45s", "45-60s", "60-90s")
    private val cardio = (5..60 step 5).map { "${it}min" }

    fun of(kind: ExerciseKind): List<String> = when (kind) {
        ExerciseKind.HOLD -> hold
        ExerciseKind.CARDIO -> cardio
        else -> strength
    }

    private fun default(kind: ExerciseKind) = when (kind) {
        ExerciseKind.HOLD -> "30-45s"
        ExerciseKind.CARDIO -> "10min"
        else -> "8-12"
    }

    /** Soma das pontas: ordena as faixas e encaixa entre elas uma que não esteja na lista (ex.: 8-10). */
    private fun rank(reps: String): Int? = Progression.parseReps(reps)?.let { it.min + it.max }

    /** Faixa seguinte ([delta] > 0) ou anterior a [reps]; nas pontas não muda. */
    fun step(kind: ExerciseKind, reps: String, delta: Int): String {
        val current = rank(reps) ?: return default(kind)
        val options = of(kind)
        return (if (delta > 0) options.firstOrNull { rank(it)!! > current } else options.lastOrNull { rank(it)!! < current }) ?: reps
    }
}
