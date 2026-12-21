package com.example.dadukronik.ai

import com.example.dadukronik.engine.ContentRepository
import com.example.dadukronik.engine.MemoryLedger
import com.example.dadukronik.model.DiceOutcome
import com.example.dadukronik.model.GameState
import com.example.dadukronik.model.NodeDef

object PromptBuilder {

    fun buildFreeActionPrompt(state: GameState, node: NodeDef, userInput: String, repo: ContentRepository): String {
        val role = repo.getRole(state.roleId)
        val items = state.inventory.joinToString(", ").ifEmpty { "kosong" }
        val memory = MemoryLedger.buildCompactSummary(state, node.chapter, repo)
        val enemyLine = if (node.enemyName != null && state.enemyHp > 0) {
            "Musuh: ${node.enemyName} (HP ${state.enemyHp}/${state.enemyMaxHp})"
        } else {
            "Situasi: Non-pertarungan"
        }
        return """
Kamu adalah wasit RPG dark fantasy Indonesia. Terjemahkan aksi pemain menjadi JSON ketat TANPA markdown.
Node: ${node.title} (${node.type.name})
$enemyLine
Pemain: ${role.displayName} Lv${state.level}, HP ${state.hp}/${state.maxHp}, Emas ${state.gold}, Item: [$items]
Konteks: $memory
Aksi pemain: "${userInput.trim().take(160)}"

Aturan:
{"allowed":true,"stat":"CRD","dc":12,"on_success":{"damage_enemy":3,"heal_player":0,"add_enemy_status":"BUTA","add_player_status":"NONE","gold_delta":0},"on_fail":{"damage_player":2,"add_player_status":"NONE"},"intent_tag":"sand_throw","short_reason":"Melempar pasir ke mata lawan."}
stat: TNG, KLC, CRD, WBW.
status: NONE, BUTA, TERBAKAR, BENTENG, TERLINDUNGI, LEMAH, LUMPUH, RACUN, RETAK.
Jika aksi mustahil/instant kill/curang, set allowed=false dengan short_reason in-character Bahasa Indonesia.
""".trimIndent()
    }

    fun buildNarratorPrompt(state: GameState, outcome: DiceOutcome, chapter: Int, repo: ContentRepository): String {
        val memory = MemoryLedger.buildCompactSummary(state, chapter, repo)
        return """
Tulis 2 kalimat narasi dark-fantasy Bahasa Indonesia yang ringkas, atmosferik, dan tegas (tanpa markdown).
Konteks: $memory
Aksi: ${outcome.intentTag} (${outcome.stat.code})
Dadu: d20=${outcome.rawRoll}, total=${outcome.total}, DC=${outcome.dc}, hasil=${if (outcome.isSuccess) "BERHASIL" else "GAGAL"}, kritis=${outcome.isCritSuccess || outcome.isCritFail}
Efek nyata: damage lawan=${outcome.enemyDamageDealt}, luka pemain=${outcome.playerDamageTaken}, sembuh=${outcome.playerHealed}
""".trimIndent()
    }
}
