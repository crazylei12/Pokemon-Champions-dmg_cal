package com.crazylei12.pokemonchampionsassistant

import android.os.Bundle
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Explicit opt-in network check; never launches an Activity or the game. */
class TeamCodeLiveQueryTest {
    @Test
    fun queriesPublicCodesThroughAppClient() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("liveTeamCodeCheck") == "true")
        val codes = args.getString("teamCodes")?.split(',').orEmpty()
        require(codes.isNotEmpty() && codes.all { normalizeTeamCode(it) != null })
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        for (code in codes) {
            val steps = JSONArray()
            val report = JSONObject().put("code", code).put("steps", steps)
            val delegate = PokemonChampionsOfficialTransport()
            val transport = OfficialTeamCodeTransport { request ->
                delegate.post(request).also { response ->
                    steps.put(JSONObject().put("path", request.path).put("http", response.status)
                        .put("apiCode", JSONObject(response.body).optInt("code", -1)))
                }
            }
            try {
                val client = PokemonChampionsOfficialTeamCodeClient.fromContext(context, transport)
                val team = client.resolve(code)
                assertEquals(normalizeTeamCode(code), team.code)
                assertEquals(6, team.members.size)
                assertTrue(team.members.all { it.moveIds.size in 1..4 })
                if (args.getString("savedSessionOnly") == "true") {
                    assertEquals(1, steps.length())
                    assertEquals("/api/trainingcode/search", steps.getJSONObject(0).getString("path"))
                }
                report.put("success", true).put("trainerName", team.trainerName)
                    .put("members", JSONArray(team.members.map { member ->
                        JSONObject().put("speciesId", member.speciesId).put("natureId", member.natureId)
                            .put("abilityId", member.abilityId).put("itemId", member.itemId)
                            .put("moves", JSONArray(member.moveIds))
                    }))
            } catch (error: Exception) {
                report.put("success", false).put("errorType", error.javaClass.simpleName)
                    .put("message", error.message)
                throw error
            } finally {
                // Public data and status only: no proof, token, Cookie, session, or raw envelope.
                instrumentation.sendStatus(0, Bundle().apply { putString("teamCodeResult", report.toString()) })
            }
        }
    }
}
