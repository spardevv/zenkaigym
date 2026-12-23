package com.zenkaigym.domain

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** Idiomas de fato disponíveis no app. */
enum class Lang { PT, EN, JA }

/** Escolha do usuário em Ajustes: seguir o sistema ou fixar um idioma. */
enum class AppLanguage(val nativeName: String) {
    SYSTEM(""),
    PT("Português (Brasil)"),
    EN("English (US)"),
    JA("日本語");

    companion object {
        fun fromName(name: String?): AppLanguage = entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

/**
 * Idioma atual. É um estado do Compose: qualquer texto montado com [tr] durante a composição
 * é refeito sozinho quando o idioma muda. Os textos do app são escritos em português e usados como chave.
 */
object I18n {
    private var current by mutableStateOf(Lang.PT)

    val lang: Lang get() = current

    /** Sistema em português ou japonês usa o respectivo idioma; qualquer outro cai em inglês. */
    fun resolve(choice: AppLanguage, systemLanguage: String): Lang = when (choice) {
        AppLanguage.PT -> Lang.PT
        AppLanguage.EN -> Lang.EN
        AppLanguage.JA -> Lang.JA
        AppLanguage.SYSTEM -> when (systemLanguage.lowercase().take(2)) {
            "pt" -> Lang.PT
            "ja" -> Lang.JA
            else -> Lang.EN
        }
    }

    fun select(choice: AppLanguage, systemLanguage: String = Locale.getDefault().language) {
        current = resolve(choice, systemLanguage)
    }
}

private val placeholder = Regex("""\{(\d+)\}""")

/**
 * Traduz um texto escrito em português. Valores variáveis entram como {0}, {1}... no texto.
 * Sem tradução cadastrada, devolve o próprio texto em português.
 */
fun tr(pt: String, vararg args: Any?): String {
    val text = when (I18n.lang) {
        Lang.PT -> pt
        Lang.EN -> Translations.en[pt] ?: pt
        Lang.JA -> Translations.ja[pt] ?: pt
    }
    if (args.isEmpty()) return text
    return placeholder.replace(text) { m -> args.getOrNull(m.groupValues[1].toInt())?.toString() ?: m.value }
}

/** Número com [digits] casas e a vírgula ou o ponto do idioma do app; [trim] tira os zeros que sobram (78,0 → 78). */
fun decimal(value: Double, digits: Int = 1, trim: Boolean = false): String {
    val text = String.format(Locale.US, "%.${digits}f", value)
    val short = if (trim && digits > 0) text.trimEnd('0').trimEnd('.') else text
    return if (I18n.lang == Lang.PT) short.replace('.', ',') else short
}

/** Texto do singular ("1 treino") ou do plural ("2 treinos"), já traduzidos por quem chama. */
fun plural(count: Int, one: String, many: String): String = if (count == 1) one else many

fun setsText(count: Int): String = plural(count, tr("1 série"), tr("{0} séries", count))
fun exercisesText(count: Int): String = plural(count, tr("1 exercício"), tr("{0} exercícios", count))
fun daysText(count: Int): String = plural(count, tr("1 dia"), tr("{0} dias", count))
