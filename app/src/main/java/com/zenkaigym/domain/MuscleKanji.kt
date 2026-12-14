package com.zenkaigym.domain

import com.zenkaigym.data.entity.MuscleGroup

/** Kanji de cada grupo muscular (o da família); cardio tem o próprio. */
fun MuscleGroup.kanji(): String = family()?.kanji ?: "走"

/** Primeiro grupo de cada kanji, na ordem recebida (grupos do mesmo kanji viram um só). */
fun List<MuscleGroup>.distinctByKanji(): List<MuscleGroup> = distinctBy { it.kanji() }
