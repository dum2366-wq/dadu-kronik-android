package com.example.dadukronik

import com.example.dadukronik.engine.SkinCatalog
import com.example.dadukronik.model.GalleryProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SkinUnlockTest {

    @Test
    fun unlockRulesForSixDiceSkinsAndThreeFrameThemes() {
        val empty = GalleryProgress()
        assertEquals(setOf("klasik_emas"), SkinCatalog.getUnlockedDiceSkins(empty))
        assertEquals(setOf("perkamen_gelap"), SkinCatalog.getUnlockedFrameThemes(empty))

        val rich = GalleryProgress(
            unlockedEndings = setOf("e1", "e2", "e3", "e4", "e5", "end_raja_bara"),
            roleWins = mapOf("pejuang" to 1),
            totalCrits = 16,
            highestOathCount = 2
        )
        assertEquals(6, SkinCatalog.getUnlockedDiceSkins(rich).size)
        assertEquals(3, SkinCatalog.getUnlockedFrameThemes(rich).size)
        assertTrue(SkinCatalog.getUnlockedDiceSkins(empty, qaUnlockAll = true).size == 6)
    }
}
