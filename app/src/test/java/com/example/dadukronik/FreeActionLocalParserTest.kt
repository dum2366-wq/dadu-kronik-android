package com.example.dadukronik

import com.example.dadukronik.engine.FreeActionLocalParser
import com.example.dadukronik.model.StatType
import com.example.dadukronik.model.StatusType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeActionLocalParserTest {

    @Test
    fun mapsIndonesianKeywordsToExpectedStatsAndStatuses() {
        val sand = FreeActionLocalParser.parse("lempar pasir ke matanya", inCombat = true, isBossNode = false)
        assertTrue(sand.allowed)
        assertEquals(StatType.KLC, sand.stat)
        assertEquals(StatusType.BUTA, sand.addEnemyStatus)

        val fire = FreeActionLocalParser.parse("sulut obor dan bakar jubahnya", inCombat = true, isBossNode = false)
        assertEquals(StatType.CRD, fire.stat)
        assertEquals(StatusType.TERBAKAR, fire.addEnemyStatus)

        val kick = FreeActionLocalParser.parse("tendang lututnya keras", inCombat = true, isBossNode = false)
        assertEquals(StatType.TNG, kick.stat)
        assertEquals(StatusType.LEMAH, kick.addEnemyStatus)

        val persuade = FreeActionLocalParser.parse("bujuk dan gertak agar mundur", inCombat = true, isBossNode = false)
        assertEquals(StatType.WBW, persuade.stat)

        val flee = FreeActionLocalParser.parse("kabur dan sembunyi di balik batu", inCombat = true, isBossNode = false)
        assertEquals(StatType.KLC, flee.stat)
    }

    @Test
    fun rejectsImpossibleInstantKillAction() {
        val cheat = FreeActionLocalParser.parse("ledakkan bos langsung sekarang", inCombat = true, isBossNode = true)
        assertFalse(cheat.allowed)
    }
}
