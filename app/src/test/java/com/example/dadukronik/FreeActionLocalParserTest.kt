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
    fun mapsIndonesianKeywordsIncludingCompanionPoisonAndArmorCrack() {
        val sand = FreeActionLocalParser.parse("lempar pasir ke matanya", inCombat = true, isBossNode = false)
        assertEquals(StatType.KLC, sand.stat)
        assertEquals(StatusType.BUTA, sand.addEnemyStatus)

        val poison = FreeActionLocalParser.parse("oles racun rawa ke senjata", inCombat = true, isBossNode = false)
        assertEquals(StatusType.RACUN, poison.addEnemyStatus)

        val crack = FreeActionLocalParser.parse("pecah zirah di dadanya", inCombat = true, isBossNode = false)
        assertEquals(StatusType.RETAK, crack.addEnemyStatus)

        val comp = FreeActionLocalParser.parse("minta bima bantu serangan kombo", inCombat = true, isBossNode = false)
        assertEquals("companion_combo", comp.intentTag)
        assertTrue(comp.allowed)
    }

    @Test
    fun rejectsImpossibleInstantKillAction() {
        val cheat = FreeActionLocalParser.parse("ledakkan bos langsung", inCombat = true, isBossNode = true)
        assertFalse(cheat.allowed)
    }
}
