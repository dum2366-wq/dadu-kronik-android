package com.example.dadukronik

import com.example.dadukronik.engine.ChroniclerEngine
import com.example.dadukronik.engine.CodexData
import com.example.dadukronik.model.StatusType
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ChroniclerAndCodexTest {

    @Test
    fun chroniclerLines_has40PlusEntriesAndCyclesWithoutImmediateRepeat() {
        val file = File("src/main/assets/chronicler_lines.json").takeIf { it.exists() }
            ?: File("app/src/main/assets/chronicler_lines.json")
        val engine = ChroniclerEngine.fromFile(file)
        assertTrue("Expected >= 40 lines, got ${engine.totalLines}", engine.totalLines >= 40)
        assertTrue(engine.triggers.containsAll(listOf("NAT_20", "NAT_1", "BOSS_PHASE_2", "VICTORY", "COMPANION_BETRAYAL")))

        val first = engine.pickLine("NAT_20")
        val second = engine.pickLine("NAT_20")
        assertNotEquals(first, second)
    }

    @Test
    fun codexData_coversAllStatusEffects() {
        for (st in StatusType.entries) {
            val tip = CodexData.tooltipFor(st)
            assertTrue(tip.detail.isNotBlank())
        }
    }
}
