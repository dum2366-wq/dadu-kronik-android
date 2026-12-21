package com.example.dadukronik.engine

import com.example.dadukronik.model.RollMode
import kotlin.math.roundToInt

object OddsCalculator {

    /**
     * Exact probability (0..100%) of succeeding on a d20 check with Nat 20 always succeeding
     * and Nat 1 always failing, across 20 outcomes (NORMAL) or 400 ordered pairs (ADV/DIS).
     */
    fun calculatePercent(dc: Int, totalBonus: Int, mode: RollMode): Int {
        fun succeeds(roll: Int): Boolean =
            roll == 20 || (roll != 1 && (roll + totalBonus) >= dc)

        return when (mode) {
            RollMode.NORMAL -> {
                var wins = 0
                for (r in 1..20) if (succeeds(r)) wins++
                ((wins * 100.0) / 20.0).roundToInt()
            }
            RollMode.ADVANTAGE -> {
                var wins = 0
                for (a in 1..20) {
                    for (b in 1..20) {
                        if (succeeds(maxOf(a, b))) wins++
                    }
                }
                ((wins * 100.0) / 400.0).roundToInt()
            }
            RollMode.DISADVANTAGE -> {
                var wins = 0
                for (a in 1..20) {
                    for (b in 1..20) {
                        if (succeeds(minOf(a, b))) wins++
                    }
                }
                ((wins * 100.0) / 400.0).roundToInt()
            }
        }
    }

    fun resolveRollMode(hasAdvantage: Boolean, hasDisadvantage: Boolean): RollMode = when {
        hasAdvantage && hasDisadvantage -> RollMode.NORMAL
        hasAdvantage -> RollMode.ADVANTAGE
        hasDisadvantage -> RollMode.DISADVANTAGE
        else -> RollMode.NORMAL
    }
}
