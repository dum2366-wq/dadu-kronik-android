package com.example.dadukronik.engine

import com.example.dadukronik.model.GameState

object MemoryLedger {
    const val MAX_BULLETS = 6

    fun append(current: List<String>, event: String): List<String> {
        val clean = event.trim().replace(Regex("\\s+"), " ").take(90)
        if (clean.isEmpty()) return current
        val updated = current + clean
        return if (updated.size > MAX_BULLETS) updated.takeLast(MAX_BULLETS) else updated
    }

    fun buildCompactSummary(state: GameState, chapter: Int, repo: ContentRepository): String {
        val compText = if (state.companions.isEmpty()) {
            "Sendiri"
        } else {
            state.companions.joinToString(", ") { ac ->
                val name = repo.getCompanion(ac.id)?.name ?: ac.id
                "$name(L${ac.loyalty})"
            }
        }
        val topFaction = state.factionScores.maxByOrNull { it.value }?.let { "${it.key}:${it.value}" } ?: "netral"
        val decisions = state.memoryBullets.takeLast(4).joinToString(" | ")
        return "Bab $chapter | Lv${state.level} | Teman: $compText | Faksi: $topFaction | Memori: $decisions"
    }
}
