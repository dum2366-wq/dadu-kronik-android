package com.example.dadukronik

import com.example.dadukronik.engine.RunPersistence
import com.example.dadukronik.model.CharacterClass
import com.example.dadukronik.model.GamePhase
import com.example.dadukronik.model.GameState
import com.example.dadukronik.model.StatusEffect
import com.example.dadukronik.model.StatusType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class RunPersistenceTest {

    @Test
    fun gameStateJsonRoundTrip_preservesAllFields() {
        val original = GameState(
            characterClass = CharacterClass.PEMBURU,
            currentNodeId = "node_4a_makam",
            visitedNodeIds = listOf("node_1_gerbang", "node_2a_bandit", "node_3_kemah", "node_4a_makam"),
            hp = 9,
            maxHp = 13,
            focus = 2,
            gold = 24,
            inventory = listOf("bubuk_asap", "bom_bara"),
            playerStatuses = listOf(StatusEffect(StatusType.BENTENG, 2)),
            enemyName = "Penjaga Makam",
            enemyHp = 11,
            enemyMaxHp = 15,
            enemyStatuses = listOf(StatusEffect(StatusType.TERBAKAR, 1)),
            enemyTurnCount = 3,
            isFirstCombatAction = false,
            bossPhaseTwo = false,
            permanentDamageBuff = 2,
            nextNodeDcReduction = 1,
            freeActionsRemaining = 4,
            freeActionsMax = 5,
            memoryBullets = listOf("Masuk rimba", "Kalahkan Bandit"),
            lastNarrative = "Pertarungan sengit di depan makam.",
            phase = GamePhase.ACTIVE,
            turnsTaken = 6,
            critsRolled = 1
        )

        val json = RunPersistence.toJson(original)
        val restored = RunPersistence.fromJson(json)
        assertNotNull(restored)
        assertEquals(original.characterClass, restored!!.characterClass)
        assertEquals(original.currentNodeId, restored.currentNodeId)
        assertEquals(original.visitedNodeIds, restored.visitedNodeIds)
        assertEquals(original.hp, restored.hp)
        assertEquals(original.focus, restored.focus)
        assertEquals(original.gold, restored.gold)
        assertEquals(original.inventory, restored.inventory)
        assertEquals(original.playerStatuses, restored.playerStatuses)
        assertEquals(original.enemyHp, restored.enemyHp)
        assertEquals(original.enemyStatuses, restored.enemyStatuses)
        assertEquals(original.permanentDamageBuff, restored.permanentDamageBuff)
        assertEquals(original.memoryBullets, restored.memoryBullets)
        assertEquals(original.phase, restored.phase)
    }
}
