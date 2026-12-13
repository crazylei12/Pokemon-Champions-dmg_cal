package com.crazylei12.pokemonchampionsassistant

import android.os.Bundle
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Explicit opt-in network check; only the production proxy factory, never official transport. */
class TeamCodeLiveQueryTest {
    @Test
    fun queriesPublicCodesThroughAppClient() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("liveTeamCodeCheck") == "true")
        val codes = args.getString("teamCodes")?.split(',').orEmpty()
        require(codes.isNotEmpty() && codes.all { normalizeTeamCode(it) != null })
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        for (code in codes) {
            val report = JSONObject().put("endpoint", TEAM_CODE_PROXY_ENDPOINT)
                .put("client", "production-proxy").put("code", normalizeTeamCode(code))
            try {
                val client = createProductionTeamCodeLookup()
                assertTrue(client is TeamCodeProxyClient)
                val team = client.resolve(code)
                assertEquals(normalizeTeamCode(code), team.code)
                assertEquals(6, team.members.size)
                assertTrue(team.members.all { it.moveIds.size in 1..4 })
                // Positional arrays give a deterministic UTF-8 encoding, independent of JSON object order.
                // Include normalized code and all member fields in team order; exclude trainer and credentials.
                val canonical = JSONArray().put(team.code).put(JSONArray(team.members.map { member ->
                    JSONArray().put(member.speciesId).put(member.level)
                        .put(member.gender ?: JSONObject.NULL).put(member.natureId)
                        .put(member.abilityId).put(member.itemId ?: JSONObject.NULL)
                        .put(JSONArray(listOf(member.statPoints.hp, member.statPoints.atk,
                            member.statPoints.def, member.statPoints.spa, member.statPoints.spd,
                            member.statPoints.spe)))
                        .put(JSONArray(member.moveIds))
                })).toString()
                val memberDataSha256 = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it.toInt() and 255) }
                report.put("success", true).put("memberCount", team.members.size)
                    .put("memberDataSha256", memberDataSha256)
            } catch (error: Exception) {
                // Do not print exception chains or headers even if a transport fails.
                report.put("success", false).put("errorType", error.javaClass.simpleName)
                throw AssertionError("Production proxy query failed; see safe result metadata")
            } finally {
                instrumentation.sendStatus(0, Bundle().apply { putString("teamCodeResult", report.toString()) })
            }
        }
    }
}
