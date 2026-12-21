package com.example.dadukronik

import com.example.dadukronik.engine.ContentRepository
import com.example.dadukronik.engine.EndingEvaluator
import com.example.dadukronik.model.ActiveCompanion
import com.example.dadukronik.model.GamePhase
import com.example.dadukronik.model.GameState
import com.example.dadukronik.model.StatusEffect
import com.example.dadukronik.model.StatusType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class EndingMatrixTest {

    private lateinit var repo: ContentRepository

    @Before
    fun setup() {
        val dir = File("src/main/assets").takeIf { it.exists() } ?: File("app/src/main/assets")
        repo = ContentRepository.fromDirectory(dir)
    }

    private fun baseState(phase: GamePhase = GamePhase.VICTORY) = GameState(
        roleId = "pejuang", currentNodeId = "ch4_boss_bara", visitedNodeIds = listOf("ch1_n1_gerbang"),
        hp = 10, maxHp = 20, focus = 2, gold = 10, phase = phase,
        companions = listOf(ActiveCompanion("raka", loyalty = 4))
    )

    @Test
    fun allTwelveMainEndingsAreReachableDeterministically() {
        val achieved = mutableSetOf<String>()

        fun check(s: GameState, expected: String, betrayed: Boolean = false) {
            val res = EndingEvaluator.evaluate(s, repo, betrayedByCompanion = betrayed)
            assertEquals(expected, res.mainEnding.id)
            assertTrue(res.biomeEpilogues.size == 4)
            assertTrue(res.roleEpilogue.isNotBlank())
            assertTrue(res.companionEpilogues.isNotEmpty())
            achieved.add(res.mainEnding.id)
        }

        check(baseState().copy(relics = listOf("relik_pecahan_mahkota"), factionScores = mapOf("skor_cahaya" to 2)), "end_fajar_tanpa_mahkota")
        check(baseState().copy(factionScores = mapOf("skor_cahaya" to 3)), "end_penjaga_cahaya")
        check(baseState().copy(worldFlags = setOf("bos_bara"), factionScores = mapOf("skor_bara" to 3)), "end_raja_bara")
        check(baseState().copy(worldFlags = setOf("pact_roh_sumur"), factionScores = mapOf("skor_roh" to 2)), "end_pact_roh_sumur")
        check(baseState().copy(worldFlags = setOf("bos_besi"), factionScores = mapOf("faksi_ordo" to 3)), "end_penguasa_benteng")
        check(baseState().copy(gold = 20, factionScores = mapOf("faksi_dagang" to 3)), "end_arsitek_emas")
        check(baseState().copy(worldFlags = setOf("bos_kabut"), factionScores = mapOf("faksi_rawa" to 2)), "end_penyelamat_rawa")
        check(baseState().copy(factionScores = emptyMap(), worldFlags = emptySet()), "end_pengembara_abadi")
        check(baseState(GamePhase.DEFEAT), "end_gugur_legenda")
        check(baseState(GamePhase.DEFEAT).copy(companions = listOf(ActiveCompanion("gatra", 0))), "end_dikhianati_kawah", betrayed = true)
        check(baseState(GamePhase.DEFEAT).copy(playerStatuses = listOf(StatusEffect(StatusType.RACUN, 2))), "end_dikutuk_kabut")
        check(baseState(GamePhase.DEFEAT).copy(playerStatuses = listOf(StatusEffect(StatusType.TERBAKAR, 2))), "end_abadi_dalam_abu")

        assertEquals(12, achieved.size)
    }
}
