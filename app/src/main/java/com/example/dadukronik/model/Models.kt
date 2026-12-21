package com.example.dadukronik.model

enum class StatType(val code: String, val label: String) {
    TNG("TNG", "Tenaga"),
    KLC("KLC", "Kelincahan"),
    CRD("CRD", "Cerdik"),
    WBW("WBW", "Wibawa");

    companion object {
        fun fromCode(code: String?): StatType? = entries.firstOrNull {
            it.code.equals(code?.trim(), ignoreCase = true)
        }
    }
}

enum class RollMode(val label: String) {
    NORMAL("Normal"),
    ADVANTAGE("▲ ADV"),
    DISADVANTAGE("▼ DIS")
}

data class CurseDef(
    val id: String,
    val name: String,
    val desc: String,
    val scoreBonusPct: Int = 25
)

enum class StatusType(val label: String, val isNegative: Boolean) {
    BUTA("Buta", true),
    TERBAKAR("Terbakar", true),
    BENTENG("Benteng", false),
    TERLINDUNGI("Terlindungi", false),
    LEMAH("Lemah", true),
    LUMPUH("Lumpuh", true),
    RACUN("Racun", true),
    RETAK("Retak", true);

    companion object {
        fun fromCode(code: String?): StatusType? {
            if (code.isNullOrBlank() || code.equals("NONE", ignoreCase = true)) return null
            return entries.firstOrNull {
                it.name.equals(code.trim(), ignoreCase = true) ||
                    it.label.equals(code.trim(), ignoreCase = true)
            }
        }
    }
}

data class StatusEffect(val type: StatusType, val turnsRemaining: Int)

data class RoleDef(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val baseHp: Int,
    val baseFocus: Int,
    val baseGold: Int,
    val stats: Map<StatType, Int>,
    val passiveDesc: String,
    val startingItemId: String,
    val iconResName: String,
    val unlockedByDefault: Boolean,
    val unlockHint: String
)

enum class ItemType { CONSUMABLE, PASSIVE }

data class ItemDef(
    val id: String,
    val name: String,
    val type: ItemType,
    val price: Int,
    val description: String,
    val statBonus: StatType? = null,
    val bonusValue: Int = 0
)

data class RelicDef(
    val id: String,
    val name: String,
    val description: String,
    val statBonus: StatType? = null,
    val bonusValue: Int = 0,
    val damageBonus: Int = 0,
    val healBonus: Int = 0,
    val maxHpBonus: Int = 0,
    val goldBonus: Int = 0,
    val allStatBonus: Int = 0
)

data class RecipeDef(
    val id: String,
    val name: String,
    val ingredientA: String,
    val ingredientB: String,
    val goldCost: Int,
    val resultItemId: String,
    val desc: String
)

data class SkillDef(
    val id: String,
    val roleId: String,
    val tier: Int,
    val name: String,
    val stat: StatType,
    val focusCost: Int,
    val cooldown: Int,
    val damage: Int = 0,
    val heal: Int = 0,
    val cleansePoison: Boolean = false,
    val playerStatus: StatusType? = null,
    val enemyStatus: StatusType? = null,
    val isUltimate: Boolean = false,
    val desc: String
)

data class SpecializationDef(
    val id: String,
    val roleId: String,
    val name: String,
    val damageBonus: Int = 0,
    val mitigationBonus: Int = 0,
    val healBonus: Int = 0,
    val focusMaxBonus: Int = 0,
    val statBonus: StatType? = null,
    val statBonusValue: Int = 0,
    val desc: String
)

data class LevelChoice(
    val id: String,
    val label: String,
    val hpBonus: Int = 0,
    val focusMaxBonus: Int = 0,
    val mainStatBonus: Int = 0,
    val damageBonus: Int = 0
)

data class LevelReward(
    val level: Int,
    val hpGain: Int,
    val choices: List<LevelChoice> = emptyList(),
    val unlockTier: Int = 0,
    val passiveUpgrade: Boolean = false,
    val unlockSpecialization: Boolean = false,
    val unlockUltimate: Boolean = false
)

data class CompanionDef(
    val id: String,
    val name: String,
    val title: String,
    val faction: String,
    val chapter: Int,
    val portraitRes: String,
    val auraDesc: String,
    val statBonus: StatType? = null,
    val statBonusValue: Int = 0,
    val damageMitigation: Int = 0,
    val poisonResistance: Int = 0,
    val killGoldBonus: Int = 0,
    val assistName: String,
    val assistDesc: String,
    val assistCooldown: Int = 2,
    val assistHeal: Int = 0,
    val assistDamage: Int = 0,
    val assistFocus: Int = 0,
    val assistCleansePoison: Boolean = false,
    val assistPlayerStatus: StatusType? = null,
    val assistEnemyStatus: StatusType? = null,
    val assistSecondaryEnemyStatus: StatusType? = null,
    val conflictWith: String = ""
)

data class ActiveCompanion(
    val id: String,
    val loyalty: Int = 2, // 0..5
    val assistCooldownLeft: Int = 0
)

enum class NodeType { EVENT, COMBAT, CAMP, ALTAR, BOSS }

data class EffectSpec(
    val damageEnemy: Int = 0,
    val healPlayer: Int = 0,
    val damagePlayer: Int = 0,
    val goldDelta: Int = 0,
    val focusDelta: Int = 0,
    val xpGain: Int = 0,
    val addEnemyStatus: StatusType? = null,
    val addPlayerStatus: StatusType? = null,
    val statusTurns: Int = 2,
    val grantItemId: String? = null,
    val grantRelicId: String? = null,
    val recruitCompanionId: String? = null,
    val addFlag: String? = null,
    val factionDeltas: Map<String, Int> = emptyMap(),
    val loyaltyAllDelta: Int = 0,
    val nextNodeId: String? = null,
    val damageBuffBonus: Int = 0,
    val dcReductionNext: Int = 0,
    val narrativeText: String = ""
)

data class ActionOption(
    val id: String,
    val label: String,
    val stat: StatType? = null,
    val dc: Int = 0,
    val goldCost: Int = 0,
    val hpCost: Int = 0,
    val onSuccess: EffectSpec = EffectSpec(),
    val onFail: EffectSpec = EffectSpec()
)

data class EnemyIntent(
    val title: String,
    val damage: Int,
    val isHeavy: Boolean,
    val statusToApply: StatusType? = null
)

data class NodeDef(
    val id: String,
    val chapter: Int = 1,
    val stepIndex: Int,
    val title: String,
    val type: NodeType,
    val artworkRes: String,
    val introText: String,
    val enemyName: String? = null,
    val enemyMaxHp: Int = 0,
    val enemyBaseDamage: Int = 0,
    val xpReward: Int = 40,
    val enemyIntents: List<EnemyIntent> = emptyList(),
    val campCompanions: List<String> = emptyList(),
    val nextNodeId: String? = null,
    val actions: List<ActionOption> = emptyList()
)

data class MainEndingDef(
    val id: String,
    val title: String,
    val isBad: Boolean,
    val isSecret: Boolean,
    val artworkRes: String,
    val hint: String,
    val summary: String
)

data class EndingResult(
    val mainEnding: MainEndingDef,
    val destinyCode: String,
    val isNewEnding: Boolean,
    val biomeEpilogues: List<String>,
    val roleEpilogue: String,
    val companionEpilogues: List<Pair<String, String>>
)

data class DiceOutcome(
    val actionId: String,
    val actionLabel: String,
    val stat: StatType,
    val rawRoll: Int,
    val secondRoll: Int? = null,
    val rollMode: RollMode = RollMode.NORMAL,
    val statBonus: Int,
    val itemBonus: Int,
    val situationalBonus: Int,
    val dc: Int,
    val total: Int,
    val isSuccess: Boolean,
    val isCritSuccess: Boolean,
    val isCritFail: Boolean,
    val isReroll: Boolean = false,
    val enemyDamageDealt: Int = 0,
    val playerDamageTaken: Int = 0,
    val playerHealed: Int = 0,
    val narrative: String = "",
    val intentTag: String = "standard_action",
    val pendingEffect: ActionOption? = null,
    val wasFreeAction: Boolean = false
)

enum class GamePhase { ACTIVE, VICTORY, DEFEAT }

data class GameState(
    val saveVersion: Int = 3,
    val roleId: String,
    val currentNodeId: String,
    val visitedNodeIds: List<String>,
    val hp: Int,
    val maxHp: Int,
    val focus: Int,
    val maxFocus: Int = 3,
    val gold: Int,
    val level: Int = 1,
    val xp: Int = 0,
    val pendingLevelUps: List<Int> = emptyList(),
    val specializationId: String? = null,
    val bonusStats: Map<StatType, Int> = emptyMap(),
    val passiveUpgraded: Boolean = false,
    val skillCooldowns: Map<String, Int> = emptyMap(),
    val ultimateUsedThisFight: Boolean = false,
    val inventory: List<String> = emptyList(),
    val relics: List<String> = emptyList(),
    val companions: List<ActiveCompanion> = emptyList(),
    val formerCompanions: Map<String, String> = emptyMap(), // id -> status tag
    val worldFlags: Set<String> = emptySet(),
    val factionScores: Map<String, Int> = emptyMap(),
    val activeCurses: Set<String> = emptySet(),
    val isBossRush: Boolean = false,
    val bossRushStep: Int = 0,
    val chattedInNodes: Set<String> = emptySet(),
    val chapterCheckpointUsed: Boolean = false,
    val playerStatuses: List<StatusEffect> = emptyList(),
    val enemyName: String? = null,
    val enemyHp: Int = 0,
    val enemyMaxHp: Int = 0,
    val enemyStatuses: List<StatusEffect> = emptyList(),
    val enemyTurnCount: Int = 0,
    val isFirstCombatAction: Boolean = true,
    val bossPhaseTwo: Boolean = false,
    val permanentDamageBuff: Int = 0,
    val nextNodeDcReduction: Int = 0,
    val enemiesDefeated: Int = 0,
    val freeActionsRemaining: Int = 5,
    val freeActionsMax: Int = 5,
    val dailySeed: String? = null,
    val memoryBullets: List<String> = emptyList(),
    val combatLog: List<String> = emptyList(),
    val lastChroniclerLine: String = "",
    val lastNarrative: String = "",
    val lastOutcome: DiceOutcome? = null,
    val phase: GamePhase = GamePhase.ACTIVE,
    val endingResult: EndingResult? = null,
    val turnsTaken: Int = 0,
    val critsRolled: Int = 0,
    val score: Int = 0
) {
    val canReroll: Boolean
        get() = phase == GamePhase.ACTIVE &&
            lastOutcome != null &&
            !lastOutcome.isSuccess &&
            !lastOutcome.isCritSuccess &&
            !lastOutcome.isReroll &&
            focus > 0
}

data class RunHistoryEntry(
    val timestampMs: Long,
    val roleId: String,
    val endingId: String,
    val endingTitle: String,
    val level: Int,
    val score: Int,
    val isVictory: Boolean,
    val isDaily: Boolean
)

data class GalleryProgress(
    val unlockedEndings: Set<String> = emptySet(),
    val roleWins: Map<String, Int> = emptyMap(),
    val discoveredRelics: Set<String> = emptySet(),
    val discoveredItems: Set<String> = emptySet(),
    val unlockedCompanionEpilogues: Set<String> = emptySet(),
    val bestiaryWins: Map<String, Int> = emptyMap(),
    val bestiaryLosses: Map<String, Int> = emptyMap(),
    val totalCrits: Int = 0,
    val totalEnemiesDefeated: Int = 0,
    val quietChapter2Clear: Boolean = false,
    val highestOathCount: Int = 0,
    val bossRushClears: Int = 0,
    val bossRushBestTurns: Int = 0,
    val dailyBestDate: String = "",
    val dailyBestScore: Int = 0,
    val history: List<RunHistoryEntry> = emptyList()
)

enum class AiMode(val id: String, val displayName: String) {
    OFFLINE("offline", "Lokal Offline (0 token)"),
    BYOK_GEMINI("gemini", "BYOK Gemini API"),
    CUSTOM_PROXY("proxy", "Custom Proxy HTTPS");

    companion object {
        fun fromId(id: String?): AiMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: OFFLINE
    }
}

data class AiSettings(
    val mode: AiMode = AiMode.OFFLINE,
    val geminiApiKey: String = "",
    val geminiModel: String = "gemini-2.5-flash",
    val proxyUrl: String = "",
    val proxyBearerToken: String = "",
    val useAiNarrator: Boolean = false,
    val freeActionQuota: Int = 5,
    val mutedSfx: Boolean = false,
    val mutedBgm: Boolean = false,
    val sfxVolume: Float = 0.85f,
    val bgmVolume: Float = 0.55f,
    val qaUnlockAllRoles: Boolean = false,
    val selectedDiceSkin: String = "klasik_emas",
    val selectedFrameTheme: String = "perkamen_gelap",
    val largeText: Boolean = false,
    val pacingId: String = "normal",
    val tutorialSeen: Boolean = false
)

data class FreeActionPlan(
    val allowed: Boolean,
    val stat: StatType,
    val dc: Int,
    val damageEnemy: Int,
    val healPlayer: Int,
    val damagePlayerOnFail: Int,
    val addEnemyStatus: StatusType?,
    val addPlayerStatusOnSuccess: StatusType?,
    val addPlayerStatusOnFail: StatusType?,
    val goldDelta: Int,
    val intentTag: String,
    val shortReason: String,
    val usedAi: Boolean = false,
    val rejectionMessage: String? = null
)
