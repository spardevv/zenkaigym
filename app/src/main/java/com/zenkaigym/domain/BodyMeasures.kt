package com.zenkaigym.domain

import com.zenkaigym.data.entity.BodyMeasure
import com.zenkaigym.data.entity.BodyPart
import com.zenkaigym.util.toDecimalOrNull

/** Uma parte do corpo na Evolução: a última medida, quanto mudou desde a primeira e o histórico (da mais nova à mais antiga). */
data class MeasureSummary(val part: BodyPart, val current: Double?, val change: Double?, val history: List<BodyMeasure>)

object BodyMeasures {
    private val CM = 10.0..250.0

    /** Medida digitada, ou null se não é um número entre 10 e 250 cm. */
    fun parse(text: String): Double? = text.toDecimalOrNull()?.takeIf { it in CM }

    /** Todas as partes, na ordem de [BodyPart]; sem registro, os valores ficam nulos. */
    fun summary(entries: List<BodyMeasure>): List<MeasureSummary> {
        val byPart = entries.groupBy { it.part }
        return BodyPart.entries.map { part ->
            val history = byPart[part].orEmpty().sortedByDescending { it.epochDay }
            val current = history.firstOrNull()?.cm
            MeasureSummary(part, current, if (history.size < 2) null else current!! - history.last().cm, history)
        }
    }
}
