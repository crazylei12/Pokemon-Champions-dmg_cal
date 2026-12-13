package com.crazylei12.pokemonchampionsassistant

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Android org.json contract: synthetic data only, no network, Activity, saves or credentials. */
class TeamCodeProxyErrorsTest {
    @Test
    fun upstreamProtocolErrorOnlyReportsThisLookupAsUnrecognized() {
        val error = failure(502, "UPSTREAM_PROTOCOL_ERROR")
        assertFailure(error, TeamCodeDataException::class.java,
            "本次队伍查询结果暂时无法识别，请稍后重试")
        for (text in listOf("维护", "不存在", "没有找到", "未找到")) {
            assertFalse(error.message.orEmpty().contains(text))
        }
    }

    @Test
    fun sessionUnavailableReportsMaintenance() {
        assertFailure(failure(503, "SESSION_UNAVAILABLE"),
            TeamCodeResolverUnavailableException::class.java, "队伍查询服务正在维护，请稍后重试")
    }

    @Test
    fun serviceBusyReportsBusyInsteadOfMaintenance() {
        assertFailure(failure(503, "SERVICE_BUSY"),
            TeamCodeResolverUnavailableException::class.java, "队伍查询服务繁忙，请稍后重试")
    }

    @Test
    fun matchingNotFoundStatusReportsMissingTeam() {
        assertFailure(failure(404, "TEAM_NOT_FOUND"), TeamCodeNotFoundException::class.java,
            "没有找到这个公开队伍码；请检查是否输入正确或已经失效")
    }

    @Test
    fun forgedNotFoundAt502UsesUpstreamFallbackWithoutServerMessage() {
        val error = failure(502, "TEAM_NOT_FOUND")
        assertFailure(error, TeamCodeResolverUnavailableException::class.java,
            "本次队伍查询的上游请求失败，请稍后重试")
        assertFalse(error is TeamCodeNotFoundException)
        assertFalse(error.message.orEmpty().contains("没有找到"))
    }

    @Test
    fun protocolErrorThenNotFoundDoesNotBlockSameClientFromResolvingSixMembers() {
        val responses = listOf(
            errorResponse(502, "UPSTREAM_PROTOCOL_ERROR"),
            errorResponse(404, "TEAM_NOT_FOUND"),
            TeamCodeProxyResponse(200, successPayload().toString().toByteArray(Charsets.UTF_8)),
        )
        var calls = 0
        val client = TeamCodeProxyClient("synthetic-only", TeamCodeProxyTransport { request ->
            assertEquals("ABCD123456", JSONObject(request.body).getString("code"))
            check(calls < responses.size) { "Unexpected retry or extra request" }
            responses[calls++]
        })

        assertFailure(requireNotNull(runCatching { client.resolve("ABCD123456") }.exceptionOrNull()),
            TeamCodeDataException::class.java, "本次队伍查询结果暂时无法识别，请稍后重试")
        assertEquals(1, calls)
        assertFailure(requireNotNull(runCatching { client.resolve("ABCD123456") }.exceptionOrNull()),
            TeamCodeNotFoundException::class.java, "没有找到这个公开队伍码；请检查是否输入正确或已经失效")
        assertEquals(2, calls)

        val team = client.resolve("ABCD123456")
        assertEquals(3, calls)
        assertEquals("ABCD123456", team.code)
        assertEquals("Synthetic", team.trainerName)
        assertEquals(6, team.members.size)
        team.members.forEach {
            assertEquals("Pikachu", it.speciesId)
            assertEquals(50, it.level)
            assertEquals("Timid", it.natureId)
            assertEquals("Static", it.abilityId)
            assertEquals(listOf("Thunderbolt"), it.moveIds)
        }
    }

    private fun failure(status: Int, code: String): Throwable {
        var calls = 0
        val client = TeamCodeProxyClient("synthetic-only", TeamCodeProxyTransport {
            calls++
            errorResponse(status, code)
        })
        val result = runCatching { client.resolve("ABCD123456") }
        assertEquals(1, calls)
        return requireNotNull(result.exceptionOrNull()) { "Expected lookup to fail" }
    }

    private fun errorResponse(status: Int, code: String): TeamCodeProxyResponse {
        val body = JSONObject().put("error", JSONObject()
            .put("code", code)
            .put("message", "synthetic-server-message: 不存在，请维护")
            .put("requestId", "synthetic-request-id"))
        return TeamCodeProxyResponse(status, body.toString().toByteArray(Charsets.UTF_8))
    }

    private fun assertFailure(error: Throwable, type: Class<out Throwable>, message: String) {
        assertEquals(type, error.javaClass)
        assertEquals(message, error.message)
        for (serverText in listOf("synthetic-server-message", "不存在，请维护", "synthetic-request-id",
            "TEAM_NOT_FOUND", "UPSTREAM_PROTOCOL_ERROR", "SESSION_UNAVAILABLE", "SERVICE_BUSY")) {
            assertFalse(error.message.orEmpty().contains(serverText))
        }
    }

    private fun successPayload(): JSONObject = JSONObject()
        .put("schemaVersion", 1).put("kind", "PokemonChampionsPublicTeam")
        .put("code", "ABCD123456").put("trainerName", "Synthetic")
        .put("members", JSONArray((1..6).map {
            JSONObject().put("speciesId", "Pikachu").put("level", 50)
                .put("natureId", "Timid").put("abilityId", "Static")
                .put("moveIds", JSONArray(listOf("Thunderbolt")))
                .put("statPoints", JSONObject(mapOf("hp" to 2, "atk" to 0, "def" to 0,
                    "spa" to 32, "spd" to 0, "spe" to 32)))
        }))
}
