package com.crazylei12.pokemonchampionsassistant

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class DamageEngineFormatTest {
    @Test
    fun nativeRequestsKeepSingleTargetAndSpreadDamageAcrossFormatRoundTrip() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        // Generated from the JVM test's FORMAT_ROUND_TRIP_REQUESTS output, not
        // handwritten engine inputs. Read only test APK assets, never user data.
        val requests = instrumentation.context.assets.open("damage-format-requests.json")
            .bufferedReader(Charsets.UTF_8).use { JSONArray(it.readText()) }
        assertEquals("DOUBLE -> SINGLE -> DOUBLE, both directions, both moves", 12, requests.length())
        val summary = JSONArray()
        val mismatches = mutableListOf<String>()
        var runtime: DamageEngineRuntime? = null
        try {
            instrumentation.runOnMainSync {
                runtime = DamageEngineRuntime(instrumentation.targetContext)
            }
            val engine = requireNotNull(runtime)
            val engineInfo = awaitReady(engine)
            instrumentation.sendStatus(0, Bundle().apply { putString("damageEngineInfo", engineInfo) })
            val info = JSONObject(engineInfo)
            assertTrue("Wrong packaged engine: $engineInfo", info.getString("version").contains("99d9953"))
            assertTrue("Engine must be offline: $engineInfo", info.getBoolean("offline"))
            instrumentation.runOnMainSync {
                assertTrue("Network loads must stay blocked", engine.webView.settings.blockNetworkLoads)
            }

            for (index in 0 until requests.length()) {
                val entry = requests.getJSONObject(index)
                val request = if (entry.has("request")) {
                    when (val value = entry.get("request")) {
                        is JSONObject -> value
                        is String -> JSONObject(value)
                        else -> error("Request $index must contain a native request object or JSON string")
                    }
                } else {
                    entry
                }
                // Derive expectations from the actual request, never an asset's expected field.
                val battle = request.getJSONObject("battle")
                val battleType = battle.getString("battleType")
                val direction = request.getString("calculationDirection")
                val moveId = request.getJSONObject("moveSelection").getString("moveId")
                val label = "index=$index format=$battleType direction=$direction move=$moveId"
                assertEquals(label, listOf("DOUBLE", "SINGLE", "DOUBLE")[index / 4], battleType)
                assertEquals(label, listOf("OWN_TO_OPPONENT", "OPPONENT_TO_OWN")[(index % 4) / 2], direction)
                assertEquals(label, listOf("Dragon Claw", "Rock Slide")[index % 2], moveId)
                assertFalse("$label retains retired spread override", battle.has("isSpreadMove"))
                val expected = when (moveId) {
                    "Dragon Claw" -> 39 to 46
                    "Rock Slide" -> if (battleType == "DOUBLE") 54 to 64 else 72 to 86
                    else -> error("Unexpected fixture move: $label")
                }

                val response = JSONObject(calculate(engine, request.toString(), label))
                if (!response.optBoolean("ok")) {
                    val failure = "$label actual=$response"
                    summary.put(failure)
                    instrumentation.sendStatus(0, Bundle().apply { putString("damageFormatResult", failure) })
                    mismatches.add(failure)
                    continue
                }
                val moves = response.getJSONObject("result").getJSONArray("moveResults")
                assertEquals("$label must calculate exactly the selected move: $response", 1, moves.length())
                val move = moves.getJSONObject(0)
                val returnedMove = move.getString("moveId").removePrefix("move.")
                    .filter { it.isLetterOrDigit() }
                assertTrue("$label returned another move: $move", returnedMove.equals(
                    moveId.filter { it.isLetterOrDigit() }, ignoreCase = true,
                ))
                val range = move.getJSONObject("selectedProfileRange")
                val actual = range.getInt("minDamage") to range.getInt("maxDamage")
                val result = "$label actual=[${actual.first},${actual.second}] " +
                    "expected=[${expected.first},${expected.second}]"
                summary.put(result)
                instrumentation.sendStatus(0, Bundle().apply { putString("damageFormatResult", result) })
                if (actual != expected) mismatches.add(result)
            }
            assertTrue(mismatches.joinToString("\n"), mismatches.isEmpty())
            assertEquals("All native requests must have been calculated", 12, summary.length())
        } finally {
            try {
                instrumentation.sendStatus(0, Bundle().apply {
                    putString("damageFormatSummary", summary.toString())
                })
            } finally {
                instrumentation.runOnMainSync { runtime?.destroy() }
            }
        }
    }

    @Test
    fun solarPowerInSunKeepsIndependentFireBoostAndRestoresUnboostedDamage() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val entry = instrumentation.context.assets.open("damage-format-requests.json")
            .bufferedReader(Charsets.UTF_8).use { JSONArray(it.readText()).getJSONObject(0) }
        val request = if (entry.has("request")) {
            when (val value = entry.get("request")) {
                is JSONObject -> value
                is String -> JSONObject(value)
                else -> error("First fixture must contain a native request object or JSON string")
            }
        } else {
            entry
        }
        fun entity(type: String, id: String, name: String) = JSONObject()
            .put("canonicalId", "$type.$id")
            .put("showdownId", name)
            .put("entityType", type)
            .put("displayName", name)
            .put("source", "user")

        val moveId = "move.flamethrower"
        request.put("calculationDirection", "OWN_TO_OPPONENT")
        request.getJSONObject("attacker").apply {
            put("species", entity("species", "houndoommega", "Houndoom-Mega"))
            put("ability", entity("ability", "solarpower", "Solar Power"))
            remove("actualStats")
            remove("item")
            put("moves", JSONArray().put(JSONObject()
                .put("move", entity("move", "flamethrower", "Flamethrower"))
                .put("source", "OWN_BUILD")))
        }
        val profiles = request.getJSONObject("defenderProfileSet")
        val selectedId = profiles.getString("selectedProfileId")
        val entries = profiles.getJSONArray("profiles")
        val selected = (0 until entries.length()).map { entries.getJSONObject(it) }
            .first { it.getString("profileId") == selectedId }
        selected.put("ability", entity("ability", "illuminate", "Illuminate"))
        request.put("moveSelection", JSONObject().put("mode", "ONE_MOVE").put("moveId", moveId))
        val battle = request.getJSONObject("battle").apply {
            put("battleType", "SINGLE")
            put("weather", "Sun")
        }
        val conditions = battle.getJSONObject("attackerSideConditions")
        val ranges = mutableListOf<Pair<Int, Int>>()
        val summary = JSONArray()
        var runtime: DamageEngineRuntime? = null
        try {
            instrumentation.runOnMainSync {
                runtime = DamageEngineRuntime(instrumentation.targetContext)
            }
            val engine = requireNotNull(runtime)
            val engineInfo = awaitReady(engine)
            instrumentation.sendStatus(0, Bundle().apply { putString("damageEngineInfo", engineInfo) })
            val info = JSONObject(engineInfo)
            assertTrue("Wrong packaged engine: $engineInfo", info.getString("version").contains("99d9953"))
            assertTrue("Engine must be offline: $engineInfo", info.getBoolean("offline"))
            instrumentation.runOnMainSync {
                assertTrue("Network loads must stay blocked", engine.webView.settings.blockNetworkLoads)
            }
            for ((index, fireBoost) in listOf(false, true, false).withIndex()) {
                conditions.put("fireBoost", fireBoost)
                val label = "index=$index format=SINGLE direction=OWN_TO_OPPONENT " +
                    "move=Flamethrower ability=Solar Power weather=Sun fireBoost=$fireBoost"
                val response = JSONObject(calculate(engine, request.toString(), label))
                assertTrue("$label failed: $response", response.optBoolean("ok"))
                val moves = response.getJSONObject("result").getJSONArray("moveResults")
                assertEquals("$label must calculate exactly Flamethrower: $response", 1, moves.length())
                val move = moves.getJSONObject(0)
                assertEquals("$label returned another move", moveId, move.getString("moveId"))
                val range = move.getJSONObject("selectedProfileRange")
                val actual = range.getInt("minDamage") to range.getInt("maxDamage")
                ranges.add(actual)
                val result = "$label actual=[${actual.first},${actual.second}]"
                summary.put(result)
                instrumentation.sendStatus(0, Bundle().apply { putString("damageFireBoostResult", result) })
            }
            assertTrue("Unboosted Flamethrower must deal damage: $summary",
                ranges[0].first > 0 && ranges[0].second >= ranges[0].first)
            assertEquals("Disabling FireBoost must restore both damage endpoints: $summary", ranges[0], ranges[2])
            assertTrue("FireBoost must raise both endpoints even with Solar Power in Sun: $summary",
                ranges[1].first > ranges[0].first && ranges[1].second > ranges[0].second)
        } finally {
            try {
                instrumentation.sendStatus(0, Bundle().apply {
                    putString("damageFireBoostSummary", summary.toString())
                })
            } finally {
                instrumentation.runOnMainSync { runtime?.destroy() }
            }
        }
    }

    private fun awaitReady(engine: DamageEngineRuntime): String {
        val handler = Handler(Looper.getMainLooper())
        val ready = CountDownLatch(1)
        var info = ""
        var status = ""
        val probe = object : Runnable {
            override fun run() {
                status = engine.status
                if (engine.isReady) {
                    info = engine.engineInfo
                    ready.countDown()
                } else {
                    handler.postDelayed(this, 100)
                }
            }
        }
        handler.post(probe)
        try {
            // Await only on the instrumentation thread so WebView callbacks can run.
            val completed = ready.await(60, TimeUnit.SECONDS)
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                status = engine.status
            }
            assertTrue("Offline engine did not become ready within 60 seconds: $status", completed)
            return info
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                handler.removeCallbacks(probe)
            }
        }
    }

    private fun calculate(engine: DamageEngineRuntime, request: String, label: String): String {
        val completed = CountDownLatch(1)
        var result: Result<String>? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            engine.calculate(request) {
                result = it
                completed.countDown()
            }
        }
        assertTrue("$label calculation timed out after 15 seconds", completed.await(15, TimeUnit.SECONDS))
        return requireNotNull(result).getOrThrow()
    }
}
