package com.zenkaigym.data

import android.content.Context
import com.zenkaigym.domain.AppLanguage
import com.zenkaigym.domain.AppStyle
import com.zenkaigym.domain.WeekStart
import com.zenkaigym.domain.IntroStore
import com.zenkaigym.domain.ThemeMode

class IntroPrefs(context: Context) : IntroStore {
    private val prefs = context.getSharedPreferences("zenkaigym_intro", Context.MODE_PRIVATE)

    override fun isSeen() = prefs.getBoolean(KEY_SEEN, false)
    override fun setSeen() = prefs.edit().putBoolean(KEY_SEEN, true).apply()

    private companion object {
        const val KEY_SEEN = "intro_seen"
    }
}

/** Marcas de primeira execução (ex.: alimentos iniciais já inseridos). */
class AppFlags(context: Context) {
    private val prefs = context.getSharedPreferences("zenkaigym_flags", Context.MODE_PRIVATE)

    var foodsSeeded: Boolean
        get() = prefs.getBoolean("foods_seeded", false)
        set(value) = prefs.edit().putBoolean("foods_seeded", value).apply()

    var themeMode: ThemeMode
        get() = ThemeMode.fromName(prefs.getString("theme_mode", null))
        set(value) = prefs.edit().putString("theme_mode", value.name).apply()

    /** Estilo visual escolhido em Ajustes; padrão: Shōnen. */
    var style: AppStyle
        get() = AppStyle.fromName(prefs.getString("app_style", null))
        set(value) = prefs.edit().putString("app_style", value.name).apply()

    /** Primeiro dia da semana; padrão: segunda. */
    var weekStart: WeekStart
        get() = WeekStart.fromName(prefs.getString("week_start", null))
        set(value) = prefs.edit().putString("week_start", value.name).apply()

    /** Idioma escolhido em Ajustes; padrão: seguir o sistema. */
    var language: AppLanguage
        get() = AppLanguage.fromName(prefs.getString("language", null))
        set(value) = prefs.edit().putString("language", value.name).apply()

    /** Dia (epochDay) com o modo treino aberto; -1 = nenhum. Faz o app reabrir direto no treino em andamento. */
    var trainingDay: Long
        get() = prefs.getLong("training_day", -1L)
        set(value) = prefs.edit().putLong("training_day", value).apply()

    /** Troca manual do treino de hoje: semana (epochDay do início), dia a partir do qual vale e sessão escolhida. -1 = nenhuma. */
    var swapWeek: Long
        get() = prefs.getLong("swap_week", -1L)
        set(value) = prefs.edit().putLong("swap_week", value).apply()
    var swapFrom: Long
        get() = prefs.getLong("swap_from", -1L)
        set(value) = prefs.edit().putLong("swap_from", value).apply()
    var swapDayId: Long
        get() = prefs.getLong("swap_day_id", -1L)
        set(value) = prefs.edit().putLong("swap_day_id", value).apply()

    /** Treino livre: o dia de descanso (epochDay) em que vale e a sessão da ficha escolhida. -1 = nenhum. */
    var freeDay: Long
        get() = prefs.getLong("free_day", -1L)
        set(value) = prefs.edit().putLong("free_day", value).apply()
    var freeDayId: Long
        get() = prefs.getLong("free_day_id", -1L)
        set(value) = prefs.edit().putLong("free_day_id", value).apply()

    /** Dia (epochDay) do último backup exportado e o dia em que o lembrete de backup foi dispensado. -1 = nunca. */
    var lastExport: Long
        get() = prefs.getLong("last_export", -1L)
        set(value) = prefs.edit().putLong("last_export", value).apply()
    var backupSnoozed: Long
        get() = prefs.getLong("backup_snoozed", -1L)
        set(value) = prefs.edit().putLong("backup_snoozed", value).apply()

    /** Manter a tela acesa no modo treino. */
    var keepScreenOn: Boolean
        get() = prefs.getBoolean("keep_screen_on", true)
        set(value) = prefs.edit().putBoolean("keep_screen_on", value).apply()

    /** Descanso fixo entre séries em segundos; 0 = automático (pela faixa de repetições). */
    var restSeconds: Int
        get() = prefs.getInt("rest_seconds", 0)
        set(value) = prefs.edit().putInt("rest_seconds", value).apply()

    /** Lembretes de refeição e treino ligados. */
    var remindersEnabled: Boolean
        get() = prefs.getBoolean("reminders_enabled", false)
        set(value) = prefs.edit().putBoolean("reminders_enabled", value).apply()

    /** Lembretes de beber água ligados (independentes dos de refeição e treino). */
    var waterReminders: Boolean
        get() = prefs.getBoolean("water_reminders", false)
        set(value) = prefs.edit().putBoolean("water_reminders", value).apply()

    /** Último nível já comemorado com a cena de subida; -1 = ainda sem referência (não comemora o nível inicial). */
    var lastLevelSeen: Int
        get() = prefs.getInt("last_level_seen", -1)
        set(value) = prefs.edit().putInt("last_level_seen", value).apply()

    /** Degraus dos títulos já comemorados ("main:2,CHEST:3"); vazio = ainda sem referência. */
    var titleTiersSeen: String
        get() = prefs.getString("title_tiers_seen", "").orEmpty()
        set(value) = prefs.edit().putString("title_tiers_seen", value).apply()

    /** O cartão "Como quer ser chamado?" do Dojo já foi respondido ou dispensado. */
    var namePromptDismissed: Boolean
        get() = prefs.getBoolean("name_prompt_dismissed", false)
        set(value) = prefs.edit().putBoolean("name_prompt_dismissed", value).apply()

    /** O pedido de permissão de notificações para o descanso já foi feito uma vez no modo treino. */
    var restPermissionAsked: Boolean
        get() = prefs.getBoolean("rest_permission_asked", false)
        set(value) = prefs.edit().putBoolean("rest_permission_asked", value).apply()

    /** Configuração inicial (tema + perfil) já concluída. */
    var setupDone: Boolean
        get() = prefs.getBoolean("setup_done", false)
        set(value) = prefs.edit().putBoolean("setup_done", value).apply()
}
