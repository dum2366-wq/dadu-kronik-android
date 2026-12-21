package com.example.dadukronik

import com.example.dadukronik.engine.ContentRepository
import com.example.dadukronik.engine.DiceRoller
import com.example.dadukronik.engine.RuleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class LevelingAndSkillTest {

    private lateinit var repo: ContentRepository

    @Before
    fun setup() {
        val dir = File("src/main/assets").takeIf { it.exists() } ?: File("app/src/main/assets")
        repo = ContentRepository.fromDirectory(dir)
    }

    @Test
    fun xpCurve_levelsFrom1To8_unlocksSkillsAndSpecialization() {
        val engine = RuleEngine(repo, DiceRoller { 18 })
        var state = engine.startNewGame("pejuang")
        assertEquals(1, state.level)
        assertEquals(1, engine.getUnlockedSkills(state).size)

        // Grant enough XP to reach Lv 8 (tuned xpCurve max = 640)
        state = engine.grantXp(state, 700)
        assertEquals(8, state.level)
        assertTrue(state.passiveUpgraded)
        assertEquals(4, engine.getUnlockedSkills(state).size)
        assertTrue(state.pendingLevelUps.containsAll(listOf(2, 5, 6)))

        // Pick Lv 5 specialization
        val spec = repo.getSpecializationsForRole("pejuang").first()
        state = engine.applyLevelChoice(state, 5, spec.id)
        assertEquals(spec.id, state.specializationId)
        assertFalse(state.pendingLevelUps.contains(5))

        // Cast Lv 8 Ultimate once per combat
        val ult = engine.getUnlockedSkills(state).first { it.isUltimate }
        assertNotNull(ult)
        state = state.copy(currentNodeId = "ch1_n2a_bandit", enemyName = "Bandit", enemyHp = 30, enemyMaxHp = 30, focus = 3)
        val afterUlt = engine.executeSkill(state, ult)
        assertTrue(afterUlt.ultimateUsedThisFight)
        val blocked = engine.executeSkill(afterUlt, ult)
        assertTrue(blocked.lastNarrative.contains("1x", ignoreCase = true))
    }
}
