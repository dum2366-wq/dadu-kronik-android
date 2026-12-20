package com.example.dadukronik.engine

import android.content.Context
import com.example.dadukronik.model.AiMode
import com.example.dadukronik.model.AiSettings
import com.example.dadukronik.model.CharacterClass
import com.example.dadukronik.model.GamePhase
import com.example.dadukronik.model.GameState
import com.example.dadukronik.model.StatusEffect
import com.example.dadukronik.model.StatusType
import org.json.JSONArray
import org.json.JSONObject

object RunPersistence {
    private const val PREFS_NAME = "dadu_kronik_prefs"
    private const val KEY_GAME_STATE = "saved_game_state_v1"
    private const val KEY_AI_SETTINGS = "saved_ai_settings_v1"

    fun toJson(state: GameState): String {
        val obj = JSONObject()
        obj.put("characterClass", state.characterClass.id)
        obj.put("currentNodeId", state.currentNodeId)
        obj.put("visitedNodeIds", JSONArray(state.visitedNodeIds))
        obj.put("hp", state.hp)
        obj.put("maxHp", state.maxHp)
        obj.put("focus", state.focus)
        obj.put("maxFocus", state.maxFocus)
        obj.put("gold", state.gold)
        obj.put("inventory", JSONArray(state.inventory))
        obj.put("playerStatuses", statusesToJson(state.playerStatuses))
        obj.put("enemyName", state.enemyName ?: JSONObject.NULL)
        obj.put("enemyHp", state.enemyHp)
        obj.put("enemyMaxHp", state.enemyMaxHp)
        obj.put("enemyStatuses", statusesToJson(state.enemyStatuses))
        obj.put("enemyTurnCount", state.enemyTurnCount)
        obj.put("isFirstCombatAction", state.isFirstCombatAction)
        obj.put("bossPhaseTwo", state.bossPhaseTwo)
        obj.put("permanentDamageBuff", state.permanentDamageBuff)
        obj.put("nextNodeDcReduction", state.nextNodeDcReduction)
        obj.put("freeActionsRemaining", state.freeActionsRemaining)
        obj.put("freeActionsMax", state.freeActionsMax)
        obj.put("memoryBullets", JSONArray(state.memoryBullets))
        obj.put("lastNarrative", state.lastNarrative)
        obj.put("phase", state.phase.name)
        obj.put("turnsTaken", state.turnsTaken)
        obj.put("critsRolled", state.critsRolled)
        return obj.toString()
    }

    fun fromJson(json: String): GameState? {
        return try {
            val obj = JSONObject(json)
            val visited = jsonArrayToList(obj.optJSONArray("visitedNodeIds"))
            val inv = jsonArrayToList(obj.optJSONArray("inventory"))
            val memories = jsonArrayToList(obj.optJSONArray("memoryBullets"))
            val enemyName = if (obj.isNull("enemyName")) null else obj.optString("enemyName").takeIf { it.isNotBlank() }

            GameState(
                characterClass = CharacterClass.fromId(obj.optString("characterClass")),
                currentNodeId = obj.getString("currentNodeId"),
                visitedNodeIds = visited,
                hp = obj.getInt("hp"),
                maxHp = obj.getInt("maxHp"),
                focus = obj.getInt("focus"),
                maxFocus = obj.optInt("maxFocus", 3),
                gold = obj.getInt("gold"),
                inventory = inv,
                playerStatuses = jsonToStatuses(obj.optJSONArray("playerStatuses")),
                enemyName = enemyName,
                enemyHp = obj.optInt("enemyHp", 0),
                enemyMaxHp = obj.optInt("enemyMaxHp", 0),
                enemyStatuses = jsonToStatuses(obj.optJSONArray("enemyStatuses")),
                enemyTurnCount = obj.optInt("enemyTurnCount", 0),
                isFirstCombatAction = obj.optBoolean("isFirstCombatAction", true),
                bossPhaseTwo = obj.optBoolean("bossPhaseTwo", false),
                permanentDamageBuff = obj.optInt("permanentDamageBuff", 0),
                nextNodeDcReduction = obj.optInt("nextNodeDcReduction", 0),
                freeActionsRemaining = obj.optInt("freeActionsRemaining", 5),
                freeActionsMax = obj.optInt("freeActionsMax", 5),
                memoryBullets = memories,
                lastNarrative = obj.optString("lastNarrative", ""),
                lastOutcome = null,
                phase = GamePhase.valueOf(obj.optString("phase", GamePhase.ACTIVE.name)),
                turnsTaken = obj.optInt("turnsTaken", 0),
                critsRolled = obj.optInt("critsRolled", 0)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveGame(context: Context, state: GameState) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_GAME_STATE, toJson(state))
            .apply()
    }

    fun loadGame(context: Context): GameState? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_GAME_STATE, null) ?: return null
        return fromJson(raw)
    }

    fun clearGame(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_GAME_STATE)
            .apply()
    }

    fun saveSettings(context: Context, settings: AiSettings) {
        val obj = JSONObject().apply {
            put("mode", settings.mode.id)
            put("geminiApiKey", settings.geminiApiKey)
            put("geminiModel", settings.geminiModel)
            put("proxyUrl", settings.proxyUrl)
            put("proxyBearerToken", settings.proxyBearerToken)
            put("useAiNarrator", settings.useAiNarrator)
            put("freeActionQuota", settings.freeActionQuota)
            put("muted", settings.muted)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_AI_SETTINGS, obj.toString())
            .apply()
    }

    fun loadSettings(context: Context): AiSettings {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_AI_SETTINGS, null) ?: return AiSettings()
        return try {
            val obj = JSONObject(raw)
            AiSettings(
                mode = AiMode.fromId(obj.optString("mode", AiMode.OFFLINE.id)),
                geminiApiKey = obj.optString("geminiApiKey", ""),
                geminiModel = obj.optString("geminiModel", "gemini-2.5-flash").ifBlank { "gemini-2.5-flash" },
                proxyUrl = obj.optString("proxyUrl", ""),
                proxyBearerToken = obj.optString("proxyBearerToken", ""),
                useAiNarrator = obj.optBoolean("useAiNarrator", false),
                freeActionQuota = obj.optInt("freeActionQuota", 5).coerceIn(1, 20),
                muted = obj.optBoolean("muted", false)
            )
        } catch (_: Exception) {
            AiSettings()
        }
    }

    private fun statusesToJson(list: List<StatusEffect>): JSONArray {
        val arr = JSONArray()
        for (s in list) {
            arr.put(JSONObject().apply {
                put("type", s.type.name)
                put("turns", s.turnsRemaining)
            })
        }
        return arr
    }

    private fun jsonToStatuses(arr: JSONArray?): List<StatusEffect> {
        if (arr == null) return emptyList()
        val list = mutableListOf<StatusEffect>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val type = StatusType.fromCode(obj.optString("type")) ?: continue
            list.add(StatusEffect(type, obj.optInt("turns", 1)))
        }
        return list
    }

    private fun jsonArrayToList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            list.add(arr.optString(i))
        }
        return list
    }
}
