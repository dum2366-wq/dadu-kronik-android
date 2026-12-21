package com.example.dadukronik

import com.example.dadukronik.engine.RunPersistence
import com.example.dadukronik.model.ActiveCompanion
import com.example.dadukronik.model.GalleryProgress
import com.example.dadukronik.model.GamePhase
import com.example.dadukronik.model.GameState
import com.example.dadukronik.model.RunHistoryEntry
import com.example.dadukronik.model.StatType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class RunPersistenceTest {

    @Test
    fun v2StateAndGallery_roundTripPreservesAllFields() {
        val original = GameState(
            saveVersion = 2,
            roleId = "bayangan",
            currentNodeId = "ch3_n4_kapten",
            visitedNodeIds = listOf("ch1_n1_gerbang", "ch2_n1_dermaga", "ch3_n4_kapten"),
            hp = 12, maxHp = 18, focus = 3, maxFocus = 4, gold = 30,
            level = 5, xp = 220, specializationId = "spec_bayangan_racun",
            bonusStats = mapOf(StatType.KLC to 1),
            inventory = listOf("eliksir_murni"),
            relics = listOf("relik_pecahan_mahkota"),
            companions = listOf(ActiveCompanion("mira", loyalty = 4, assistCooldownLeft = 1)),
            worldFlags = setOf("pact_roh_sumur", "bab2_diam_diam"),
            factionScores = mapOf("faksi_rawa" to 3, "skor_cahaya" to 2),
            dailySeed = "20261221",
            phase = GamePhase.ACTIVE,
            score = 420
        )
        val restored = RunPersistence.fromJson(RunPersistence.toJson(original))
        assertNotNull(restored)
        assertEquals(2, restored!!.saveVersion)
        assertEquals("bayangan", restored.roleId)
        assertEquals(5, restored.level)
        assertEquals("spec_bayangan_racun", restored.specializationId)
        assertEquals(listOf("relik_pecahan_mahkota"), restored.relics)
        assertEquals(4, restored.companions.first().loyalty)
        assertEquals("20261221", restored.dailySeed)

        val gal = GalleryProgress(
            unlockedEndings = setOf("end_fajar_tanpa_mahkota"),
            roleWins = mapOf("bayangan" to 1),
            discoveredRelics = setOf("relik_pecahan_mahkota"),
            dailyBestDate = "20261221",
            dailyBestScore = 420,
            history = listOf(RunHistoryEntry(1000L, "bayangan", "end_fajar_tanpa_mahkota", "Fajar Tanpa Mahkota", 8, 420, true, true))
        )
        val galRestored = RunPersistence.galleryFromJson(RunPersistence.galleryToJson(gal))
        assertEquals(gal.unlockedEndings, galRestored.unlockedEndings)
        assertEquals(gal.dailyBestScore, galRestored.dailyBestScore)
        assertEquals(1, galRestored.history.size)
    }

    @Test
    fun v1LegacySave_migratesSafelyToV2() {
        val v1Json = """
            {
              "characterClass": "PEMBURU",
              "currentNodeId": "node_2a_bandit",
              "visitedNodeIds": ["node_1_gerbang", "node_2a_bandit"],
              "hp": 11, "maxHp": 13, "focus": 2, "gold": 15,
              "inventory": ["bubuk_asap"], "phase": "ACTIVE"
            }
        """.trimIndent()
        val migrated = RunPersistence.fromJson(v1Json)
        assertNotNull(migrated)
        assertEquals(2, migrated!!.saveVersion)
        assertEquals("pemburu", migrated.roleId)
        assertEquals("ch1_n2a_bandit", migrated.currentNodeId)
        assertEquals(listOf("ch1_n1_gerbang", "ch1_n2a_bandit"), migrated.visitedNodeIds)
    }
}
