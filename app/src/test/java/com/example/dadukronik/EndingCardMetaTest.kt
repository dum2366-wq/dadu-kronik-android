package com.example.dadukronik

import com.example.dadukronik.engine.ContentRepository
import com.example.dadukronik.engine.EndingCardMetaBuilder
import com.example.dadukronik.engine.EndingEvaluator
import com.example.dadukronik.model.ActiveCompanion
import com.example.dadukronik.model.GamePhase
import com.example.dadukronik.model.GameState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class EndingCardMetaTest {

    private lateinit var repo: ContentRepository

    @Before
    fun setup() {
        val dir = File("src/main/assets").takeIf { it.exists() } ?: File("app/src/main/assets")
        repo = ContentRepository.fromDirectory(dir)
    }

    @Test
    fun buildsValidShareCardMetaWithoutAndroidDependencies() {
        val base = GameState(
            roleId = "pawang_bara", currentNodeId = "ch4_boss_bara", visitedNodeIds = listOf("ch1_n1_gerbang"),
            hp = 12, maxHp = 24, focus = 2, gold = 20, level = 8, score = 780, critsRolled = 4,
            activeCurses = setOf("beban_takdir", "gema_kelam"),
            dailySeed = "20261221",
            companions = listOf(ActiveCompanion("bima", loyalty = 4)),
            worldFlags = setOf("bos_bara"),
            phase = GamePhase.VICTORY
        )
        val state = base.copy(endingResult = EndingEvaluator.evaluate(base, repo))
        val meta = EndingCardMetaBuilder.build(state, repo, "perunggu_retak")
        assertEquals("Pawang Bara", meta.roleLabel)
        assertEquals(8, meta.level)
        assertEquals(2, meta.oathCount)
        assertTrue(meta.isDaily)
        assertTrue(meta.companionsLine.contains("Bima"))
    }
}
