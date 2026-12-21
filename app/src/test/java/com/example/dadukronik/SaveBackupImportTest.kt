package com.example.dadukronik

import com.example.dadukronik.engine.RunPersistence
import com.example.dadukronik.engine.SaveBackupManager
import com.example.dadukronik.model.AiSettings
import com.example.dadukronik.model.GalleryProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SaveBackupImportTest {

    @Test
    fun exportAndImport_roundTripsProgressAndNeverExportsSecrets() {
        val gallery = GalleryProgress(
            unlockedEndings = setOf("end_raja_bara", "end_penjaga_cahaya"),
            totalCrits = 18,
            highestOathCount = 3,
            bossRushClears = 1,
            bestiaryWins = mapOf("ch4_boss_bara" to 2)
        )
        val settings = AiSettings(
            geminiApiKey = "SECRET_API_KEY_NEVER_EXPORT",
            proxyBearerToken = "SECRET_BEARER_TOKEN",
            selectedDiceSkin = "bara_kawah",
            selectedFrameTheme = "perunggu_retak",
            largeText = true,
            pacingId = "santai"
        )

        val json = SaveBackupManager.exportJson(gallery, settings)
        assertFalse(json.contains("SECRET_API_KEY_NEVER_EXPORT"))
        assertFalse(json.contains("SECRET_BEARER_TOKEN"))

        val imported = SaveBackupManager.importJson(json)
        assertNotNull(imported)
        assertEquals(gallery.unlockedEndings, imported!!.gallery.unlockedEndings)
        assertEquals(18, imported.gallery.totalCrits)
        assertEquals(3, imported.gallery.highestOathCount)
        assertEquals("bara_kawah", imported.selectedDiceSkin)
        assertEquals(true, imported.largeText)
        assertEquals("santai", imported.pacingId)
    }

    @Test
    fun invalidBackupJson_isRejectedCleanly() {
        assertNull(SaveBackupManager.importJson("{broken"))
        assertNull(SaveBackupManager.importJson("""{"app":"OtherApp","backupVersion":1}"""))
    }

    @Test
    fun v2Save_migratesToV3() {
        val v2Json = """
            {
              "saveVersion": 2,
              "roleId": "cendekia",
              "currentNodeId": "ch2_n3_monster",
              "visitedNodeIds": ["ch1_n1_gerbang", "ch2_n3_monster"],
              "hp": 14, "maxHp": 18, "focus": 2, "gold": 12, "level": 4, "phase": "ACTIVE"
            }
        """.trimIndent()
        val migrated = RunPersistence.fromJson(v2Json)
        assertNotNull(migrated)
        assertEquals(3, migrated!!.saveVersion)
        assertEquals("cendekia", migrated.roleId)
        assertEquals(4, migrated.level)
    }
}
