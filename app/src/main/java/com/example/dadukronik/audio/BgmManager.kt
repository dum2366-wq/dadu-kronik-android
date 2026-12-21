package com.example.dadukronik.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import kotlin.math.max
import kotlin.math.min

object BgmManager {
    val CANONICAL_TRACKS = listOf(
        "bgm_menu" to "Menu Utama & Galeri",
        "bgm_hutan_abu" to "Bab 1 — Hutan Abu",
        "bgm_rawa_kabut" to "Bab 2 — Rawa Kabut",
        "bgm_benteng_besi" to "Bab 3 — Benteng Besi Retak",
        "bgm_kemah" to "Node Kemah / Tempa / Pedagang",
        "bgm_battle" to "Pertarungan Biasa & Mini-Bos",
        "bgm_boss_final" to "3 Bos Final Bab 4",
        "bgm_ending" to "Gulungan Kronik / Ending"
    )

    private var activePlayer: MediaPlayer? = null
    private var fadingOutPlayer: MediaPlayer? = null
    private var currentTrackName: String? = null
    private var volume: Float = 0.55f
    private var isMuted: Boolean = false
    private var foregroundCount: Int = 0
    private val handler = Handler(Looper.getMainLooper())
    private var fadeRunnable: Runnable? = null

    fun resolveTrackResId(context: Context, trackName: String): Int {
        return try {
            context.resources.getIdentifier(trackName, "raw", context.packageName)
        } catch (_: Exception) {
            0
        }
    }

    fun getInstalledStatuses(context: Context): List<Triple<String, String, Boolean>> {
        return CANONICAL_TRACKS.map { (id, label) ->
            Triple(id, label, resolveTrackResId(context, id) != 0)
        }
    }

    fun setVolumeAndMute(vol: Float, muted: Boolean) {
        volume = vol.coerceIn(0f, 1f)
        isMuted = muted
        val target = if (isMuted) 0f else volume
        try {
            activePlayer?.setVolume(target, target)
        } catch (_: Exception) {}
    }

    fun onForeground() {
        foregroundCount += 1
        if (foregroundCount == 1) {
            try {
                activePlayer?.takeIf { !it.isPlaying }?.start()
            } catch (_: Exception) {}
        }
    }

    fun onBackground() {
        foregroundCount = max(0, foregroundCount - 1)
        if (foregroundCount == 0) {
            try {
                activePlayer?.takeIf { it.isPlaying }?.pause()
            } catch (_: Exception) {}
        }
    }

    fun playTrack(context: Context, trackName: String, loop: Boolean = true) {
        if (trackName == currentTrackName) return
        val resId = resolveTrackResId(context, trackName)
        if (resId == 0) {
            // Track not uploaded yet — fail silently & safely without crashing
            return
        }
        val appCtx = context.applicationContext
        val newPlayer = try {
            MediaPlayer.create(appCtx, resId)?.apply {
                isLooping = loop
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setVolume(0f, 0f)
                start()
            }
        } catch (_: Exception) {
            null
        } ?: return

        fadeRunnable?.let { handler.removeCallbacks(it) }
        releasePlayer(fadingOutPlayer)
        fadingOutPlayer = activePlayer
        activePlayer = newPlayer
        currentTrackName = trackName

        val steps = 26
        val stepDelayMs = 50L // ~1300ms crossfade
        var step = 0
        val runnable = object : Runnable {
            override fun run() {
                step += 1
                val progress = min(1f, step.toFloat() / steps)
                val targetVol = if (isMuted) 0f else volume
                try {
                    activePlayer?.setVolume(targetVol * progress, targetVol * progress)
                    fadingOutPlayer?.setVolume(targetVol * (1f - progress), targetVol * (1f - progress))
                } catch (_: Exception) {}

                if (step < steps) {
                    handler.postDelayed(this, stepDelayMs)
                } else {
                    releasePlayer(fadingOutPlayer)
                    fadingOutPlayer = null
                }
            }
        }
        fadeRunnable = runnable
        handler.post(runnable)
    }

    fun stopAll() {
        fadeRunnable?.let { handler.removeCallbacks(it) }
        releasePlayer(activePlayer)
        releasePlayer(fadingOutPlayer)
        activePlayer = null
        fadingOutPlayer = null
        currentTrackName = null
    }

    private fun releasePlayer(mp: MediaPlayer?) {
        try {
            mp?.stop()
        } catch (_: Exception) {}
        try {
            mp?.release()
        } catch (_: Exception) {}
    }
}
