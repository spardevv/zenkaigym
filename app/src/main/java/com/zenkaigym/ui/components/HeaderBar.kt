package com.zenkaigym.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zenkaigym.domain.tr
import com.zenkaigym.ui.theme.Zen

/** Atalhos que o app oferece às telas internas; [toMenu] é nulo em telas largas, onde não há tela de menu. */
class HeaderNav(val toDojo: () -> Unit, val toMenu: (() -> Unit)?)

/** Nulo quando a tela é montada sozinha (testes e prévias): sobra o botão do Dojo, que usa o voltar da própria tela. */
val LocalHeaderNav = staticCompositionLocalOf<HeaderNav?> { null }

/**
 * Botões do começo do cabeçalho das telas internas: voltar ao menu (seta) e ir para o Dojo (道), só de ícone.
 * Numa subpágina, [backLabel] diz para onde o primeiro botão volta; [iconOnly] deixa o rótulo só para o leitor de
 * tela. [showDojo] desliga o 道 onde ele sobraria. Entra no parâmetro `back` do [ZenFixedHeader].
 */
@Composable
fun HeaderBar(onBack: () -> Unit, backLabel: String? = null, showDojo: Boolean = true, iconOnly: Boolean = false) {
    val nav = LocalHeaderNav.current
    // Na tela principal o voltar dela leva ao Dojo; numa subpágina, o Dojo vem dos atalhos do app.
    val toDojo = if (!showDojo) null else if (backLabel == null) onBack else nav?.toDojo
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (backLabel != null && !iconOnly) {
            ZenButton(backLabel, onBack, accent = Zen.p.card, small = true, leading = ZenIcons.ArrowLeft)
        } else {
            val back = if (backLabel != null) onBack else nav?.toMenu
            val description = if (backLabel != null) tr("Voltar para {0}", backLabel) else tr("Voltar para o menu")
            back?.let {
                ZenButton(
                    "", it, accent = Zen.p.card, small = true, leading = ZenIcons.ArrowLeft,
                    modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description }
                )
            }
        }
        toDojo?.let {
            val description = tr("Ir para o Dojo")
            ZenButton("道", it, accent = Zen.p.card, small = true, modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description })
        }
    }
}

/** Botão só com o ícone de três pontos; a [description] serve ao leitor de tela. */
@Composable
fun MoreButton(onClick: () -> Unit, description: String = tr("Mais opções")) {
    ZenButton("", onClick, accent = Zen.p.card, small = true, leading = ZenIcons.More, modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description })
}
