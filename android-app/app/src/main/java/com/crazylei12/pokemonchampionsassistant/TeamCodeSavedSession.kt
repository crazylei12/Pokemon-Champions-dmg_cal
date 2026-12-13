package com.crazylei12.pokemonchampionsassistant

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

// Private state wins over the packaged seed in every build; invalid state never falls back to login.
// Hold the process lock across load/search/save so multiple clients cannot reuse stale sid/version.
// body/headers are templates only. The top-level sid/version/cookies are authoritative.
internal class TeamCodeSavedSessionStore(
    private val privateFile: File,
    private val seedJson: () -> String? = { null },
) {
    fun <T> withSession(action: (TeamCodeSavedSession?) -> T): T = synchronized(processLock) {
        val text = if (privateFile.exists()) privateFile.readText(Charsets.UTF_8) else seedJson()
        val session = text?.let(TeamCodeSavedSession::fromJson)
        action(session)
    }

    fun save(session: TeamCodeSavedSession) = synchronized(processLock) {
        val parent = privateFile.absoluteFile.parentFile
            ?: throw IOException("无法保存查询会话")
        if (!parent.isDirectory && !parent.mkdirs()) throw IOException("无法保存查询会话")
        val temporary = File(parent, privateFile.name + ".tmp")
        try {
            temporary.writeText(session.toJson().toString(), Charsets.UTF_8)
            try {
                Files.move(temporary.toPath(), privateFile.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary.toPath(), privateFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            temporary.delete()
        }
    }

    companion object {
        private val processLock = Any()

        fun fromContext(context: Context): TeamCodeSavedSessionStore {
            return TeamCodeSavedSessionStore(File(context.filesDir, "team_code_session/state_private.json")) {
                try {
                    context.assets.open("team_code_session_seed.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
                } catch (_: FileNotFoundException) {
                    null
                }
            }
        }
    }
}

internal class TeamCodeSavedSession private constructor(
    val token: String,
    var sid: String,
    var version: Long,
    val cookies: LinkedHashMap<String, String>,
    val body: JSONObject,
    val headers: Map<String, String>,
    var sexp: Any?,
) {
    fun mergeCookies(setCookieHeaders: List<String>) {
        setCookieHeaders.forEach { header ->
            val pair = header.substringBefore(';')
            val separator = pair.indexOf('=')
            if (separator > 0) cookies[pair.substring(0, separator).trim()] = pair.substring(separator + 1)
        }
    }

    fun cookieHeader(): String = cookies.entries.joinToString("; ") { (name, value) -> "$name=$value" }

    fun toJson(): JSONObject = JSONObject()
        .put("token", token)
        .put("sid", sid)
        .put("version", version)
        .put("cookies", JSONObject(cookies as Map<*, *>))
        .put("body", body)
        .put("headers", JSONObject(headers))
        .put("sexp", sexp ?: JSONObject.NULL)

    companion object {
        fun fromJson(text: String): TeamCodeSavedSession {
            try {
                val root = JSONObject(text)
                val token = root.get("token") as? String
                val sid = root.get("sid") as? String
                val version = validVersion(root.get("version"))
                require(!token.isNullOrBlank() && sid != null && sid.length == 60)
                val cookies = stringMap(root.getJSONObject("cookies"))
                val body = root.getJSONObject("body")
                body.getJSONObject("pmp")
                val headers = readHeaders(root.get("headers"))
                val sexp = root.opt("sexp").takeUnless { it == null || it === JSONObject.NULL }
                return TeamCodeSavedSession(token, sid, version, cookies, body, headers, sexp)
            } catch (_: Exception) {
                // Never include the raw input or JSON exception: it may contain credentials.
                throw TeamCodeDataException("查询会话配置格式无效，请更新已有会话配置；不会自动重新登录")
            }
        }

        fun validVersion(value: Any?): Long {
            require(value is Number && value.toDouble().isFinite())
            val result = value.toLong()
            require(result in 0..9_007_199_254_740_991L && value.toDouble() == result.toDouble())
            return result
        }

        private fun stringMap(source: JSONObject): LinkedHashMap<String, String> = linkedMapOf<String, String>().apply {
            source.keys().forEach { name ->
                val value = source.get(name)
                require(name.isNotBlank() && value is String)
                put(name, value)
            }
        }

        // Captures contain either flat rawHeaders, [name,value] pairs, or an object.
        private fun readHeaders(source: Any): Map<String, String> {
            val result = linkedMapOf<String, String>()
            fun add(name: Any?, value: Any?) {
                require(name is String && name.isNotBlank())
                result[name] = when (value) {
                    is String -> value
                    // Node captures may store Content-Length as a number, even though it is filtered before sending.
                    is Number -> {
                        require(value.toDouble().isFinite())
                        value.toString()
                    }
                    else -> throw IllegalArgumentException()
                }
            }
            if (source is JSONObject) {
                source.keys().forEach { name -> add(name, source.get(name)) }
                return result
            }
            require(source is JSONArray)
            if (source.length() > 0 && source.opt(0) is JSONArray) {
                for (index in 0 until source.length()) {
                    val pair = source.getJSONArray(index)
                    require(pair.length() == 2)
                    add(pair.get(0), pair.get(1))
                }
            } else {
                require(source.length() % 2 == 0)
                for (index in 0 until source.length() step 2) add(source.get(index), source.get(index + 1))
            }
            return result
        }
    }
}
