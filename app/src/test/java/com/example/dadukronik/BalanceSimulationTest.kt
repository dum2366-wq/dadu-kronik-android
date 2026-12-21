package com.example.dadukronik

import com.example.dadukronik.engine.ContentRepository
import com.example.dadukronik.engine.DiceRoller
import com.example.dadukronik.engine.RuleEngine
import com.example.dadukronik.model.GamePhase
import com.example.dadukronik.model.NodeType
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class BalanceSimulationTest {

    @Test
    fun simulate480RunsAcrossAll8Roles_reportBalanceMetrics() {
        val dir = File("src/main/assets").takeIf { it.exists() } ?: File("app/src/main/assets")
        val repo = ContentRepository.fromDirectory(dir)
        val runsPerRole = 60 // 60 * 8 = 480 runs
        val totalWinsByRole = LinkedHashMap<String, Int>()
        val ch4Levels = mutableListOf<Int>()
        val normalFightTurns = mutableListOf<Int>()
        val miniBossTurns = mutableListOf<Int>()
        val finalBossTurns = mutableListOf<Int>()
        val bossesReached = mutableSetOf<String>()

        for ((roleIdx, role) in repo.allRoles.withIndex()) {
            var wins = 0
            for (r in 0 until runsPerRole) {
                val rng = Random(10_000L + roleIdx * 1000L + r)
                val engine = RuleEngine(repo, DiceRoller { rng.nextInt(1, 21) })
                var state = engine.startNewGame(role.id, freeActionQuota = 5)
                var enteredCh4 = false
                var fightStartNode = ""
                var fightTurns = 0
                var guard = 0

                while (state.phase == GamePhase.ACTIVE && guard < 120) {
                    guard++
                    // Auto pick pending level-ups
                    while (state.pendingLevelUps.isNotEmpty()) {
                        val lv = state.pendingLevelUps.first()
                        val rew = repo.levelRewards[lv] ?: break
                        val choiceId = if (rew.unlockSpecialization) {
                            val specs = repo.getSpecializationsForRole(state.roleId)
                            specs[r % specs.size].id
                        } else {
                            rew.choices[r % rew.choices.size].id
                        }
                        state = engine.applyLevelChoice(state, lv, choiceId)
                    }

                    val node = engine.getCurrentNode(state)
                    if (!enteredCh4 && node.chapter == 4) {
                        enteredCh4 = true
                        ch4Levels.add(state.level)
                    }
                    if (node.type == NodeType.BOSS) bossesReached.add(node.id)

                    if (node.id != fightStartNode) {
                        if (fightStartNode.isNotEmpty() && fightTurns > 0) {
                            val prev = repo.getNode(fightStartNode)
                            when {
                                prev.type == NodeType.BOSS -> finalBossTurns.add(fightTurns)
                                prev.enemyMaxHp >= 20 -> miniBossTurns.add(fightTurns)
                                prev.type == NodeType.COMBAT -> normalFightTurns.add(fightTurns)
                            }
                        }
                        fightStartNode = node.id
                        fightTurns = 0
                    }

                    // Use healing consumable when low HP
                    if (state.hp <= state.maxHp * 0.45f) {
                        val healItem = state.inventory.firstOrNull {
                            it == "eliksir_murni" || it == "ramuan_penyembuh" || it == "perban_kasar" || it == "penawar_kabut"
                        }
                        if (healItem != null) {
                            state = engine.useItem(state, healItem)
                            continue
                        }
                    }

                    // If paused for reroll, spend Focus if available
                    if (state.canReroll) {
                        state = if (state.focus >= 1) engine.rerollWithFocus(state) else engine.acceptFailedRoll(state)
                        if (node.type == NodeType.COMBAT || node.type == NodeType.BOSS) fightTurns++
                        continue
                    }

                    // In combat, occasionally use companion assist or unlocked skill
                    if (node.type == NodeType.COMBAT || node.type == NodeType.BOSS) {
                        val readyComp = state.companions.firstOrNull { it.assistCooldownLeft == 0 }
                        if (readyComp != null) {
                            state = engine.executeCompanionAssist(state, readyComp.id)
                            continue
                        }
                        val usableSkill = engine.getUnlockedSkills(state).lastOrNull {
                            (state.skillCooldowns[it.id] ?: 0) == 0 &&
                                state.focus >= it.focusCost &&
                                !(it.isUltimate && state.ultimateUsedThisFight)
                        }
                        if (usableSkill != null && (state.enemyHp >= 10 || usableSkill.isUltimate)) {
                            state = engine.executeSkill(state, usableSkill)
                            fightTurns++
                            continue
                        }
                    }

                    // Choose best stat check action or random branch action
                    val affordable = node.actions.filter { it.goldCost <= state.gold && (it.hpCost == 0 || state.hp > it.hpCost + 2) }
                    val pool = if (affordable.isNotEmpty()) affordable else node.actions
                    val action = if (node.type == NodeType.COMBAT || node.type == NodeType.BOSS) {
                        pool.maxByOrNull { a ->
                            val st = a.stat
                            if (st == null) 0 else engine.getEffectiveStatBonus(state, st) * 10 - a.dc
                        } ?: pool.first()
                    } else {
                        pool[rng.nextInt(pool.size)]
                    }
                    state = engine.executeAction(state, action)
                    if (node.type == NodeType.COMBAT || node.type == NodeType.BOSS) fightTurns++
                }

                if (fightStartNode.isNotEmpty() && fightTurns > 0) {
                    val prev = repo.getNode(fightStartNode)
                    if (prev.type == NodeType.BOSS) finalBossTurns.add(fightTurns)
                }
                if (state.phase == GamePhase.VICTORY) wins++
            }
            totalWinsByRole[role.id] = wins
        }

        val avgNormal = normalFightTurns.average()
        val avgMini = miniBossTurns.average()
        val avgBoss = finalBossTurns.average()
        val avgCh4Lv = ch4Levels.average()

        println("=== BALANCE SIMULATION (480 runs, 60/role) ===")
        for ((roleId, w) in totalWinsByRole) {
            val pct = w * 100.0 / runsPerRole
            println("Role $roleId: $w/$runsPerRole (${"%.1f".format(pct)}%)")
        }
        println("Avg Normal Fight Turns: ${"%.2f".format(avgNormal)} (n=${normalFightTurns.size})")
        println("Avg Mini-Boss Turns: ${"%.2f".format(avgMini)} (n=${miniBossTurns.size})")
        println("Avg Final Boss Turns: ${"%.2f".format(avgBoss)} (n=${finalBossTurns.size})")
        println("Avg Level Entering Ch4: ${"%.2f".format(avgCh4Lv)} (n=${ch4Levels.size})")
        println("Final Bosses Reached: $bossesReached")

        assertTrue("Semua 3 Bos Final harus terjangkau", bossesReached.size == 3)
    }
}
