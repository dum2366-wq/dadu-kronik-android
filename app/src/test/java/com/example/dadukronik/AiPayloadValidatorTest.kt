package com.example.dadukronik

import com.example.dadukronik.engine.AiPayloadValidator
import com.example.dadukronik.model.StatType
import com.example.dadukronik.model.StatusType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiPayloadValidatorTest {

    @Test
    fun clampsExtremeDamageAndOutOfRangeDc() {
        val raw = """
            ```json
            {
              "allowed": true,
              "stat": "TNG",
              "dc": 99,
              "on_success": {
                "damage_enemy": 9999,
                "heal_player": 50,
                "add_enemy_status": "TERBAKAR",
                "add_player_status": "UNKNOWN_STATUS",
                "gold_delta": 500
              },
              "on_fail": {
                "damage_player": 42,
                "add_player_status": "LEMAH"
              },
              "intent_tag": "super_blast",
              "short_reason": "Menghantam sekuat tenaga."
            }
            ```
        """.trimIndent()

        val plan = AiPayloadValidator.validateAndClamp(raw, isBossNode = true)
        assertNotNull(plan)
        assertTrue(plan!!.allowed)
        assertEquals(StatType.TNG, plan.stat)
        assertEquals(18, plan.dc)
        assertEquals(5, plan.damageEnemy) // clamped to boss max 5
        assertEquals(4, plan.healPlayer)
        assertEquals(15, plan.goldDelta)
        assertEquals(6, plan.damagePlayerOnFail)
        assertEquals(StatusType.TERBAKAR, plan.addEnemyStatus)
        assertNull(plan.addPlayerStatusOnSuccess)
        assertEquals(StatusType.LEMAH, plan.addPlayerStatusOnFail)
    }

    @Test
    fun handlesAllowedFalseCleanly() {
        val raw = """{"allowed":false,"short_reason":"Raksasa terlalu besar untuk diledakkan dengan satu jentikan."}"""
        val plan = AiPayloadValidator.validateAndClamp(raw, isBossNode = true)
        assertNotNull(plan)
        assertFalse(plan!!.allowed)
        assertTrue(plan.rejectionMessage!!.contains("terlalu besar"))
    }

    @Test
    fun returnsNullOnMalformedOrEmptyJson() {
        assertNull(AiPayloadValidator.validateAndClamp("", isBossNode = false))
        assertNull(AiPayloadValidator.validateAndClamp("ini bukan json", isBossNode = false))
        assertNull(AiPayloadValidator.validateAndClamp("{broken json", isBossNode = false))
    }
}
