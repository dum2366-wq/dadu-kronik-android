package com.example.dadukronik.engine

import com.example.dadukronik.model.FreeActionPlan
import com.example.dadukronik.model.StatType
import com.example.dadukronik.model.StatusType
import org.json.JSONObject

object AiPayloadValidator {
    const val MIN_DC = 8
    const val MAX_DC = 18
    const val MAX_DAMAGE_NORMAL = 6
    const val MAX_DAMAGE_BOSS = 5
    const val MAX_HEAL = 4
    const val MAX_PLAYER_DAMAGE = 6
    const val MIN_GOLD_DELTA = -10
    const val MAX_GOLD_DELTA = 15

    fun validateAndClamp(rawJson: String, isBossNode: Boolean, playerLevel: Int = 1): FreeActionPlan? {
        val cleaned = extractJsonObject(rawJson) ?: return null
        return try {
            val obj = JSONObject(cleaned)
            val allowed = obj.optBoolean("allowed", false)
            val shortReason = obj.optString("short_reason", "").trim().take(120)
                .ifEmpty { "Aksi tidak dapat dijalankan dalam hukum dunia ini." }

            if (!allowed) {
                return FreeActionPlan(
                    allowed = false,
                    stat = StatType.CRD,
                    dc = 12,
                    damageEnemy = 0,
                    healPlayer = 0,
                    damagePlayerOnFail = 0,
                    addEnemyStatus = null,
                    addPlayerStatusOnSuccess = null,
                    addPlayerStatusOnFail = null,
                    goldDelta = 0,
                    intentTag = obj.optString("intent_tag", "rejected").take(32),
                    shortReason = shortReason,
                    usedAi = true,
                    rejectionMessage = shortReason
                )
            }

            val stat = StatType.fromCode(obj.optString("stat", "CRD")) ?: StatType.CRD
            val dc = obj.optInt("dc", 12).coerceIn(MIN_DC, MAX_DC)
            val onSuccess = obj.optJSONObject("on_success") ?: JSONObject()
            val onFail = obj.optJSONObject("on_fail") ?: JSONObject()

            val levelBonus = ((playerLevel - 1) / 3).coerceIn(0, 2)
            val maxDmg = if (isBossNode) MAX_DAMAGE_BOSS + levelBonus else MAX_DAMAGE_NORMAL + levelBonus
            val dmgEnemy = onSuccess.optInt("damage_enemy", 0).coerceIn(0, maxDmg)
            val healPlayer = onSuccess.optInt("heal_player", 0).coerceIn(0, MAX_HEAL + levelBonus)
            val goldDelta = onSuccess.optInt("gold_delta", 0).coerceIn(MIN_GOLD_DELTA, MAX_GOLD_DELTA)
            val addEnemyStatus = StatusType.fromCode(onSuccess.optString("add_enemy_status", "NONE"))
            val addPlayerStatusSuccess = StatusType.fromCode(onSuccess.optString("add_player_status", "NONE"))
            val dmgPlayerFail = onFail.optInt("damage_player", 2).coerceIn(0, MAX_PLAYER_DAMAGE)
            val addPlayerStatusFail = StatusType.fromCode(onFail.optString("add_player_status", "NONE"))

            val intentTag = obj.optString("intent_tag", "free_action")
                .lowercase()
                .replace(Regex("[^a-z0-9_]"), "_")
                .take(32)
                .ifEmpty { "free_action" }

            FreeActionPlan(
                allowed = true,
                stat = stat,
                dc = dc,
                damageEnemy = dmgEnemy,
                healPlayer = healPlayer,
                damagePlayerOnFail = dmgPlayerFail,
                addEnemyStatus = addEnemyStatus,
                addPlayerStatusOnSuccess = addPlayerStatusSuccess,
                addPlayerStatusOnFail = addPlayerStatusFail,
                goldDelta = goldDelta,
                intentTag = intentTag,
                shortReason = shortReason,
                usedAi = true
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun extractJsonObject(raw: String): String? {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start == -1 || end <= start) return null
        return trimmed.substring(start, end + 1)
    }
}
