package com.example.dadukronik

import com.example.dadukronik.engine.ContentRepository
import com.example.dadukronik.engine.DiceRoller
import com.example.dadukronik.engine.RuleEngine
import com.example.dadukronik.model.ActiveCompanion
import com.example.dadukronik.model.GalleryProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class RoleAndCompanionTest {

    private lateinit var repo: ContentRepository

    @Before
    fun setup() {
        val dir = File("src/main/assets").takeIf { it.exists() } ?: File("app/src/main/assets")
        repo = ContentRepository.fromDirectory(dir)
    }

    @Test
    fun roles_unlockRulesAndQaModeWork() {
        val defaultUnlocked = repo.getUnlockedRoleIds(GalleryProgress(), qaUnlockAll = false)
        assertEquals(5, defaultUnlocked.size)
        assertFalse(defaultUnlocked.contains("bayangan"))
        assertFalse(defaultUnlocked.contains("pawang_bara"))
        assertFalse(defaultUnlocked.contains("pandai_besi"))

        val withProgress = repo.getUnlockedRoleIds(
            GalleryProgress(unlockedEndings = setOf("end_raja_bara"), totalEnemiesDefeated = 8, discoveredRelics = setOf("r1", "r2", "r3", "r4", "r5")),
            qaUnlockAll = false
        )
        assertEquals(8, withProgress.size)

        val qaUnlocked = repo.getUnlockedRoleIds(GalleryProgress(), qaUnlockAll = true)
        assertEquals(8, qaUnlocked.size)
    }

    @Test
    fun companion_assistCooldownAndChapter4Betrayal() {
        val engine = RuleEngine(repo, DiceRoller { 12 })
        var state = engine.startNewGame("ksatria_sumpah").copy(
            currentNodeId = "ch1_n2a_bandit",
            enemyName = "Bandit Rimba",
            enemyHp = 12,
            enemyMaxHp = 12,
            companions = listOf(ActiveCompanion("mira", loyalty = 3, assistCooldownLeft = 0))
        )

        val afterAssist = engine.executeCompanionAssist(state, "mira")
        assertTrue(afterAssist.enemyHp < 12)
        assertTrue(afterAssist.companions.first().assistCooldownLeft > 0)

        // Betrayal check in Chapter 4 with loyalty 0
        val betrayalState = state.copy(
            currentNodeId = "ch4_n2_kesetiaan",
            companions = listOf(ActiveCompanion("gatra", loyalty = 0))
        )
        val afterBetrayal = engine.executeAction(betrayalState, engine.getCurrentNode(betrayalState).actions[2])
        assertEquals("end_dikhianati_kawah", afterBetrayal.endingResult?.mainEnding?.id)
    }

    @Test
    fun crafting_appliesPandaiBesiAndBimaDiscount() {
        val engine = RuleEngine(repo, DiceRoller { 10 })
        val state = engine.startNewGame("pandai_besi").copy(
            gold = 10,
            inventory = listOf("perban_kasar", "ramuan_penyembuh"),
            companions = listOf(ActiveCompanion("bima", loyalty = 2))
        )
        // Base recipe cost 3 - Pandai Besi 2 - Bima 1 -> clamped min 1g
        val crafted = engine.craftRecipe(state, "resep_eliksir")
        assertEquals(9, crafted.gold)
        assertTrue(crafted.inventory.contains("eliksir_murni"))
    }
}
