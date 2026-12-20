package com.example.dadukronik.engine

import com.example.dadukronik.model.ActionOption
import com.example.dadukronik.model.CharacterClass
import com.example.dadukronik.model.DiceOutcome
import com.example.dadukronik.model.EffectSpec
import com.example.dadukronik.model.EnemyIntent
import com.example.dadukronik.model.FreeActionPlan
import com.example.dadukronik.model.GamePhase
import com.example.dadukronik.model.GameState
import com.example.dadukronik.model.NodeDef
import com.example.dadukronik.model.NodeType
import com.example.dadukronik.model.StatType
import com.example.dadukronik.model.StatusEffect
import com.example.dadukronik.model.StatusType

class RuleEngine(
    private val repository: ScenarioRepository,
    private val diceRoller: DiceRoller = RandomDiceRoller()
) {
    companion object {
        const val MAX_INVENTORY_SLOTS = 3
        const val MAX_FOCUS = 3
    }

    fun startNewGame(characterClass: CharacterClass, freeActionQuota: Int = 5): GameState {
        val startNode = repository.firstNode()
        return GameState(
            characterClass = characterClass,
            currentNodeId = startNode.id,
            visitedNodeIds = listOf(startNode.id),
            hp = characterClass.baseHp,
            maxHp = characterClass.baseHp,
            focus = characterClass.baseFocus.coerceAtMost(MAX_FOCUS),
            maxFocus = MAX_FOCUS,
            gold = characterClass.baseGold,
            inventory = listOf(characterClass.startingItemId),
            enemyName = startNode.enemyName,
            enemyHp = startNode.enemyMaxHp,
            enemyMaxHp = startNode.enemyMaxHp,
            freeActionsRemaining = freeActionQuota,
            freeActionsMax = freeActionQuota,
            memoryBullets = listOf("Ekspedisi dimulai sebagai ${characterClass.displayName}."),
            lastNarrative = startNode.introText,
            phase = GamePhase.ACTIVE
        )
    }

    fun getCurrentNode(state: GameState): NodeDef = repository.getNode(state.currentNodeId)

    fun getNextEnemyIntent(state: GameState): EnemyIntent? {
        val node = getCurrentNode(state)
        if (node.enemyIntents.isEmpty() || state.enemyHp <= 0) return null
        val index = if (state.bossPhaseTwo && node.type == NodeType.BOSS) {
            (state.enemyTurnCount % 2) + 1 // Heavier phase 2 intents
        } else {
            state.enemyTurnCount % node.enemyIntents.size
        }
        return node.enemyIntents[index.coerceIn(0, node.enemyIntents.lastIndex)]
    }

    fun getEffectiveStatBonus(state: GameState, stat: StatType): Int {
        val base = state.characterClass.stats[stat] ?: 0
        val itemBonus = state.inventory.sumOf { itemId ->
            val def = ItemCatalog.get(itemId)
            if (def?.statBonus == stat) def.bonusValue else 0
        }
        return base + itemBonus
    }

    fun getSituationalBonus(state: GameState, isReroll: Boolean = false): Int {
        var bonus = 0
        val node = getCurrentNode(state)
        val inCombat = node.type == NodeType.COMBAT || node.type == NodeType.BOSS

        // Pemburu passive: +1 on first action in each combat
        if (state.characterClass == CharacterClass.PEMBURU && inCombat && state.isFirstCombatAction) {
            bonus += 1
        }
        // Cendekia passive: +1 on reroll result
        if (state.characterClass == CharacterClass.CENDEKIA && isReroll) {
            bonus += 1
        }
        // Player statuses
        if (hasStatus(state.playerStatuses, StatusType.BENTENG)) bonus += 1
        if (hasStatus(state.playerStatuses, StatusType.LEMAH)) bonus -= 1
        if (hasStatus(state.playerStatuses, StatusType.LUMPUH)) bonus -= 1
        // Enemy blinded helps player
        if (inCombat && hasStatus(state.enemyStatuses, StatusType.BUTA)) bonus += 2
        return bonus
    }

    fun executeAction(
        state: GameState,
        action: ActionOption,
        isFreeAction: Boolean = false,
        intentTag: String = action.id
    ): GameState {
        if (state.phase != GamePhase.ACTIVE) return state

        // Check costs
        if (action.goldCost > 0 && state.gold < action.goldCost) {
            return state.copy(lastNarrative = "Emasmu tidak cukup! Butuh ${action.goldCost} Emas.")
        }
        var working = state.copy(
            gold = (state.gold - action.goldCost).coerceAtLeast(0),
            hp = (state.hp - action.hpCost).coerceAtLeast(1)
        )

        // Direct auto-success actions (Camp rest, Altar sacrifice)
        if (action.stat == null) {
            val updated = applyEffect(working, action.onSuccess, isSuccess = true, isCritSuccess = false, isCritFail = false)
            val mem = MemoryLedger.append(updated.memoryBullets, "${getCurrentNode(state).title}: ${action.label}")
            return updated.copy(
                memoryBullets = mem,
                lastOutcome = null,
                turnsTaken = state.turnsTaken + 1
            )
        }

        val node = getCurrentNode(working)
        val effectiveDc = (action.dc - working.nextNodeDcReduction).coerceIn(8, 18)
        val roll = diceRoller.rollD20()
        val statBonus = working.characterClass.stats[action.stat] ?: 0
        val itemBonus = working.inventory.sumOf { itemId ->
            val def = ItemCatalog.get(itemId)
            if (def?.statBonus == action.stat) def.bonusValue else 0
        }
        val sitBonus = getSituationalBonus(working, isReroll = false)
        val total = roll + statBonus + itemBonus + sitBonus

        val isCritSuccess = roll == 20
        val isCritFail = roll == 1
        val isSuccess = isCritSuccess || (!isCritFail && total >= effectiveDc)

        val outcome = DiceOutcome(
            actionId = action.id,
            actionLabel = action.label,
            stat = action.stat,
            rawRoll = roll,
            statBonus = statBonus,
            itemBonus = itemBonus,
            situationalBonus = sitBonus,
            dc = effectiveDc,
            total = total,
            isSuccess = isSuccess,
            isCritSuccess = isCritSuccess,
            isCritFail = isCritFail,
            isReroll = false,
            intentTag = intentTag,
            pendingEffect = action,
            wasFreeAction = isFreeAction
        )

        // Consume free action quota if applicable
        if (isFreeAction && working.freeActionsRemaining > 0) {
            working = working.copy(freeActionsRemaining = working.freeActionsRemaining - 1)
        }

        // Pause before applying fail penalty if player can reroll!
        // Still apply immediately if Nat 20, Success, or player has no Focus to reroll.
        val canHoldForReroll = !isSuccess && !isCritSuccess && working.focus > 0
        if (canHoldForReroll) {
            val preview = if (isCritFail) {
                "Natural 1! Lemparan kritis gagal. Gunakan 1 Fokus untuk Lempar Ulang, atau terima nasibmu."
            } else {
                "Lemparan meleset ($total vs DC $effectiveDc). Kamu bisa pakai 1 Fokus untuk Lempar Ulang!"
            }
            return working.copy(
                lastOutcome = outcome.copy(narrative = preview),
                lastNarrative = preview,
                nextNodeDcReduction = 0
            )
        }

        return commitOutcome(working, outcome, action)
    }

    fun executeFreeAction(state: GameState, plan: FreeActionPlan): GameState {
        if (!plan.allowed) {
            return state.copy(
                lastNarrative = plan.rejectionMessage ?: plan.shortReason
            )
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
                statusTurns = 2,
                narrativeText = "Trik cerdikmu berhasil! ${plan.shortReason}"
            ),
            onFail = EffectSpec(
                damagePlayer = plan.damagePlayerOnFail,
                addPlayerStatus = plan.addPlayerStatusOnFail,
                statusTurns = 1,
                narrativeText = "Rencanamu gagal di saat genting! ${plan.shortReason}"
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
        val total = roll + prev.statBonus + prev.itemBonus + sitBonus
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

        val afterFocus = state.copy(focus = (state.focus - 1).coerceAtLeast(0))
        return commitOutcome(afterFocus, updatedOutcome, action)
    }

    fun acceptFailedRoll(state: GameState): GameState {
        val prev = state.lastOutcome ?: return state
        val action = prev.pendingEffect ?: return state
        if (prev.isSuccess || state.phase != GamePhase.ACTIVE) return state
        return commitOutcome(state, prev, action)
    }

    private fun commitOutcome(state: GameState, outcome: DiceOutcome, action: ActionOption): GameState {
        val spec = if (outcome.isSuccess) action.onSuccess else action.onFail
        val applied = applyEffect(
            state = state.copy(nextNodeDcReduction = 0),
            spec = spec,
            isSuccess = outcome.isSuccess,
            isCritSuccess = outcome.isCritSuccess,
            isCritFail = outcome.isCritFail
        )

        val node = getCurrentNode(state)
        val memTag = when {
            outcome.isCritSuccess -> "${node.title}: Kritis 20 (${action.stat?.code ?: ""})"
            outcome.isCritFail -> "${node.title}: Gagal Kritis 1"
            outcome.isSuccess -> "${node.title}: Berhasil (${action.label.take(28)})"
            else -> "${node.title}: Gagal (${action.label.take(28)})"
        }

        val finalOutcome = outcome.copy(
            enemyDamageDealt = (state.enemyHp - applied.enemyHp).coerceAtLeast(0),
            playerDamageTaken = (state.hp - applied.hp).coerceAtLeast(0),
            playerHealed = (applied.hp - state.hp).coerceAtLeast(0),
            goldDelta = applied.gold - state.gold,
            focusDelta = applied.focus - state.focus,
            appliedEnemyStatus = spec.addEnemyStatus,
            appliedPlayerStatus = spec.addPlayerStatus,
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
        var focus = state.focus
        var gold = state.gold
        var enemyHp = state.enemyHp
        var inventory = state.inventory
        var playerStatuses = state.playerStatuses
        var enemyStatuses = state.enemyStatuses
        var permanentDmgBuff = state.permanentDamageBuff
        var dcReductionNext = state.nextNodeDcReduction
        var bossPhaseTwo = state.bossPhaseTwo
        var phase = state.phase
        var narrativeParts = mutableListOf<String>()

        if (spec.narrativeText.isNotBlank()) {
            narrativeParts.add(spec.narrativeText)
        }

        // Enemy damage calculation
        var dmgToEnemy = spec.damageEnemy
        if (dmgToEnemy > 0) {
            dmgToEnemy += permanentDmgBuff
            if (inventory.contains("belati_tajam")) dmgToEnemy += 1
            if (isCritSuccess) dmgToEnemy += 2
            enemyHp = (enemyHp - dmgToEnemy).coerceAtLeast(0)
            narrativeParts.add("Lawan menerima $dmgToEnemy damage.")
        }

        // Critical success bonus
        if (isCritSuccess) {
            focus = (focus + 1).coerceAtMost(MAX_FOCUS)
            gold += 3
            narrativeParts.add("Kritis! (+1 Fokus, +3 Emas)")
        }

        // Player healing
        if (spec.healPlayer > 0) {
            hp = (hp + spec.healPlayer).coerceAtMost(state.maxHp)
        }

        // Gold & focus deltas
        gold = (gold + spec.goldDelta).coerceAtLeast(0)
        focus = (focus + spec.focusDelta).coerceIn(0, MAX_FOCUS)
        permanentDmgBuff += spec.damageBuffBonus
        dcReductionNext += spec.dcReductionNext

        // Grant item (max 3 slots)
        if (!spec.grantItemId.isNullOrBlank()) {
            if (inventory.size < MAX_INVENTORY_SLOTS) {
                inventory = inventory + spec.grantItemId
                val itemName = ItemCatalog.get(spec.grantItemId)?.name ?: spec.grantItemId
                narrativeParts.add("Memperoleh $itemName.")
            } else {
                gold += 4
                narrativeParts.add("Tas penuh! Item ditukar menjadi +4 Emas.")
            }
        }

        // Add statuses
        if (spec.addEnemyStatus != null && isCombat && enemyHp > 0) {
            enemyStatuses = upsertStatus(enemyStatuses, spec.addEnemyStatus, spec.statusTurns)
        }
        if (spec.addPlayerStatus != null) {
            playerStatuses = upsertStatus(playerStatuses, spec.addPlayerStatus, spec.statusTurns)
        }

        // Enemy burn DoT tick
        if (isCombat && enemyHp > 0 && hasStatus(enemyStatuses, StatusType.TERBAKAR)) {
            enemyHp = (enemyHp - 2).coerceAtLeast(0)
            narrativeParts.add("Status Terbakar melukai lawan -2 HP.")
        }

        // Boss phase 2 check
        if (node.type == NodeType.BOSS && !bossPhaseTwo && enemyHp in 1..(node.enemyMaxHp / 2)) {
            bossPhaseTwo = true
            narrativeParts.add("Raksasa Abu mengamuk! Fase 2 dimulai!")
        }

        // Player damage on fail / crit fail
        var dmgToPlayer = spec.damagePlayer
        if (isCritFail && dmgToPlayer == 0) {
            dmgToPlayer = 2
        } else if (isCritFail) {
            dmgToPlayer += 1
        }
        if (dmgToPlayer > 0 && isCombat && !isSuccess) {
            if (state.characterClass == CharacterClass.PEJUANG) {
                dmgToPlayer = (dmgToPlayer - 1).coerceAtLeast(1)
            }
            if (inventory.contains("jimat_besi")) {
                dmgToPlayer = (dmgToPlayer - 1).coerceAtLeast(1)
            }
            if (hasStatus(playerStatuses, StatusType.BENTENG)) {
                dmgToPlayer = (dmgToPlayer - 1).coerceAtLeast(1)
            }
            if (hasStatus(enemyStatuses, StatusType.LEMAH)) {
                dmgToPlayer = (dmgToPlayer - 1).coerceAtLeast(1)
            }
        }
        if (dmgToPlayer > 0) {
            hp = (hp - dmgToPlayer).coerceAtLeast(0)
            narrativeParts.add("Kamu kehilangan $dmgToPlayer HP.")
        }

        // Player burn DoT tick
        if (hp > 0 && hasStatus(playerStatuses, StatusType.TERBAKAR)) {
            hp = (hp - 1).coerceAtLeast(0)
            narrativeParts.add("Api kecil membakarmu (-1 HP).")
        }

        // Decrement status durations
        playerStatuses = tickStatuses(playerStatuses)
        enemyStatuses = tickStatuses(enemyStatuses)

        // Advance node / check victory or defeat
        var currentNodeId = state.currentNodeId
        var visited = state.visitedNodeIds
        var enemyName = state.enemyName
        var enemyMaxHp = state.enemyMaxHp
        var enemyTurnCount = state.enemyTurnCount
        var isFirstCombatAction = if (isCombat) false else state.isFirstCombatAction

        if (hp <= 0) {
            phase = GamePhase.DEFEAT
            narrativeParts.add("Langkahmu terhenti di Hutan Abu...")
        } else if (isCombat && enemyHp <= 0) {
            if (node.type == NodeType.BOSS) {
                phase = GamePhase.VICTORY
                narrativeParts.add("Raksasa Abu tumbang menjadi debu emas! Gerbang Fajar terbuka lebar!")
            } else {
                gold += 6
                val nextId = spec.nextNodeId ?: node.nextNodeId
                if (nextId != null) {
                    val nextNode = repository.getNode(nextId)
                    currentNodeId = nextNode.id
                    visited = if (visited.contains(nextNode.id)) visited else visited + nextNode.id
                    enemyName = nextNode.enemyName
                    enemyHp = nextNode.enemyMaxHp
                    enemyMaxHp = nextNode.enemyMaxHp
                    enemyStatuses = emptyList()
                    enemyTurnCount = 0
                    isFirstCombatAction = true
                    narrativeParts.add("Lawan kalah (+6 Emas)! Lanjut ke: ${nextNode.title}.")
                }
            }
        } else if (isCombat) {
            enemyTurnCount += 1
        } else {
            val nextId = spec.nextNodeId ?: node.nextNodeId
            if (nextId != null) {
                val nextNode = repository.getNode(nextId)
                currentNodeId = nextNode.id
                visited = if (visited.contains(nextNode.id)) visited else visited + nextNode.id
                enemyName = nextNode.enemyName
                enemyHp = nextNode.enemyMaxHp
                enemyMaxHp = nextNode.enemyMaxHp
                enemyStatuses = emptyList()
                enemyTurnCount = 0
                isFirstCombatAction = true
            }
        }

        return state.copy(
            currentNodeId = currentNodeId,
            visitedNodeIds = visited,
            hp = hp,
            focus = focus,
            gold = gold,
            inventory = inventory,
            playerStatuses = playerStatuses,
            enemyName = enemyName,
            enemyHp = enemyHp,
            enemyMaxHp = enemyMaxHp,
            enemyStatuses = enemyStatuses,
            enemyTurnCount = enemyTurnCount,
            isFirstCombatAction = isFirstCombatAction,
            bossPhaseTwo = bossPhaseTwo,
            permanentDamageBuff = permanentDmgBuff,
            nextNodeDcReduction = dcReductionNext,
            lastNarrative = narrativeParts.joinToString(" "),
            phase = phase
        )
    }

    fun useItem(state: GameState, itemId: String): GameState {
        if (!state.inventory.contains(itemId) || state.phase != GamePhase.ACTIVE) return state
        val item = ItemCatalog.get(itemId) ?: return state
        if (item.type != com.example.dadukronik.model.ItemType.CONSUMABLE) {
            return state.copy(lastNarrative = "${item.name} adalah item pasif—efeknya selalu aktif di tas.")
        }

        val node = getCurrentNode(state)
        val inCombat = node.type == NodeType.COMBAT || node.type == NodeType.BOSS
        var hp = state.hp
        var focus = state.focus
        var enemyHp = state.enemyHp
        var playerStatuses = state.playerStatuses
        var enemyStatuses = state.enemyStatuses
        val remainingInv = state.inventory.toMutableList().apply { remove(itemId) }
        val msg: String

        when (itemId) {
            "perban_kasar" -> {
                hp = (hp + 4).coerceAtMost(state.maxHp)
                playerStatuses = playerStatuses.filterNot { it.type == StatusType.LEMAH }
                msg = "Perban Kasar dipakai: +4 HP dan status Lemah hilang."
            }
            "ramuan_penyembuh" -> {
                hp = (hp + 7).coerceAtMost(state.maxHp)
                msg = "Ramuan Penyembuh diminum: +7 HP pulih seketika."
            }
            "bubuk_asap" -> {
                focus = (focus + 1).coerceAtMost(MAX_FOCUS)
                if (inCombat && enemyHp > 0) {
                    enemyStatuses = upsertStatus(enemyStatuses, StatusType.BUTA, 2)
                    msg = "Bubuk Asap meledak! Lawan Buta (2 giliran) & kamu +1 Fokus."
                } else {
                    msg = "Bubuk Asap disiagakan: +1 Fokus."
                }
            }
            "bom_bara" -> {
                if (inCombat && enemyHp > 0) {
                    val dmg = if (node.type == NodeType.BOSS) 4 else 5
                    enemyHp = (enemyHp - dmg).coerceAtLeast(0)
                    enemyStatuses = upsertStatus(enemyStatuses, StatusType.TERBAKAR, 2)
                    msg = "Bom Bara menghantam lawan (-$dmg HP, Terbakar 2 giliran)!"
                } else {
                    remainingInv.add(itemId)
                    return state.copy(lastNarrative = "Bom Bara hanya bisa dipakai saat bertarung.")
                }
            }
            else -> return state
        }

        var nextState = state.copy(
            hp = hp,
            focus = focus,
            enemyHp = enemyHp,
            inventory = remainingInv,
            playerStatuses = playerStatuses,
            enemyStatuses = enemyStatuses,
            lastNarrative = msg,
            memoryBullets = MemoryLedger.append(state.memoryBullets, "Pakai ${item.name}")
        )

        if (inCombat && enemyHp <= 0) {
            if (node.type == NodeType.BOSS) {
                nextState = nextState.copy(
                    phase = GamePhase.VICTORY,
                    lastNarrative = "$msg Raksasa Abu tumbang oleh bara! Gerbang Fajar terbuka!"
                )
            } else {
                val nextNode = node.nextNodeId?.let { repository.getNode(it) }
                if (nextNode != null) {
                    nextState = nextState.copy(
                        currentNodeId = nextNode.id,
                        visitedNodeIds = if (nextState.visitedNodeIds.contains(nextNode.id)) nextState.visitedNodeIds else nextState.visitedNodeIds + nextNode.id,
                        gold = nextState.gold + 6,
                        enemyName = nextNode.enemyName,
                        enemyHp = nextNode.enemyMaxHp,
                        enemyMaxHp = nextNode.enemyMaxHp,
                        enemyStatuses = emptyList(),
                        enemyTurnCount = 0,
                        isFirstCombatAction = true,
                        lastNarrative = "$msg Lawan tumbang (+6 Emas)! Lanjut ke ${nextNode.title}."
                    )
                }
            }
        }
        return nextState
    }

    fun buyItem(state: GameState, itemId: String): GameState {
        val item = ItemCatalog.get(itemId) ?: return state
        if (state.gold < item.price) {
            return state.copy(lastNarrative = "Emas tidak cukup untuk membeli ${item.name} (${item.price} Emas).")
        }
        if (state.inventory.size >= MAX_INVENTORY_SLOTS) {
            return state.copy(lastNarrative = "Tas penuh (maks. $MAX_INVENTORY_SLOTS slot)!")
        }
        return state.copy(
            gold = state.gold - item.price,
            inventory = state.inventory + itemId,
            lastNarrative = "Berhasil membeli ${item.name} (-${item.price} Emas)."
        )
    }

    private fun hasStatus(list: List<StatusEffect>, type: StatusType): Boolean =
        list.any { it.type == type && it.turnsRemaining > 0 }

    private fun upsertStatus(list: List<StatusEffect>, type: StatusType, turns: Int): List<StatusEffect> {
        val filtered = list.filterNot { it.type == type }
        return filtered + StatusEffect(type, turns.coerceAtLeast(1))
    }

    private fun tickStatuses(list: List<StatusEffect>): List<StatusEffect> =
        list.mapNotNull {
            val next = it.turnsRemaining - 1
            if (next > 0) it.copy(turnsRemaining = next) else null
        }
}
