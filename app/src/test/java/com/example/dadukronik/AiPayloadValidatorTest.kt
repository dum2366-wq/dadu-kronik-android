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
    fun clampsExtremeDamageAndWhitelistsV2Statuses() {
        val raw = """
            ```json
            {
              "allowed": true,
              "stat": "TNG",
              "dc": 99,
              "on_success": {
                "damage_enemy": 9999,
                "heal_player": 50,
                "add_enemy_status": "RACUN",
                "add_player_status": "TERLINDUNGI",
                "gold_delta": 500
              },
              "on_fail": {
                "damage_player": 42,
                "add_player_status": "RETAK"
              },
              "intent_tag": "super_blast",
              "short_reason": "Menghantam sekuat tenaga."
            }
            ```
        """.trimIndent()

        val plan = AiPayloadValidator.validateAndClamp(raw, isBossNode = true, playerLevel = 1)
        assertNotNull(plan)
        assertTrue(plan!!.allowed)
        assertEquals(StatType.TNG, plan.stat)
        assertEquals(18, plan.dc)
        assertEquals(5, plan.damageEnemy)
        assertEquals(4, plan.healPlayer)
        assertEquals(15, plan.goldDelta)
        assertEquals(6, plan.damagePlayerOnFail)
        assertEquals(StatusType.RACUN, plan.addEnemyStatus)
        assertEquals(StatusType.TERLINDUNGI, plan.addPlayerStatusOnSuccess)
        assertEquals(StatusType.RETAK, plan.addPlayerStatusOnFail)
    }

    @Test
    fun handlesAllowedFalseAndMalformedJson() {
        val rej = AiPayloadValidator.validateAndClamp("""{"allowed":false,"short_reason":"Mustahil dilakukan."}""", true)
        assertNotNull(rej)
        assertFalse(rej!!.allowed)
        assertNull(AiPayloadValidator.validateAndClamp("bukan json", false))
    }
}
