package com.zenkaigym.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class ColorContrastTest {
    @After fun restore() { accentSet = AccentSet.SHONEN_LIGHT }

    @Test fun pretoNoBrancoE21() {
        assertEquals(21f, contrastRatio(Color.Black, Color.White), 0.01f)
        assertEquals(21f, contrastRatio(Color.White, Color.Black), 0.01f)
        assertEquals(1f, contrastRatio(Color.Gray, Color.Gray), 0.001f)
    }

    @Test fun soOGraficoDePesoDoKawaiiClaroGanhaContorno() {
        // O gráfico de peso usa Daidai sobre o cartão de cada estilo (lidos do tema, não copiados).
        val palettes = mapOf(
            AccentSet.SHONEN_LIGHT to LightPalette, AccentSet.SHONEN_DARK to DarkPalette,
            AccentSet.KAWAII_LIGHT to KawaiiLightPalette, AccentSet.KAWAII_DARK to KawaiiDarkPalette,
            AccentSet.ISEKAI_LIGHT to IsekaiLightPalette, AccentSet.ISEKAI_DARK to IsekaiDarkPalette,
        )
        val outlined = palettes.filter { (set, palette) ->
            accentSet = set
            needsInkOutline(Daidai, palette.card)
        }.keys
        assertEquals(setOf(AccentSet.KAWAII_LIGHT), outlined)
    }
}
