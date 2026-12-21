package com.example.dadukronik.engine

import com.example.dadukronik.model.EndingResult
import com.example.dadukronik.model.GamePhase
import com.example.dadukronik.model.GameState
import com.example.dadukronik.model.StatusType

object EndingEvaluator {

    fun evaluate(
        state: GameState,
        repo: ContentRepository,
        alreadyUnlocked: Set<String> = emptySet(),
        betrayedByCompanion: Boolean = false
    ): EndingResult {
        val f = state.factionScores
        val ordo = f["faksi_ordo"] ?: 0
        val dagang = f["faksi_dagang"] ?: 0
        val rawa = f["faksi_rawa"] ?: 0
        val bara = f["skor_bara"] ?: 0
        val cahaya = f["skor_cahaya"] ?: 0
        val roh = f["skor_roh"] ?: 0
        val hasCrownRelic = state.relics.contains("relik_pecahan_mahkota")
        val hasPoison = state.playerStatuses.any { it.type == StatusType.RACUN }
        val hasBurn = state.playerStatuses.any { it.type == StatusType.TERBAKAR }
        val isChapter4OrDefeat = state.currentNodeId.startsWith("ch4_")

        val mainId = when {
            betrayedByCompanion -> "end_dikhianati_kawah"
            state.phase == GamePhase.DEFEAT && (hasPoison || state.currentNodeId.startsWith("ch2_")) -> "end_dikutuk_kabut"
            state.phase == GamePhase.DEFEAT && (hasBurn || state.worldFlags.contains("terima_bara")) -> "end_abadi_dalam_abu"
            state.phase == GamePhase.DEFEAT -> "end_gugur_legenda"
            hasCrownRelic && cahaya >= 2 -> "end_fajar_tanpa_mahkota"
            state.worldFlags.contains("pact_roh_sumur") && roh >= 2 -> "end_pact_roh_sumur"
            state.worldFlags.contains("bos_bara") || bara >= 3 -> "end_raja_bara"
            state.worldFlags.contains("bos_kabut") && rawa >= 2 -> "end_penyelamat_rawa"
            dagang >= 3 && state.gold >= 15 -> "end_arsitek_emas"
            ordo >= 3 || state.worldFlags.contains("bos_besi") -> "end_penguasa_benteng"
            cahaya >= 3 || state.worldFlags.contains("sumpah_cahaya") -> "end_penjaga_cahaya"
            isChapter4OrDefeat || state.phase == GamePhase.VICTORY -> "end_pengembara_abadi"
            else -> "end_pengembara_abadi"
        }

        val mainDef = repo.mainEndings.firstOrNull { it.id == mainId } ?: repo.mainEndings.last()

        val hutanKey = when {
            cahaya >= 2 -> "light"
            bara >= 2 -> "ember"
            else -> "neutral"
        }
        val rawaKey = when {
            state.worldFlags.contains("bantu_suku_rawa") || rawa >= 2 -> "ally"
            dagang >= 2 -> "trade"
            else -> "neutral"
        }
        val bentengKey = when {
            ordo >= dagang && ordo >= 2 -> "ordo"
            dagang > ordo && dagang >= 2 -> "dagang"
            else -> "neutral"
        }
        val mahkotaKey = when (mainId) {
            "end_fajar_tanpa_mahkota" -> "destroyed"
            "end_raja_bara", "end_penguasa_benteng", "end_arsitek_emas" -> "claimed"
            else -> "sealed"
        }

        val biomeEpilogues = listOfNotNull(
            repo.layerB["hutan_abu"]?.get(hutanKey),
            repo.layerB["rawa_kabut"]?.get(rawaKey),
            repo.layerB["benteng_besi"]?.get(bentengKey),
            repo.layerB["mahkota"]?.get(mahkotaKey)
        )

        val roleEpi = repo.roleEpilogues[state.roleId] ?: "Namamu dikenang sebagai pengembara pemberani."

        val compEpi = mutableListOf<Pair<String, String>>()
        for (ac in state.companions) {
            val def = repo.getCompanion(ac.id) ?: continue
            val tag = when {
                betrayedByCompanion && ac.loyalty == 0 -> "betrayed"
                ac.loyalty >= 4 -> "loyal"
                state.phase == GamePhase.DEFEAT -> "fallen"
                else -> "friendly"
            }
            val text = "${def.name} ${repo.companionEpilogues[tag] ?: "berjalan ke arah fajar."}"
            compEpi.add(def.name to text)
        }
        for ((fid, statusTag) in state.formerCompanions) {
            val def = repo.getCompanion(fid) ?: continue
            val text = "${def.name} ${repo.companionEpilogues[statusTag] ?: "berpisah di persimpangan."}"
            compEpi.add(def.name to text)
        }

        val code = "DK-${mainDef.id.takeLast(4).uppercase()}-${hutanKey.first().uppercase()}${rawaKey.first().uppercase()}${bentengKey.first().uppercase()}${mahkotaKey.first().uppercase()}"

        return EndingResult(
            mainEnding = mainDef,
            destinyCode = code,
            isNewEnding = !alreadyUnlocked.contains(mainDef.id),
            biomeEpilogues = biomeEpilogues,
            roleEpilogue = roleEpi,
            companionEpilogues = compEpi
        )
    }
}
