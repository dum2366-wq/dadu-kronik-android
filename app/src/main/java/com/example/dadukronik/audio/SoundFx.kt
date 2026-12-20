package com.example.dadukronik.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.example.dadukronik.R

class SoundFx(context: Context, var isMuted: Boolean = false) {
    private val soundPool: SoundPool
    private val sounds = mutableMapOf<Sfx, Int>()

    enum class Sfx {
        TAP, DICE_ROLL, DICE_HIT, CRIT_SUCCESS, CRIT_FAIL, ATTACK, HEAL
    }

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build()

        sounds[Sfx.TAP] = soundPool.load(context, R.raw.sfx_tap, 1)
        sounds[Sfx.DICE_ROLL] = soundPool.load(context, R.raw.sfx_dice_roll, 1)
        sounds[Sfx.DICE_HIT] = soundPool.load(context, R.raw.sfx_dice_hit, 1)
        sounds[Sfx.CRIT_SUCCESS] = soundPool.load(context, R.raw.sfx_crit_success, 1)
        sounds[Sfx.CRIT_FAIL] = soundPool.load(context, R.raw.sfx_crit_fail, 1)
        sounds[Sfx.ATTACK] = soundPool.load(context, R.raw.sfx_attack, 1)
        sounds[Sfx.HEAL] = soundPool.load(context, R.raw.sfx_heal, 1)
    }

    fun play(sfx: Sfx, volume: Float = 0.85f) {
        if (isMuted) return
        val id = sounds[sfx] ?: return
        soundPool.play(id, volume, volume, 1, 0, 1.0f)
    }

    fun release() {
        soundPool.release()
    }
}
