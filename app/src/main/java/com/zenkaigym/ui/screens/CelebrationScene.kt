package com.zenkaigym.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkaigym.data.entity.Sex
import com.zenkaigym.data.entity.UserProfile
import com.zenkaigym.domain.AppStyle
import com.zenkaigym.domain.LevelInfo
import com.zenkaigym.domain.LevelUp
import com.zenkaigym.domain.TitleBoard
import com.zenkaigym.domain.TitleUp
import com.zenkaigym.domain.Titles
import com.zenkaigym.domain.tr
import com.zenkaigym.ui.components.LocalMotionEnabled
import com.zenkaigym.ui.components.ZenButton
import com.zenkaigym.ui.theme.Aka
import com.zenkaigym.ui.theme.Daidai
import com.zenkaigym.ui.theme.Ki
import com.zenkaigym.ui.theme.Sakura
import com.zenkaigym.ui.theme.Sumi
import com.zenkaigym.ui.theme.Zen
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---- O que é comemorado -----------------------------------------------------------------------------------

/** Uma família que mudou de título. */
private data class Unlocked(val kanji: String, val family: String, val title: String)

/** Textos prontos de uma comemoração; a encenação muda conforme o estilo. */
private data class Celebration(
    val headline: String,
    val systemLine: String,
    val kanji: String,
    val title: String,
    val subtitle: String?,
    val message: String,
    val unlocked: List<Unlocked> = emptyList()
)

/** "Ana, a Guerreira Rainha"; sem nome, null. */
private fun calledBy(name: String?, rawTitle: String, sex: Sex): String? {
    if (name == null) return null
    val feminine = sex == Sex.FEMALE || rawTitle.startsWith("Fofura")
    return if (feminine) tr("{0}, a {1}", name, tr(rawTitle)) else tr("{0}, o {1}", name, tr(rawTitle))
}

/** Cena de novo título: o principal em destaque (ou o do grupo que subiu) e a lista dos grupos. */
@Composable
fun TitleUpScene(up: TitleUp, style: AppStyle, profile: UserProfile?, onDismiss: () -> Unit) {
    val sex = profile?.sex ?: Sex.MALE
    val best = up.main ?: up.groups.maxByOrNull { it.toTier } ?: return
    val raw = Titles.name(style, best.toTier, sex)
    val family = best.family
    CelebrationScene(
        style,
        Celebration(
            headline = tr("NOVO TÍTULO!"),
            systemLine = tr("[SISTEMA] Título obtido"),
            kanji = family?.kanji ?: Titles.kanji(best.toTier),
            title = tr(raw),
            subtitle = if (family == null) calledBy(profile?.name, raw, sex) else listOfNotNull(profile?.name, family.label).joinToString(" · "),
            message = tr("Seu treino deixou marca. O próximo título te espera."),
            // Com um grupo só (sem o principal) o destaque já diz tudo.
            unlocked = if (up.main == null && up.groups.size == 1) emptyList() else up.groups.mapNotNull { change ->
                change.family?.let { Unlocked(it.kanji, it.label, tr(Titles.name(style, change.toTier, sex))) }
            }
        ),
        onDismiss
    )
}

/** Cena de subida de nível, no mesmo palco do estilo, com o título atual. */
@Composable
fun LevelUpScene(up: LevelUp, board: TitleBoard, style: AppStyle, profile: UserProfile?, onDismiss: () -> Unit) {
    val sex = profile?.sex ?: Sex.MALE
    val raw = Titles.name(style, board.main.tier, sex)
    CelebrationScene(
        style,
        Celebration(
            headline = tr("SUBIU DE NÍVEL!"),
            systemLine = tr("[SISTEMA] Nível aumentado"),
            kanji = Titles.kanji(board.main.tier),
            title = tr("NÍVEL {0}", up.toLevel),
            subtitle = calledBy(profile?.name, raw, sex) ?: tr(raw),
            message = tr("Mais XP acumulado. Continue assim!")
        ),
        onDismiss
    )
}

/** Onde o usuário está agora: a mesma cena, aberta pelo cartão de nível, com o título de todos os grupos. */
@Composable
fun CurrentLevelScene(level: LevelInfo, board: TitleBoard, style: AppStyle, profile: UserProfile?, onDismiss: () -> Unit) {
    val sex = profile?.sex ?: Sex.MALE
    val raw = Titles.name(style, board.main.tier, sex)
    CelebrationScene(
        style,
        Celebration(
            headline = tr("VOCÊ ESTÁ NO"),
            systemLine = tr("[SISTEMA] Status atual"),
            kanji = Titles.kanji(board.main.tier),
            title = tr("NÍVEL {0}", level.level),
            subtitle = calledBy(profile?.name, raw, sex) ?: tr(raw),
            message = tr("{0} / {1} XP para o nível {2}", level.xpIntoLevel, level.xpForNext, level.level + 1),
            unlocked = board.groups.map { (family, info) ->
                Unlocked(family.kanji, family.label, tr(Titles.name(style, info.tier, sex)))
            }
        ),
        onDismiss
    )
}

// ---- Palco comum ------------------------------------------------------------------------------------------

/**
 * Cobre a tela até tocar em qualquer lugar, voltar ou "Continuar". [intro] vai de 0 a 1 na entrada e [loop]
 * gira sem parar. Com as animações do sistema desligadas, mostra direto o quadro final, parado.
 */
@Composable
private fun CelebrationScene(style: AppStyle, content: Celebration, onDismiss: () -> Unit) {
    val motion = LocalMotionEnabled.current
    val haptics = LocalHapticFeedback.current
    val intro = remember(content) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(content) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        if (motion) intro.animateTo(1f, tween(1500, easing = LinearEasing))
    }
    val loop: State<Float> = if (motion) {
        rememberInfiniteTransition(label = "celebration").animateFloat(
            0f, 1f, infiniteRepeatable(tween(8_000, easing = LinearEasing), RepeatMode.Restart), label = "celebration-loop"
        )
    } else remember { mutableFloatStateOf(0f) }
    BackHandler(onBack = onDismiss)

    Box(
        Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss)
    ) {
        val t = { intro.value }
        when (style) {
            AppStyle.SHONEN -> ShonenBackdrop(t, loop)
            AppStyle.KAWAII -> KawaiiBackdrop(t, loop)
            AppStyle.ISEKAI -> IsekaiBackdrop(t, loop)
        }
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            // Tudo cabe numa tela: o emblema encolhe (até sumir) para dar lugar ao texto. A rolagem só existe para
            // quando nem assim cabe (celular deitado ou fonte do sistema muito grande).
            val height = maxHeight
            val short = maxHeight < 480.dp
            val columns = if (short && maxWidth >= 560.dp) 3 else 2
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = height).height(IntrinsicSize.Min),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Column(
                    Modifier.widthIn(max = if (columns == 3) 640.dp else 420.dp).fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = if (short) 4.dp else 12.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val emblem = 150.dp
                    when (style) {
                        AppStyle.SHONEN -> ShonenStage(content, emblem, columns, t, loop)
                        AppStyle.KAWAII -> KawaiiStage(content, emblem, columns, t, loop)
                        AppStyle.ISEKAI -> IsekaiStage(content, emblem, columns, t, loop)
                    }
                    Spacer(Modifier.height(if (short) 6.dp else 14.dp))
                    ZenButton(tr("Continuar"), onDismiss, accent = if (style == AppStyle.SHONEN) Aka else Sakura, fill = true)
                }
            }
        }
    }
}

/**
 * Reduz o conteúdo por igual até a altura que sobrou; pequeno demais para ler, some. Como a altura mínima é zero,
 * o palco sabe que pode tirar espaço daqui antes de precisar rolar.
 */
private object ShrinkToFit : LayoutModifier {
    private val MIN_HEIGHT = 56.dp

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(Constraints())
        val scale = if (constraints.hasBoundedHeight) (constraints.maxHeight / placeable.height.toFloat()).coerceAtMost(1f) else 1f
        if (placeable.height * scale < MIN_HEIGHT.toPx()) return layout(0, 0) {}
        val width = (placeable.width * scale).toInt()
        val height = (placeable.height * scale).toInt()
        return layout(width, height) {
            placeable.placeWithLayer((width - placeable.width) / 2, (height - placeable.height) / 2) {
                scaleX = scale
                scaleY = scale
            }
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int) = 0
}

/** Quanto de um trecho [from]..[to] da entrada já passou, de 0 a 1. */
private fun span(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)

/** Passa do ponto e volta (para entradas com quique). */
private fun overshoot(x: Float): Float {
    val c = 2.2f
    val y = x - 1f
    return 1f + (c + 1f) * y * y * y + c * y * y
}

/** Famílias e seus títulos, em cartões lado a lado; a última linha se estica se vier incompleta. */
@Composable
private fun UnlockedList(
    items: List<Unlocked>, columns: Int, text: Color, accent: Color, chipColor: Color,
    chipShape: androidx.compose.ui.graphics.Shape, alpha: () -> Float
) {
    if (items.isEmpty()) return
    Spacer(Modifier.height(10.dp))
    Column(Modifier.fillMaxWidth().graphicsLayer { this.alpha = alpha() }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(columns).forEach { line ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                line.forEach {
                    Row(
                        Modifier.weight(1f).fillMaxHeight().clip(chipShape).background(chipColor).padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(it.kanji, color = accent, fontSize = 20.sp, fontWeight = FontWeight.Black, modifier = Modifier.clearAndSetSemantics {})
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(it.family, color = text.copy(alpha = 0.8f), fontSize = 12.sp, lineHeight = 15.sp)
                            Text(it.title, color = text, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }
}

// ---- Shōnen: power-up -------------------------------------------------------------------------------------

/** 集中線 girando, retícula de mangá nos cantos e o clarão branco do impacto. */
@Composable
private fun ShonenBackdrop(t: () -> Float, loop: State<Float>) {
    val accent = Daidai
    Canvas(Modifier.fillMaxSize().background(Sumi)) {
        val c = center
        val far = size.maxDimension
        val near = size.minDimension * 0.26f
        rotate(loop.value * 45f) {
            for (k in 0 until 40) {
                val a = Math.toRadians(k * 9.0)
                val w = 0.035
                val path = Path().apply {
                    moveTo(c.x + cos(a).toFloat() * near, c.y + sin(a).toFloat() * near)
                    lineTo(c.x + cos(a + w).toFloat() * far, c.y + sin(a + w).toFloat() * far)
                    lineTo(c.x + cos(a - w).toFloat() * far, c.y + sin(a - w).toFloat() * far)
                    close()
                }
                drawPath(path, if (k % 2 == 0) accent.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.14f))
            }
        }
        halftone(Offset.Zero)
        halftone(Offset(size.width, size.height))
        val flash = 1f - span(t(), 0f, 0.22f)
        if (flash > 0f) drawRect(Color.White.copy(alpha = flash * 0.9f))
    }
}

/** Pontos que diminuem a partir de um canto. */
private fun DrawScope.halftone(corner: Offset) {
    val step = 14.dp.toPx()
    val reach = size.minDimension * 0.55f
    val dx = if (corner.x == 0f) 1f else -1f
    val dy = if (corner.y == 0f) 1f else -1f
    var i = 0
    while (i * step < reach) {
        var j = 0
        while (j * step < reach) {
            val x = i * step
            val y = j * step
            val fade = 1f - (kotlin.math.hypot(x, y) / reach)
            if (fade > 0f) drawCircle(Color.White.copy(alpha = 0.22f), radius = step * 0.34f * fade, center = Offset(corner.x + dx * x, corner.y + dy * y))
            j++
        }
        i++
    }
}

/** Coroa de chamas pontudas que tremulam em volta do emblema. */
private fun DrawScope.aura(phase: Float, radius: Float, color: Color, spikes: Int) {
    val path = Path()
    val points = spikes * 2
    for (k in 0..points) {
        val a = k * 2 * PI / points - PI / 2
        val tip = k % 2 == 1
        // As pontas de cima são mais altas: a energia "sobe".
        val up = (1.0 - sin(a)) / 2.0
        val flicker = sin(phase * 2 * PI * 9 + k * 1.7)
        val r = if (tip) radius * (1.18f + 0.42f * up.toFloat() + 0.10f * flicker.toFloat()) else radius * 0.92f
        val x = center.x + (cos(a) * r).toFloat()
        val y = center.y + (sin(a) * r).toFloat()
        if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}

@Composable
private fun ColumnScope.ShonenStage(content: Celebration, emblem: Dp, columns: Int, t: () -> Float, loop: State<Float>) {
    val accent = Daidai
    val inner = Ki
    val italic = FontStyle.Italic
    // A tela treme no impacto e sossega.
    val shake = Modifier.graphicsLayer {
        val v = t()
        val strength = 1f - span(v, 0.15f, 0.55f)
        if (v < 1f) translationX = sin(v * 90f) * 10.dp.toPx() * strength
    }
    Column(Modifier.weight(1f, fill = false).then(shake).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            content.headline, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Black, fontStyle = italic,
            textAlign = TextAlign.Center, modifier = Modifier.graphicsLayer { alpha = span(t(), 0.1f, 0.3f) }
        )
        Box(Modifier.weight(1f, fill = false).then(ShrinkToFit).size(emblem * 1.75f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = span(t(), 0.2f, 0.45f) }) {
                val radius = size.minDimension * 0.30f
                aura(loop.value, radius * 1.12f, accent.copy(alpha = 0.85f), 16)
                aura(loop.value + 0.37f, radius * 0.95f, inner, 13)
            }
            Box(
                Modifier
                    .graphicsLayer {
                        val v = overshoot(span(t(), 0.1f, 0.45f))
                        translationY = (1f - v) * -500f
                        rotationZ = (1f - v) * -25f
                    }
                    .size(emblem)
                    .background(Aka)
                    .border(5.dp, Sumi),
                contentAlignment = Alignment.Center
            ) {
                Text(content.kanji, color = Sumi, fontSize = (emblem.value * 0.6f).sp, fontWeight = FontWeight.Black)
            }
            Text(
                "ドン!", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.TopEnd).clearAndSetSemantics {}.graphicsLayer {
                    val v = span(t(), 0.35f, 0.5f)
                    alpha = v
                    rotationZ = 14f
                    scaleX = 2f - v
                    scaleY = 2f - v
                }
            )
        }
        // O título bate na tela como um carimbo.
        Text(
            content.title.uppercase(), color = inner, fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Black, fontStyle = italic,
            textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer {
                val v = span(t(), 0.5f, 0.68f)
                alpha = v
                scaleX = 1f + (1f - v) * 2f
                scaleY = 1f + (1f - v) * 2f
            }
        )
        content.subtitle?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        }
        UnlockedList(content.unlocked, columns, Color.White, inner, Color(0xFF2E2E34), Zen.look.smallShape) { span(t(), 0.7f, 0.9f) }
        Spacer(Modifier.height(10.dp))
        Text(
            content.message, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer { alpha = span(t(), 0.75f, 0.95f) }
        )
    }
}

// ---- Kawaii: presente fofo --------------------------------------------------------------------------------

private val KawaiiInk = Color(0xFF4A2A55)
private val KawaiiPink = Color(0xFFFF7EB6)
private val KawaiiLilac = Color(0xFFB794F6)
private val KawaiiBlue = Color(0xFF8AD4F5)
private val KawaiiYellow = Color(0xFFFFD166)

/** Céu pastel com raios girando, corações e bolhas subindo e brilhinhos piscando. */
@Composable
private fun KawaiiBackdrop(t: () -> Float, loop: State<Float>) {
    Canvas(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFFFE4F1), Color(0xFFEBDCFF), Color(0xFFD9F1FF))))) {
        val phase = loop.value
        val grow = span(t(), 0f, 0.5f)
        val c = Offset(center.x, size.height * 0.40f)
        rotate(phase * 30f, c) {
            for (k in 0 until 12) {
                val a = k * PI / 6
                val w = 0.11
                val far = size.maxDimension * grow
                val path = Path().apply {
                    moveTo(c.x, c.y)
                    lineTo(c.x + (cos(a - w) * far).toFloat(), c.y + (sin(a - w) * far).toFloat())
                    lineTo(c.x + (cos(a + w) * far).toFloat(), c.y + (sin(a + w) * far).toFloat())
                    close()
                }
                drawPath(path, Color.White.copy(alpha = 0.55f))
            }
        }
        val colors = listOf(KawaiiPink, KawaiiLilac, KawaiiBlue, KawaiiYellow)
        for (k in 0 until 18) {
            // Posições fixas espalhadas; cada item sobe num ritmo próprio e recomeça embaixo.
            val speed = 1 + k % 3
            val rise = (k * 0.137f + phase * speed) % 1f
            val x = size.width * ((k * 0.618f) % 1f) + sin((rise * 4 + k) * PI.toFloat()) * 12.dp.toPx()
            val y = size.height * (1.08f - rise * 1.16f)
            val r = (7 + (k % 4) * 3).dp.toPx() * grow
            val color = colors[k % colors.size].copy(alpha = 0.8f)
            if (k % 2 == 0) heart(Offset(x, y), r, color)
            else drawCircle(color, r, Offset(x, y), style = Stroke(2.5.dp.toPx()))
        }
        for (k in 0 until 14) {
            val twinkle = (sin((phase * 6 + k * 0.23f) * 2 * PI.toFloat()) + 1f) / 2f
            val at = Offset(size.width * ((k * 0.381f + 0.05f) % 1f), size.height * ((k * 0.257f + 0.08f) % 1f))
            sparkle(at, (4 + 9 * twinkle).dp.toPx() * grow, if (k % 2 == 0) KawaiiYellow else Color.White)
        }
    }
}

private fun DrawScope.heart(at: Offset, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(at.x, at.y + r)
        cubicTo(at.x - r * 1.6f, at.y - r * 0.1f, at.x - r * 0.8f, at.y - r * 1.3f, at.x, at.y - r * 0.45f)
        cubicTo(at.x + r * 0.8f, at.y - r * 1.3f, at.x + r * 1.6f, at.y - r * 0.1f, at.x, at.y + r)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.sparkle(at: Offset, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(at.x, at.y - r)
        quadraticTo(at.x, at.y, at.x + r, at.y)
        quadraticTo(at.x, at.y, at.x, at.y + r)
        quadraticTo(at.x, at.y, at.x - r, at.y)
        quadraticTo(at.x, at.y, at.x, at.y - r)
        close()
    }
    drawPath(path, color)
}

@Composable
private fun ColumnScope.KawaiiStage(content: Celebration, emblem: Dp, columns: Int, t: () -> Float, loop: State<Float>) {
    Text(
        content.headline + " ♡", color = KawaiiInk, fontSize = 28.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
        modifier = Modifier.graphicsLayer { alpha = span(t(), 0.05f, 0.25f) }
    )
    Spacer(Modifier.height(12.dp))
    // Gelatina: surge passando do tamanho e balança achatando e esticando até assentar.
    Box(
        Modifier
            .weight(1f, fill = false)
            .then(ShrinkToFit)
            .graphicsLayer {
                val v = t()
                val pop = overshoot(span(v, 0f, 0.3f))
                val wobble = if (v < 1f) sin(span(v, 0.25f, 1f) * 6f * PI.toFloat()) * 0.16f * (1f - span(v, 0.25f, 1f)) else 0f
                scaleX = pop * (1f + wobble)
                scaleY = pop * (1f - wobble)
                translationY = sin(loop.value * 8f * PI.toFloat()) * 5.dp.toPx()
            }
            .size(emblem)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color.White, Color(0xFFFFC2DE))))
            .border(6.dp, KawaiiPink, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(content.kanji, color = KawaiiInk, fontSize = (emblem.value * 0.52f).sp, fontWeight = FontWeight.Black)
    }
    Spacer(Modifier.height(12.dp))
    // Faixa que se desenrola com o título.
    Box(
        Modifier
            .graphicsLayer { scaleX = overshoot(span(t(), 0.35f, 0.65f)) }
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Color.White)
            .border(3.dp, KawaiiLilac, RoundedCornerShape(28.dp))
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(content.title, color = KawaiiInk, fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
    }
    content.subtitle?.let {
        Spacer(Modifier.height(10.dp))
        Text(it, color = KawaiiInk, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
    }
    UnlockedList(content.unlocked, columns, KawaiiInk, KawaiiInk, Color.White.copy(alpha = 0.85f), RoundedCornerShape(16.dp)) { span(t(), 0.65f, 0.85f) }
    Spacer(Modifier.height(10.dp))
    Text(
        content.message, color = KawaiiInk, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
        modifier = Modifier.graphicsLayer { alpha = span(t(), 0.7f, 0.9f) }
    )
}

// ---- Isekai: janela do sistema ----------------------------------------------------------------------------

private val IsekaiCyan = Color(0xFF4DE8FF)
private val IsekaiViolet = Color(0xFFB57BFF)
private val IsekaiRed = Color(0xFFFF4D7A)

/** Grade holográfica, linha de varredura e o círculo mágico girando atrás da janela. */
@Composable
private fun IsekaiBackdrop(t: () -> Float, loop: State<Float>) {
    Canvas(Modifier.fillMaxSize().background(Color(0xFF060B1A))) {
        val phase = loop.value
        val step = 36.dp.toPx()
        val line = IsekaiCyan.copy(alpha = 0.10f)
        var x = (size.width % step) / 2
        while (x < size.width) {
            drawLine(line, Offset(x, 0f), Offset(x, size.height), 1f)
            x += step
        }
        var y = (phase * step * 4) % step
        while (y < size.height) {
            drawLine(line, Offset(0f, y), Offset(size.width, y), 1f)
            y += step
        }
        val scan = (phase * 3 % 1f) * size.height
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, IsekaiCyan.copy(alpha = 0.20f), Color.Transparent), startY = scan - 60.dp.toPx(), endY = scan + 60.dp.toPx()),
            topLeft = Offset(0f, scan - 60.dp.toPx()),
            size = androidx.compose.ui.geometry.Size(size.width, 120.dp.toPx())
        )
        magicCircle(Offset(center.x, size.height * 0.40f), size.minDimension * 0.46f * overshoot(span(t(), 0f, 0.35f)), phase)
    }
}

private fun DrawScope.magicCircle(c: Offset, r: Float, phase: Float) {
    if (r <= 0f) return
    val thin = Stroke(1.5.dp.toPx())
    drawCircle(IsekaiCyan.copy(alpha = 0.55f), r, c, style = thin)
    drawCircle(IsekaiCyan.copy(alpha = 0.35f), r * 0.92f, c, style = thin)
    drawCircle(IsekaiViolet.copy(alpha = 0.45f), r * 0.66f, c, style = thin)
    // Runas: traços curtos de formas variadas na coroa de fora.
    rotate(phase * 90f, c) {
        for (k in 0 until 36) {
            rotate(k * 10f, c) {
                val top = c.y - r * 0.99f
                val bottom = c.y - r * 0.93f
                val half = r * (0.010f + 0.008f * (k % 3))
                drawLine(IsekaiCyan.copy(alpha = 0.8f), Offset(c.x - half, top), Offset(c.x + half, bottom), 2.dp.toPx())
                if (k % 2 == 0) drawLine(IsekaiCyan.copy(alpha = 0.8f), Offset(c.x + half, top), Offset(c.x - half, (top + bottom) / 2), 2.dp.toPx())
            }
        }
    }
    // Dois triângulos girando ao contrário formam o selo do centro.
    rotate(-phase * 135f, c) {
        for (turn in 0..1) {
            val path = Path()
            for (k in 0..2) {
                val a = (k * 120.0 + turn * 60.0 - 90.0) * PI / 180
                val p = Offset(c.x + (cos(a) * r * 0.90f).toFloat(), c.y + (sin(a) * r * 0.90f).toFloat())
                if (k == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            path.close()
            drawPath(path, IsekaiViolet.copy(alpha = 0.5f), style = thin)
        }
    }
}

@Composable
private fun ColumnScope.IsekaiStage(content: Celebration, emblem: Dp, columns: Int, t: () -> Float, loop: State<Float>) {
    val shape = CutCornerShape(18.dp)
    Column(
        Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            // Abre como uma janela de jogo: primeiro vira uma linha, depois cresce.
            .graphicsLayer {
                val v = t()
                scaleX = span(v, 0.08f, 0.22f).coerceAtLeast(0.01f)
                scaleY = span(v, 0.22f, 0.36f).coerceAtLeast(0.01f)
            }
            .clip(shape)
            .background(Color(0xEB0B1430))
            .border(1.5.dp, IsekaiCyan, shape)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Typewriter(content.systemLine, t, loop)
        Spacer(Modifier.height(4.dp))
        Text(
            content.headline, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
            letterSpacing = 2.sp
        )
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .weight(1f, fill = false)
                .then(ShrinkToFit)
                .size(emblem * 0.85f)
                .clip(shape)
                .background(Brush.linearGradient(listOf(IsekaiCyan.copy(alpha = 0.28f), IsekaiViolet.copy(alpha = 0.34f))))
                .border(2.dp, IsekaiCyan, shape),
            contentAlignment = Alignment.Center
        ) {
            Text(content.kanji, color = Color.White, fontSize = (emblem.value * 0.48f).sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.height(10.dp))
        GlitchTitle(content.title, t, loop)
        content.subtitle?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = IsekaiCyan, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        }
        UnlockedList(content.unlocked, columns, Color.White, IsekaiCyan, Color(0xFF122647), CutCornerShape(8.dp)) { span(t(), 0.75f, 0.9f) }
        Spacer(Modifier.height(10.dp))
        Text(
            content.message, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer { alpha = span(t(), 0.8f, 0.95f) }
        )
    }
}

/** Mensagem do sistema digitada letra por letra, com cursor. O leitor de tela recebe a frase inteira. */
@Composable
private fun Typewriter(text: String, t: () -> Float, loop: State<Float>) {
    val shown = (text.length * span(t(), 0.36f, 0.66f)).toInt()
    val cursor = if ((loop.value * 16).toInt() % 2 == 0) "▌" else " "
    Box(Modifier.clearAndSetSemantics { contentDescription = text }) {
        // O texto inteiro invisível segura o tamanho, para nada pular enquanto digita.
        Text("$text▌", color = Color.Transparent, fontFamily = FontFamily.Monospace, fontSize = 14.sp, textAlign = TextAlign.Center)
        Text(text.take(shown) + cursor, color = IsekaiCyan, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
    }
}

/** Título com separação de cores que falha e se estabiliza. */
@Composable
private fun GlitchTitle(title: String, t: () -> Float, loop: State<Float>) {
    Box(contentAlignment = Alignment.Center) {
        listOf(IsekaiRed to 1f, IsekaiCyan to -1f, Color.White to 0f).forEach { (color, side) ->
            Text(
                title.uppercase(), color = color, fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                modifier = (if (side == 0f) Modifier else Modifier.clearAndSetSemantics {}).graphicsLayer {
                    val v = t()
                    val broken = 1f - span(v, 0.6f, 0.95f)
                    alpha = span(v, 0.55f, 0.62f) * if (side == 0f) 1f else 0.8f
                    val jitter = sin(loop.value * 900f + v * 140f)
                    translationX = side * 3.dp.toPx() * (0.35f + broken * 2.5f * kotlin.math.abs(jitter))
                    if (side == 0f) translationX = broken * jitter * 4.dp.toPx()
                }
            )
        }
    }
}
