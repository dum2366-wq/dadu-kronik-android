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

enum class StatusType(val label: String, val isNegative: Boolean) {
    BUTA("Buta", true),
    TERBAKAR("Terbakar", true),
    BENTENG("Benteng", false),
    LEMAH("Lemah", true),
    LUMPUH("Lumpuh", true);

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

data class StatusEffect(
    val type: StatusType,
    val turnsRemaining: Int
)

enum class CharacterClass(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val baseHp: Int,
    val baseFocus: Int,
    val baseGold: Int,
    val stats: Map<StatType, Int>,
    val passiveDesc: String,
    val startingItemId: String,
    val iconResName: String
) {
    PEJUANG(
        id = "pejuang",
        displayName = "Pejuang",
        subtitle = "Perisai Benteng Abu",
        baseHp = 16,
        baseFocus = 3,
        baseGold = 10,
        stats = mapOf(StatType.TNG to 3, StatType.KLC to 0, StatType.CRD to -1, StatType.WBW to 1),
        passiveDesc = "Pasif: +1 mitigasi damage fisik saat gagal bertahan.",
        startingItemId = "perban_kasar",
        iconResName = "ic_class_pejuang"
    ),
    PEMBURU(
        id = "pemburu",
        displayName = "Pemburu",
        subtitle = "Pelacak Rimba Kelam",
        baseHp = 13,
        baseFocus = 3,
        baseGold = 12,
        stats = mapOf(StatType.TNG to 0, StatType.KLC to 3, StatType.CRD to 1, StatType.WBW to -1),
        passiveDesc = "Pasif: +1 bonus pada aksi pertama di tiap pertarungan.",
        startingItemId = "bubuk_asap",
        iconResName = "ic_class_pemburu"
    ),
    CENDEKIA(
        id = "cendekia",
        displayName = "Cendekia",
        subtitle = "Pembawa Lentera Kuno",
        baseHp = 11,
        baseFocus = 3,
        baseGold = 15,
        stats = mapOf(StatType.TNG to -1, StatType.KLC to 0, StatType.CRD to 3, StatType.WBW to 1),
        passiveDesc = "Pasif: Reroll tetap 1 Fokus, namun dapat +1 hasil reroll.",
        startingItemId = "lentera_kuno",
        iconResName = "ic_class_cendekia"
    );

    companion object {
        fun fromId(id: String?): CharacterClass =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: PEJUANG
    }
}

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

enum class NodeType { EVENT, COMBAT, CAMP, ALTAR, BOSS }

data class EffectSpec(
    val damageEnemy: Int = 0,
    val healPlayer: Int = 0,
    val damagePlayer: Int = 0,
    val goldDelta: Int = 0,
    val focusDelta: Int = 0,
    val addEnemyStatus: StatusType? = null,
    val addPlayerStatus: StatusType? = null,
    val statusTurns: Int = 2,
    val grantItemId: String? = null,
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
    val requiresFreeChoice: Boolean = false,
    val onSuccess: EffectSpec = EffectSpec(),
    val onFail: EffectSpec = EffectSpec(),
    val onCritSuccessText: String = "",
    val onCritFailText: String = ""
)

data class EnemyIntent(
    val title: String,
    val damage: Int,
    val isHeavy: Boolean,
    val statusToApply: StatusType? = null
)

data class NodeDef(
    val id: String,
    val stepIndex: Int, // 1..6
    val title: String,
    val type: NodeType,
    val artworkRes: String,
    val introText: String,
    val enemyName: String? = null,
    val enemyMaxHp: Int = 0,
    val enemyBaseDamage: Int = 0,
    val enemyIntents: List<EnemyIntent> = emptyList(),
    val nextNodeId: String? = null,
    val actions: List<ActionOption> = emptyList()
)

data class DiceOutcome(
    val actionId: String,
    val actionLabel: String,
    val stat: StatType,
    val rawRoll: Int,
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
    val goldDelta: Int = 0,
    val focusDelta: Int = 0,
    val appliedEnemyStatus: StatusType? = null,
    val appliedPlayerStatus: StatusType? = null,
    val narrative: String = "",
    val intentTag: String = "standard_action",
    val pendingEffect: ActionOption? = null,
    val wasFreeAction: Boolean = false
)

enum class GamePhase {
    ACTIVE,
    NODE_CLEARED,
    VICTORY,
    DEFEAT
}

data class GameState(
    val characterClass: CharacterClass,
    val currentNodeId: String,
    val visitedNodeIds: List<String>,
    val hp: Int,
    val maxHp: Int,
    val focus: Int,
    val maxFocus: Int = 3,
    val gold: Int,
    val inventory: List<String>,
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
    val freeActionsRemaining: Int = 5,
    val freeActionsMax: Int = 5,
    val memoryBullets: List<String> = emptyList(),
    val lastNarrative: String = "",
    val lastOutcome: DiceOutcome? = null,
    val phase: GamePhase = GamePhase.ACTIVE,
    val turnsTaken: Int = 0,
    val critsRolled: Int = 0
) {
    val canReroll: Boolean
        get() = phase == GamePhase.ACTIVE &&
            lastOutcome != null &&
            !lastOutcome.isSuccess &&
            !lastOutcome.isCritSuccess &&
            !lastOutcome.isReroll &&
            focus > 0
}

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
    val muted: Boolean = false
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
