package com.example.dadukronik.engine

enum class PacingPreset(val id: String, val label: String, val multiplier: Float) {
    SANTAI("santai", "Santai", 1.35f),
    NORMAL("normal", "Normal", 1.0f),
    CEPAT("cepat", "Cepat", 0.55f);

    companion object {
        fun fromId(id: String?): PacingPreset =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: NORMAL
    }
}

object GamePacing {
    const val BASE_ROLL_ANIM_MS = 560L
    const val BASE_RESULT_HOLD_MS = 800L
    const val BASE_CRIT_HOLD_MS = 1100L
    const val BASE_BGM_CROSSFADE_MS = 1300L

    fun rollAnimMs(preset: PacingPreset): Long = (BASE_ROLL_ANIM_MS * preset.multiplier).toLong()
    fun resultHoldMs(preset: PacingPreset, isCrit: Boolean): Long =
        ((if (isCrit) BASE_CRIT_HOLD_MS else BASE_RESULT_HOLD_MS) * preset.multiplier).toLong()
}
