package com.zenkaigym.ui.screens

import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import com.zenkaigym.util.formatEpochDay
import com.zenkaigym.util.dayOfWeekFromEpochDay
import com.zenkaigym.util.WEEK_DAYS_SHORT
import com.zenkaigym.ui.theme.Zen
import com.zenkaigym.ui.theme.Midori
import com.zenkaigym.ui.theme.Ki
import com.zenkaigym.ui.components.ZenChip
import com.zenkaigym.data.entity.MealType
import com.zenkaigym.domain.Yesterday
import androidx.compose.runtime.Composable
import com.zenkaigym.domain.DojoWorkoutState
import com.zenkaigym.domain.tr
import com.zenkaigym.ui.components.SheetOption
import com.zenkaigym.ui.components.ZenSheet
import com.zenkaigym.ui.theme.Aka

/** Folha do ⋯ do treino de hoje: as ações secundárias de cada estado do cartão. */
@Composable
fun WorkoutSheet(
    state: DojoWorkoutState,
    title: String,
    subtitle: String?,
    onDismiss: () -> Unit,
    onMarkDone: () -> Unit,
    onUndoDone: () -> Unit,
    onSkip: () -> Unit,
    onChange: () -> Unit,
    /** Treino livre num dia de descanso: não há o que remarcar, só desistir dele. */
    free: Boolean = false,
    onRest: () -> Unit = {},
    onYesterday: (() -> Unit)? = null
) {
    ZenSheet(onDismiss, accent = Aka, title = title, subtitle = subtitle) {
        when (state) {
            DojoWorkoutState.PENDING, DojoWorkoutState.IN_PROGRESS -> {
                SheetOption(tr("Marcar como feito"), tr("Conta o treino de hoje sem registrar séries."), onMarkDone)
                if (free) SheetOption(tr("Voltar ao descanso"), tr("Desiste do treino livre. As séries já registradas ficam no histórico."), onRest)
                else SheetOption(tr("Não realizado"), tr("A sessão passa para o próximo dia de treino."), onSkip)
                SheetOption(tr("Trocar o treino de hoje"), tr("Escolhe outra sessão da semana só para hoje."), onChange)
            }
            DojoWorkoutState.DONE ->
                SheetOption(tr("Desfazer conclusão"), tr("O treino de hoje volta a ficar pendente."), onUndoDone)
            DojoWorkoutState.SKIPPED ->
                SheetOption(tr("Trocar o treino de hoje"), tr("Escolhe outra sessão da semana só para hoje."), onChange)
            else -> Unit
        }
        YesterdayOption(onYesterday)
    }
}

/** Folha do ⋯ da refeição: prato fora do cardápio, não realizei e atalho para a Dieta. */
@Composable
fun MealSheet(
    title: String,
    subtitle: String,
    canSkip: Boolean,
    onDismiss: () -> Unit,
    onOther: () -> Unit,
    onSkip: () -> Unit,
    onMenu: () -> Unit,
    onYesterday: (() -> Unit)? = null
) {
    ZenSheet(onDismiss, accent = Aka, title = title, subtitle = subtitle) {
        SheetOption(tr("Comi outra coisa"), tr("Registra um prato da sua lista ou um prato livre, em kcal."), onOther)
        if (canSkip) SheetOption(tr("Não realizei"), tr("As próximas refeições do dia se ajustam."), onSkip)
        SheetOption(tr("Ver no cardápio"), tr("Abre a Dieta no dia de hoje."), onMenu)
        YesterdayOption(onYesterday)
    }
}

@Composable
private fun YesterdayOption(onClick: (() -> Unit)?) {
    if (onClick != null) SheetOption(tr("Marcar o dia de ontem"), tr("O treino e as refeições que ficaram sem marca."), onClick)
}

/**
 * Folha de ontem: o treino e cada refeição com "Feito" e "Não fiz". Tocar na marca escolhida a desfaz; a folha
 * continua aberta para marcar tudo de uma vez.
 */
@Composable
fun YesterdaySheet(
    yesterday: Yesterday,
    onDismiss: () -> Unit,
    onWorkout: (Boolean?) -> Unit,
    onMeal: (MealType, Boolean?, Int) -> Unit
) {
    ZenSheet(
        onDismiss, accent = Ki, title = tr("Ontem"),
        subtitle = WEEK_DAYS_SHORT[dayOfWeekFromEpochDay(yesterday.epochDay) - 1] + " · " + formatEpochDay(yesterday.epochDay)
    ) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
            yesterday.session?.let {
                MarkRow(tr(it.day.name), tr("Treino"), yesterday.workout, Ki, onWorkout)
            }
            yesterday.meals.forEach { entry ->
                val type = entry.meal.meal.type
                MarkRow(tr(entry.meal.meal.name), tr("{0} kcal", entry.kcal), entry.done, Midori) { onMeal(type, it, entry.kcal) }
            }
        }
    }
}

@Composable
private fun MarkRow(name: String, detail: String, done: Boolean?, accent: Color, onMark: (Boolean?) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, color = Zen.p.muted, style = MaterialTheme.typography.bodySmall)
        }
        listOf(true to tr("Feito"), false to tr("Não fiz")).forEach { (value, label) ->
            ZenChip(
                label, done == value, { onMark(if (done == value) null else value) },
                Modifier.width(72.dp).semantics { contentDescription = "$name: $label" },
                accent = if (value) accent else Zen.p.muted, compact = true
            )
        }
    }
}
