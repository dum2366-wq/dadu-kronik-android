package com.example.dadukronik

import com.example.dadukronik.engine.ContentRepository
import com.example.dadukronik.engine.DiceRoller
import com.example.dadukronik.engine.RuleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class CurseOathAndBossRushTest {

    private lateinit var repo: ContentRepository

    @Before
    fun setup() {
        val dir = File("src/main/assets").takeIf { it.exists() } ?: File("app/src/main/assets")
        repo = ContentRepository.fromDirectory(dir)
    }

    @Test
    fun allFiveCursesApplyExpectedModifiersAndScoreMultiplier() {
        val engine = RuleEngine(repo, DiceRoller { 15 })
        val allCurses = repo.curses.map { it.id }.toSet()
        assertEquals(5, allCurses.size)

        val state = engine.startNewGame("pejuang", activeCurses = allCurses)
        assertEquals(2, state.maxFocus) // jiwa_rapuh
        assertEquals(11, engine.getEffectiveDc(state, 10)) // beban_takdir
        assertEquals(2.25, engine.getScoreMultiplier(state), 0.001) // +125%
        assertTrue(engine.getEffectiveShopPrice(state, 10) > 10) // pasar_serakah
        assertTrue(engine.getEffectiveCraftCost(state, 6) > 4) // pasar_serakah
    }

    @Test
    fun bossRushStartsAtLevel7WithSeparateFlagAndScaledHp() {
        val engine = RuleEngine(repo, DiceRoller { 15 })
        val rush = engine.startBossRush("ksatria_sumpah", setOf("gema_kelam"))
        assertTrue(rush.isBossRush)
        assertEquals(7, rush.level)
        assertEquals(2, rush.relics.size)
        assertEquals(1, rush.companions.size)
        assertTrue(rush.enemyMaxHp > repo.getNode(RuleEngine.BOSS_RUSH_SEQUENCE.first()).enemyMaxHp)
    }
}
