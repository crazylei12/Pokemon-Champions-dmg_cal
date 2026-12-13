package com.crazylei12.pokemonchampionsassistant

import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import javax.net.ssl.SSLException

internal const val TEAM_CODE_PROXY_ENDPOINT = "https://47.103.153.110/v1/team-code/resolve"
internal const val TEAM_CODE_PROXY_MAX_BYTES = 128 * 1024

// Deliberately not a data class: toString must never expose the authorization header.
internal class TeamCodeProxyRequest(val authorization: String, val body: String) {
    val endpoint: String get() = TEAM_CODE_PROXY_ENDPOINT
}

internal class TeamCodeProxyResponse(val status: Int, val body: ByteArray)

internal fun interface TeamCodeProxyTransport {
    fun post(request: TeamCodeProxyRequest): TeamCodeProxyResponse
}

internal class HttpsTeamCodeProxyTransport : TeamCodeProxyTransport {
    override fun post(request: TeamCodeProxyRequest): TeamCodeProxyResponse {
        // Android's domain-scoped network_security_config supplies the dedicated CA.
        // Keep the platform TLS socket factory and IP SAN hostname verification intact.
        val connection = URL(TEAM_CODE_PROXY_ENDPOINT).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 10_000
            connection.readTimeout = 45_000
            connection.useCaches = false
            connection.doOutput = true
            connection.setRequestProperty("Authorization", request.authorization)
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("Accept", "application/json")
            val bytes = request.body.toByteArray(Charsets.UTF_8)
            // Streaming avoids HttpURLConnection replaying a POST on authentication/redirect.
            connection.setFixedLengthStreamingMode(bytes.size)
            connection.outputStream.use { it.write(bytes) }
            val status = connection.responseCode
            if (connection.contentLengthLong > TEAM_CODE_PROXY_MAX_BYTES) {
                throw TeamCodeDataException("队伍查询返回的数据过大")
            }
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.use(::readTeamCodeProxyBody) ?: byteArrayOf()
            return TeamCodeProxyResponse(status, body)
        } finally {
            connection.disconnect()
        }
    }
}

internal fun readTeamCodeProxyBody(stream: InputStream): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = stream.read(buffer, 0, minOf(buffer.size, TEAM_CODE_PROXY_MAX_BYTES + 1 - output.size()))
        if (count == -1) return output.toByteArray()
        output.write(buffer, 0, count)
        if (output.size() > TEAM_CODE_PROXY_MAX_BYTES) throw TeamCodeDataException("队伍查询返回的数据过大")
    }
}

private fun proxyResponseError(response: TeamCodeProxyResponse): TeamCodeImportException {
    // The body is bounded before this point. Only exact, status-matched business codes are trusted;
    // server messages, request IDs and raw bodies must never become UI text.
    val businessCode = try {
        JSONObject(response.body.toString(Charsets.UTF_8)).optJSONObject("error")?.opt("code") as? String
    } catch (_: JSONException) {
        null
    }
    when (response.status) {
        400 -> if (businessCode == "INVALID_TEAM_CODE") {
            return TeamCodeDataException("队伍码必须是 10 位英文字母或数字")
        }
        404 -> if (businessCode == "TEAM_NOT_FOUND") return TeamCodeNotFoundException()
        502 -> if (businessCode == "UPSTREAM_PROTOCOL_ERROR") {
            return TeamCodeDataException("本次队伍查询结果暂时无法识别，请稍后重试")
        }
        503 -> when (businessCode) {
            "SESSION_UNAVAILABLE" -> return TeamCodeResolverUnavailableException("队伍查询服务正在维护，请稍后重试")
            "SERVICE_BUSY" -> return TeamCodeResolverUnavailableException("队伍查询服务繁忙，请稍后重试")
        }
    }
    return TeamCodeResolverUnavailableException(when (response.status) {
        401, 403 -> "队伍查询服务授权失败，请更新应用或稍后重试"
        429 -> "队伍查询过于频繁，请稍后重试"
        502 -> "本次队伍查询的上游请求失败，请稍后重试"
        503 -> "队伍查询服务暂不可用，请稍后重试"
        504 -> "本次队伍查询的上游请求超时，请稍后重试"
        else -> "本次队伍查询失败，请稍后重试"
    })
}

/** The only production lookup. No official login, saved session, retry or fallback. */
internal fun createProductionTeamCodeLookup(): TeamCodeLookup =
    TeamCodeProxyClient(BuildConfig.TEAM_CODE_PROXY_ACCESS_TOKEN)

internal class TeamCodeProxyClient(
    private val accessToken: String,
    private val transport: TeamCodeProxyTransport = HttpsTeamCodeProxyTransport(),
) : TeamCodeLookup {
    override fun resolve(rawCode: String): ResolvedTeamCode {
        val code = normalizeTeamCode(rawCode)
            ?: throw TeamCodeDataException("队伍码必须是 10 位英文字母或数字")
        if (accessToken.isBlank() || accessToken.any { it <= ' ' || it >= '\u007f' }) {
            throw TeamCodeResolverUnavailableException("队伍查询服务授权未配置，请更新应用")
        }
        try {
            val response = transport.post(TeamCodeProxyRequest(
                authorization = "Bearer $accessToken",
                body = JSONObject().put("code", code).toString(),
            ))
            if (response.body.size > TEAM_CODE_PROXY_MAX_BYTES) throw TeamCodeDataException("队伍查询返回的数据过大")
            if (response.status == 200) {
                return try {
                    parseTeamCodeResponse(response.body.toString(Charsets.UTF_8), code)
                } catch (error: TeamCodeDataException) {
                    // Keep local import validation intact; only a remote result gets this context.
                    throw TeamCodeDataException("本次队伍查询返回的数据无法解析，请稍后重试", error)
                }
            }
            throw proxyResponseError(response)
        } catch (error: TeamCodeImportException) {
            throw error
        } catch (error: SSLException) {
            throw TeamCodeResolverUnavailableException("无法与队伍查询服务建立安全连接，请检查时间或更新应用", error)
        } catch (error: SocketTimeoutException) {
            throw TeamCodeResolverUnavailableException("队伍查询服务响应超时，请稍后重试", error)
        } catch (error: IOException) {
            throw TeamCodeResolverUnavailableException("无法连接队伍查询服务，请检查网络后重试", error)
        }
    }
}
