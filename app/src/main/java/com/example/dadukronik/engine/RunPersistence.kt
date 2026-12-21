package com.example.dadukronik.engine

import android.content.Context
import com.example.dadukronik.model.ActiveCompanion
import com.example.dadukronik.model.AiMode
import com.example.dadukronik.model.AiSettings
import com.example.dadukronik.model.GalleryProgress
import com.example.dadukronik.model.GamePhase
import com.example.dadukronik.model.GameState
import com.example.dadukronik.model.RunHistoryEntry
import com.example.dadukronik.model.StatType
import com.example.dadukronik.model.StatusEffect
import com.example.dadukronik.model.StatusType
import org.json.JSONArray
import org.json.JSONObject

object RunPersistence {
    private const val PREFS_NAME = "dadu_kronik_prefs"
    private const val KEY_GAME_STATE = "saved_game_state_v1"
    private const val KEY_BOSS_RUSH = "boss_rush_save"
    private const val KEY_CHECKPOINT = "chapter_checkpoint_v3"
    private const val KEY_AI_SETTINGS = "saved_ai_settings_v1"
    private const val KEY_GALLERY = "saved_gallery_v2"

    fun toJson(state: GameState): String {
        val o = JSONObject()
        o.put("saveVersion", 3)
        o.put("roleId", state.roleId)
        o.put("currentNodeId", state.currentNodeId)
        o.put("visitedNodeIds", JSONArray(state.visitedNodeIds))
        o.put("hp", state.hp)
        o.put("maxHp", state.maxHp)
        o.put("focus", state.focus)
        o.put("maxFocus", state.maxFocus)
        o.put("gold", state.gold)
        o.put("level", state.level)
        o.put("xp", state.xp)
        o.put("pendingLevelUps", JSONArray(state.pendingLevelUps))
        o.put("specializationId", state.specializationId ?: JSONObject.NULL)
        o.put("bonusStats", JSONObject().apply { state.bonusStats.forEach { (k, v) -> put(k.code, v) } })
        o.put("passiveUpgraded", state.passiveUpgraded)
        o.put("skillCooldowns", JSONObject().apply { state.skillCooldowns.forEach { (k, v) -> put(k, v) } })
        o.put("ultimateUsedThisFight", state.ultimateUsedThisFight)
        o.put("inventory", JSONArray(state.inventory))
        o.put("relics", JSONArray(state.relics))
        o.put("companions", JSONArray().apply {
            state.companions.forEach {
                put(JSONObject().apply {
                    put("id", it.id); put("loyalty", it.loyalty); put("cd", it.assistCooldownLeft)
                })
            }
        })
        o.put("formerCompanions", JSONObject().apply { state.formerCompanions.forEach { (k, v) -> put(k, v) } })
        o.put("worldFlags", JSONArray(state.worldFlags.toList()))
        o.put("factionScores", JSONObject().apply { state.factionScores.forEach { (k, v) -> put(k, v) } })
        o.put("activeCurses", JSONArray(state.activeCurses.toList()))
        o.put("isBossRush", state.isBossRush)
        o.put("bossRushStep", state.bossRushStep)
        o.put("chattedInNodes", JSONArray(state.chattedInNodes.toList()))
        o.put("chapterCheckpointUsed", state.chapterCheckpointUsed)
        o.put("playerStatuses", statusesToJson(state.playerStatuses))
        o.put("enemyName", state.enemyName ?: JSONObject.NULL)
        o.put("enemyHp", state.enemyHp)
        o.put("enemyMaxHp", state.enemyMaxHp)
        o.put("enemyStatuses", statusesToJson(state.enemyStatuses))
        o.put("enemyTurnCount", state.enemyTurnCount)
        o.put("isFirstCombatAction", state.isFirstCombatAction)
        o.put("bossPhaseTwo", state.bossPhaseTwo)
        o.put("permanentDamageBuff", state.permanentDamageBuff)
        o.put("nextNodeDcReduction", state.nextNodeDcReduction)
        o.put("enemiesDefeated", state.enemiesDefeated)
        o.put("freeActionsRemaining", state.freeActionsRemaining)
        o.put("freeActionsMax", state.freeActionsMax)
        o.put("dailySeed", state.dailySeed ?: JSONObject.NULL)
        o.put("memoryBullets", JSONArray(state.memoryBullets))
        o.put("combatLog", JSONArray(state.combatLog.takeLast(20)))
        o.put("lastChroniclerLine", state.lastChroniclerLine)
        o.put("lastNarrative", state.lastNarrative)
        o.put("phase", state.phase.name)
        o.put("turnsTaken", state.turnsTaken)
        o.put("critsRolled", state.critsRolled)
        o.put("score", state.score)
        return o.toString()
    }

    fun fromJson(json: String): GameState? {
        return try {
            val o = JSONObject(json)
            val saveVer = o.optInt("saveVersion", 1)
            val roleId = if (saveVer >= 2) o.optString("roleId", "pejuang") else o.optString("characterClass", "pejuang").lowercase()
            val rawNodeId = o.optString("currentNodeId", "ch1_n1_gerbang")
            val migratedNodeId = if (saveVer < 2) migrateV1NodeId(rawNodeId) else rawNodeId

            val bonusStats = mutableMapOf<StatType, Int>()
            o.optJSONObject("bonusStats")?.let { bs ->
                val keys = bs.keys()
                while (keys.hasNext()) { val k = keys.next(); StatType.fromCode(k)?.let { bonusStats[it] = bs.optInt(k, 0) } }
            }
            val cooldowns = mutableMapOf<String, Int>()
            o.optJSONObject("skillCooldowns")?.let { sc ->
                val keys = sc.keys()
                while (keys.hasNext()) { val k = keys.next(); cooldowns[k] = sc.optInt(k, 0) }
            }
            val former = mutableMapOf<String, String>()
            o.optJSONObject("formerCompanions")?.let { fc ->
                val keys = fc.keys()
                while (keys.hasNext()) { val k = keys.next(); former[k] = fc.optString(k, "friendly") }
            }
            val factions = mutableMapOf<String, Int>()
            o.optJSONObject("factionScores")?.let { fs ->
                val keys = fs.keys()
                while (keys.hasNext()) { val k = keys.next(); factions[k] = fs.optInt(k, 0) }
            }
            val comps = mutableListOf<ActiveCompanion>()
            o.optJSONArray("companions")?.let { ca ->
                for (i in 0 until ca.length()) {
                    val co = ca.optJSONObject(i) ?: continue
                    comps.add(ActiveCompanion(co.getString("id"), co.optInt("loyalty", 2), co.optInt("cd", 0)))
                }
            }
            val pendingLevels = mutableListOf<Int>()
            o.optJSONArray("pendingLevelUps")?.let { pa -> for (i in 0 until pa.length()) pendingLevels.add(pa.getInt(i)) }

            GameState(
                saveVersion = 3,
                roleId = roleId,
                currentNodeId = migratedNodeId,
                visitedNodeIds = jsonArrayToList(o.optJSONArray("visitedNodeIds")).map { if (saveVer < 2) migrateV1NodeId(it) else it },
                hp = o.optInt("hp", 16),
                maxHp = o.optInt("maxHp", 16),
                focus = o.optInt("focus", 3),
                maxFocus = o.optInt("maxFocus", 3),
                gold = o.optInt("gold", 10),
                level = o.optInt("level", 1),
                xp = o.optInt("xp", 0),
                pendingLevelUps = pendingLevels,
                specializationId = if (o.isNull("specializationId")) null else o.optString("specializationId").takeIf { it.isNotBlank() },
                bonusStats = bonusStats,
                passiveUpgraded = o.optBoolean("passiveUpgraded", false),
                skillCooldowns = cooldowns,
                ultimateUsedThisFight = o.optBoolean("ultimateUsedThisFight", false),
                inventory = jsonArrayToList(o.optJSONArray("inventory")),
                relics = jsonArrayToList(o.optJSONArray("relics")),
                companions = comps,
                formerCompanions = former,
                worldFlags = jsonArrayToList(o.optJSONArray("worldFlags")).toSet(),
                factionScores = factions,
                activeCurses = jsonArrayToList(o.optJSONArray("activeCurses")).toSet(),
                isBossRush = o.optBoolean("isBossRush", false),
                bossRushStep = o.optInt("bossRushStep", 0),
                chattedInNodes = jsonArrayToList(o.optJSONArray("chattedInNodes")).toSet(),
                chapterCheckpointUsed = o.optBoolean("chapterCheckpointUsed", false),
                playerStatuses = jsonToStatuses(o.optJSONArray("playerStatuses")),
                enemyName = if (o.isNull("enemyName")) null else o.optString("enemyName").takeIf { it.isNotBlank() },
                enemyHp = o.optInt("enemyHp", 0),
                enemyMaxHp = o.optInt("enemyMaxHp", 0),
                enemyStatuses = jsonToStatuses(o.optJSONArray("enemyStatuses")),
                enemyTurnCount = o.optInt("enemyTurnCount", 0),
                isFirstCombatAction = o.optBoolean("isFirstCombatAction", true),
                bossPhaseTwo = o.optBoolean("bossPhaseTwo", false),
                permanentDamageBuff = o.optInt("permanentDamageBuff", 0),
                nextNodeDcReduction = o.optInt("nextNodeDcReduction", 0),
                enemiesDefeated = o.optInt("enemiesDefeated", 0),
                freeActionsRemaining = o.optInt("freeActionsRemaining", 5),
                freeActionsMax = o.optInt("freeActionsMax", 5),
                dailySeed = if (o.isNull("dailySeed")) null else o.optString("dailySeed").takeIf { it.isNotBlank() },
                memoryBullets = jsonArrayToList(o.optJSONArray("memoryBullets")),
                combatLog = jsonArrayToList(o.optJSONArray("combatLog")),
                lastChroniclerLine = o.optString("lastChroniclerLine", ""),
                lastNarrative = o.optString("lastNarrative", ""),
                lastOutcome = null,
                phase = GamePhase.entries.firstOrNull { it.name == o.optString("phase") } ?: GamePhase.ACTIVE,
                turnsTaken = o.optInt("turnsTaken", 0),
                critsRolled = o.optInt("critsRolled", 0),
                score = o.optInt("score", 0)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun migrateV1NodeId(oldId: String): String = when (oldId) {
        "node_1_gerbang" -> "ch1_n1_gerbang"
        "node_2a_bandit" -> "ch1_n2a_bandit"
        "node_2b_jembatan" -> "ch1_n2b_jembatan"
        "node_3_kemah" -> "ch1_n3_kemah"
        "node_4a_makam" -> "ch1_n4a_makam"
        "node_4b_sumur" -> "ch1_n4b_sumur"
        "node_5_altar" -> "ch1_n5_altar"
        "node_6_bos" -> "ch4_boss_bara"
        else -> oldId
    }

    fun saveGame(context: Context, state: GameState) {
        val key = if (state.isBossRush) KEY_BOSS_RUSH else KEY_GAME_STATE
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(key, toJson(state)).apply()
    }

    fun loadGame(context: Context): GameState? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_GAME_STATE, null)?.let(::fromJson)

    fun loadBossRush(context: Context): GameState? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_BOSS_RUSH, null)?.let(::fromJson)

    fun clearBossRush(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().remove(KEY_BOSS_RUSH).apply()
    }

    fun saveCheckpoint(context: Context, state: GameState) {
        if (state.isBossRush || state.activeCurses.isNotEmpty() || !state.dailySeed.isNullOrBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(KEY_CHECKPOINT, toJson(state)).apply()
    }

    fun loadCheckpoint(context: Context): GameState? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_CHECKPOINT, null)?.let(::fromJson)

    fun saveSettings(context: Context, settings: AiSettings) {
        val o = JSONObject().apply {
            put("mode", settings.mode.id)
            put("geminiApiKey", settings.geminiApiKey)
            put("geminiModel", settings.geminiModel)
            put("proxyUrl", settings.proxyUrl)
            put("proxyBearerToken", settings.proxyBearerToken)
            put("useAiNarrator", settings.useAiNarrator)
            put("freeActionQuota", settings.freeActionQuota)
            put("mutedSfx", settings.mutedSfx)
            put("mutedBgm", settings.mutedBgm)
            put("sfxVolume", settings.sfxVolume.toDouble())
            put("bgmVolume", settings.bgmVolume.toDouble())
            put("qaUnlockAllRoles", settings.qaUnlockAllRoles)
            put("selectedDiceSkin", settings.selectedDiceSkin)
            put("selectedFrameTheme", settings.selectedFrameTheme)
            put("largeText", settings.largeText)
            put("pacingId", settings.pacingId)
            put("tutorialSeen", settings.tutorialSeen)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(KEY_AI_SETTINGS, o.toString()).apply()
    }

    fun loadSettings(context: Context): AiSettings {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_AI_SETTINGS, null) ?: return AiSettings()
        return try {
            val o = JSONObject(raw)
            AiSettings(
                mode = AiMode.fromId(o.optString("mode", AiMode.OFFLINE.id)),
                geminiApiKey = o.optString("geminiApiKey", ""),
                geminiModel = o.optString("geminiModel", "gemini-2.5-flash").ifBlank { "gemini-2.5-flash" },
                proxyUrl = o.optString("proxyUrl", ""),
                proxyBearerToken = o.optString("proxyBearerToken", ""),
                useAiNarrator = o.optBoolean("useAiNarrator", false),
                freeActionQuota = o.optInt("freeActionQuota", 5).coerceIn(1, 20),
                mutedSfx = o.optBoolean("mutedSfx", o.optBoolean("muted", false)),
                mutedBgm = o.optBoolean("mutedBgm", false),
                sfxVolume = o.optDouble("sfxVolume", 0.85).toFloat().coerceIn(0f, 1f),
                bgmVolume = o.optDouble("bgmVolume", 0.55).toFloat().coerceIn(0f, 1f),
                qaUnlockAllRoles = o.optBoolean("qaUnlockAllRoles", false),
                selectedDiceSkin = o.optString("selectedDiceSkin", "klasik_emas"),
                selectedFrameTheme = o.optString("selectedFrameTheme", "perkamen_gelap"),
                largeText = o.optBoolean("largeText", false),
                pacingId = o.optString("pacingId", "normal"),
                tutorialSeen = o.optBoolean("tutorialSeen", false)
            )
        } catch (_: Exception) {
            AiSettings()
        }
    }

    fun galleryToJson(g: GalleryProgress): String {
        val o = JSONObject()
        o.put("unlockedEndings", JSONArray(g.unlockedEndings.toList()))
        o.put("roleWins", JSONObject().apply { g.roleWins.forEach { (k, v) -> put(k, v) } })
        o.put("discoveredRelics", JSONArray(g.discoveredRelics.toList()))
        o.put("discoveredItems", JSONArray(g.discoveredItems.toList()))
        o.put("unlockedCompanionEpilogues", JSONArray(g.unlockedCompanionEpilogues.toList()))
        o.put("bestiaryWins", JSONObject().apply { g.bestiaryWins.forEach { (k, v) -> put(k, v) } })
        o.put("bestiaryLosses", JSONObject().apply { g.bestiaryLosses.forEach { (k, v) -> put(k, v) } })
        o.put("totalCrits", g.totalCrits)
        o.put("totalEnemiesDefeated", g.totalEnemiesDefeated)
        o.put("quietChapter2Clear", g.quietChapter2Clear)
        o.put("highestOathCount", g.highestOathCount)
        o.put("bossRushClears", g.bossRushClears)
        o.put("bossRushBestTurns", g.bossRushBestTurns)
        o.put("dailyBestDate", g.dailyBestDate)
        o.put("dailyBestScore", g.dailyBestScore)
        o.put("history", JSONArray().apply {
            g.history.take(20).forEach { h ->
                put(JSONObject().apply {
                    put("ts", h.timestampMs); put("roleId", h.roleId); put("endingId", h.endingId)
                    put("endingTitle", h.endingTitle); put("level", h.level); put("score", h.score)
                    put("isVictory", h.isVictory); put("isDaily", h.isDaily)
                })
            }
        })
        return o.toString()
    }

    fun galleryFromJson(raw: String): GalleryProgress {
        return try {
            val o = JSONObject(raw)
            fun readIntMap(key: String): Map<String, Int> {
                val map = mutableMapOf<String, Int>()
                o.optJSONObject(key)?.let { mo ->
                    val keys = mo.keys()
                    while (keys.hasNext()) { val k = keys.next(); map[k] = mo.optInt(k, 0) }
                }
                return map
            }
            val hist = mutableListOf<RunHistoryEntry>()
            o.optJSONArray("history")?.let { ha ->
                for (i in 0 until ha.length()) {
                    val h = ha.optJSONObject(i) ?: continue
                    hist.add(RunHistoryEntry(h.optLong("ts", 0L), h.optString("roleId", "pejuang"), h.optString("endingId", ""), h.optString("endingTitle", ""), h.optInt("level", 1), h.optInt("score", 0), h.optBoolean("isVictory", false), h.optBoolean("isDaily", false)))
                }
            }
            GalleryProgress(
                unlockedEndings = jsonArrayToList(o.optJSONArray("unlockedEndings")).toSet(),
                roleWins = readIntMap("roleWins"),
                discoveredRelics = jsonArrayToList(o.optJSONArray("discoveredRelics")).toSet(),
                discoveredItems = jsonArrayToList(o.optJSONArray("discoveredItems")).toSet(),
                unlockedCompanionEpilogues = jsonArrayToList(o.optJSONArray("unlockedCompanionEpilogues")).toSet(),
                bestiaryWins = readIntMap("bestiaryWins"),
                bestiaryLosses = readIntMap("bestiaryLosses"),
                totalCrits = o.optInt("totalCrits", 0),
                totalEnemiesDefeated = o.optInt("totalEnemiesDefeated", 0),
                quietChapter2Clear = o.optBoolean("quietChapter2Clear", false),
                highestOathCount = o.optInt("highestOathCount", 0),
                bossRushClears = o.optInt("bossRushClears", 0),
                bossRushBestTurns = o.optInt("bossRushBestTurns", 0),
                dailyBestDate = o.optString("dailyBestDate", ""),
                dailyBestScore = o.optInt("dailyBestScore", 0),
                history = hist
            )
        } catch (_: Exception) {
            GalleryProgress()
        }
    }

    fun loadGallery(context: Context): GalleryProgress =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_GALLERY, null)?.let(::galleryFromJson) ?: GalleryProgress()

    fun saveGallery(context: Context, gallery: GalleryProgress) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(KEY_GALLERY, galleryToJson(gallery)).apply()
    }

    private fun statusesToJson(list: List<StatusEffect>): JSONArray = JSONArray().apply {
        list.forEach { put(JSONObject().apply { put("type", it.type.name); put("turns", it.turnsRemaining) }) }
    }

    private fun jsonToStatuses(arr: JSONArray?): List<StatusEffect> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull {
            val o = arr.optJSONObject(it) ?: return@mapNotNull null
            val t = StatusType.fromCode(o.optString("type")) ?: return@mapNotNull null
            StatusEffect(t, o.optInt("turns", 1))
        }
    }

    private fun jsonArrayToList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { arr.optString(it) }
    }
}
