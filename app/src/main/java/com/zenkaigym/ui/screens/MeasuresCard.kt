package com.zenkaigym.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zenkaigym.data.entity.BodyMeasure
import com.zenkaigym.data.entity.BodyPart
import com.zenkaigym.domain.BodyMeasures
import com.zenkaigym.domain.MeasureSummary
import com.zenkaigym.domain.decimal
import com.zenkaigym.domain.tr
import com.zenkaigym.ui.components.KanjiBadge
import com.zenkaigym.ui.components.SectionTitle
import com.zenkaigym.ui.components.ZenButton
import com.zenkaigym.ui.components.ZenCard
import com.zenkaigym.ui.components.ZenDialog
import com.zenkaigym.ui.components.ZenField
import com.zenkaigym.ui.components.ZenIcon
import com.zenkaigym.ui.components.ZenIcons
import com.zenkaigym.ui.theme.Aka
import com.zenkaigym.ui.theme.Daidai
import com.zenkaigym.ui.theme.Zen
import com.zenkaigym.util.formatEpochDay

/** Medidas com a fita (aba Peso da Evolução): a última de cada parte e quanto mudou; tocar registra ou corrige. */
@Composable
fun MeasuresCard(
    measures: List<BodyMeasure>,
    onRegister: (BodyPart, Double) -> Unit,
    onEdit: (Long, Double) -> Unit,
    onRemove: (Long) -> Unit
) {
    val summary = remember(measures) { BodyMeasures.summary(measures) }
    var open by remember { mutableStateOf<BodyPart?>(null) }
    ZenCard(accent = Daidai, entranceIndex = 3) {
        SectionTitle(tr("Medidas corporais"), accent = Daidai)
        Spacer(Modifier.height(4.dp))
        Text(tr("Toque numa parte para registrar em centímetros."), color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(6.dp))
        summary.forEach { m ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button) { open = m.part },
                verticalAlignment = Alignment.CenterVertically
            ) {
                KanjiBadge(m.part.kanji, color = Daidai, size = 34.dp)
                Text(m.part.label, Modifier.weight(1f).padding(horizontal = 10.dp), style = MaterialTheme.typography.bodyLarge)
                Column(horizontalAlignment = Alignment.End) {
                    Text(m.current?.let(::cmText) ?: "—", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                    m.change?.let {
                        Text(tr("{0} desde o início", signedCm(it)), color = Zen.p.muted, style = MaterialTheme.typography.labelSmall)
                    }
                }
                ZenIcon(ZenIcons.Edit, Modifier.padding(start = 8.dp), size = 16.dp, color = Zen.p.muted)
            }
        }
    }

    open?.let { part ->
        MeasureDialog(
            summary.first { it.part == part }, onDismiss = { open = null },
            onRegister = { open = null; onRegister(part, it) },
            onEdit = { id, cm -> open = null; onEdit(id, cm) },
            onRemove = { open = null; onRemove(it) }
        )
    }
}

/** Nova medida da parte e as últimas registradas; tocar numa delas passa a corrigi-la. */
@Composable
private fun MeasureDialog(
    summary: MeasureSummary,
    onDismiss: () -> Unit,
    onRegister: (Double) -> Unit,
    onEdit: (Long, Double) -> Unit,
    onRemove: (Long) -> Unit
) {
    var editing by remember { mutableStateOf<BodyMeasure?>(null) }
    var text by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }
    val current = editing
    fun save() {
        val cm = BodyMeasures.parse(text)
        invalid = cm == null
        if (cm != null) current?.let { onEdit(it.id, cm) } ?: onRegister(cm)
    }
    ZenDialog(summary.part.label, onDismiss, accent = Daidai, footer = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ZenButton(if (current == null) tr("Registrar") else tr("Salvar"), ::save, Modifier.weight(1f), accent = Daidai, fill = true)
            if (current != null) ZenButton(tr("Remover"), { onRemove(current.id) }, Modifier.weight(1f), accent = Aka, fill = true)
        }
    }) {
        ZenField(
            if (current == null) tr("Nova medida (cm)") else tr("Medida de {0} (cm)", formatEpochDay(current.epochDay)),
            text, { text = it; invalid = false }, keyboardType = KeyboardType.Decimal
        )
        if (invalid) {
            Spacer(Modifier.height(6.dp))
            Text(tr("Medida inválida (10–250 cm)."), color = Aka, style = MaterialTheme.typography.labelLarge)
        }
        if (summary.history.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            summary.history.take(8).forEach { entry ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) {
                        editing = entry
                        text = decimal(entry.cm, trim = true)
                        invalid = false
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(formatEpochDay(entry.epochDay), Modifier.weight(1f), color = Zen.p.muted)
                    Text(cmText(entry.cm), style = MaterialTheme.typography.bodyLarge)
                    ZenIcon(ZenIcons.Edit, Modifier.padding(start = 8.dp), size = 16.dp, color = Zen.p.muted)
                }
            }
        }
    }
}

private fun cmText(cm: Double): String = decimal(cm, trim = true) + " cm"

private fun signedCm(change: Double): String =
    (if (change > 0) "+" else if (change < 0) "−" else "") + cmText(kotlin.math.abs(change))
