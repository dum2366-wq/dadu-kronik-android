package com.example.dadukronik.engine

import kotlin.random.Random

fun interface DiceRoller {
    fun rollD20(): Int
}

class RandomDiceRoller(private val random: Random = Random.Default) : DiceRoller {
    override fun rollD20(): Int = random.nextInt(1, 21)
}
