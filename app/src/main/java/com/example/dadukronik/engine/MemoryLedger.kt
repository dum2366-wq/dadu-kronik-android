package com.example.dadukronik.engine

object MemoryLedger {
    const val MAX_BULLETS = 5

    fun append(current: List<String>, event: String): List<String> {
        val clean = event.trim().replace(Regex("\\s+"), " ").take(90)
        if (clean.isEmpty()) return current
        val updated = (current + clean)
        return if (updated.size > MAX_BULLETS) {
            updated.takeLast(MAX_BULLETS)
        } else {
            updated
        }
    }
}
