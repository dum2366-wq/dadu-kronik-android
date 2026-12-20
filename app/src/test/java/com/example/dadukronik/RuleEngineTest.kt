package com.example.dadukronik

import com.example.dadukronik.engine.DiceRoller
import com.example.dadukronik.engine.RuleEngine
import com.example.dadukronik.engine.ScenarioRepository
import com.example.dadukronik.model.CharacterClass
import com.example.dadukronik.model.GamePhase
import com.example.dadukronik.model.StatType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class RuleEngineTest {

    private lateinit var repository: ScenarioRepository

    @Before
    fun setup() {
        val file = File("src/main/assets/scenarios.json").takeIf { it.exists() }
            ?: File("app/src/main/assets/scenarios.json")
        repository = ScenarioRepository.fromJsonString(file.readText())
    }

    private fun fixedDice(vararg values: Int): DiceRoller {
        var idx = 0
        return DiceRoller {
            val v = values[idx.coerceAtMost(values.lastIndex)]
            idx += 1
            v
        }
    }

    @Test
    fun startNewGame_appliesClassDefaultsAndStartingItem() {
        val engine = RuleEngine(repository, fixedDice(10))
        val pejuang = engine.startNewGame(CharacterClass.PEJUANG)
        assertEquals(16, pejuang.hp)
        assertEquals(3, pejuang.focus)
        assertEquals(10, pejuang.gold)
        assertEquals(listOf("perban_kasar"), pejuang.inventory)

        val pemburu = engine.startNewGame(CharacterClass.PEMBURU)
        assertEquals(13, pemburu.hp)
        assertEquals(listOf("bubuk_asap"), pemburu.inventory)

        val cendekia = engine.startNewGame(CharacterClass.CENDEKIA)
        assertEquals(11, cendekia.hp)
        assertEquals(listOf("lentera_kuno"), cendekia.inventory)
    }

    @Test
    fun natural20_grantsCritSuccessAndBonusGoldAndFocus() {
        val engine = RuleEngine(repository, fixedDice(20))
        var state = engine.startNewGame(CharacterClass.PEJUANG)
        state = state.copy(focus = 1, gold = 10)
        val action = engine.getCurrentNode(state).actions.first()
        val after = engine.executeAction(state, action)
        assertTrue(after.lastOutcome!!.isCritSuccess)
        assertTrue(after.lastOutcome!!.isSuccess)
        assertEquals(2, after.focus) // +1 focus from crit
        assertEquals(16, after.gold) // +3 from action +3 from crit
    }

    @Test
    fun natural1_holdsForRerollWhenFocusAvailable_thenRerollsWithCendekiaBonus() {
        // Cendekia gets +1 situational bonus on reroll. CRD +3, Lentera Kuno +1 = +4.
        // Action 2 (jalur_jembatan) DC 10. Reroll raw 5 + 4 + 1 = 10 -> SUCCESS!
        val engine = RuleEngine(repository, fixedDice(1, 5))
        val start = engine.startNewGame(CharacterClass.CENDEKIA)
        val action = engine.getCurrentNode(start).actions[1]

        val paused = engine.executeAction(start, action)
        assertTrue(paused.lastOutcome!!.isCritFail)
        assertTrue(paused.canReroll)
        assertEquals(3, paused.focus)

        val rerolled = engine.rerollWithFocus(paused)
        assertEquals(2, rerolled.focus)
        assertTrue(rerolled.lastOutcome!!.isReroll)
        assertTrue(rerolled.lastOutcome!!.isSuccess)
        assertEquals("node_2b_jembatan", rerolled.currentNodeId)
    }

    @Test
    fun pejuangPassive_mitigatesCombatFailDamage() {
        val engine = RuleEngine(repository, fixedDice(2))
        var state = engine.startNewGame(CharacterClass.PEJUANG)
        state = state.copy(
            currentNodeId = "node_2a_bandit",
            enemyName = "Bandit Rimba",
            enemyHp = 12,
            enemyMaxHp = 12,
            focus = 0
        )
        // Action 0 fail damage = 3; Pejuang mitigates 1 -> loses 2 HP
        val after = engine.executeAction(state, engine.getCurrentNode(state).actions[0])
        assertEquals(14, after.hp)
    }

    @Test
    fun pemburuPassive_addsPlusOneOnFirstCombatAction() {
        val engine = RuleEngine(repository, fixedDice(15))
        var state = engine.startNewGame(CharacterClass.PEMBURU)
        state = state.copy(
            currentNodeId = "node_2a_bandit",
            enemyName = "Bandit Rimba",
            enemyHp = 12,
            enemyMaxHp = 12,
            isFirstCombatAction = true
        )
        val sitBonus = engine.getSituationalBonus(state)
        assertEquals(1, sitBonus)
    }

    @Test
    fun inventory_respectsMaxThreeSlotsAndMerchantPurchase() {
        val engine = RuleEngine(repository, fixedDice(10))
        var state = engine.startNewGame(CharacterClass.PEJUANG).copy(gold = 50)
        state = engine.buyItem(state, "ramuan_penyembuh")
        state = engine.buyItem(state, "bom_bara")
        assertEquals(3, state.inventory.size)
        val blocked = engine.buyItem(state, "jimat_besi")
        assertEquals(3, blocked.inventory.size)
        assertTrue(blocked.lastNarrative.contains("penuh", ignoreCase = true))
    }

    @Test
    fun fullBranch_sixNodesToBossVictoryAndPhaseTwo() {
        val engine = RuleEngine(repository, fixedDice(20))
        var state = engine.startNewGame(CharacterClass.PEJUANG)
        // Node 1 -> 2A
        state = engine.executeAction(state, engine.getCurrentNode(state).actions[0])
        assertEquals("node_2a_bandit", state.currentNodeId)

        // Defeat Bandit (12 HP) with Nat 20s (5+2=7 dmg each)
        state = engine.executeAction(state, engine.getCurrentNode(state).actions[0])
        state = engine.executeAction(state, engine.getCurrentNode(state).actions[0])
        assertEquals("node_3_kemah", state.currentNodeId)

        // Camp -> Node 4A
        state = engine.executeAction(state, engine.getCurrentNode(state).actions[0])
        assertEquals("node_4a_makam", state.currentNodeId)

        // Defeat Penjaga Makam (15 HP) -> Node 5 Altar
        state = engine.executeAction(state, engine.getCurrentNode(state).actions[0])
        state = engine.executeAction(state, engine.getCurrentNode(state).actions[0])
        assertEquals("node_5_altar", state.currentNodeId)

        // Altar blood sacrifice (+2 permanent damage) -> Node 6 Boss
        state = engine.executeAction(state, engine.getCurrentNode(state).actions[0])
        assertEquals("node_6_bos", state.currentNodeId)
        assertEquals(2, state.permanentDamageBuff)

        // Hit boss (24 HP). Nat 20 + 6 base + 2 buff + 2 crit = 10 dmg -> 14 HP left, then 4 HP (Phase 2!)
        state = engine.executeAction(state, engine.getCurrentNode(state).actions[0])
        state = engine.executeAction(state, engine.getCurrentNode(state).actions[0])
        assertTrue(state.bossPhaseTwo)

        // Finishing blow -> Victory!
        state = engine.executeAction(state, engine.getCurrentNode(state).actions[0])
        assertEquals(GamePhase.VICTORY, state.phase)
    }

    @Test
    fun defeat_whenHpReachesZero() {
        val engine = RuleEngine(repository, fixedDice(1))
        var state = engine.startNewGame(CharacterClass.CENDEKIA).copy(
            currentNodeId = "node_6_bos",
            enemyName = "Raksasa Abu",
            enemyHp = 24,
            enemyMaxHp = 24,
            hp = 2,
            focus = 0
        )
        val after = engine.executeAction(state, engine.getCurrentNode(state).actions[0])
        assertEquals(0, after.hp)
        assertEquals(GamePhase.DEFEAT, after.phase)
        assertFalse(after.canReroll)
        assertEquals(StatType.CRD, StatType.fromCode("crd"))
    }
}
