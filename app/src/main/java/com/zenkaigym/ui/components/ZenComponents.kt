package com.zenkaigym.ui.components

import androidx.compose.ui.semantics.heading
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.TextUnit
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkaigym.ui.theme.Aka
import com.zenkaigym.ui.theme.Ao
import com.zenkaigym.ui.theme.Sakura
import com.zenkaigym.ui.theme.Ki
import com.zenkaigym.ui.theme.Sumi
import com.zenkaigym.ui.theme.Zen
import kotlin.math.cos
import kotlin.math.sin

private val BorderWidth = 3.dp

/**
 * Cartão estilo mangá: borda grossa, sombra sólida deslocada e faixa de destaque opcional.
 * Com [onClick] o cartão inteiro vira botão (a área de toque e a ondulação seguem o formato do estilo);
 * com [backdrop] o fundo decorativo do estilo aparece atrás do conteúdo, recortado pelo cartão.
 */
@Composable
fun ZenCard(
    modifier: Modifier = Modifier,
    accent: Color? = null,
    entranceIndex: Int = 0,
    onClick: (() -> Unit)? = null,
    backdrop: Boolean = false,
    /** Preenche a altura dada pelo pai (ex.: dois quadros de uma linha com a mesma altura). */
    fillHeight: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = Zen.p
    val look = Zen.look
    Box(
        modifier
            .zenEntrance(entranceIndex)
            .padding(end = look.shadow, bottom = look.shadow)
            .zenShadow(look.shadow, p.shadow, look.shape)
            .clip(look.shape)
            .background(p.card)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .border(look.border, p.border, look.shape)
    ) {
        if (backdrop) StyleBackdrop(Modifier.matchParentSize(), fadeTo = p.card)
        Column(Modifier.fillMaxWidth().then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)) {
            if (accent != null) {
                if (look.isekai) {
                    // Isekai: filete fino de neon no topo do painel, como o cabeçalho de uma janela de status.
                    Box(Modifier.fillMaxWidth().height(3.dp).background(accent))
                } else if (look.kawaii) {
                    // Kawaii: faixa de cor mais fina e sem linha dura embaixo.
                    Box(Modifier.fillMaxWidth().height(8.dp).background(accent))
                } else {
                    Box(Modifier.fillMaxWidth().height(10.dp).background(accent))
                    Box(Modifier.fillMaxWidth().height(BorderWidth).background(p.border))
                }
            }
            Column(Modifier.fillMaxWidth().then(if (fillHeight) Modifier.weight(1f) else Modifier).padding(14.dp), content = content)
        }
    }
}

@Composable
fun ZenButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Aka,
    enabled: Boolean = true,
    fill: Boolean = false,
    small: Boolean = false,
    leading: ImageVector? = null,
    trailing: ImageVector? = null
) {
    val p = Zen.p
    val look = Zen.look
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // Afunda até a sombra ao pressionar. O valor é lido só no layout (offset com lambda),
    // então a animação não recompõe o botão a cada quadro.
    val press = animateDpAsState(
        if (pressed) 4.dp else 0.dp,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press"
    )
    // Habilitar/desabilitar troca a cor suavemente (ex.: botão que libera ao preencher um campo).
    val background by animateColorAsState(if (enabled) accent else p.muted, tween(180), label = "button-bg")
    Box(
        modifier
            .padding(end = 4.dp, bottom = 4.dp)
            .zenShadow(4.dp, p.shadow, look.shape)
    ) {
        Box(
            Modifier
                .offset {
                    val o = press.value.roundToPx()
                    IntOffset(o, o)
                }
                .then(if (fill) Modifier.fillMaxWidth() else Modifier)
                .clip(look.shape)
                .background(background)
                .border(look.border, p.border, look.shape)
                // Só ícone ou um caractere (ex.: 道): largura mínima de um alvo de toque.
                .defaultMinSize(minWidth = if (text.length <= 1) MIN_TOUCH else 0.dp, minHeight = MIN_TOUCH)
                .clickable(interaction, null, enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = if (small) 10.dp else 16.dp, vertical = if (small) 7.dp else 12.dp),
            contentAlignment = Alignment.Center
        ) {
            val ink = if (enabled && (accent == p.card || accent == p.bg)) p.ink else Sumi
            val iconSize = if (small) 15.dp else 18.dp
            val label = text.uppercase()
            val baseSp = if (small) 12f else 14f
            val spacing = if (small) 0.5.sp else 1.sp
            if (leading == null && trailing == null) {
                FitLabel(label, ink, baseSp, spacing)
            } else {
                // Com ícone, o rótulo usa weight: o ícone é medido primeiro e o texto encolhe no que sobra.
                // O weight só vale em largura limitada; sem ícone, o rótulo vai direto (ex.: faixa com rolagem horizontal).
                // Sem texto, o botão é só o ícone (o chamador dá a descrição para leitores de tela).
                val hasLabel = label.isNotEmpty()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (leading != null) {
                        ZenIcon(leading, size = iconSize, color = ink)
                        if (hasLabel) Spacer(Modifier.width(6.dp))
                    }
                    if (hasLabel) FitLabel(label, ink, baseSp, spacing, Modifier.weight(1f, fill = false))
                    if (trailing != null) {
                        if (hasLabel) Spacer(Modifier.width(6.dp))
                        ZenIcon(trailing, size = iconSize, color = ink)
                    }
                }
            }
        }
    }
}

/**
 * Rótulo de botão/chip numa linha só: se não couber (idioma mais longo, tela estreita, botões lado a lado),
 * a fonte encolhe até um mínimo, para que todos os botões de uma fileira fiquem com a mesma altura.
 */
@Composable
private fun FitLabel(text: String, color: Color, baseSp: Float, letterSpacing: TextUnit, modifier: Modifier = Modifier) {
    var size by remember(text, baseSp) { mutableFloatStateOf(baseSp) }
    Text(
        text, modifier, color = color, style = MaterialTheme.typography.labelLarge,
        fontSize = size.sp, letterSpacing = if (size < baseSp) 0.sp else letterSpacing,
        maxLines = 1, softWrap = false, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (it.hasVisualOverflow && size > MIN_LABEL_SP) size = (size - 1f).coerceAtLeast(MIN_LABEL_SP) }
    )
}

private const val MIN_LABEL_SP = 9f

/** Tamanho mínimo recomendado para alvos de toque (acessibilidade). */
internal val MIN_TOUCH = 48.dp

@Composable
fun ZenChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Ki,
    compact: Boolean = false,
    mark: ImageVector? = null,
    border: Dp? = null
) {
    val p = Zen.p
    val interaction = remember { MutableInteractionSource() }
    val background by animateColorAsState(if (selected) accent else p.card, tween(200), label = "chip-bg")
    val content by animateColorAsState(if (selected) Sumi else p.ink, tween(200), label = "chip-fg")
    val look = Zen.look
    Box(
        modifier
            .pressScale(interaction)
            .clip(look.shape)
            .background(background)
            .border(border ?: look.border, p.border, look.shape)
            .defaultMinSize(minHeight = MIN_TOUCH)
            .semantics { this.selected = selected }
            .clickable(interaction, null, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 0.dp else 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        val baseSp = if (compact) 12f else 14f
        val spacing = if (compact) 0.sp else 1.sp
        if (mark == null) {
            FitLabel(text, content, baseSp, spacing)
        } else {
            // [mark] é um ícone pequeno antes do rótulo (aba, refeição feita, dia do lixo). Vem primeiro e o texto
            // recebe o resto; sem weight, para funcionar também em faixas com rolagem horizontal (largura ilimitada).
            Row(verticalAlignment = Alignment.CenterVertically) {
                ZenIcon(mark, size = if (compact) 10.dp else 16.dp, color = content)
                Spacer(Modifier.width(if (compact) 2.dp else 6.dp))
                FitLabel(text, content, baseSp, spacing)
            }
        }
    }
}

@Composable
fun ZenField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    placeholder: String = "",
    imeAction: ImeAction = ImeAction.Done,
    /** Texto longo (ex.: modo de preparo): quebra linhas e começa com [minLines] de altura. */
    singleLine: Boolean = true,
    minLines: Int = 1
) {
    val p = Zen.p
    Column(modifier) {
        Text(label.uppercase(), color = p.muted, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(4.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = if (singleLine) 1 else minLines,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = p.ink),
            cursorBrush = SolidColor(Aka),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            modifier = Modifier
                .fillMaxWidth()
                .clip(Zen.look.smallShape)
                .background(p.bg)
                .border(Zen.look.border, p.border, Zen.look.smallShape)
                .padding(12.dp),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(placeholder, color = p.muted, style = MaterialTheme.typography.bodyLarge)
                    }
                    inner()
                }
            }
        )
    }
}

@Composable
fun KanjiBadge(kanji: String, modifier: Modifier = Modifier, color: Color = Aka, size: Dp = 46.dp) {
    val p = Zen.p
    // Isekai: selo octogonal (chanfrado) no lugar do círculo.
    val badgeShape: Shape = if (Zen.look.isekai) CutCornerShape(size * 0.28f) else CircleShape
    Box(
        modifier
            .size(size)
            .clip(badgeShape)
            .background(color)
            .border(Zen.look.border, p.border, badgeShape),
        contentAlignment = Alignment.Center
    ) {
        Text(kanji, color = Sumi, fontWeight = FontWeight.Black, fontSize = (size.value * 0.5f).sp)
        // Kawaii: um brilho no canto do selo.
        if (Zen.look.kawaii) {
            Text(
                "✦", color = p.card, fontSize = (size.value * 0.24f).sp,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = size * 0.1f, end = size * 0.14f)
            )
        }
    }
}

@Composable
fun ZenHeader(
    title: String,
    kanji: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    accent: Color = Aka,
    trailing: (@Composable () -> Unit)? = null
) {
    val p = Zen.p
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title.uppercase(), Modifier.semantics { heading() }, style = MaterialTheme.typography.displayMedium)
            Box(Modifier.width(72.dp).height(6.dp).clip(Zen.look.smallShape).background(accent))
            if (subtitle != null) {
                Spacer(Modifier.height(6.dp))
                Text(subtitle, color = p.muted, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        // [trailing] substitui o selo da direita (um bloco vazio o esconde).
        if (trailing != null) trailing() else KanjiBadge(kanji, color = accent, size = 56.dp)
    }
}

/**
 * Cabeçalho fixo da página (título, subtítulo e selo), sempre no topo e fora da rolagem: o conteúdo da tela
 * rola abaixo dele. Com [back] (os botões de voltar das telas internas), tudo cabe em uma linha: voltar, título,
 * [actions] e o selo, para sobrar altura ao conteúdo. [showSeal] tira o selo onde a linha não tem espaço.
 */
@Composable
fun ZenFixedHeader(
    title: String,
    kanji: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    accent: Color = Aka,
    back: (@Composable () -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null,
    showSeal: Boolean = true,
    trailing: (@Composable () -> Unit)? = null
) {
    val gutter = currentWindowLayout.gutter
    Column(modifier.fillMaxWidth().padding(start = gutter, end = gutter, top = gutter, bottom = 10.dp)) {
        if (back != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                back()
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    FitTitle(title.uppercase())
                    Box(Modifier.width(48.dp).height(5.dp).clip(Zen.look.smallShape).background(accent))
                    if (subtitle != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(subtitle, color = Zen.p.muted, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                actions?.invoke()
                if (showSeal) KanjiBadge(kanji, Modifier.padding(start = 4.dp), color = accent, size = 44.dp)
            }
        } else ZenHeader(title, kanji, subtitle = subtitle, accent = accent, trailing = trailing)
    }
}

/** Título do cabeçalho de uma linha: encolhe até caber; no menor tamanho, os longos quebram em duas linhas. */
@Composable
private fun FitTitle(text: String) {
    val style = MaterialTheme.typography.displayMedium
    var size by remember(text) { mutableFloatStateOf(style.fontSize.value) }
    val smallest = size <= MIN_TITLE_SP
    Text(
        text, Modifier.semantics { heading() }, style = style, fontSize = size.sp, lineHeight = (size * 1.1f).sp,
        maxLines = if (smallest) 2 else 1, softWrap = smallest, overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (it.hasVisualOverflow && size > MIN_TITLE_SP) size = (size - 2f).coerceAtLeast(MIN_TITLE_SP) }
    )
}

private const val MIN_TITLE_SP = 18f

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, accent: Color = Aka) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (Zen.look.kawaii) Box(Modifier.size(14.dp).clip(CircleShape).background(accent))
        else if (Zen.look.isekai) Box(Modifier.size(11.dp).rotate(45f).background(accent)) // losango, como um marcador de menu de RPG
        else Box(Modifier.width(8.dp).height(22.dp).background(accent))
        Spacer(Modifier.width(8.dp))
        Text(text.uppercase(), style = MaterialTheme.typography.headlineSmall)
    }
}

/** Linhas de velocidade irradiando do canto superior direito. */
@Composable
fun SpeedLines(modifier: Modifier = Modifier) {
    val color = Zen.p.muted.copy(alpha = 0.18f)
    Canvas(modifier.fillMaxSize()) {
        val origin = Offset(size.width, 0f)
        val lines = 26
        for (i in 0 until lines) {
            val angle = Math.PI / 2 + Math.PI / 2 * i / (lines - 1)
            val dx = cos(angle).toFloat()
            val dy = sin(angle).toFloat()
            val start = size.width * (0.35f + (i % 4) * 0.08f)
            val end = size.width * (0.9f + (i % 3) * 0.25f)
            drawLine(
                color,
                Offset(origin.x + dx * start, origin.y + dy * start),
                Offset(origin.x + dx * end, origin.y + dy * end),
                strokeWidth = if (i % 3 == 0) 3f else 1.5f
            )
        }
    }
}

/** Kawaii: brilhos, corações e bolinhas no topo da página, no lugar das linhas de velocidade. */
@Composable
fun Sparkles(modifier: Modifier = Modifier) {
    val pink = Aka.copy(alpha = 0.4f)
    val lilac = Sakura.copy(alpha = 0.4f)
    val blue = Ao.copy(alpha = 0.45f)
    Canvas(modifier.fillMaxSize()) {
        // Posições fixas (frações da área) para o desenho não "pular" entre telas.
        val marks = listOf(
            Triple(0.86f, 0.10f, 0), Triple(0.70f, 0.26f, 1), Triple(0.93f, 0.40f, 2), Triple(0.58f, 0.08f, 2),
            Triple(0.78f, 0.55f, 0), Triple(0.47f, 0.32f, 1), Triple(0.96f, 0.70f, 1), Triple(0.64f, 0.78f, 2),
            Triple(0.36f, 0.12f, 0), Triple(0.88f, 0.88f, 2)
        )
        marks.forEachIndexed { i, (fx, fy, kind) ->
            val c = Offset(size.width * fx, size.height * fy)
            val r = (if (i % 3 == 0) 9f else 6f) * density
            when (kind) {
                0 -> drawHeart(c, r, pink)
                1 -> drawSparkle(c, r, lilac)
                else -> drawCircle(blue, r * 0.6f, c)
            }
        }
    }
}

/** Coração simples (dois círculos e um triângulo) centrado em [c]. */
fun DrawScope.drawHeart(c: Offset, r: Float, color: Color) {
    drawCircle(color, r * 0.55f, Offset(c.x - r * 0.45f, c.y - r * 0.2f))
    drawCircle(color, r * 0.55f, Offset(c.x + r * 0.45f, c.y - r * 0.2f))
    val path = Path().apply {
        moveTo(c.x - r * 0.98f, c.y - r * 0.02f)
        lineTo(c.x + r * 0.98f, c.y - r * 0.02f)
        lineTo(c.x, c.y + r * 0.95f)
        close()
    }
    drawPath(path, color)
}

/** Estrelinha de quatro pontas (brilho) centrada em [c]. */
fun DrawScope.drawSparkle(c: Offset, r: Float, color: Color) {
    val k = r * 0.28f
    val path = Path().apply {
        moveTo(c.x, c.y - r)
        lineTo(c.x + k, c.y - k)
        lineTo(c.x + r, c.y)
        lineTo(c.x + k, c.y + k)
        lineTo(c.x, c.y + r)
        lineTo(c.x - k, c.y + k)
        lineTo(c.x - r, c.y)
        lineTo(c.x - k, c.y - k)
        close()
    }
    drawPath(path, color)
}

/**
 * Isekai: grade holográfica de interface de jogo — linhas finas de neon que somem para baixo,
 * um brilho no topo, um feixe diagonal e cantos de mira.
 */
@Composable
fun HudGrid(modifier: Modifier = Modifier, fadeTo: Color = Zen.p.bg) {
    val line = Ao.copy(alpha = 0.10f)
    val glow = Ao.copy(alpha = 0.18f)
    val beam = Ao.copy(alpha = 0.35f)
    val bg = fadeTo
    Canvas(modifier.fillMaxSize()) {
        val step = 28.dp.toPx()
        var x = 0f
        while (x <= size.width) {
            drawLine(line, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += step
        }
        var y = 0f
        while (y <= size.height) {
            drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += step
        }
        // Brilho vindo do topo e desvanecimento da grade para o fundo da página.
        drawRect(Brush.verticalGradient(listOf(glow, Color.Transparent), startY = 0f, endY = size.height * 0.7f))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, bg), startY = size.height * 0.35f, endY = size.height))
        // Feixe diagonal e cantos de mira (estilo "janela de status").
        drawLine(beam, Offset(size.width * 0.62f, 0f), Offset(size.width, size.width * 0.38f), strokeWidth = 2f)
        drawLine(beam.copy(alpha = 0.18f), Offset(size.width * 0.70f, 0f), Offset(size.width, size.width * 0.30f), strokeWidth = 1f)
        val m = 10.dp.toPx()
        val b = 16.dp.toPx()
        drawLine(beam, Offset(m, m), Offset(m + b, m), strokeWidth = 2f)
        drawLine(beam, Offset(m, m), Offset(m, m + b), strokeWidth = 2f)
        drawLine(beam, Offset(size.width - m, m), Offset(size.width - m - b, m), strokeWidth = 2f)
        drawLine(beam, Offset(size.width - m, m), Offset(size.width - m, m + b), strokeWidth = 2f)
    }
}

/**
 * Sombra deslocada do estilo, no contorno do próprio [shape]: retângulo sólido no Shōnen, arredondada no
 * Kawaii e chanfrada (um "eco" de holograma) no Isekai.
 */
fun Modifier.zenShadow(offset: Dp, color: Color, shape: Shape): Modifier = drawBehind {
    val o = offset.toPx()
    val path = Path().apply {
        when (val outline = shape.createOutline(size, layoutDirection, this@drawBehind)) {
            is Outline.Rectangle -> addRect(outline.rect)
            is Outline.Rounded -> addRoundRect(outline.roundRect)
            is Outline.Generic -> addPath(outline.path)
        }
    }
    translate(o, o) { drawPath(path, color) }
}

/** Fundo decorativo do estilo: brilhos (Kawaii), grade de HUD (Isekai) ou linhas de velocidade (Shōnen). */
@Composable
fun StyleBackdrop(modifier: Modifier = Modifier, fadeTo: Color = Zen.p.bg) {
    when {
        Zen.look.kawaii -> Sparkles(modifier)
        Zen.look.isekai -> HudGrid(modifier, fadeTo)
        else -> SpeedLines(modifier)
    }
}

@Composable
fun ZenPage(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Zen.p.bg)) {
        StyleBackdrop(Modifier.height(if (Zen.look.isekai) 320.dp else 260.dp).fillMaxWidth())
        // Em telas largas (tablet, dobrável, paisagem) o conteúdo fica numa coluna centralizada.
        Box(Modifier.align(Alignment.TopCenter).widthIn(max = currentWindowLayout.contentMaxWidth).fillMaxSize()) { content() }
    }
}

@Composable
fun StatPill(label: String, value: String, modifier: Modifier = Modifier, color: Color = Ki) {
    val p = Zen.p
    Column(
        modifier
            .clip(Zen.look.smallShape)
            .background(color)
            .border(Zen.look.border, p.border, Zen.look.smallShape)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Uma linha só: o valor encolhe e o rótulo usa fonte menor, para caber em telas estreitas.
        Text(value, color = Sumi, style = MaterialTheme.typography.titleMedium, fontSize = 16.sp, maxLines = 1, softWrap = false)
        Text(
            label.uppercase(), color = Sumi, style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp, letterSpacing = 0.sp, maxLines = 1, softWrap = false
        )
    }
}
