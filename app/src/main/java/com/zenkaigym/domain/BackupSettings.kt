package com.zenkaigym.domain

/** Ajustes que vão no backup ao lado do banco. Nulo = o arquivo não trazia esse ajuste (o do aparelho continua). */
data class BackupSettings(
    val theme: ThemeMode? = null, val style: AppStyle? = null, val weekStart: WeekStart? = null, val language: AppLanguage? = null,
    val keepScreenOn: Boolean? = null, val restSeconds: Int? = null, val reminders: Boolean? = null, val waterReminders: Boolean? = null
) {
    /** Uma linha "chave=valor" por ajuste. */
    fun encode(): String = listOf(
        THEME to theme?.name, STYLE to style?.name, WEEK_START to weekStart?.name, LANGUAGE to language?.name,
        SCREEN to keepScreenOn, REST to restSeconds, REMINDERS to reminders, WATER to waterReminders
    ).filter { it.second != null }.joinToString("\n") { "${it.first}=${it.second}" }

    companion object {
        private const val THEME = "tema"
        private const val STYLE = "estilo"
        private const val WEEK_START = "inicio_da_semana"
        private const val LANGUAGE = "idioma"
        private const val SCREEN = "tela_acesa"
        private const val REST = "descanso"
        private const val REMINDERS = "lembretes"
        private const val WATER = "lembretes_agua"

        /** Lê o texto de [encode]; chaves e valores desconhecidos são ignorados. */
        fun decode(text: String): BackupSettings {
            val values = text.lines().filter { '=' in it }.associate { it.substringBefore('=').trim() to it.substringAfter('=').trim() }
            return BackupSettings(
                theme = ThemeMode.entries.firstOrNull { it.name == values[THEME] },
                style = AppStyle.entries.firstOrNull { it.name == values[STYLE] },
                weekStart = WeekStart.entries.firstOrNull { it.name == values[WEEK_START] },
                language = AppLanguage.entries.firstOrNull { it.name == values[LANGUAGE] },
                keepScreenOn = values[SCREEN]?.toBooleanStrictOrNull(),
                restSeconds = values[REST]?.toIntOrNull()?.takeIf { it in Progression.REST_PRESETS },
                reminders = values[REMINDERS]?.toBooleanStrictOrNull(),
                waterReminders = values[WATER]?.toBooleanStrictOrNull()
            )
        }
    }
}

/** Quando o Dojo lembra de guardar um backup. */
object BackupReminder {
    const val EVERY_DAYS = 30

    /**
     * Passaram [EVERY_DAYS] dias desde o último backup ([lastExport]) ou, se nunca houve, desde o primeiro registro
     * ([firstDay]); quem dispensou o aviso em [snoozed] só o revê depois do mesmo prazo. -1 = nunca.
     */
    fun due(today: Long, firstDay: Long, lastExport: Long, snoozed: Long): Boolean =
        today - maxOf(if (lastExport >= 0) lastExport else firstDay, snoozed) >= EVERY_DAYS
}
