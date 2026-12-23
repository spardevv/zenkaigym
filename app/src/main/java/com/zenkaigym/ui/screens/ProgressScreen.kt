package com.zenkaigym.ui.screens

import com.zenkaigym.domain.daysText
import com.zenkaigym.domain.setsText
import com.zenkaigym.domain.plural
import com.zenkaigym.domain.decimal
import com.zenkaigym.ui.components.LocalMotionEnabled
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.State
import androidx.compose.foundation.layout.width
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import kotlin.math.floor
import com.zenkaigym.ui.components.color
import com.zenkaigym.domain.Titles
import com.zenkaigym.domain.TitleInfo
import com.zenkaigym.domain.TitleBoard
import com.zenkaigym.domain.MuscleFamily
import com.zenkaigym.domain.AppStyle
import com.zenkaigym.data.entity.UserProfile
import com.zenkaigym.data.entity.Sex
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import com.zenkaigym.ui.components.IconText
import com.zenkaigym.ui.components.ZenIcon
import com.zenkaigym.ui.components.ZenIcons
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkaigym.data.entity.WeightEntry
import com.zenkaigym.domain.Achievement
import com.zenkaigym.domain.LevelInfo
import com.zenkaigym.domain.ProgressStats
import com.zenkaigym.domain.XpRules
import com.zenkaigym.ui.share.WeekShare
import androidx.compose.ui.platform.LocalContext
import com.zenkaigym.domain.tr
import com.zenkaigym.ui.ZenViewModel
import com.zenkaigym.ui.components.KanjiBadge
import com.zenkaigym.ui.components.ScrollHints
import com.zenkaigym.ui.components.SectionTitle
import com.zenkaigym.ui.components.StatTile
import com.zenkaigym.ui.components.ZenBarChart
import com.zenkaigym.ui.components.ZenButton
import com.zenkaigym.ui.components.ZenCard
import com.zenkaigym.ui.components.ZenTab
import com.zenkaigym.ui.components.ZenTabs
import com.zenkaigym.ui.components.ZenFixedHeader
import com.zenkaigym.ui.components.HeaderBar
import com.zenkaigym.ui.components.ZenPage
import com.zenkaigym.ui.components.ZenProgressBar
import com.zenkaigym.ui.components.currentWindowLayout
import com.zenkaigym.ui.theme.Aka
import com.zenkaigym.ui.theme.Ao
import com.zenkaigym.ui.theme.Daidai
import com.zenkaigym.ui.theme.Ki
import com.zenkaigym.ui.theme.Midori
import com.zenkaigym.ui.theme.Sakura
import com.zenkaigym.ui.theme.Sumi
import com.zenkaigym.ui.theme.Zen
import com.zenkaigym.ui.theme.needsInkOutline
import com.zenkaigym.util.WEEK_DAYS_SHORT
import com.zenkaigym.util.formatEpochDay
import com.zenkaigym.util.todayDayOfWeek
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class ProgressTab(val pt: String, val icon: ImageVector) {
    SUMMARY("Resumo", ZenIcons.Summary),
    TRAINING("Treino", ZenIcons.Workout),
    DIET("Dieta", ZenIcons.Diet),
    WEIGHT("Peso", ZenIcons.Weight),
    ACHIEVEMENTS("Conquistas", ZenIcons.Trophy)
}

/** Cada aba usa a cor do assunto, a mesma das telas de Treino, Dieta e Conquistas. */
@Composable
private fun ProgressTab.accent(): Color = when (this) {
    ProgressTab.SUMMARY -> Daidai
    ProgressTab.TRAINING -> Ki
    ProgressTab.DIET -> Midori
    ProgressTab.WEIGHT -> Ao
    ProgressTab.ACHIEVEMENTS -> Sakura
}

private val AchievementColors = listOf(Ki, Aka, Ao, Midori, Daidai, Sakura)

/**
 * Evolução: um painel de jogador leve — nível e XP, metas e sequências da semana, e gráficos de treino, dieta e peso.
 * Tudo é calculado do que o usuário já registra; nada aqui exige uma ação extra.
 */
@Composable
fun ProgressScreen(viewModel: ZenViewModel, onBack: () -> Unit) {
    val stats by viewModel.progressStats.collectAsStateWithLifecycle()
    val weights by viewModel.weights.collectAsStateWithLifecycle()
    val clock by viewModel.clock.collectAsStateWithLifecycle()
    val style by viewModel.style.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val measures by viewModel.measures.collectAsStateWithLifecycle()
    val yesterday by viewModel.yesterday.collectAsStateWithLifecycle()
    var markingYesterday by remember { mutableStateOf(false) }
    val openYesterday: (() -> Unit)? = if (yesterday?.isEmpty == false) ({ markingYesterday = true }) else null
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    // Exercício aberto no histórico da aba Treino; o voltar do sistema fecha o detalhe antes de sair da tela.
    var historyId by rememberSaveable { mutableStateOf<Long?>(null) }
    BackHandler(enabled = historyId != null) { historyId = null }
    val tab = ProgressTab.entries[tabIndex.coerceIn(0, ProgressTab.entries.lastIndex)]
    val gutter = currentWindowLayout.gutter

    ZenPage {
        Column(Modifier.fillMaxSize()) {
            ZenFixedHeader(tr("Evolução"), "進", accent = Daidai, back = { HeaderBar(onBack) })
            ZenTabs(
                ProgressTab.entries.map { ZenTab(tr(it.pt), it.accent(), it.icon) },
                tabIndex, { tabIndex = it; historyId = null }
            )
            Spacer(Modifier.height(10.dp))
            val scroll = rememberScrollState()
            LaunchedEffect(tab, historyId) { scroll.scrollTo(0) }
            Box(Modifier.weight(1f)) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(scroll)
                        .padding(start = gutter, end = gutter, top = 4.dp, bottom = gutter),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val s = stats
                    if (s == null) {
                        Text(tr("Carregando…"), color = Zen.p.muted)
                    } else when (tab) {
                        ProgressTab.SUMMARY -> SummaryTab(s, style, profile, onYesterday = openYesterday, onShowLevel = viewModel::showLevel, onSeeAchievements = { tabIndex = ProgressTab.ACHIEVEMENTS.ordinal; historyId = null })
                        ProgressTab.TRAINING -> TrainingTab(s, viewModel, historyId, onOpenHistory = { historyId = it }, onCloseHistory = { historyId = null })
                        ProgressTab.DIET -> DietTab(s, clock.epochDay)
                        ProgressTab.WEIGHT -> {
                            WeightTab(s, weights, viewModel::addWeight, viewModel::editWeight, viewModel::removeWeight)
                            MeasuresCard(measures, viewModel::addMeasure, viewModel::editMeasure, viewModel::removeMeasure)
                        }
                        ProgressTab.ACHIEVEMENTS -> AchievementsTab(s)
                    }
                }
                ScrollHints(scroll.canScrollBackward, scroll.canScrollForward, Modifier.matchParentSize())
            }
        }
    }

    if (markingYesterday) yesterday?.let {
        YesterdaySheet(
            it, onDismiss = { markingYesterday = false },
            onWorkout = viewModel::markYesterdayWorkout, onMeal = viewModel::markYesterdayMeal
        )
    }
}

// ---- Nível ----

/** Nível, título principal e barra de XP. */
@Composable
private fun LevelCard(level: LevelInfo, main: TitleInfo, style: AppStyle, sex: Sex, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = Zen.p
    ZenCard(modifier, accent = Daidai, entranceIndex = 0, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            KanjiBadge(Titles.kanji(main.tier), color = Daidai, size = 56.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(tr("NÍVEL {0}", level.level), style = MaterialTheme.typography.headlineSmall)
                Text(tr(Titles.name(style, main.tier, sex)).uppercase(), color = p.muted, style = MaterialTheme.typography.labelLarge)
            }
            Text("${level.xp} XP", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.height(12.dp))
        ZenProgressBar(level.fraction, Daidai, height = 14.dp)
        Spacer(Modifier.height(4.dp))
        Text(
            tr("{0} / {1} XP para o nível {2}", level.xpIntoLevel, level.xpForNext, level.level + 1),
            color = p.muted, style = MaterialTheme.typography.labelSmall
        )
        Spacer(Modifier.height(10.dp))
        TapHint(tr("Toque para ver sua evolução"), Daidai)
    }
}

/** Faixa que diz que o cartão abre alguma coisa; a seta vai e volta (parada com as animações desligadas). */
@Composable
private fun TapHint(text: String, accent: Color) {
    val nudge: State<Float> = if (LocalMotionEnabled.current) {
        rememberInfiniteTransition(label = "tap-hint").animateFloat(
            0f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "tap-hint-arrow"
        )
    } else remember { mutableFloatStateOf(0f) }
    Row(
        Modifier.fillMaxWidth().clip(Zen.look.smallShape).background(accent)
            .border(Zen.look.border, Zen.p.border, Zen.look.smallShape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = Sumi, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black)
        Spacer(Modifier.width(8.dp))
        // O deslocamento é lido só no desenho, sem recompor a cada quadro.
        ZenIcon(ZenIcons.ChevronRight, size = 18.dp, color = Sumi, modifier = Modifier.graphicsLayer { translationX = nudge.value * 5.dp.toPx() })
    }
}

/** Pontos com uma casa, arredondados para baixo (9,96 não aparece como 10 antes de o título mudar). */
private fun pointsText(points: Double): String {
    val tenths = floor(points * 10).toInt()
    return if (tenths % 10 == 0) (tenths / 10).toString() else decimal(tenths / 10.0)
}

/** O título de cada família muscular e quanto falta para o próximo; o principal é a média deles. */
@Composable
private fun TitlesCard(titles: TitleBoard, style: AppStyle, sex: Sex) {
    val p = Zen.p
    ZenCard(accent = Daidai, entranceIndex = 1) {
        SectionTitle(tr("Títulos"), accent = Daidai)
        Spacer(Modifier.height(6.dp))
        Text(
            tr("Título principal: média dos seis grupos ({0} pts).", pointsText(titles.main.points)),
            color = p.muted, style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(4.dp))
        titles.main.next?.let { next ->
            ZenProgressBar(titles.main.fraction, Daidai, height = 10.dp)
            Spacer(Modifier.height(4.dp))
            Text(
                tr("Próximo: {0} em {1} pts", tr(Titles.name(style, titles.main.tier + 1, sex)), next),
                color = p.muted, style = MaterialTheme.typography.labelSmall
            )
        }
        MuscleFamily.entries.forEach { family ->
            val info = titles.groups.getValue(family)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                KanjiBadge(family.kanji, color = family.color(), size = 40.dp)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(family.label, Modifier.weight(1f), color = p.muted, style = MaterialTheme.typography.labelSmall)
                        Text(
                            info.next?.let { tr("{0} / {1} pts", pointsText(info.points), it) } ?: tr("Título máximo"),
                            color = p.muted, style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Text(tr(Titles.name(style, info.tier, sex)), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    ZenProgressBar(info.fraction, family.color(), height = 8.dp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            tr("Cada série vale 1 ponto no músculo principal e 0,5 nos que ajudam; recorde vale +5."),
            color = p.muted, style = MaterialTheme.typography.labelSmall
        )
    }
}

// ---- Resumo ----

@Composable
private fun SummaryTab(s: ProgressStats, style: AppStyle, profile: UserProfile?, onYesterday: (() -> Unit)?, onShowLevel: () -> Unit, onSeeAchievements: () -> Unit) {
    val context = LocalContext.current
    val sex = profile?.sex ?: Sex.MALE
    LevelCard(s.level, s.titles.main, style, sex, onShowLevel)
    WeekCard(s, onYesterday)
    ChallengesCard(s)
    TitlesCard(s.titles, style, sex)

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(tr("Semanas na meta"), s.weekStreak, Modifier.weight(1f), accent = if (s.weekStreak >= 2) Ki else null)
        StatTile(tr("Dias de dieta"), s.dietStreak, Modifier.weight(1f), accent = if (s.dietStreak >= 3) Midori else null)
        StatTile(tr("Recordes"), s.records, Modifier.weight(1f))
    }
    ShieldsCard(s)

    ZenButton(
        tr("Compartilhar resumo da semana"), { WeekShare.share(context, s, style, sex, profile?.name) },
        Modifier.fillMaxWidth(), accent = Daidai, fill = true, leading = ZenIcons.ArrowRight
    )

    val next = s.achievements.filter { !it.unlocked }.sortedByDescending { it.fraction }.take(3)
    ZenCard(accent = Sakura, entranceIndex = 2) {
        SectionTitle(tr("Próximas conquistas"), accent = Sakura)
        Spacer(Modifier.height(10.dp))
        if (next.isEmpty()) {
            Text(tr("Todas as conquistas desbloqueadas. Lenda!"), color = Zen.p.muted)
        } else {
            next.forEachIndexed { i, a ->
                AchievementRow(a, AchievementColors[s.achievements.indexOf(a) % AchievementColors.size])
                if (i < next.lastIndex) Spacer(Modifier.height(12.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        ZenButton(
            tr("Ver conquistas ({0}/{1})", s.unlockedCount, s.achievements.size),
            onSeeAchievements, accent = Sakura, fill = true, small = true, trailing = ZenIcons.ArrowRight
        )
    }

    Text(
        tr(
            "XP: treino +{0} · série +{1} · refeição +{2} · recorde +{3} · peso +{4}",
            XpRules.SESSION, XpRules.SET, XpRules.MEAL, XpRules.RECORD, XpRules.WEIGHT
        ) + " · " + tr("desafio +{0}", XpRules.CHALLENGE),
        color = Zen.p.muted, style = MaterialTheme.typography.labelSmall
    )
}

/** Três desafios da semana com barra de progresso; renovam no início de cada semana. */
@Composable
private fun ChallengesCard(s: ProgressStats) {
    val done = s.challenges.count { it.completed }
    ZenCard(accent = Aka, entranceIndex = 2) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(tr("Desafios da semana"), Modifier.weight(1f), accent = Aka)
            Text("$done / ${s.challenges.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.height(10.dp))
        s.challenges.forEachIndexed { i, c ->
            if (i > 0) Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                KanjiBadge(c.kanji, color = if (c.completed) Midori else Aka, size = 34.dp)
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr(c.title, c.target), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (c.completed) ZenIcon(ZenIcons.Check, size = 16.dp, color = Midori)
                        else Text("${c.progress} / ${c.target}", color = Zen.p.muted, style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(4.dp))
                    ZenProgressBar(c.fraction, if (c.completed) Midori else Aka, height = 8.dp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            tr("Cada desafio cumprido vale +{0} XP. Novos desafios toda semana · {1} cumpridos no total.", XpRules.CHALLENGE, s.challengesCompleted),
            color = Zen.p.muted, style = MaterialTheme.typography.labelSmall
        )
    }
}

/** Escudos de sequência: quantos estão guardados e como se ganha. */
@Composable
private fun ShieldsCard(s: ProgressStats) {
    ZenCard(accent = Ao, entranceIndex = 3) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            KanjiBadge("盾", color = Ao, size = 40.dp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(tr("ESCUDOS DE SEQUÊNCIA"), style = MaterialTheme.typography.titleMedium)
                Text(
                    tr("Treino: {0} · Dieta: {1}", s.weekShields, s.dietShields) +
                        if (s.shieldsUsed > 0) " · " + tr("já salvaram {0}×", s.shieldsUsed) else "",
                    color = Zen.p.muted, style = MaterialTheme.typography.labelLarge
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            tr("4 semanas seguidas na meta de treino valem um escudo (guarda 1); 7 dias seguidos com todas as refeições valem outro (guarda 2). Um período perdido gasta o escudo e a sequência continua."),
            color = Zen.p.muted, style = MaterialTheme.typography.labelSmall
        )
    }
}

/** Meta da semana: treinos feitos x planejados, os sete dias e a dieta até agora. */
@Composable
private fun WeekCard(s: ProgressStats, onYesterday: (() -> Unit)?) {
    val p = Zen.p
    val look = Zen.look
    ZenCard(accent = Ki, entranceIndex = 1) {
        SectionTitle(tr("Esta semana"), accent = Ki)
        Spacer(Modifier.height(10.dp))
        if (s.plannedPerWeek > 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Treinos"), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                Text("${s.weekSessions} / ${s.plannedPerWeek}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(4.dp))
            ZenProgressBar(s.weekSessions.toFloat() / s.plannedPerWeek, Ki)
        } else {
            Text(plural(s.weekSessions, tr("1 treino nesta semana"), tr("{0} treinos nesta semana", s.weekSessions)), style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(12.dp))
        val todayDow = todayDayOfWeek()
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Zen.week.days.forEachIndexed { i, dow ->
                val done = s.weekDots.getOrElse(i) { false }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(look.smallShape)
                            .background(if (done) Ki else p.bg)
                            .border(if (dow == todayDow) look.border else look.thinBorder, p.border, look.smallShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (done) ZenIcon(ZenIcons.Check, size = 18.dp, color = Sumi)
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(WEEK_DAYS_SHORT[dow - 1], color = if (dow == todayDow) p.ink else p.muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Dieta"), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Text("${s.weekDietPercent}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.height(4.dp))
        ZenProgressBar(s.weekDietPercent / 100f, Midori)
        if (onYesterday != null) {
            Spacer(Modifier.height(12.dp))
            ZenButton(tr("Marcar ontem"), onYesterday, accent = p.card, small = true)
        }
    }
}

// ---- Treino ----

/** Visão geral do treino e, no fim, o histórico por exercício; ao abrir um exercício, só o detalhe dele. */
@Composable
private fun TrainingTab(
    s: ProgressStats, viewModel: ZenViewModel, historyId: Long?,
    onOpenHistory: (Long) -> Unit, onCloseHistory: () -> Unit
) {
    val exercises by viewModel.loggedExercises.collectAsStateWithLifecycle()
    val selected = exercises.firstOrNull { it.id == historyId }
    if (selected != null) {
        HistoryDetail(selected, viewModel, onBack = onCloseHistory)
        return
    }
    TrainingOverview(s)
    SectionTitle(tr("Histórico"), accent = Ki)
    HistoryList(exercises, onSelect = { onOpenHistory(it.id) })
}

@Composable
private fun TrainingOverview(s: ProgressStats) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(tr("Treinos"), s.totalSessions, Modifier.weight(1f))
        StatTile(tr("Séries"), s.totalSets, Modifier.weight(1f))
        StatTile(tr("Volume"), s.totalVolumeKg.roundToInt(), Modifier.weight(1f), format = ::volumeText)
    }
    if (!s.hasTrainingData) {
        ZenCard(accent = Ki, entranceIndex = 1) { EmptyProgress("体", Ki, tr("Registre suas séries no modo treino para ver a evolução aqui.")) }
        return
    }

    ZenCard(accent = Ki, entranceIndex = 1) {
        SectionTitle(tr("Treinos por semana"), accent = Ki)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(tr("Média / semana"), (s.avgSessionsPerWeek * 10).roundToInt(), Modifier.weight(1f), format = { decimal(it / 10.0) })
            StatTile(tr("Melhor semana"), s.bestWeekSessions, Modifier.weight(1f))
            StatTile(tr("Melhor sequência"), s.bestWeekStreak, Modifier.weight(1f), format = { tr("{0} sem.", it) })
        }
        Spacer(Modifier.height(12.dp))
        val top = maxOf(s.plannedPerWeek, s.sessionsPerWeek.maxOrNull() ?: 0, 1).toFloat()
        ZenBarChart(
            values = s.sessionsPerWeek.map { it.toFloat() },
            color = Ki,
            maxValue = top,
            describe = { i ->
                val back = s.sessionsPerWeek.size - 1 - i
                val week = if (back == 0) tr("Esta semana") else tr("Há {0} sem.", back)
                plural(s.sessionsPerWeek[i], tr("{0} · 1 treino", week), tr("{0} · {1} treinos", week, s.sessionsPerWeek[i]))
            },
            startLabel = tr("{0} semanas atrás", s.sessionsPerWeek.size - 1),
            endLabel = tr("Agora")
        )
        if (s.plannedPerWeek > 0) {
            Spacer(Modifier.height(4.dp))
            Text(plural(s.plannedPerWeek, tr("Meta: 1 treino por semana."), tr("Meta: {0} treinos por semana.", s.plannedPerWeek)), color = Zen.p.muted, style = MaterialTheme.typography.labelSmall)
        }
    }

    ZenCard(accent = Aka, entranceIndex = 2) {
        SectionTitle(tr("Volume por semana"), accent = Aka)
        Spacer(Modifier.height(10.dp))
        val change = if (s.volumePerWeek.size >= 2 && s.volumePerWeek[s.volumePerWeek.size - 2] > 0.0) {
            ((s.volumePerWeek.last() - s.volumePerWeek[s.volumePerWeek.size - 2]) / s.volumePerWeek[s.volumePerWeek.size - 2] * 100).roundToInt()
        } else null
        change?.let {
            IconText(
                if (it >= 0) tr("+{0}% sobre a semana passada", it) else tr("−{0}% sobre a semana passada", -it),
                Modifier.background(if (it >= 0) Midori else Daidai).padding(horizontal = 8.dp, vertical = 3.dp),
                leading = if (it >= 0) ZenIcons.TrendUp else ZenIcons.TrendDown,
                color = Sumi, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), iconSize = 12.dp
            )
            Spacer(Modifier.height(10.dp))
        }
        ZenBarChart(
            values = s.volumePerWeek.map { it.toFloat() },
            color = Aka,
            describe = { i ->
                val back = s.volumePerWeek.size - 1 - i
                val week = if (back == 0) tr("Esta semana") else tr("Há {0} sem.", back)
                tr("{0} · {1}", week, volumeText(s.volumePerWeek[i].roundToInt()))
            },
            startLabel = tr("{0} semanas atrás", s.volumePerWeek.size - 1),
            endLabel = tr("Agora")
        )
        Spacer(Modifier.height(4.dp))
        Text(tr("Volume = carga × repetições. Toque numa barra para ver a semana."), color = Zen.p.muted, style = MaterialTheme.typography.labelSmall)
    }

    if (s.cardioMinutes > 0) {
        ZenCard(accent = Midori, entranceIndex = 3) {
            SectionTitle(tr("Cardio"), accent = Midori)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(tr("Min. na semana"), s.thisWeek.cardioMinutes, Modifier.weight(1f))
                StatTile(tr("kcal na semana"), s.thisWeek.cardioKcal, Modifier.weight(1f))
                StatTile(tr("Min. no total"), s.cardioMinutes, Modifier.weight(1f))
            }
            Spacer(Modifier.height(4.dp))
            Text(
                tr("Calorias estimadas pela intensidade de cada atividade e pelo seu peso. Distância e ritmo ficam no Histórico."),
                color = Zen.p.muted, style = MaterialTheme.typography.labelSmall
            )
        }
    }

    ZenCard(accent = Ao, entranceIndex = 3) {
        SectionTitle(tr("Músculos · 30 dias"), accent = Ao)
        Spacer(Modifier.height(10.dp))
        if (s.groups.isEmpty()) {
            Text(tr("Nenhuma série nos últimos 30 dias."), color = Zen.p.muted)
        } else {
            val top = s.groups.first().sets.toFloat()
            s.groups.take(6).forEachIndexed { i, g ->
                if (i > 0) Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(g.group.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(setsText(g.sets), color = Zen.p.muted, style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(3.dp))
                ZenProgressBar(g.sets / top, Ao, height = 8.dp)
            }
        }
    }

    ZenCard(accent = Ki, entranceIndex = 4) {
        SectionTitle(tr("Recordes recentes"), accent = Ki)
        Spacer(Modifier.height(8.dp))
        if (s.recentRecords.isEmpty()) {
            Text(tr("Quando você superar uma carga ou suas repetições, o recorde aparece aqui."), color = Zen.p.muted)
        } else {
            s.recentRecords.forEach { r ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr(r.name), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(formatEpochDay(r.epochDay), color = Zen.p.muted, style = MaterialTheme.typography.labelSmall)
                    }
                    Text(
                        r.valueText,
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black
                    )
                    Text(
                        "  +${r.gainText}",
                        color = Sumi, style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.background(Midori).padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

// ---- Dieta ----

@Composable
private fun DietTab(s: ProgressStats, today: Long) {
    if (!s.hasDietData) {
        ZenCard(accent = Midori, entranceIndex = 0) {
            EmptyProgress("食", Midori, tr("Marque as refeições como feitas no Dojo para acompanhar sua constância."))
        }
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(tr("Média · 14 dias"), s.dietAveragePercent, Modifier.weight(1f), format = { "$it%" })
        StatTile(tr("Sequência"), s.dietStreak, Modifier.weight(1f), format = { daysText(it) }, accent = if (s.dietStreak >= 3) Midori else null)
        StatTile(tr("Melhor"), s.bestDietStreak, Modifier.weight(1f), format = { daysText(it) })
    }

    ZenCard(accent = Midori, entranceIndex = 1) {
        SectionTitle(tr("Constância por semana"), accent = Midori)
        Spacer(Modifier.height(10.dp))
        ZenBarChart(
            values = s.dietWeekly,
            color = Midori,
            maxValue = 1f,
            describe = { i ->
                val back = s.dietWeekly.size - 1 - i
                val week = if (back == 0) tr("Esta semana") else tr("Há {0} sem.", back)
                tr("{0} · {1}% das refeições", week, (s.dietWeekly[i] * 100).roundToInt())
            },
            startLabel = tr("{0} semanas atrás", s.dietWeekly.size - 1),
            endLabel = tr("Agora")
        )
    }

    ZenCard(accent = Ao, entranceIndex = 2) {
        SectionTitle(tr("Últimos 14 dias"), accent = Ao)
        Spacer(Modifier.height(10.dp))
        ZenBarChart(
            values = s.dietDaily,
            color = Ao,
            maxValue = 1f,
            describe = { i ->
                val day = today - (s.dietDaily.size - 1 - i)
                tr("{0} · {1}% das refeições", formatEpochDay(day), (s.dietDaily[i] * 100).roundToInt())
            },
            startLabel = formatEpochDay(today - (s.dietDaily.size - 1)),
            endLabel = tr("Hoje")
        )
        Spacer(Modifier.height(4.dp))
        Text(plural(s.mealsDone, tr("1 refeição registrada no total."), tr("{0} refeições registradas no total.", s.mealsDone)), color = Zen.p.muted, style = MaterialTheme.typography.labelSmall)
    }
}

// ---- Peso ----

@Composable
private fun WeightTab(
    s: ProgressStats,
    weights: List<WeightEntry>,
    onRegister: (Double) -> Unit,
    onEdit: (Long, Double) -> Unit,
    onRemove: (Long) -> Unit
) {
    val w = s.weight
    if (w == null || w.entries < 2) {
        ZenCard(accent = Daidai, entranceIndex = 0) {
            SectionTitle(tr("Evolução do peso"), accent = Daidai)
            Spacer(Modifier.height(10.dp))
            if (w != null) Text(decimal(w.current) + " kg", style = MaterialTheme.typography.displayMedium)
            EmptyProgress("秤", Daidai, tr("Registre seu peso aqui ao menos duas vezes para ver a evolução."))
        }
        WeightLogCard(weights, onRegister, onEdit, onRemove)
        return
    }
    fun tenths(v: Double) = (v * 10).roundToInt()
    fun signed(tenth: Int) = (if (tenth > 0) "+" else if (tenth < 0) "−" else "") + decimal(abs(tenth) / 10.0)

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(tr("Atual"), tenths(w.current), Modifier.weight(1f), format = { decimal(it / 10.0) + " kg" })
        StatTile(tr("Desde o início"), tenths(w.change), Modifier.weight(1f), format = { signed(it) + " kg" })
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(tr("Últimos 30 dias"), tenths(w.change30 ?: 0.0), Modifier.weight(1f), format = { if (w.change30 == null) "—" else signed(it) + " kg" })
        StatTile(tr("Por semana"), tenths(w.perWeek ?: 0.0), Modifier.weight(1f), format = { if (w.perWeek == null) "—" else signed(it) + " kg" })
    }

    ZenCard(accent = Daidai, entranceIndex = 1) {
        SectionTitle(tr("Evolução do peso"), accent = Daidai)
        Spacer(Modifier.height(8.dp))
        w.onTrack?.let { onTrack ->
            Text(
                if (onTrack) tr("No rumo do seu objetivo") else tr("Fora do rumo do objetivo por enquanto"),
                color = Sumi, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                modifier = Modifier.background(if (onTrack) Midori else Daidai).padding(horizontal = 8.dp, vertical = 3.dp)
            )
            Spacer(Modifier.height(10.dp))
        }
        WeightTrendChart(weights.takeLast(24), Daidai)
        Spacer(Modifier.height(6.dp))
        Text(
            tr("Menor {0} kg · Maior {1} kg · {2} registros", decimal(w.min), decimal(w.max), w.entries),
            color = Zen.p.muted, style = MaterialTheme.typography.labelSmall
        )
    }
    WeightLogCard(weights, onRegister, onEdit, onRemove)
}

/** Linha do peso ao longo do tempo (pelo dia de cada registro), com área sob a curva e a faixa mínima–máxima. */
@Composable
private fun WeightTrendChart(entries: List<WeightEntry>, color: Color) {
    val p = Zen.p
    val min = entries.minOf { it.weightKg }
    val max = entries.maxOf { it.weightKg }
    val outlineColor = if (needsInkOutline(color, p.card)) p.ink else null
    val summary = tr("Evolução do peso: de {0} kg para {1} kg", decimal(entries.first().weightKg), decimal(entries.last().weightKg))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(decimal(max) + " kg", color = p.muted, style = MaterialTheme.typography.labelSmall)
    }
    Canvas(Modifier.fillMaxWidth().height(130.dp).semantics { contentDescription = summary }) {
        val padX = 10.dp.toPx()
        val padY = 10.dp.toPx()
        val range = (max - min).coerceAtLeast(0.5)
        val firstDay = entries.first().epochDay
        val span = (entries.last().epochDay - firstDay).coerceAtLeast(1)
        // Com poucos dias distintos (ex.: dois registros no mesmo dia) o espaçamento por data vira uma linha reta
        // na vertical; nesse caso os pontos ficam igualmente espaçados.
        val byPosition = entries.map { it.epochDay }.distinct().size < 3
        fun x(e: WeightEntry) = padX + (size.width - 2 * padX) *
            if (byPosition) entries.indexOf(e).toFloat() / (entries.size - 1).coerceAtLeast(1)
            else (e.epochDay - firstDay).toFloat() / span
        fun y(e: WeightEntry) = padY + (size.height - 2 * padY) * (1f - ((e.weightKg - min) / range).toFloat())
        // Linhas-guia (máximo, meio e mínimo).
        listOf(padY, size.height / 2, size.height - padY).forEach {
            drawLine(p.border.copy(alpha = 0.25f), Offset(padX, it), Offset(size.width - padX, it), strokeWidth = 1.dp.toPx())
        }
        val line = Path().apply { entries.forEachIndexed { i, e -> if (i == 0) moveTo(x(e), y(e)) else lineTo(x(e), y(e)) } }
        val area = Path().apply {
            addPath(line)
            lineTo(x(entries.last()), size.height - padY)
            lineTo(x(entries.first()), size.height - padY)
            close()
        }
        drawPath(area, color.copy(alpha = 0.18f))
        // Cor clara demais para o cartão (Kawaii claro): linha e pontos ganham um contorno na cor do texto.
        val outline = 1.25.dp.toPx()
        // Junta arredondada só com contorno (a ponta de quina vazaria); sem contorno a linha fica como sempre foi.
        val join = if (outlineColor != null) StrokeJoin.Round else StrokeJoin.Miter
        outlineColor?.let { drawPath(line, it, style = Stroke(width = 3.dp.toPx() + 2 * outline, cap = StrokeCap.Round, join = join)) }
        drawPath(line, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = join))
        entries.forEachIndexed { i, e ->
            val radius = if (i == entries.lastIndex) 6.dp.toPx() else 3.5.dp.toPx()
            outlineColor?.let { drawCircle(it, radius + outline, Offset(x(e), y(e))) }
            drawCircle(color, radius, Offset(x(e), y(e)))
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(decimal(min) + " kg", color = p.muted, style = MaterialTheme.typography.labelSmall)
        Text(
            "${formatEpochDay(entries.first().epochDay)} → ${formatEpochDay(entries.last().epochDay)}",
            color = p.muted, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End
        )
    }
}

// ---- Conquistas ----

@Composable
private fun AchievementsTab(s: ProgressStats) {
    ZenCard(accent = Sakura, entranceIndex = 0) {
        SectionTitle(tr("Conquistas"), accent = Sakura)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("{0} de {1} desbloqueadas", s.unlockedCount, s.achievements.size), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(4.dp))
        ZenProgressBar(s.unlockedCount.toFloat() / s.achievements.size.coerceAtLeast(1), Sakura)
    }
    ZenCard(accent = Ki, entranceIndex = 1) {
        // Desbloqueadas primeiro; dentro de cada grupo, a ordem original.
        val indexed = s.achievements.withIndex().sortedBy { if (it.value.unlocked) 0 else 1 }
        indexed.forEachIndexed { pos, (index, a) ->
            if (pos > 0) Spacer(Modifier.height(14.dp))
            AchievementRow(a, AchievementColors[index % AchievementColors.size])
        }
    }
}

@Composable
private fun AchievementRow(a: Achievement, accent: Color) {
    val p = Zen.p
    Row(verticalAlignment = Alignment.Top) {
        KanjiBadge(a.kanji, color = if (a.unlocked) accent else p.muted.copy(alpha = 0.55f), size = 44.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(tr(a.title), style = MaterialTheme.typography.titleMedium, color = if (a.unlocked) p.ink else p.muted)
            Text(tr(a.description), color = p.muted, style = MaterialTheme.typography.bodyMedium)
            if (!a.unlocked) {
                Spacer(Modifier.height(6.dp))
                ZenProgressBar(a.fraction, accent, height = 8.dp)
                Spacer(Modifier.height(2.dp))
                Text(a.progressText, color = p.muted, style = MaterialTheme.typography.labelSmall)
            }
        }
        if (a.unlocked) ZenIcon(ZenIcons.Check, Modifier.padding(start = 8.dp), size = 20.dp, color = Midori)
    }
}

// ---- Auxiliares ----

@Composable
private fun EmptyProgress(kanji: String, accent: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        KanjiBadge(kanji, color = accent, size = 40.dp)
        Text(text, Modifier.padding(start = 12.dp), color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Volume legível: até 999 em kg, depois em toneladas. */
internal fun volumeText(kg: Int): String = if (kg >= 1000) decimal(kg / 1000.0) + " t" else "$kg kg"

private fun kgText(kg: Double): String = decimal(kg, trim = true)
