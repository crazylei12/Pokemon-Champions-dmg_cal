package com.crazylei12.pokemonchampionsassistant

import android.os.Bundle
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.hasText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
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

    /** Adds one marked team only; never deletes existing files, even on failure. */
    @Test
    fun savesMarkedTeamAndRereadsAfterRecreate() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("liveTeamCodeCheck") == "true")
        assumeTrue(args.getString("allowMarkedTeamSave") == "true")
        val label = requireNotNull(args.getString("teamSaveLabel")) { "teamSaveLabel is required" }
        require(label.startsWith("验收-") && label.length in 4..24)
        val code = requireNotNull(args.getString("teamCodes")?.substringBefore(','))
        require(normalizeTeamCode(code) != null)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val directory = context.filesDir.resolve("saved-teams")
        val before = savedHashes(directory)
        require(TeamRepository.load(context).none { it.name == label }) { "Acceptance label already exists; use a new label" }
        compose.onNodeWithText("首页").performClick()
        compose.onNodeWithText("导入队伍码").performClick()
        compose.onNode(hasSetTextAction()).performTextInput(code)
        compose.onNodeWithText("解析并预览").performClick()
        compose.waitUntil(60_000) {
            compose.onAllNodes(hasText("已解析 $code", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasSetTextAction() and hasText("配置名称"))
            .performScrollTo().performTextReplacement(label)
        compose.onNodeWithText("保存为我的队伍").performScrollTo().performClick()
        compose.waitUntil(15_000) { savedHashes(directory).keys.minus(before.keys).size == 1 }
        compose.waitForIdle()
        val after = savedHashes(directory)
        assertEquals("Existing team files changed", before, after.filterKeys { it in before })
        assertEquals(before.size + 1, after.size)
        val addedName = after.keys.minus(before.keys).single()
        val json = JSONObject(directory.resolve(addedName).readText(Charsets.UTF_8))
        val id = json.getString("savedTeamId")
        assertTrue(id.startsWith("team-code-"))
        assertEquals("$id.json", addedName)
        assertEquals(label, json.getString("teamName"))
        assertEquals(6, (json.optJSONArray("pokemon") ?: json.getJSONArray("members")).length())
        val saved = TeamRepository.load(context).single { it.id == id }
        assertEquals(label, saved.name)
        assertEquals(6, saved.pokemon.size)
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        val reread = TeamRepository.load(context).single { it.id == id }
        assertEquals(label, reread.name)
        assertEquals(6, reread.pokemon.size)
        assertEquals(after, savedHashes(directory))
        instrumentation.sendStatus(0, Bundle().apply {
            putString("teamCodeSaveResult", "markedSave=true; oldFilesUnchanged=true; added=1; members=6; reread=true; cleanup=false")
        })
    }

    private fun savedHashes(directory: File): Map<String, String> = directory.listFiles()
        .orEmpty().filter(File::isFile).associate { file ->
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count == -1) break
                    digest.update(buffer, 0, count)
                }
            }
            file.name to digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
        }
}
