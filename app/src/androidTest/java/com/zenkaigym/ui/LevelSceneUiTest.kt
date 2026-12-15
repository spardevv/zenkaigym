package com.zenkaigym.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zenkaigym.domain.AppStyle
import com.zenkaigym.domain.LevelInfo
import com.zenkaigym.domain.MuscleFamily
import com.zenkaigym.domain.Titles
import com.zenkaigym.ui.screens.CurrentLevelScene
import com.zenkaigym.ui.theme.ZenkaigymTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LevelSceneUiTest {
    @get:Rule val rule = createComposeRule()

    /** Num celular pequeno, com os títulos mais longos, tudo aparece sem rolar em qualquer estilo. */
    @Test fun nivelCabeNumaTelaSemRolar() {
        var style by mutableStateOf(AppStyle.SHONEN)
        val board = Titles.board(MuscleFamily.entries.associateWith { 5_000.0 })
        rule.setContent {
            ZenkaigymTheme(darkTheme = false) {
                Box(Modifier.size(360.dp, 640.dp)) { CurrentLevelScene(LevelInfo(30, 90_000, 340, 900), board, style, null, onDismiss = {}) }
            }
        }
        AppStyle.entries.forEach {
            style = it
            rule.waitForIdle()
            val scroll = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange), useUnmergedTree = true)
                .fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
            assertEquals("$it rola", 0f, scroll.maxValue())
            listOf("VOCÊ ESTÁ NO", "Core", "para o nível", "CONTINUAR").forEach { text ->
                rule.onNodeWithText(text, substring = true, ignoreCase = true, useUnmergedTree = true).assertIsDisplayed()
            }
        }
    }
}
