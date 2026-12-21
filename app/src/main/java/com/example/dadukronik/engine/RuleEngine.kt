package com.example.dadukronik.engine

import com.example.dadukronik.model.ActionOption
import com.example.dadukronik.model.ActiveCompanion
import com.example.dadukronik.model.DiceOutcome
import com.example.dadukronik.model.EffectSpec
import com.example.dadukronik.model.EnemyIntent
import com.example.dadukronik.model.FreeActionPlan
import com.example.dadukronik.model.GalleryProgress
import com.example.dadukronik.model.GamePhase
import com.example.dadukronik.model.GameState
import com.example.dadukronik.model.ItemType
import com.example.dadukronik.model.NodeDef
import com.example.dadukronik.model.NodeType
import com.example.dadukronik.model.RoleDef
import com.example.dadukronik.model.RunHistoryEntry
import com.example.dadukronik.model.SkillDef
import com.example.dadukronik.model.StatType
import com.example.dadukronik.model.StatusEffect
import com.example.dadukronik.model.StatusType
import kotlin.random.Random

class RuleEngine(
    val repository: ContentRepository,
    private val diceRoller: DiceRoller = RandomDiceRoller()
) {
    companion object {
        const val MAX_INVENTORY_SLOTS = 3
        const val MAX_COMPANIONS = 2
        const val MAX_LEVEL = 8
    }

    fun startNewGame(
        roleId: String,
        freeActionQuota: Int = 5,
        dailySeed: String? = null
    ): GameState {
        val role = repository.getRole(roleId)
        val startNode = repository.firstNode()
        val seededRoller = if (!dailySeed.isNullOrBlank()) {
            RandomDiceRoller(Random(dailySeed.hashCode().toLong()))
        } else null
        return GameState(
            saveVersion = 2,
            roleId = role.id,
            currentNodeId = startNode.id,
            visitedNodeIds = listOf(startNode.id),
            hp = role.baseHp,
            maxHp = role.baseHp,
            focus = role.baseFocus,
            maxFocus = role.baseFocus,
            gold = role.baseGold,
            inventory = listOf(role.startingItemId),
            enemyName = startNode.enemyName,
            enemyHp = startNode.enemyMaxHp,
            enemyMaxHp = startNode.enemyMaxHp,
            freeActionsRemaining = freeActionQuota,
            freeActionsMax = freeActionQuota,
            dailySeed = dailySeed,
            memoryBullets = listOf("Ekspedisi dimulai sebagai ${role.displayName}" + if (dailySeed != null) " (Harian $dailySeed)." else "."),
            lastNarrative = startNode.introText,
            phase = GamePhase.ACTIVE
        ).also {
            if (seededRoller != null && diceRoller is RandomDiceRoller) {
                // Keep seeded identity stored in GameState
            }
        }
    }

    fun getRole(state: GameState): RoleDef = repository.getRole(state.roleId)
    fun getCurrentNode(state: GameState): NodeDef = repository.getNode(state.currentNodeId)

    fun getXpForNextLevel(level: Int): Int {
        if (level >= MAX_LEVEL) return repository.xpCurve.lastOrNull() ?: 500
        return repository.xpCurve.getOrElse(level) { 500 }
    }

    fun getUnlockedSkills(state: GameState): List<SkillDef> {
        val maxTier = when {
            state.level >= 8 -> 4
            state.level >= 7 -> 3
            state.level >= 3 -> 2
            else -> 1
        }
        return repository.getSkillsForRole(state.roleId).filter { it.tier <= maxTier }
    }

    fun getNextEnemyIntent(state: GameState): EnemyIntent? {
        val node = getCurrentNode(state)
        if (node.enemyIntents.isEmpty() || state.enemyHp <= 0) return null
        val index = if (state.bossPhaseTwo && node.type == NodeType.BOSS) {
            (state.enemyTurnCount % node.enemyIntents.size)
        } else {
            state.enemyTurnCount % node.enemyIntents.size
        }
        return node.enemyIntents[index]
    }

    fun getEffectiveStatBonus(state: GameState, stat: StatType): Int {
        val role = getRole(state)
        val base = role.stats[stat] ?: 0
        val bonus = state.bonusStats[stat] ?: 0
        val itemBonus = state.inventory.sumOf { id ->
            val def = repository.getItem(id)
            if (def?.statBonus == stat) def.bonusValue else 0
        }
        val relicBonus = state.relics.sumOf { id ->
            val r = repository.getRelic(id) ?: return@sumOf 0
            r.allStatBonus + if (r.statBonus == stat) r.bonusValue else 0
        }
        val compBonus = state.companions.sumOf { ac ->
            val c = repository.getCompanion(ac.id)
            if (c?.statBonus == stat) c.statBonusValue else 0
        }
        val spec = repository.getSpecialization(state.specializationId)
        val specBonus = if (spec?.statBonus == stat) spec.statBonusValue else 0
        return base + bonus + itemBonus + relicBonus + compBonus + specBonus
    }

    fun getSituationalBonus(state: GameState, isReroll: Boolean = false): Int {
        var bonus = 0
        val node = getCurrentNode(state)
        val inCombat = node.type == NodeType.COMBAT || node.type == NodeType.BOSS
        if (state.roleId == "pemburu" && inCombat && state.isFirstCombatAction) bonus += 1
        if (state.roleId == "cendekia" && isReroll) bonus += if (state.passiveUpgraded) 2 else 1
        if (hasStatus(state.playerStatuses, StatusType.BENTENG)) bonus += 1
        if (hasStatus(state.playerStatuses, StatusType.TERLINDUNGI)) bonus += 1
        if (hasStatus(state.playerStatuses, StatusType.LEMAH)) bonus -= 1
        if (hasStatus(state.playerStatuses, StatusType.LUMPUH)) bonus -= 1
        if (inCombat && hasStatus(state.enemyStatuses, StatusType.BUTA)) bonus += 2
        return bonus
    }

    fun getDamageMitigation(state: GameState): Int {
        var mit = 0
        if (state.roleId == "pejuang") mit += if (state.passiveUpgraded) 2 else 1
        if (state.inventory.contains("jimat_besi")) mit += 1
        if (hasStatus(state.playerStatuses, StatusType.BENTENG)) mit += 1
        if (hasStatus(state.playerStatuses, StatusType.TERLINDUNGI)) mit += 1
        if (hasStatus(state.enemyStatuses, StatusType.LEMAH)) mit += 1
        if (state.relics.contains("relik_lencana_abu") && state.hp <= state.maxHp / 2) mit += 1
        if (state.roleId == "pandai_besi" && state.relics.isNotEmpty()) mit += 1
        mit += state.companions.sumOf { repository.getCompanion(it.id)?.damageMitigation ?: 0 }
        mit += repository.getSpecialization(state.specializationId)?.mitigationBonus ?: 0
        return mit
    }

    fun executeAction(
        state: GameState,
        action: ActionOption,
        isFreeAction: Boolean = false,
        intentTag: String = action.id
    ): GameState {
        if (state.phase != GamePhase.ACTIVE) return state
        if (action.goldCost > 0 && state.gold < action.goldCost) {
            return state.copy(lastNarrative = "Emasmu tidak cukup! Butuh ${action.goldCost}g.")
        }
        var working = state.copy(
            gold = (state.gold - action.goldCost).coerceAtLeast(0),
            hp = (state.hp - action.hpCost).coerceAtLeast(1)
        )

        if (action.stat == null) {
            val updated = applyEffect(working, action.onSuccess, isSuccess = true, isCritSuccess = false, isCritFail = false)
            return updated.copy(
                memoryBullets = MemoryLedger.append(updated.memoryBullets, "${getCurrentNode(state).title}: ${action.label.take(36)}"),
                lastOutcome = null,
                turnsTaken = state.turnsTaken + 1
            )
        }

        val effectiveDc = (action.dc - working.nextNodeDcReduction).coerceIn(8, 18)
        val roll = diceRoller.rollD20()
        val statBonus = getEffectiveStatBonus(working, action.stat)
        val sitBonus = getSituationalBonus(working, isReroll = false)
        val total = roll + statBonus + sitBonus
        val isCritSuccess = roll == 20
        val isCritFail = roll == 1
        val isSuccess = isCritSuccess || (!isCritFail && total >= effectiveDc)

        val outcome = DiceOutcome(
            actionId = action.id,
            actionLabel = action.label,
            stat = action.stat,
            rawRoll = roll,
            statBonus = statBonus,
            itemBonus = 0,
            situationalBonus = sitBonus,
            dc = effectiveDc,
            total = total,
            isSuccess = isSuccess,
            isCritSuccess = isCritSuccess,
            isCritFail = isCritFail,
            intentTag = intentTag,
            pendingEffect = action,
            wasFreeAction = isFreeAction
        )

        if (isFreeAction && working.freeActionsRemaining > 0) {
            working = working.copy(freeActionsRemaining = working.freeActionsRemaining - 1)
        }

        if (!isSuccess && !isCritSuccess && working.focus > 0) {
            val msg = if (isCritFail) {
                "Natural 1! Gagal kritis. Pakai 1 Fokus untuk Lempar Ulang, atau terima nasib."
            } else {
                "Lemparan meleset ($total vs DC $effectiveDc). Pakai 1 Fokus untuk Lempar Ulang!"
            }
            return working.copy(lastOutcome = outcome.copy(narrative = msg), lastNarrative = msg, nextNodeDcReduction = 0)
        }

        return commitOutcome(working, outcome, action)
    }

    fun executeSkill(state: GameState, skill: SkillDef): GameState {
        if (state.phase != GamePhase.ACTIVE) return state
        val node = getCurrentNode(state)
        val inCombat = node.type == NodeType.COMBAT || node.type == NodeType.BOSS
        if (!inCombat || state.enemyHp <= 0) {
            return state.copy(lastNarrative = "Jurus ${skill.name} hanya bisa dipakai saat bertarung.")
        }
        if (skill.isUltimate && state.ultimateUsedThisFight) {
            return state.copy(lastNarrative = "Jurus Puncak hanya bisa digunakan 1x per pertarungan.")
        }
        val cdLeft = state.skillCooldowns[skill.id] ?: 0
        if (cdLeft > 0) {
            return state.copy(lastNarrative = "${skill.name} masih menunggu $cdLeft giliran.")
        }
        if (state.focus < skill.focusCost) {
            return state.copy(lastNarrative = "Fokus kurang untuk ${skill.name} (butuh ${skill.focusCost} Fokus).")
        }

        val action = ActionOption(
            id = "skill_${skill.id}",
            label = "Jurus: ${skill.name}",
            stat = skill.stat,
            dc = if (skill.isUltimate) 11 else 12,
            onSuccess = EffectSpec(
                damageEnemy = skill.damage,
                healPlayer = skill.heal,
                addEnemyStatus = skill.enemyStatus,
                addPlayerStatus = skill.playerStatus,
                narrativeText = "${skill.name} menghantam tepat sasaran!"
            ),
            onFail = EffectSpec(
                damageEnemy = (skill.damage / 2).coerceAtLeast(1),
                damagePlayer = 2,
                narrativeText = "${skill.name} hanya menyerempet tipis dan lawan membalas!"
            )
        )

        var working = state.copy(
            focus = (state.focus - skill.focusCost).coerceAtLeast(0),
            skillCooldowns = state.skillCooldowns + (skill.id to skill.cooldown),
            ultimateUsedThisFight = state.ultimateUsedThisFight || skill.isUltimate
        )
        if (skill.cleansePoison) {
            working = working.copy(playerStatuses = working.playerStatuses.filterNot { it.type == StatusType.RACUN })
        }
        return executeAction(working, action, isFreeAction = false, intentTag = skill.id)
    }

    fun executeCompanionAssist(state: GameState, companionId: String): GameState {
        if (state.phase != GamePhase.ACTIVE) return state
        val ac = state.companions.firstOrNull { it.id == companionId } ?: return state
        val def = repository.getCompanion(companionId) ?: return state
        if (ac.assistCooldownLeft > 0) {
            return state.copy(lastNarrative = "Bantuan ${def.name} siap dalam ${ac.assistCooldownLeft} giliran.")
        }
        val node = getCurrentNode(state)
        val inCombat = node.type == NodeType.COMBAT || node.type == NodeType.BOSS

        var hp = (state.hp + def.assistHeal).coerceAtMost(state.maxHp)
        var focus = (state.focus + def.assistFocus).coerceAtMost(state.maxFocus)
        var enemyHp = state.enemyHp
        var pStatuses = state.playerStatuses
        var eStatuses = state.enemyStatuses
        if (def.assistCleansePoison) pStatuses = pStatuses.filterNot { it.type == StatusType.RACUN }
        if (def.assistPlayerStatus != null) pStatuses = upsertStatus(pStatuses, def.assistPlayerStatus, 2)
        if (inCombat && enemyHp > 0) {
            if (def.assistDamage > 0) {
                val loyaltyBonus = if (ac.loyalty >= 4) 2 else 0
                enemyHp = (enemyHp - (def.assistDamage + loyaltyBonus)).coerceAtLeast(0)
            }
            if (def.assistEnemyStatus != null) eStatuses = upsertStatus(eStatuses, def.assistEnemyStatus, 2)
            if (def.assistSecondaryEnemyStatus != null) eStatuses = upsertStatus(eStatuses, def.assistSecondaryEnemyStatus, 2)
        }

        val updatedComps = state.companions.map {
            if (it.id == companionId) it.copy(assistCooldownLeft = def.assistCooldown) else it
        }
        val msg = "${def.name} melancarkan ${def.assistName}! ${def.assistDesc}"
        var next = state.copy(
            hp = hp,
            focus = focus,
            enemyHp = enemyHp,
            playerStatuses = pStatuses,
            enemyStatuses = eStatuses,
            companions = updatedComps,
            lastNarrative = msg,
            memoryBullets = MemoryLedger.append(state.memoryBullets, "${def.name} membantu: ${def.assistName}")
        )
        if (inCombat && enemyHp <= 0) {
            next = handleEnemyDefeated(next, node)
        }
        return next
    }

    fun executeFreeAction(state: GameState, plan: FreeActionPlan): GameState {
        if (!plan.allowed) {
            return state.copy(lastNarrative = plan.rejectionMessage ?: plan.shortReason)
        }
        val action = ActionOption(
            id = "free_${plan.intentTag}",
            label = plan.shortReason,
            stat = plan.stat,
            dc = plan.dc,
            onSuccess = EffectSpec(
                damageEnemy = plan.damageEnemy,
                healPlayer = plan.healPlayer,
                goldDelta = plan.goldDelta,
                addEnemyStatus = plan.addEnemyStatus,
                addPlayerStatus = plan.addPlayerStatusOnSuccess,
                narrativeText = "Trikmu berhasil! ${plan.shortReason}"
            ),
            onFail = EffectSpec(
                damagePlayer = plan.damagePlayerOnFail,
                addPlayerStatus = plan.addPlayerStatusOnFail,
                narrativeText = "Rencanamu meleset! ${plan.shortReason}"
            )
        )
        return executeAction(state, action, isFreeAction = true, intentTag = plan.intentTag)
    }

    fun rerollWithFocus(state: GameState): GameState {
        val prev = state.lastOutcome ?: return state
        val action = prev.pendingEffect ?: return state
        if (!state.canReroll) return state

        val roll = diceRoller.rollD20()
        val sitBonus = getSituationalBonus(state, isReroll = true)
        val total = roll + prev.statBonus + sitBonus
        val isCritSuccess = roll == 20
        val isCritFail = roll == 1
        val isSuccess = isCritSuccess || (!isCritFail && total >= prev.dc)

        val updatedOutcome = prev.copy(
            rawRoll = roll,
            situationalBonus = sitBonus,
            total = total,
            isSuccess = isSuccess,
            isCritSuccess = isCritSuccess,
            isCritFail = isCritFail,
            isReroll = true
        )
        return commitOutcome(state.copy(focus = (state.focus - 1).coerceAtLeast(0)), updatedOutcome, action)
    }

    fun acceptFailedRoll(state: GameState): GameState {
        val prev = state.lastOutcome ?: return state
        val action = prev.pendingEffect ?: return state
        if (prev.isSuccess || state.phase != GamePhase.ACTIVE) return state
        return commitOutcome(state, prev, action)
    }

    private fun commitOutcome(state: GameState, outcome: DiceOutcome, action: ActionOption): GameState {
        val spec = if (outcome.isSuccess) action.onSuccess else action.onFail
        val applied = applyEffect(state.copy(nextNodeDcReduction = 0), spec, outcome.isSuccess, outcome.isCritSuccess, outcome.isCritFail)
        val node = getCurrentNode(state)
        val memTag = when {
            outcome.isCritSuccess -> "${node.title}: Kritis 20"
            outcome.isCritFail -> "${node.title}: Gagal 1"
            outcome.isSuccess -> "${node.title}: Berhasil (${action.label.take(24)})"
            else -> "${node.title}: Gagal (${action.label.take(24)})"
        }
        val finalOutcome = outcome.copy(
            enemyDamageDealt = (state.enemyHp - applied.enemyHp).coerceAtLeast(0),
            playerDamageTaken = (state.hp - applied.hp).coerceAtLeast(0),
            playerHealed = (applied.hp - state.hp).coerceAtLeast(0),
            narrative = applied.lastNarrative,
            pendingEffect = null
        )
        return applied.copy(
            lastOutcome = finalOutcome,
            memoryBullets = MemoryLedger.append(applied.memoryBullets, memTag),
            turnsTaken = state.turnsTaken + 1,
            critsRolled = state.critsRolled + if (outcome.isCritSuccess) 1 else 0
        )
    }

    private fun applyEffect(
        state: GameState,
        spec: EffectSpec,
        isSuccess: Boolean,
        isCritSuccess: Boolean,
        isCritFail: Boolean
    ): GameState {
        val node = getCurrentNode(state)
        val isCombat = node.type == NodeType.COMBAT || node.type == NodeType.BOSS

        var hp = state.hp
        var maxHp = state.maxHp
        var focus = state.focus
        var gold = state.gold
        var enemyHp = state.enemyHp
        var inventory = state.inventory
        var relics = state.relics
        var companions = state.companions
        var formerCompanions = state.formerCompanions
        var worldFlags = state.worldFlags
        var factionScores = state.factionScores.toMutableMap()
        var playerStatuses = state.playerStatuses
        var enemyStatuses = state.enemyStatuses
        var permanentDmgBuff = state.permanentDamageBuff
        var dcReductionNext = state.nextNodeDcReduction
        var bossPhaseTwo = state.bossPhaseTwo
        var phase = state.phase
        val notes = mutableListOf<String>()

        if (spec.narrativeText.isNotBlank()) notes.add(spec.narrativeText)

        // Flags & Factions
        if (!spec.addFlag.isNullOrBlank()) worldFlags = worldFlags + spec.addFlag
        spec.factionDeltas.forEach { (k, v) -> factionScores[k] = (factionScores[k] ?: 0) + v }

        // Loyalty delta
        if (spec.loyaltyAllDelta != 0 && companions.isNotEmpty()) {
            val extra = if (spec.loyaltyAllDelta > 0 && state.roleId == "tabib_rimba") 1 else 0
            companions = companions.map { it.copy(loyalty = (it.loyalty + spec.loyaltyAllDelta + extra).coerceIn(0, 5)) }
        }

        // Recruit companion (max 2 slots; check conflicts)
        if (!spec.recruitCompanionId.isNullOrBlank()) {
            val def = repository.getCompanion(spec.recruitCompanionId)
            if (def != null && companions.none { it.id == def.id }) {
                val initLoyalty = if (state.roleId == "tabib_rimba") 3 else 2
                // Check conflict with existing companion
                if (def.conflictWith.isNotBlank() && companions.any { it.id == def.conflictWith }) {
                    companions = companions.map {
                        if (it.id == def.conflictWith) it.copy(loyalty = (it.loyalty - 1).coerceAtLeast(0)) else it
                    }
                    val rivalName = repository.getCompanion(def.conflictWith)?.name ?: def.conflictWith
                    notes.add("Ketegangan! $rivalName kurang suka dengan ${def.name}.")
                }
                if (companions.size >= MAX_COMPANIONS) {
                    val dropped = companions.first()
                    companions = companions.drop(1) + ActiveCompanion(def.id, initLoyalty, 0)
                    formerCompanions = formerCompanions + (dropped.id to if (dropped.loyalty <= 1) "betrayed" else "friendly")
                    val dName = repository.getCompanion(dropped.id)?.name ?: dropped.id
                    notes.add("$dName berpisah memberi tempat untuk ${def.name}.")
                } else {
                    companions = companions + ActiveCompanion(def.id, initLoyalty, 0)
                    notes.add("${def.name} bergabung ke tim!")
                }
            }
        }

        // Damage to enemy
        var dmgToEnemy = spec.damageEnemy
        if (dmgToEnemy > 0 && isCombat) {
            dmgToEnemy += permanentDmgBuff
            if (inventory.contains("belati_tajam")) dmgToEnemy += 1
            if (inventory.contains("belati_bara")) dmgToEnemy += 2
            if (relics.contains("relik_taring_rimba") && state.isFirstCombatAction) dmgToEnemy += 1
            if (relics.contains("relik_hati_bara")) dmgToEnemy += 1
            if (hasStatus(enemyStatuses, StatusType.RETAK)) {
                dmgToEnemy += if (relics.contains("relik_pelat_retak")) 2 else 1
            }
            if (state.roleId == "bayangan" && (hasStatus(enemyStatuses, StatusType.BUTA) || hasStatus(enemyStatuses, StatusType.LEMAH))) dmgToEnemy += 2
            if (state.roleId == "pawang_bara" && hasStatus(enemyStatuses, StatusType.TERBAKAR)) dmgToEnemy += 2
            dmgToEnemy += repository.getSpecialization(state.specializationId)?.damageBonus ?: 0
            if (isCritSuccess) dmgToEnemy += 2
            enemyHp = (enemyHp - dmgToEnemy).coerceAtLeast(0)
            notes.add("Lawan -$dmgToEnemy HP.")
        }

        if (isCritSuccess) {
            focus = (focus + 1).coerceAtMost(state.maxFocus)
            gold += 3
            notes.add("Kritis 20! (+1 Fokus, +3g)")
        }

        val healBonus = (if (relics.contains("relik_botol_hijau")) 1 else 0) +
            (repository.getSpecialization(state.specializationId)?.healBonus ?: 0)
        if (spec.healPlayer > 0) {
            hp = (hp + spec.healPlayer + healBonus).coerceAtMost(maxHp)
        }
        gold = (gold + spec.goldDelta).coerceAtLeast(0)
        focus = (focus + spec.focusDelta).coerceIn(0, state.maxFocus)
        permanentDmgBuff += spec.damageBuffBonus
        dcReductionNext += spec.dcReductionNext

        // Grant item
        if (!spec.grantItemId.isNullOrBlank()) {
            if (inventory.size < MAX_INVENTORY_SLOTS) {
                inventory = inventory + spec.grantItemId
                notes.add("Dapat ${repository.getItem(spec.grantItemId)?.name ?: spec.grantItemId}.")
            } else {
                gold += 4
                notes.add("Tas penuh, item jadi +4g.")
            }
        }
        // Grant relic (separate list, no 3-slot limit!)
        if (!spec.grantRelicId.isNullOrBlank() && !relics.contains(spec.grantRelicId)) {
            val rDef = repository.getRelic(spec.grantRelicId)
            relics = relics + spec.grantRelicId
            if (rDef != null && rDef.maxHpBonus > 0) {
                maxHp += rDef.maxHpBonus
                hp = (hp + rDef.maxHpBonus).coerceAtMost(maxHp)
            }
            notes.add("Relik baru: ${rDef?.name ?: spec.grantRelicId}!")
        }

        // Apply statuses
        if (spec.addEnemyStatus != null && isCombat && enemyHp > 0) {
            enemyStatuses = upsertStatus(enemyStatuses, spec.addEnemyStatus, spec.statusTurns)
        }
        if (spec.addPlayerStatus != null) {
            playerStatuses = upsertStatus(playerStatuses, spec.addPlayerStatus, spec.statusTurns)
        }

        // Enemy DoTs
        if (isCombat && enemyHp > 0) {
            if (hasStatus(enemyStatuses, StatusType.TERBAKAR)) {
                enemyHp = (enemyHp - 2).coerceAtLeast(0); notes.add("Terbakar -2 HP lawan.")
            }
            if (hasStatus(enemyStatuses, StatusType.RACUN)) {
                enemyHp = (enemyHp - 2).coerceAtLeast(0); notes.add("Racun -2 HP lawan.")
            }
        }

        if (node.type == NodeType.BOSS && !bossPhaseTwo && enemyHp in 1..(node.enemyMaxHp / 2)) {
            bossPhaseTwo = true
            notes.add("FASE 2 DIMULAI! Bos mengamuk!")
        }

        // Player damage on fail / crit fail
        var dmgToPlayer = spec.damagePlayer
        if (isCritFail) dmgToPlayer = if (dmgToPlayer == 0) 2 else dmgToPlayer + 1
        if (dmgToPlayer > 0 && isCombat && !isSuccess) {
            dmgToPlayer = (dmgToPlayer - getDamageMitigation(state)).coerceAtLeast(1)
        }
        if (dmgToPlayer > 0) {
            // Loyal companion (4–5) saves player from fatal blow once
            val savior = if (hp - dmgToPlayer <= 0) companions.firstOrNull { it.loyalty >= 4 } else null
            if (savior != null) {
                hp = 1
                companions = companions.map { if (it.id == savior.id) it.copy(loyalty = 3) else it }
                val sName = repository.getCompanion(savior.id)?.name ?: savior.id
                notes.add("$sName menahan serangan fatal! Kamu selamat dengan 1 HP!")
            } else {
                hp = (hp - dmgToPlayer).coerceAtLeast(0)
                notes.add("Kamu -$dmgToPlayer HP.")
            }
        }

        // Player DoTs
        if (hp > 0 && hasStatus(playerStatuses, StatusType.TERBAKAR)) {
            val burn = if (relics.contains("relik_hati_bara")) 0 else 1
            if (burn > 0) { hp = (hp - burn).coerceAtLeast(0); notes.add("Terbakar -$burn HP.") }
        }
        if (hp > 0 && hasStatus(playerStatuses, StatusType.RACUN)) {
            val resist = (if (state.roleId == "tabib_rimba") 1 else 0) +
                (if (relics.contains("relik_botol_hijau")) 1 else 0) +
                companions.sumOf { repository.getCompanion(it.id)?.poisonResistance ?: 0 }
            val poisonDmg = (2 - resist).coerceAtLeast(0)
            if (poisonDmg > 0) { hp = (hp - poisonDmg).coerceAtLeast(0); notes.add("Racun -$poisonDmg HP.") }
        }

        // Tick statuses and cooldowns
        playerStatuses = tickStatuses(playerStatuses)
        enemyStatuses = tickStatuses(enemyStatuses)
        val nextSkillCds = state.skillCooldowns.mapValues { (_, v) -> (v - 1).coerceAtLeast(0) }.filterValues { it > 0 }
        companions = companions.map { it.copy(assistCooldownLeft = (it.assistCooldownLeft - 1).coerceAtLeast(0)) }

        var nextState = state.copy(
            hp = hp, maxHp = maxHp, focus = focus, gold = gold,
            inventory = inventory, relics = relics,
            companions = companions, formerCompanions = formerCompanions,
            worldFlags = worldFlags, factionScores = factionScores,
            playerStatuses = playerStatuses, enemyHp = enemyHp, enemyStatuses = enemyStatuses,
            bossPhaseTwo = bossPhaseTwo, permanentDamageBuff = permanentDmgBuff,
            nextNodeDcReduction = dcReductionNext,
            skillCooldowns = nextSkillCds,
            isFirstCombatAction = if (isCombat) false else state.isFirstCombatAction,
            lastNarrative = notes.joinToString(" "),
            phase = phase
        )

        if (spec.xpGain > 0) nextState = grantXp(nextState, spec.xpGain)

        // Check betrayal in Chapter 4
        if (node.chapter == 4 && companions.any { it.loyalty == 0 }) {
            val traitor = companions.first { it.loyalty == 0 }
            nextState = nextState.copy(phase = GamePhase.DEFEAT)
            val ending = EndingEvaluator.evaluate(nextState, repository, betrayedByCompanion = true)
            return nextState.copy(
                endingResult = ending,
                lastNarrative = "${repository.getCompanion(traitor.id)?.name ?: "Temanmu"} mengkhianatimu di ambang Kawah!"
            )
        }

        if (nextState.hp <= 0) {
            nextState = nextState.copy(phase = GamePhase.DEFEAT)
            return nextState.copy(endingResult = EndingEvaluator.evaluate(nextState, repository))
        }

        return if (isCombat && nextState.enemyHp <= 0) {
            handleEnemyDefeated(nextState, node, spec.nextNodeId)
        } else if (isCombat) {
            nextState.copy(enemyTurnCount = state.enemyTurnCount + 1)
        } else {
            val nextId = spec.nextNodeId ?: node.nextNodeId
            if (nextId != null) moveToNode(nextState, nextId) else nextState
        }
    }

    private fun handleEnemyDefeated(state: GameState, node: NodeDef, overrideNextId: String? = null): GameState {
        val goldBonus = 6 +
            (if (state.relics.contains("relik_koin_dagang")) 3 else 0) +
            state.companions.sumOf { repository.getCompanion(it.id)?.killGoldBonus ?: 0 }
        var updated = grantXp(
            state.copy(
                gold = state.gold + goldBonus,
                enemiesDefeated = state.enemiesDefeated + 1,
                ultimateUsedThisFight = false,
                skillCooldowns = emptyMap(),
                score = state.score + if (node.type == NodeType.BOSS) 250 else 80
            ),
            node.xpReward
        )

        return if (node.type == NodeType.BOSS) {
            updated = updated.copy(phase = GamePhase.VICTORY, score = updated.score + updated.gold * 2 + updated.level * 40)
            updated.copy(
                endingResult = EndingEvaluator.evaluate(updated, repository),
                lastNarrative = "${updated.lastNarrative} Bos Final tumbang! Kronikmu selesai!"
            )
        } else {
            val nextId = overrideNextId ?: node.nextNodeId
            if (nextId != null) {
                moveToNode(updated, nextId).copy(
                    lastNarrative = "${updated.lastNarrative} Lawan kalah (+${goldBonus}g, +${node.xpReward} XP)!"
                )
            } else updated
        }
    }

    private fun moveToNode(state: GameState, nextId: String): GameState {
        val nextNode = repository.getNode(nextId)
        var pStatuses = state.playerStatuses
        if (nextNode.type == NodeType.BOSS && (state.roleId == "ksatria_sumpah" || state.relics.contains("relik_segel_ordo"))) {
            pStatuses = upsertStatus(pStatuses, StatusType.TERLINDUNGI, 2)
        }
        return state.copy(
            currentNodeId = nextNode.id,
            visitedNodeIds = if (state.visitedNodeIds.contains(nextNode.id)) state.visitedNodeIds else state.visitedNodeIds + nextNode.id,
            enemyName = nextNode.enemyName,
            enemyHp = nextNode.enemyMaxHp,
            enemyMaxHp = nextNode.enemyMaxHp,
            enemyStatuses = emptyList(),
            enemyTurnCount = 0,
            isFirstCombatAction = true,
            bossPhaseTwo = false,
            ultimateUsedThisFight = false,
            playerStatuses = pStatuses
        )
    }

    fun grantXp(state: GameState, amount: Int): GameState {
        if (amount <= 0 || state.level >= MAX_LEVEL) return state
        var newXp = state.xp + amount
        var newLevel = state.level
        var maxHp = state.maxHp
        var hp = state.hp
        var passiveUpgraded = state.passiveUpgraded
        val pending = state.pendingLevelUps.toMutableList()

        while (newLevel < MAX_LEVEL && newXp >= getXpForNextLevel(newLevel)) {
            newLevel += 1
            val rew = repository.levelRewards[newLevel]
            if (rew != null) {
                maxHp += rew.hpGain
                hp = (hp + rew.hpGain).coerceAtMost(maxHp)
                if (rew.passiveUpgrade) passiveUpgraded = true
                if (rew.choices.isNotEmpty() || rew.unlockSpecialization) pending.add(newLevel)
            }
        }
        return state.copy(
            xp = newXp,
            level = newLevel,
            maxHp = maxHp,
            hp = hp,
            passiveUpgraded = passiveUpgraded,
            pendingLevelUps = pending
        )
    }

    fun applyLevelChoice(state: GameState, level: Int, choiceId: String): GameState {
        val rew = repository.levelRewards[level] ?: return state
        val remaining = state.pendingLevelUps.filterNot { it == level }

        if (rew.unlockSpecialization) {
            val spec = repository.getSpecialization(choiceId) ?: return state
            return state.copy(
                specializationId = spec.id,
                maxFocus = state.maxFocus + spec.focusMaxBonus,
                focus = (state.focus + spec.focusMaxBonus).coerceAtMost(state.maxFocus + spec.focusMaxBonus),
                pendingLevelUps = remaining,
                lastNarrative = "Spesialisasi dipilih: ${spec.name}!"
            )
        }

        val ch = rew.choices.firstOrNull { it.id == choiceId } ?: return state
        var maxHp = state.maxHp + ch.hpBonus
        var hp = (state.hp + ch.hpBonus).coerceAtMost(maxHp)
        var maxFocus = state.maxFocus + ch.focusMaxBonus
        var focus = (state.focus + ch.focusMaxBonus).coerceAtMost(maxFocus)
        var dmg = state.permanentDamageBuff + ch.damageBonus
        val bStats = state.bonusStats.toMutableMap()
        if (ch.mainStatBonus > 0) {
            val mainStat = getRole(state).stats.maxByOrNull { it.value }?.key ?: StatType.TNG
            bStats[mainStat] = (bStats[mainStat] ?: 0) + ch.mainStatBonus
        }
        return state.copy(
            maxHp = maxHp, hp = hp, maxFocus = maxFocus, focus = focus,
            permanentDamageBuff = dmg, bonusStats = bStats, pendingLevelUps = remaining,
            lastNarrative = "Berkah Lv $level aktif: ${ch.label}."
        )
    }

    fun useItem(state: GameState, itemId: String): GameState {
        if (!state.inventory.contains(itemId) || state.phase != GamePhase.ACTIVE) return state
        val item = repository.getItem(itemId) ?: return state
        if (item.type != ItemType.CONSUMABLE) {
            return state.copy(lastNarrative = "${item.name} bersifat pasif—efeknya selalu aktif.")
        }
        val node = getCurrentNode(state)
        val inCombat = node.type == NodeType.COMBAT || node.type == NodeType.BOSS
        val healBonus = (if (state.relics.contains("relik_botol_hijau")) 1 else 0) +
            (repository.getSpecialization(state.specializationId)?.healBonus ?: 0)
        var hp = state.hp
        var focus = state.focus
        var enemyHp = state.enemyHp
        var pStatuses = state.playerStatuses
        var eStatuses = state.enemyStatuses
        val inv = state.inventory.toMutableList().apply { remove(itemId) }
        val msg: String

        when (itemId) {
            "perban_kasar" -> {
                hp = (hp + 4 + healBonus).coerceAtMost(state.maxHp)
                pStatuses = pStatuses.filterNot { it.type == StatusType.LEMAH }
                msg = "Perban Kasar dipakai (+${4 + healBonus} HP, Lemah hilang)."
            }
            "ramuan_penyembuh" -> {
                hp = (hp + 7 + healBonus).coerceAtMost(state.maxHp)
                msg = "Ramuan Penyembuh diminum (+${7 + healBonus} HP)."
            }
            "penawar_kabut" -> {
                hp = (hp + 4 + healBonus).coerceAtMost(state.maxHp)
                pStatuses = pStatuses.filterNot { it.type == StatusType.RACUN }
                msg = "Penawar Kabut diminum (Racun bersih, +${4 + healBonus} HP)."
            }
            "eliksir_murni" -> {
                hp = (hp + 11 + healBonus).coerceAtMost(state.maxHp)
                focus = (focus + 1).coerceAtMost(state.maxFocus)
                pStatuses = pStatuses.filterNot { it.type == StatusType.RACUN || it.type == StatusType.LEMAH }
                msg = "Eliksir Murni dipakai (+${11 + healBonus} HP, +1 Fokus, Racun/Lemah bersih)."
            }
            "bubuk_asap" -> {
                focus = (focus + 1).coerceAtMost(state.maxFocus)
                if (inCombat && enemyHp > 0) eStatuses = upsertStatus(eStatuses, StatusType.BUTA, 2)
                msg = "Bubuk Asap meledak (+1 Fokus" + if (inCombat) ", lawan Buta)." else ")."
            }
            "bom_bara" -> {
                if (!inCombat) return state.copy(lastNarrative = "Bom Bara hanya bisa dipakai saat bertarung.")
                val dmg = if (node.type == NodeType.BOSS) 4 else 5
                enemyHp = (enemyHp - dmg).coerceAtLeast(0)
                eStatuses = upsertStatus(eStatuses, StatusType.TERBAKAR, 2)
                msg = "Bom Bara meledak (-$dmg HP lawan, Terbakar)."
            }
            "botol_racun_rawa" -> {
                if (!inCombat) return state.copy(lastNarrative = "Botol Racun hanya bisa dipakai saat bertarung.")
                enemyHp = (enemyHp - 3).coerceAtLeast(0)
                eStatuses = upsertStatus(eStatuses, StatusType.RACUN, 3)
                msg = "Racun Rawa mengenai lawan (-3 HP, Racun 3 giliran)."
            }
            else -> return state
        }
        var next = state.copy(hp = hp, focus = focus, enemyHp = enemyHp, inventory = inv, playerStatuses = pStatuses, enemyStatuses = eStatuses, lastNarrative = msg)
        if (inCombat && enemyHp <= 0) next = handleEnemyDefeated(next, node)
        return next
    }

    fun craftRecipe(state: GameState, recipeId: String): GameState {
        val r = repository.recipes.firstOrNull { it.id == recipeId } ?: return state
        val discount = (if (state.roleId == "pandai_besi") 2 else 0) +
            (if (state.companions.any { it.id == "bima" }) 1 else 0)
        val cost = (r.goldCost - discount).coerceAtLeast(1)
        if (state.gold < cost) return state.copy(lastNarrative = "Emas kurang untuk tempa ${r.name} (butuh ${cost}g).")
        val inv = state.inventory.toMutableList()
        if (!inv.remove(r.ingredientA) || !inv.remove(r.ingredientB)) {
            return state.copy(lastNarrative = "Bahan belum lengkap untuk ${r.name}.")
        }
        inv.add(r.resultItemId)
        return state.copy(
            gold = state.gold - cost,
            inventory = inv,
            lastNarrative = "Tempa berhasil! Memperoleh ${repository.getItem(r.resultItemId)?.name ?: r.name} (-${cost}g)."
        )
    }

    fun buyItem(state: GameState, itemId: String): GameState {
        val item = repository.getItem(itemId) ?: return state
        val discount = if (state.companions.any { it.id == "nadia" }) 2 else 0
        val price = (item.price - discount).coerceAtLeast(2)
        if (state.gold < price) return state.copy(lastNarrative = "Emas tidak cukup untuk ${item.name} (${price}g).")
        if (state.inventory.size >= MAX_INVENTORY_SLOTS) return state.copy(lastNarrative = "Tas penuh (maks $MAX_INVENTORY_SLOTS slot)!")
        return state.copy(
            gold = state.gold - price,
            inventory = state.inventory + itemId,
            lastNarrative = "Membeli ${item.name} (-${price}g)."
        )
    }

    fun recordRunToGallery(gallery: GalleryProgress, state: GameState): GalleryProgress {
        val ending = state.endingResult ?: return gallery
        val isWin = state.phase == GamePhase.VICTORY
        val wins = gallery.roleWins.toMutableMap()
        if (isWin) wins[state.roleId] = (wins[state.roleId] ?: 0) + 1
        val compEpis = gallery.unlockedCompanionEpilogues + state.companions.map { it.id }
        val entry = RunHistoryEntry(
            timestampMs = System.currentTimeMillis(),
            roleId = state.roleId,
            endingId = ending.mainEnding.id,
            endingTitle = ending.mainEnding.title,
            level = state.level,
            score = state.score,
            isVictory = isWin,
            isDaily = !state.dailySeed.isNullOrBlank()
        )
        val bestDate = if (!state.dailySeed.isNullOrBlank() && state.score >= gallery.dailyBestScore) state.dailySeed else gallery.dailyBestDate
        val bestScore = if (!state.dailySeed.isNullOrBlank() && state.score >= gallery.dailyBestScore) state.score else gallery.dailyBestScore
        return gallery.copy(
            unlockedEndings = gallery.unlockedEndings + ending.mainEnding.id,
            roleWins = wins,
            discoveredRelics = gallery.discoveredRelics + state.relics,
            discoveredItems = gallery.discoveredItems + state.inventory,
            unlockedCompanionEpilogues = compEpis,
            totalCrits = gallery.totalCrits + state.critsRolled,
            totalEnemiesDefeated = gallery.totalEnemiesDefeated + state.enemiesDefeated,
            quietChapter2Clear = gallery.quietChapter2Clear || state.worldFlags.contains("bab2_diam_diam"),
            dailyBestDate = bestDate,
            dailyBestScore = bestScore,
            history = (listOf(entry) + gallery.history).take(20)
        )
    }

    private fun hasStatus(list: List<StatusEffect>, type: StatusType): Boolean =
        list.any { it.type == type && it.turnsRemaining > 0 }

    private fun upsertStatus(list: List<StatusEffect>, type: StatusType, turns: Int): List<StatusEffect> =
        list.filterNot { it.type == type } + StatusEffect(type, turns.coerceAtLeast(1))

    private fun tickStatuses(list: List<StatusEffect>): List<StatusEffect> =
        list.mapNotNull { if (it.turnsRemaining - 1 > 0) it.copy(turnsRemaining = it.turnsRemaining - 1) else null }
}
