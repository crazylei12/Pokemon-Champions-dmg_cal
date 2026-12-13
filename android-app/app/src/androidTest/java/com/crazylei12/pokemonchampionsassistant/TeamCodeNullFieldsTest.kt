package com.crazylei12.pokemonchampionsassistant

import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Platform org.json regression: synthetic data only, no network, Activity, saves or credentials. */
class TeamCodeNullFieldsTest {
    @Test
    fun explicitJsonNullMembersCanBePreviewedWithoutItems() {
        val payload = JSONObject().put("schemaVersion", 1).put("kind", "PokemonChampionsPublicTeam")
            .put("code", "ABCD123456").put("trainerName", JSONObject.NULL)
            .put("members", JSONArray((1..6).map {
                JSONObject().put("speciesId", "Pikachu").put("level", 50)
                    .put("gender", JSONObject.NULL).put("natureId", "Timid")
                    .put("abilityId", "Static").put("itemId", JSONObject.NULL)
                    .put("statPoints", JSONObject(mapOf("hp" to 2, "atk" to 0, "def" to 0,
                        "spa" to 32, "spd" to 0, "spe" to 32)))
                    .put("moveIds", JSONArray(listOf("Thunderbolt")))
            }))
        // Android's optString(NULL) is literally "null", unlike the JVM test dependency.
        assertEquals("null", JSONObject("{\"value\":null}").optString("value"))
        val team = TeamCodeProxyClient("synthetic-only", TeamCodeProxyTransport {
            TeamCodeProxyResponse(200, payload.toString().toByteArray(Charsets.UTF_8))
        }).resolve("ABCD123456")
        assertNull(team.trainerName)
        assertEquals(6, team.members.size)
        team.members.forEach { assertNull(it.itemId); assertNull(it.gender) }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preview = OpponentPresetRepository(context).configurationsForTeamCode(team)
        assertEquals(6, preview.size)
        preview.forEach { assertNull(it.item) }
    }
}
