package com.crazylei12.pokemonchampionsassistant

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OwnTeamLanguageTest {
    private val names = JSONArray(File("../../src/data/localization/zh-Hans.json").readText())
    private val japanese = JSONObject(File("src/main/assets/own-ja.json").readText())
    private val catalog = OwnTeamEntityCatalog(names, japanese)

    @Test fun formSuffixBeatsShortBaseNameWhenOneGlyphIsWrong() {
        assertEquals("species.squawkabillyyellow", catalog.resolve("怒鹦哥-黃羽毛", "species")?.canonicalId)
        assertEquals("species.tatsugiricurlymega", catalog.resolve("3超级米立龙-上引姿势", "species")?.canonicalId)
    }

    @Test fun mixedNamesKeepCanonicalIdsAndChineseLabels() {
        for ((text, expected) in mapOf(
            "Ｓｎｅａｓｌｅｒ" to "大狃拉",
            "ハッサム" to "巨钳螳螂",
            "ﾊｯｻﾑ" to "巨钳螳螂",
            "Sini stcha" to "来悲粗茶",
        )) {
            assertEquals(expected, catalog.resolve(text, "species")?.displayName)
        }
        assertNull(catalog.resolve("ハッサム", "item")?.takeIf { it.confidence == 1.0 })
        assertNull(catalog.resolve("", "species"))
    }

    @Test fun everyJapaneseAliasRoundTripsWithoutCrossingFields() {
        assertEquals(1194, japanese.length())
        for (id in japanese.keys()) {
            val raw = japanese.getString(id)
            val result = catalog.resolve(raw, id.substringBefore('.'))
            assertEquals(raw, id, result?.canonicalId)
            assertEquals(raw, 1.0, result?.confidence ?: 0.0, 0.0)
        }
    }

    @Test fun everyOfficialEnglishNameResolvesInItsOwnField() {
        for (i in 0 until names.length()) {
            val row = names.getJSONObject(i)
            val type = row.getString("entityType")
            if (type !in setOf("species", "move", "ability", "item")) continue
            val raw = row.getString("englishName")
            assertEquals(raw, row.getString("canonicalId"), catalog.resolve(raw, type)?.canonicalId)
        }
    }
}
