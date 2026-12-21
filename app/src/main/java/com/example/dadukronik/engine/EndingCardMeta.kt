package com.example.dadukronik.engine

import com.example.dadukronik.model.GameState

data class EndingCardMeta(
    val title: String,
    val badge: String,
    val roleLabel: String,
    val level: Int,
    val destinyCode: String,
    val crits: Int,
    val score: Int,
    val oathCount: Int,
    val isDaily: Boolean,
    val isBossRush: Boolean,
    val summary: String,
    val companionsLine: String,
    val frameThemeId: String
)

object EndingCardMetaBuilder {
    fun build(state: GameState, repo: ContentRepository, frameThemeId: String): EndingCardMeta {
        val end = state.endingResult ?: error("EndingResult belum tersedia")
        val role = repo.getRole(state.roleId)
        val badge = when {
            end.mainEnding.isSecret -> "★ ENDING RAHASIA"
            end.mainEnding.isBad -> "☠ BAD ENDING"
            else -> "✦ ENDING UTAMA"
        }
        val compLine = if (end.companionEpilogues.isEmpty()) {
            "Menempuh perjalanan seorang diri"
        } else {
            end.companionEpilogues.take(2).joinToString(" • ") { it.first }
        }
        return EndingCardMeta(
            title = end.mainEnding.title,
            badge = badge,
            roleLabel = role.displayName,
            level = state.level,
            destinyCode = end.destinyCode,
            crits = state.critsRolled,
            score = state.score,
            oathCount = state.activeCurses.size,
            isDaily = !state.dailySeed.isNullOrBlank(),
            isBossRush = state.isBossRush,
            summary = end.mainEnding.summary,
            companionsLine = compLine,
            frameThemeId = frameThemeId
        )
    }
}
