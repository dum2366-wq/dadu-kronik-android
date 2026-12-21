package com.example.dadukronik.engine

import com.example.dadukronik.model.RollMode
import kotlin.random.Random

fun interface DiceRoller {
    fun rollD20(): Int

    fun rollWithMode(mode: RollMode): Pair<Int, Int?> = when (mode) {
        RollMode.NORMAL -> rollD20() to null
        RollMode.ADVANTAGE -> {
            val a = rollD20()
            val b = rollD20()
            maxOf(a, b) to minOf(a, b)
        }
        RollMode.DISADVANTAGE -> {
            val a = rollD20()
            val b = rollD20()
            minOf(a, b) to maxOf(a, b)
        }
    }
}

class RandomDiceRoller(private val random: Random = Random.Default) : DiceRoller {
    override fun rollD20(): Int = random.nextInt(1, 21)
}
