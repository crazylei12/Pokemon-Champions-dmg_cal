package com.crazylei12.pokemonchampionsassistant

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.SocketTimeoutException
import javax.net.ssl.SSLHandshakeException

/** Contract: one HTTPS POST, bounded data, no official fallback and no server text in UI errors. */
class TeamCodeProxyClientTest {
    @Test fun successUsesOnlyFixedProxyAndNormalizedCode() {
        val requests = mutableListOf<TeamCodeProxyRequest>()
        val client = TeamCodeProxyClient("test-only", TeamCodeProxyTransport { request ->
            requests += request
            TeamCodeProxyResponse(200, success().toByteArray())
        })
        val team = client.resolve(" abcd 123456 ")
        assertEquals("ABCD123456", team.code)
        assertEquals(6, team.members.size)
        assertEquals("https://47.103.153.110/v1/team-code/resolve", requests.single().endpoint)
        assertEquals("Bearer test-only", requests.single().authorization)
        assertEquals(setOf("code"), JSONObject(requests.single().body).keys().asSequence().toSet())
        assertEquals(team.code, JSONObject(requests.single().body).getString("code"))
        assertFalse(requests.single().toString().contains("test-only"))
    }

    @Test fun explicitJsonNullOptionalFieldsRemainNull() {
        val payload = JSONObject(success()).put("trainerName", JSONObject.NULL)
        val members = payload.getJSONArray("members")
        for (index in 0 until members.length()) {
            members.getJSONObject(index).put("itemId", JSONObject.NULL).put("gender", JSONObject.NULL)
        }
        val team = TeamCodeProxyClient("test-only", TeamCodeProxyTransport {
            TeamCodeProxyResponse(200, payload.toString().toByteArray(Charsets.UTF_8))
        }).resolve("ABCD123456")
        assertNull(team.trainerName)
        assertEquals(6, team.members.size)
        team.members.forEach { assertNull(it.itemId); assertNull(it.gender) }
    }

    @Test fun optionalStringsPreserveValuesAndTreatMissingOrBlankAsNull() {
        for (value in listOf(null, "", "  ", "  Leftovers  ")) {
            val payload = JSONObject(success()).put("trainerName", value)
            val member = payload.getJSONArray("members").getJSONObject(0)
                .put("itemId", value).put("gender", value)
            val team = parseTeamCodeResponse(payload.toString(), "ABCD123456")
            val expected = value?.trim()?.takeIf(String::isNotBlank)
            assertEquals(expected, team.trainerName)
            assertEquals(expected, team.members[0].itemId)
            assertEquals(expected, team.members[0].gender)
            assertEquals(value != null, member.has("itemId"))
        }
    }

    @Test fun invalidSuccessPayloadIsAResultErrorWithoutChangingLocalImportErrors() {
        val payloads = listOf("", "not-json-sensitive-server-body", "[]", "{}",
            errorBody("TEAM_NOT_FOUND"), success("ZZZZ123456"),
            success().replace("PokemonChampionsPublicTeam", "wrong"),
            JSONObject(success()).put("members", JSONArray()).toString())
        for (body in payloads) {
            assertFailure(failure(200, body), TeamCodeDataException::class.java,
                "本次队伍查询返回的数据无法解析，请稍后重试")
        }
        val localError = runCatching { parseTeamCodeResponse("{}", "ABCD123456") }.exceptionOrNull()
        assertEquals(TeamCodeDataException::class.java, localError?.javaClass)
        assertEquals("队伍查询返回的数据版本不受支持", localError?.message)
    }

    @Test fun httpAndBusinessCodeMatrixUsesOnlyStatusMatchedAllowlist() {
        val codes = listOf("INVALID_TEAM_CODE", "ACCESS_DENIED", "TEAM_NOT_FOUND", "ROUTE_NOT_FOUND",
            "RATE_LIMITED", "SERVICE_BUSY", "SESSION_UNAVAILABLE", "UPSTREAM_PROTOCOL_ERROR",
            "UPSTREAM_UNAVAILABLE", "UNKNOWN_CODE")
        for (status in listOf(200, 400, 401, 403, 404, 429, 502, 503, 504, 302, 500)) {
            for (code in codes) {
                val expected = when {
                    status == 200 -> TeamCodeDataException::class.java to "本次队伍查询返回的数据无法解析，请稍后重试"
                    status == 400 && code == "INVALID_TEAM_CODE" -> TeamCodeDataException::class.java to "队伍码必须是 10 位英文字母或数字"
                    status == 404 && code == "TEAM_NOT_FOUND" -> TeamCodeNotFoundException::class.java to "没有找到这个公开队伍码；请检查是否输入正确或已经失效"
                    status == 502 && code == "UPSTREAM_PROTOCOL_ERROR" -> TeamCodeDataException::class.java to "本次队伍查询结果暂时无法识别，请稍后重试"
                    status == 503 && code == "SESSION_UNAVAILABLE" -> TeamCodeResolverUnavailableException::class.java to "队伍查询服务正在维护，请稍后重试"
                    status == 503 && code == "SERVICE_BUSY" -> TeamCodeResolverUnavailableException::class.java to "队伍查询服务繁忙，请稍后重试"
                    else -> TeamCodeResolverUnavailableException::class.java to fallbackMessage(status)
                }
                assertFailure(failure(status, errorBody(code)), expected.first, expected.second)
            }
        }
    }

    @Test fun missingMalformedAndUnknownErrorsUseConservativeStatusFallbacks() {
        val bodies = listOf("", "<html>sensitive-server-body</html>", "{", "null", "[]", "{}",
            """{"error":null}""", """{"error":"TEAM_NOT_FOUND"}""",
            """{"error":{"code":404,"message":"sensitive-server-body"}}""",
            """{"code":"TEAM_NOT_FOUND","message":"sensitive-server-body"}""",
            errorBody("TEAM_NOT_FOUND "), errorBody("team_not_found"), errorBody("UNKNOWN_CODE"))
        for (status in listOf(400, 401, 403, 404, 429, 502, 503, 504, 302, 500)) {
            for (body in bodies) {
                assertFailure(failure(status, body), TeamCodeResolverUnavailableException::class.java,
                    fallbackMessage(status))
            }
        }
    }

    @Test fun protocolFailuresDoNotPoisonLaterLookupsOrTriggerRetries() {
        var calls = 0
        val client = TeamCodeProxyClient("test-only", TeamCodeProxyTransport {
            calls++
            when (calls) {
                1, 2 -> TeamCodeProxyResponse(502, errorBody("UPSTREAM_PROTOCOL_ERROR").toByteArray(Charsets.UTF_8))
                else -> TeamCodeProxyResponse(200, success().toByteArray(Charsets.UTF_8))
            }
        })
        repeat(2) {
            assertFailure(requireNotNull(runCatching { client.resolve("ABCD123456") }.exceptionOrNull()),
                TeamCodeDataException::class.java, "本次队伍查询结果暂时无法识别，请稍后重试")
            assertEquals(it + 1, calls)
        }
        assertEquals("ABCD123456", client.resolve("ABCD123456").code)
        assertEquals(3, calls)
    }

    @Test fun transportTlsTimeoutAndIoErrorsAreStableAndSingleAttempt() {
        for ((cause, message) in listOf(SSLHandshakeException("sensitive-server-body") to "无法与队伍查询服务建立安全连接，请检查时间或更新应用",
            SocketTimeoutException("sensitive-server-body") to "队伍查询服务响应超时，请稍后重试",
            IOException("sensitive-server-body") to "无法连接队伍查询服务，请检查网络后重试")) {
            var calls = 0
            val error = runCatching { TeamCodeProxyClient("test-only", TeamCodeProxyTransport {
                calls++
                throw cause
            }).resolve("ABCD123456") }.exceptionOrNull()
            assertEquals(1, calls)
            assertFailure(requireNotNull(error), TeamCodeResolverUnavailableException::class.java, message)
        }
    }

    @Test fun oversizedResponsesAreRejectedAtStreamAndClientBoundaries() {
        val bytes = ByteArray(TEAM_CODE_PROXY_MAX_BYTES + 1) { ' '.code.toByte() }
        assertFailure(requireNotNull(runCatching { readTeamCodeProxyBody(ByteArrayInputStream(bytes)) }.exceptionOrNull()),
            TeamCodeDataException::class.java, "队伍查询返回的数据过大")
        assertEquals(TEAM_CODE_PROXY_MAX_BYTES,
            readTeamCodeProxyBody(ByteArrayInputStream(bytes.copyOf(TEAM_CODE_PROXY_MAX_BYTES))).size)
        for (status in listOf(200, 404, 502, 503, 504)) {
            val error = runCatching { TeamCodeProxyClient("test-only", TeamCodeProxyTransport {
                TeamCodeProxyResponse(status, bytes)
            }).resolve("ABCD123456") }.exceptionOrNull()
            assertFailure(requireNotNull(error), TeamCodeDataException::class.java, "队伍查询返回的数据过大")
        }
    }

    @Test fun invalidCodeAndMissingOrMalformedTokenNeverCallTransport() {
        var calls = 0
        val transport = TeamCodeProxyTransport { calls++; error("must not call") }
        assertTrue(runCatching { TeamCodeProxyClient("test-only", transport).resolve("invalid") }.exceptionOrNull() is TeamCodeDataException)
        for (token in listOf("", " ", "bad\r\nheader")) {
            assertTrue(runCatching { TeamCodeProxyClient(token, transport).resolve("ABCD123456") }.exceptionOrNull() is TeamCodeResolverUnavailableException)
        }
        assertEquals(0, calls)
    }

    @Test fun productionFactoryIsProxyOnly() {
        // This factory is also the Worker's only production lookup; it has no Context/session inputs.
        assertTrue(createProductionTeamCodeLookup() is TeamCodeProxyClient)
    }

    private fun fallbackMessage(status: Int): String = when (status) {
        401, 403 -> "队伍查询服务授权失败，请更新应用或稍后重试"
        429 -> "队伍查询过于频繁，请稍后重试"
        502 -> "本次队伍查询的上游请求失败，请稍后重试"
        503 -> "队伍查询服务暂不可用，请稍后重试"
        504 -> "本次队伍查询的上游请求超时，请稍后重试"
        else -> "本次队伍查询失败，请稍后重试"
    }

    private fun errorBody(code: String): String = JSONObject().put("error", JSONObject()
        .put("code", code).put("message", "sensitive-server-body Bearer test-only")
        .put("requestId", "secret-request-id")).toString()

    private fun assertFailure(error: Throwable, type: Class<out Throwable>, message: String) {
        assertEquals(type, error.javaClass)
        assertEquals(message, error.message)
        for (secret in listOf("sensitive-server-body", "test-only", "Bearer", "secret-request-id")) {
            assertFalse(error.message.orEmpty().contains(secret))
        }
    }

    private fun failure(status: Int, body: String): Throwable {
        var calls = 0
        val result = runCatching { TeamCodeProxyClient("test-only", TeamCodeProxyTransport {
            calls++
            TeamCodeProxyResponse(status, body.toByteArray(Charsets.UTF_8))
        }).resolve("ABCD123456") }
        assertEquals(1, calls)
        return requireNotNull(result.exceptionOrNull())
    }

    private fun success(code: String = "ABCD123456"): String = JSONObject()
        .put("schemaVersion", 1).put("kind", "PokemonChampionsPublicTeam").put("code", code)
        .put("trainerName", "Synthetic")
        .put("members", JSONArray((1..6).map { JSONObject()
            .put("speciesId", "Pikachu").put("level", 50).put("natureId", "Timid")
            .put("abilityId", "Static").put("moveIds", JSONArray(listOf("Thunderbolt")))
            .put("statPoints", JSONObject(mapOf("hp" to 2, "atk" to 0, "def" to 0, "spa" to 32, "spd" to 0, "spe" to 32)))
        })).toString()
}
