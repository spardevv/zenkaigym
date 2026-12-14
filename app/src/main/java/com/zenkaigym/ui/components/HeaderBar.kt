package com.zenkaigym.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.layout.width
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
 * Barra de cima das telas internas, com [actions] à direita. Nas telas abertas pelo menu, à esquerda ficam dois
 * botões só de ícone: voltar ao menu (seta) e ir para o Dojo (道). Numa subpágina, [backLabel] diz para onde o
 * primeiro botão volta. [showDojo] desliga o 道 onde ele sobraria. Entra no parâmetro `back` do [ZenFixedHeader].
 */
@Composable
fun HeaderBar(
    onBack: () -> Unit,
    backLabel: String? = null,
    showDojo: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val nav = LocalHeaderNav.current
    // Na tela principal o voltar dela leva ao Dojo; numa subpágina, o Dojo vem dos atalhos do app.
    val toDojo = if (!showDojo) null else if (backLabel == null) onBack else nav?.toDojo
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (backLabel != null) {
            ZenButton(backLabel, onBack, accent = Zen.p.card, small = true, leading = ZenIcons.ArrowLeft)
            Spacer(Modifier.width(8.dp))
        } else nav?.toMenu?.let { toMenu ->
            val description = tr("Voltar para o menu")
            ZenButton(
                "", toMenu, accent = Zen.p.card, small = true, leading = ZenIcons.ArrowLeft,
                modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description }
            )
            Spacer(Modifier.width(8.dp))
        }
        toDojo?.let {
            val description = tr("Ir para o Dojo")
            ZenButton("道", it, accent = Zen.p.card, small = true, modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description })
        }
        Spacer(Modifier.weight(1f))
        actions()
    }
}

/** Botão só com o ícone de três pontos; a [description] serve ao leitor de tela. */
@Composable
fun MoreButton(onClick: () -> Unit, description: String = tr("Mais opções")) {
    ZenButton("", onClick, accent = Zen.p.card, small = true, leading = ZenIcons.More, modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description })
}
