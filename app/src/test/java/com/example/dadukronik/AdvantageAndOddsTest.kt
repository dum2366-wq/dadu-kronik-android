package com.example.dadukronik

import com.example.dadukronik.engine.OddsCalculator
import com.example.dadukronik.model.RollMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdvantageAndOddsTest {

    @Test
    fun resolveRollMode_cancelsWhenBothActive() {
        assertEquals(RollMode.NORMAL, OddsCalculator.resolveRollMode(hasAdvantage = false, hasDisadvantage = false))
        assertEquals(RollMode.ADVANTAGE, OddsCalculator.resolveRollMode(hasAdvantage = true, hasDisadvantage = false))
        assertEquals(RollMode.DISADVANTAGE, OddsCalculator.resolveRollMode(hasAdvantage = false, hasDisadvantage = true))
        assertEquals(RollMode.NORMAL, OddsCalculator.resolveRollMode(hasAdvantage = true, hasDisadvantage = true))
    }

    @Test
    fun exactOddsMath_handlesNat20AndNat1Edges() {
        // DC 11 with +0 bonus: 11..20 succeed = 10/20 = 50%
        assertEquals(50, OddsCalculator.calculatePercent(11, 0, RollMode.NORMAL))
        // Advantage: 1 - (10/20)^2 = 75%
        assertEquals(75, OddsCalculator.calculatePercent(11, 0, RollMode.ADVANTAGE))
        // Disadvantage: (10/20)^2 = 25%
        assertEquals(25, OddsCalculator.calculatePercent(11, 0, RollMode.DISADVANTAGE))

        // Extreme DC 99: Nat 20 still succeeds = 1/20 = 5%
        assertEquals(5, OddsCalculator.calculatePercent(99, 0, RollMode.NORMAL))
        // Extreme easy DC 2 with +10 bonus: Nat 1 still fails = 19/20 = 95%
        assertEquals(95, OddsCalculator.calculatePercent(2, 10, RollMode.NORMAL))
        assertTrue(OddsCalculator.calculatePercent(13, 2, RollMode.ADVANTAGE) > OddsCalculator.calculatePercent(13, 2, RollMode.NORMAL))
    }
}
