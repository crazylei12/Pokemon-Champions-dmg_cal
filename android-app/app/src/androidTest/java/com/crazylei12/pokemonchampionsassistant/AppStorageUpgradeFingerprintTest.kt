package com.crazylei12.pokemonchampionsassistant

import android.os.Bundle
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import java.security.MessageDigest

/** Run before/after an in-place release upgrade on each phone; no Activity, migration or writes. */
class AppStorageUpgradeFingerprintTest {
    @Test
    fun readOnlyAppStorageFingerprint() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val root = context.filesDir
        val files = (listOf("saved-teams", "battle-session").flatMap { name ->
            root.resolve(name).takeIf { it.isDirectory }?.walkTopDown()?.filter { it.isFile }?.toList().orEmpty()
        } + listOf("pending-own-team.json", "own-team-import-draft.json", "user-opponent-presets.json")
            .map(root::resolve).filter { it.isFile }).sortedBy { it.relativeTo(root).invariantSeparatorsPath }
        val aggregate = MessageDigest.getInstance("SHA-256")
        val rows = JSONArray()
        for ((index, file) in files.withIndex()) {
            val size = file.length()
            val modified = file.lastModified()
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count == -1) break
                    digest.update(buffer, 0, count)
                }
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
            // The aggregate covers names without exposing user-controlled filenames in stdout.
            aggregate.update(file.relativeTo(root).invariantSeparatorsPath.toByteArray(Charsets.UTF_8))
            aggregate.update(0.toByte())
            aggregate.update(hash.toByteArray(Charsets.US_ASCII))
            rows.put(JSONObject().put("index", index).put("bytes", size).put("sha256", hash))
            assertEquals("Storage changed during fingerprint; retry while app is idle", size, file.length())
            assertEquals("Storage changed during fingerprint; retry while app is idle", modified, file.lastModified())
        }
        val report = JSONObject().put("readOnly", true).put("fileCount", files.size).put("files", rows)
            .put("aggregateSha256", aggregate.digest().joinToString("") { "%02x".format(it.toInt() and 255) })
        instrumentation.sendStatus(0, Bundle().apply { putString("appStorageFingerprint", report.toString()) })
    }
}
