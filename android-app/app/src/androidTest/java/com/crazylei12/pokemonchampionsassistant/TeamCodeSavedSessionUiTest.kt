package com.crazylei12.pokemonchampionsassistant

import android.os.Bundle
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class TeamCodeSavedSessionUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun previewsPublicTeamWithoutSaving() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("liveTeamCodeCheck") == "true")
        val code = args.getString("teamCodes")?.substringBefore(',') ?: "802CTR9L23"
        require(normalizeTeamCode(code) != null)
        compose.onNodeWithText("首页").performClick()
        compose.onNodeWithText("导入队伍码").performClick()
        compose.onNode(hasSetTextAction()).performTextInput(code)
        compose.onNodeWithText("解析并预览").performClick()
        compose.waitUntil(60_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText("已解析 $code", substring = true))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("已解析 $code", substring = true).performScrollTo().assertIsDisplayed()
        instrumentation.sendStatus(0, Bundle().apply {
            putString("teamCodeUiResult", "previewSuccess=true; code=$code; saved=false")
        })
    }
}
