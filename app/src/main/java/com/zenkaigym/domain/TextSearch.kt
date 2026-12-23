package com.zenkaigym.domain

import java.text.Normalizer

/** Busca nas listas do app: sem diferenciar acentos nem maiúsculas, com as palavras em qualquer ordem. */
object TextSearch {
    private val accents = Regex("\\p{Mn}+")

    private fun plain(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD).replace(accents, "").lowercase()

    fun matches(query: String, text: String): Boolean {
        val target = plain(text)
        return plain(query).split(' ').filter { it.isNotBlank() }.all { it in target }
    }
}
