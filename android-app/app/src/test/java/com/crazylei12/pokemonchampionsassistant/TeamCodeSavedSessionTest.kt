package com.crazylei12.pokemonchampionsassistant

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class TeamCodeSavedSessionTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun savedConfigurationOnlySearchesAndUsesTopLevelStateInsteadOfStaleTemplate() {
        val file = stateFile()
        val server = SessionServer()
        val result = client(store(file), server).resolve(CODE.lowercase())
        assertEquals(6, result.members.size)
        assertEquals(listOf(SEARCH), server.requests.map { it.path })
        val request = server.requests.single()
        val body = JSONObject(request.body)
        assertEquals("template-value", body.getString("preserved"))
        assertEquals("template-id", body.getJSONObject("pmp").getString("cbid"))
        assertEquals("new-cookie", JSONObject(file.readText()).getJSONObject("cookies").getString("session"))
        assertFalse(request.headers.keys.any { it.lowercase() in setOf("host", "content-length", "connection") })
        assertEquals("seed-agent", request.headers["User-Agent"])
        assertEquals("session=seed-cookie; extra=keep", request.headers["Cookie"])
    }

    @Test fun rawEncryptedSidRotationPersistsVersionCookiesAndExpiryForExistingAndNewClients() {
        val file = stateFile()
        val server = SessionServer(rotate = true)
        val first = client(store(file), server)
        val alreadyCreated = client(store(file), server)
        first.resolve(CODE)
        val saved = JSONObject(file.readText())
        assertEquals("B".repeat(60), saved.getString("sid"))
        assertEquals(19L, saved.getLong("version"))
        assertEquals(9999L, saved.getLong("sexp"))
        assertEquals("new-cookie", saved.getJSONObject("cookies").getString("session"))
        alreadyCreated.resolve(CODE)
        client(store(file), server).resolve(CODE)
        assertEquals(3, server.requests.size)
        assertTrue(server.requests.all { it.path == SEARCH })
    }

    @Test fun responseWithoutSidKeepsCurrentSidAndUsesDecryptionVersionWhenUdIsAbsent() {
        val file = stateFile()
        val server = SessionServer(includeUd = false)
        client(store(file), server).resolve(CODE)
        val saved = JSONObject(file.readText())
        assertEquals(SID, saved.getString("sid"))
        assertEquals(8L, saved.getLong("version"))
        client(store(file), server).resolve(CODE)
    }

    @Test fun missingPrivateFileUsesSeedOnceAndThenAlwaysReadsPrivateUpdates() {
        val file = File(temporary.root, "nested/state_private.json")
        var seedReads = 0
        val store = TeamCodeSavedSessionStore(file) { seedReads++; seed().toString() }
        val server = SessionServer(rotate = true)
        client(store, server).resolve(CODE)
        client(store, server).resolve(CODE)
        assertEquals(1, seedReads)
        assertEquals("B".repeat(60), JSONObject(file.readText()).getString("sid"))
    }

    @Test fun validPrivateConfigurationDoesNotReadSeed() {
        val file = stateFile()
        val store = TeamCodeSavedSessionStore(file) { error("Private state must take precedence over the packaged seed") }
        val server = SessionServer(rotate = true)
        client(store, server).resolve(CODE)
        client(store, server).resolve(CODE)
        assertEquals("B".repeat(60), JSONObject(file.readText()).getString("sid"))
        assertEquals(listOf(SEARCH, SEARCH), server.requests.map { it.path })
    }

    @Test fun invalidPrivateConfigurationDoesNotUseSeedOrAuthenticate() {
        val file = stateFile("{broken")
        var seedReads = 0
        val store = TeamCodeSavedSessionStore(file) { seedReads++; seed().toString() }
        var calls = 0
        val error = assertThrows(TeamCodeDataException::class.java) {
            client(store, OfficialTeamCodeTransport { calls++; error("No request allowed") }).resolve(CODE)
        }
        assertTrue(error.message.orEmpty().contains("会话"))
        assertFalse(error.message.orEmpty().contains("调试"))
        assertEquals(0, seedReads)
        assertEquals(0, calls)
    }

    @Test fun invalidSeedOrRequiredFieldsFailBeforeAnyRequest() {
        val invalid = listOf(
            "not json",
            seed().put("sid", "short").toString(),
            seed().put("token", "").toString(),
            seed().put("version", 1.5).toString(),
            seed().put("version", "7").toString(),
            seed().put("cookies", JSONArray()).toString(),
            seed().put("headers", JSONArray().put("orphan")).toString(),
            seed().put("body", JSONObject()).toString(),
        )
        invalid.forEachIndexed { index, text ->
            val store = TeamCodeSavedSessionStore(File(temporary.root, "missing-$index.json")) { text }
            assertThrows(TeamCodeDataException::class.java) {
                client(store, OfficialTeamCodeTransport { error("No request allowed") }).resolve(CODE)
            }
        }
    }

    @Test fun expiredResponse1102MergesCookiesAndFailsWithoutAuthentication() {
        val file = stateFile()
        val paths = mutableListOf<String>()
        val error = assertThrows(TeamCodeResolverUnavailableException::class.java) {
            client(store(file), OfficialTeamCodeTransport {
                paths += it.path
                OfficialHttpResponse(200, mapOf("set-cookie" to listOf("session=error-cookie; Path=/")), "{\"code\":1102}")
            }).resolve(CODE)
        }
        assertTrue(error.message.orEmpty().contains("1102"))
        assertEquals(listOf(SEARCH), paths)
        assertEquals("error-cookie", JSONObject(file.readText()).getJSONObject("cookies").getString("session"))
    }

    @Test fun sessionIsSavedEvenWhenTeamMappingFails() {
        val file = stateFile()
        val server = SessionServer(rotate = true, malformedTeam = true)
        assertThrows(TeamCodeDataException::class.java) { client(store(file), server).resolve(CODE) }
        val saved = JSONObject(file.readText())
        assertEquals("B".repeat(60), saved.getString("sid"))
        assertEquals(19L, saved.getLong("version"))
    }

    @Test fun plaintextOrWrongLengthRotatedSidIsRejectedWithoutAuthentication() {
        listOf("B".repeat(60), rawEncrypt("short", SID, RESPONSE_DUMMY, 8)).forEach { rotated ->
            val file = stateFile()
            val server = SessionServer(sidOverride = rotated)
            assertThrows(TeamCodeDataException::class.java) { client(store(file), server).resolve(CODE) }
            assertEquals(listOf(SEARCH), server.requests.map { it.path })
            assertEquals(SID, JSONObject(file.readText()).getString("sid"))
        }
    }

    @Test fun supportsFlatPairAndObjectHeadersWithoutTrustingTheirCookieOrDummy() {
        val pairs = listOf(
            JSONArray().put("Cookie").put("stale=header").put("X-PKB-DMY-VAL").put("old").put("User-Agent").put("seed-agent"),
            JSONArray().put(JSONArray().put("Cookie").put("stale=header"))
                .put(JSONArray().put("User-Agent").put("seed-agent")),
            JSONObject().put("Cookie", "stale=header").put("User-Agent", "seed-agent"),
        )
        pairs.forEach { headers ->
            val file = stateFile(seed().put("headers", headers).toString())
            val server = SessionServer()
            client(store(file), server).resolve(CODE)
            assertEquals("seed-agent", server.requests.single().headers["User-Agent"])
        }
    }

    @Test fun numericContentLengthInCapturedHeadersDoesNotPreventSearchAndIsNeverForwarded() {
        val captures = listOf(
            JSONArray().put(JSONArray().put("Content-Length").put(1234))
                .put(JSONArray().put("User-Agent").put("seed-agent")),
            JSONArray().put("Content-Length").put(1234).put("User-Agent").put("seed-agent"),
            JSONObject().put("Content-Length", 1234).put("User-Agent", "seed-agent"),
        )
        captures.forEach { headers ->
            val file = stateFile(seed().put("headers", headers).toString())
            val server = SessionServer()
            assertEquals(6, client(store(file), server).resolve(CODE).members.size)
            val request = server.requests.single()
            assertEquals(SEARCH, request.path)
            assertFalse(request.headers.keys.any { it.equals("Content-Length", ignoreCase = true) })
            assertEquals("seed-agent", request.headers["User-Agent"])
        }
    }

    @Test fun headerObjectsArraysBooleansAndNullRemainInvalidRatherThanBeingStringified() {
        val invalidValues = listOf(JSONObject(), JSONArray(), true, JSONObject.NULL)
        invalidValues.forEach { value ->
            val captures = listOf(
                JSONArray().put(JSONArray().put("Content-Length").put(value)),
                JSONArray().put("Content-Length").put(value),
                JSONObject().put("Content-Length", value),
            )
            captures.forEach { headers ->
                val file = stateFile(seed().put("headers", headers).toString())
                assertThrows(TeamCodeDataException::class.java) {
                    client(store(file), OfficialTeamCodeTransport { error("No request allowed") }).resolve(CODE)
                }
            }
        }
    }

    @Test fun concurrentClientsSerializeAndReloadTheLatestSession() {
        val file = stateFile()
        val server = SessionServer(rotate = true)
        val clients = listOf(client(store(file), server), client(store(file), server))
        val executor = Executors.newFixedThreadPool(2)
        val start = CountDownLatch(1)
        try {
            val results = clients.map { client -> executor.submit<ResolvedTeamCode> {
                check(start.await(5, TimeUnit.SECONDS))
                client.resolve(CODE)
            } }
            start.countDown()
            results.forEach { assertEquals(6, it.get(10, TimeUnit.SECONDS).members.size) }
            assertEquals(2, server.requests.size)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test fun noConfigurationRetainsOriginalAuthenticationPath() {
        val paths = mutableListOf<String>()
        var seedReads = 0
        val store = TeamCodeSavedSessionStore(File(temporary.root, "absent.json")) { seedReads++; null }
        assertNull(store.withSession { it })
        assertThrows(TeamCodeResolverUnavailableException::class.java) {
            client(store, OfficialTeamCodeTransport {
                paths += it.path
                OfficialHttpResponse(200, emptyMap(), "{\"code\":1102}")
            }).resolve(CODE)
        }
        assertEquals(listOf("/auth/get-token"), paths)
        assertEquals(2, seedReads)
        assertFalse(File(temporary.root, "absent.json").exists())
    }

    private fun stateFile(text: String = seed().toString()): File = temporary.newFile().apply { writeText(text) }
    private fun store(file: File) = TeamCodeSavedSessionStore(file)

    private fun client(store: TeamCodeSavedSessionStore, transport: OfficialTeamCodeTransport) =
        PokemonChampionsOfficialTeamCodeClient(
            identityUuid = "G".repeat(42),
            entityMap = entityMap(),
            integrityProvider = TeamCodeIntegrityProvider { error("Saved sessions must not use integrity") },
            transport = transport,
            deviceName = "TEST",
            osName = "TEST",
            randomInt = { origin, _ -> origin },
            sessionStore = store,
        )

    private class SessionServer(
        private val rotate: Boolean = false,
        private val includeUd: Boolean = true,
        private val malformedTeam: Boolean = false,
        private val sidOverride: String? = null,
    ) : OfficialTeamCodeTransport {
        val requests = mutableListOf<OfficialHttpRequest>()
        private var sid = SID
        private var version = 7L
        override fun post(request: OfficialHttpRequest): OfficialHttpResponse {
            requests += request
            assertEquals(SEARCH, request.path)
            val outer = JSONObject(request.body)
            assertEquals(sid, outer.getString("sid"))
            val pmp = outer.getJSONObject("pmp")
            assertEquals(version, pmp.getLong("udVer"))
            assertEquals(CODE, pmp.getString("code"))
            val dummy = request.headers.getValue("X-PKB-DMY-VAL")
            val decrypted = TeamCodeProtocolCrypto.decryptApiPayload(outer.getString("pmc"), dummy, TOKEN, sid, version)
            assertEquals(pmp.toString(), decrypted.text)
            assertEquals(TeamCodeProtocolCrypto.createApiRequestHash(outer.getString("pmc"), dummy, TOKEN, sid, 0x1000), outer.getString("hsh"))
            val expectedCookie = if (requests.size == 1) "seed-cookie" else "new-cookie"
            assertEquals("session=$expectedCookie; extra=keep", request.headers["Cookie"])
            val cryptoVersion = version + 1
            val nextVersion = if (includeUd) version + 12 else cryptoVersion
            val payload = teamPayload(malformedTeam)
            if (includeUd) payload.put("UD", JSONObject().put("udVer", nextVersion))
            val response = JSONObject().put("code", 0).put("sexp", 9999)
                .put("pmc", TeamCodeProtocolCrypto.encryptApiPayload(payload.toString(), RESPONSE_DUMMY, TOKEN, sid, cryptoVersion))
            if (sidOverride != null) response.put("sid", sidOverride)
            else if (rotate) response.put("sid", rawEncrypt("B".repeat(60), sid, RESPONSE_DUMMY, cryptoVersion))
            if (rotate) sid = "B".repeat(60)
            version = nextVersion
            return OfficialHttpResponse(200, mapOf(
                "x-pkb-dmy-val" to listOf(RESPONSE_DUMMY),
                "Set-Cookie" to listOf("session=new-cookie; Path=/; Secure"),
            ), response.toString())
        }
    }

    companion object {
        private const val CODE = "A4RBRNN9YE"
        private const val SEARCH = "/api/trainingcode/search"
        private val SID = "A".repeat(60)
        private const val TOKEN = "synthetic-token"
        private const val RESPONSE_DUMMY = "6000000000000000042"

        private fun seed() = JSONObject().put("token", TOKEN).put("sid", SID).put("version", 7)
            .put("cookies", JSONObject().put("session", "seed-cookie").put("extra", "keep"))
            .put("body", JSONObject().put("sid", "stale-template-sid").put("pmc", "stale-pmc").put("hsh", "stale-hash")
                .put("preserved", "template-value").put("pmp", JSONObject().put("cbid", "template-id").put("udVer", 0).put("code", "OLDOLDOLD0")))
            .put("headers", JSONArray().put("User-Agent").put("seed-agent").put("Host").put("stale-host")
                .put("Cookie").put("stale=header").put("Content-Length").put("1").put("Connection").put("keep-alive")
                .put("X-PKB-DMY-VAL").put("old-dummy"))
            .put("sexp", 1234)

        private fun entityMap(): TeamCodeEntityMap {
            val species = JSONObject().put("1:0", "Bulbasaur")
            repeat(427) { species.put("synthetic-$it", "Bulbasaur") }
            return TeamCodeEntityMap.fromJson(JSONObject().put("schemaVersion", 1).put("masterDataVersion", 20)
                .put("species", species).put("moves", JSONObject().put("1", "Pound"))
                .put("abilities", JSONObject().put("1", "Overgrow")).put("items", JSONObject().put("1", "Leftovers"))
                .put("natures", JSONArray().apply { repeat(25) { put("Hardy") } }).toString())
        }

        private fun teamPayload(malformed: Boolean) = JSONObject().put("tng", JSONObject().put("unam", "Synthetic")
            .put("mem", JSONArray().apply {
                repeat(6) {
                    put(JSONObject().put("b0", if (malformed) 9999 else 1).put("b1", 0).put("b2", 0).put("b5", 1).put("b8", 0)
                        .put("b9", 0).put("ba", 0).put("bb", 0).put("bc", 0).put("bd", 0).put("be", 0)
                        .put("bf", JSONArray().put(1)))
                }
            }))

        // Independent server-side raw AES fixture: rotated sid is NOT gzipped.
        private fun rawEncrypt(text: String, sid: String, dummy: String, version: Long): String {
            fun md5(value: String) = MessageDigest.getInstance("MD5").digest(value.toByteArray())
                .joinToString("") { "%02x".format(it.toInt() and 0xff) }
            fun bytes(hex: String) = ByteArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
            val first = md5("$sid\$$TOKEN\$$dummy")
            val offset = (dummy.toLong() % 32).toInt()
            val key = first + md5("$version${first.substring(offset)}${first.substring(0, offset)}")
            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(bytes(key), "AES"), IvParameterSpec(bytes(md5("$sid=$dummy=$TOKEN"))))
            return Base64.getEncoder().encodeToString(cipher.doFinal(text.toByteArray(Charsets.UTF_8)))
        }
    }
}
