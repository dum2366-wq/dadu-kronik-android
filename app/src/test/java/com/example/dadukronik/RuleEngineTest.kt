package com.example.dadukronik

import com.example.dadukronik.engine.ContentRepository
import com.example.dadukronik.engine.DiceRoller
import com.example.dadukronik.engine.RuleEngine
import com.example.dadukronik.model.GamePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class RuleEngineTest {

    private lateinit var repo: ContentRepository

    @Before
    fun setup() {
        val dir = File("src/main/assets").takeIf { it.exists() } ?: File("app/src/main/assets")
        repo = ContentRepository.fromDirectory(dir)
    }

    private fun fixedDice(vararg values: Int): DiceRoller {
        var idx = 0
        return DiceRoller { values[idx++.coerceAtMost(values.lastIndex)] }
    }

    @Test
    fun nat20_givesCritSuccessFocusAndGold() {
        val engine = RuleEngine(repo, fixedDice(20))
        val start = engine.startNewGame("pejuang").copy(focus = 1, gold = 10)
        val after = engine.executeAction(start, engine.getCurrentNode(start).actions[0])
        assertTrue(after.lastOutcome!!.isCritSuccess)
        assertEquals(2, after.focus)
        assertEquals(16, after.gold)
    }

    @Test
    fun nat1_pausesForReroll_andCendekiaGetsPlusOneOnReroll() {
        val engine = RuleEngine(repo, fixedDice(1, 5))
        val start = engine.startNewGame("cendekia")
        val action = engine.getCurrentNode(start).actions[1] // CRD DC 10
        val paused = engine.executeAction(start, action)
        assertTrue(paused.lastOutcome!!.isCritFail)
        assertTrue(paused.canReroll)

        val rerolled = engine.rerollWithFocus(paused)
        assertEquals(2, rerolled.focus)
        assertTrue(rerolled.lastOutcome!!.isSuccess)
    }

    @Test
    fun pejuangPassiveMitigatesDamage_andPemburuBonusOnFirstCombatAction() {
        val pejEngine = RuleEngine(repo, fixedDice(2))
        val pejState = pejEngine.startNewGame("pejuang").copy(
            currentNodeId = "ch1_n2a_bandit", enemyName = "Bandit", enemyHp = 12, enemyMaxHp = 12, focus = 0
        )
        // Action 0 fail damage = 3, Pejuang mitigates 1 -> 16 HP
        assertEquals(16, pejEngine.executeAction(pejState, pejEngine.getCurrentNode(pejState).actions[0]).hp)

        val pemEngine = RuleEngine(repo, fixedDice(10))
        val pemState = pemEngine.startNewGame("pemburu").copy(
            currentNodeId = "ch1_n2a_bandit", enemyName = "Bandit", enemyHp = 12, enemyMaxHp = 12, isFirstCombatAction = true
        )
        assertEquals(1, pemEngine.getSituationalBonus(pemState))
    }

    @Test
    fun defeat_whenHpZero_setsEndingResult() {
        val engine = RuleEngine(repo, fixedDice(1))
        val state = engine.startNewGame("cendekia").copy(
            currentNodeId = "ch4_boss_bara", enemyName = "Raksasa", enemyHp = 34, enemyMaxHp = 34, hp = 2, focus = 0
        )
        val after = engine.executeAction(state, engine.getCurrentNode(state).actions[0])
        assertEquals(0, after.hp)
        assertEquals(GamePhase.DEFEAT, after.phase)
        assertTrue(after.endingResult != null)
    }
}
