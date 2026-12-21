package com.example.dadukronik.ui

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.dadukronik.R
import com.example.dadukronik.audio.BgmManager
import com.example.dadukronik.databinding.ActivityGalleryBinding
import com.example.dadukronik.engine.ContentRepository
import com.example.dadukronik.engine.RunPersistence
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GalleryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityGalleryBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityGalleryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.contentGallery) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val dp = resources.displayMetrics.density
            v.setPadding(
                (16 * dp).toInt() + bars.left,
                (18 * dp).toInt() + bars.top,
                (16 * dp).toInt() + bars.right,
                (18 * dp).toInt() + bars.bottom
            )
            insets
        }

        val repo = ContentRepository.fromAssets(this)
        val gallery = RunPersistence.loadGallery(this)
        val dp = resources.displayMetrics.density

        binding.btnOpenCodex.setOnClickListener { CodexBottomSheet.show(this, repo, gallery) }
        binding.btnCloseGallery.setOnClickListener { finish() }

        binding.tvGalleryStats.text = buildString {
            append("Ending Terbuka: ${gallery.unlockedEndings.size}/${repo.mainEndings.size} • Sumpah Tertinggi: ${gallery.highestOathCount}/5\n")
            append("Relik: ${gallery.discoveredRelics.size}/${repo.relics.size} • Item: ${gallery.discoveredItems.size}/${repo.items.size} • Nat 20: ${gallery.totalCrits}\n")
            append("Boss Rush Selesai: ${gallery.bossRushClears} (Tercepat: ${if (gallery.bossRushBestTurns > 0) "${gallery.bossRushBestTurns} giliran" else "—"})\n")
            append("Musuh Kalah: ${gallery.totalEnemiesDefeated} • Skor Harian: ")
            append(if (gallery.dailyBestScore > 0) "${gallery.dailyBestScore} (${gallery.dailyBestDate})" else "—")
        }

        for (end in repo.mainEndings) {
            val unlocked = gallery.unlockedEndings.contains(end.id)
            binding.llEndingsList.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(if (unlocked) R.drawable.bg_card_gold else R.drawable.bg_panel_subtle)
                setPadding((12 * dp).toInt(), (9 * dp).toInt(), (12 * dp).toInt(), (9 * dp).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (7 * dp).toInt() }
                addView(TextView(this@GalleryActivity).apply {
                    text = if (unlocked) {
                        val tag = when {
                            end.isSecret -> " ★ RAHASIA"
                            end.isBad -> " [Bad]"
                            else -> ""
                        }
                        "✓ ${end.title}$tag"
                    } else {
                        "🔒 ??? (Terkunci)"
                    }
                    setTextColor(ContextCompat.getColor(this@GalleryActivity, if (unlocked) R.color.gold_bright else R.color.text_muted_sand))
                    textSize = 13.5f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                })
                addView(TextView(this@GalleryActivity).apply {
                    text = if (unlocked) end.summary else "Petunjuk: ${end.hint}"
                    setTextColor(ContextCompat.getColor(this@GalleryActivity, if (unlocked) R.color.text_parchment else R.color.text_muted_sand))
                    textSize = 11.5f
                })
            })
        }

        val sdf = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
        if (gallery.history.isEmpty()) {
            binding.llHistoryList.addView(TextView(this).apply {
                text = "Belum ada riwayat ekspedisi."
                setTextColor(ContextCompat.getColor(this@GalleryActivity, R.color.text_muted_sand))
                textSize = 12f
            })
        } else {
            for (h in gallery.history) {
                binding.llHistoryList.addView(TextView(this).apply {
                    val dailyTag = if (h.isDaily) " [Harian]" else ""
                    val res = if (h.isVictory) "MENANG" else "GUGUR"
                    text = "$res • ${repo.getRole(h.roleId).displayName} Lv${h.level}$dailyTag — ${h.endingTitle} (Skor ${h.score}) • ${sdf.format(Date(h.timestampMs))}"
                    textSize = 11.5f
                    setPadding((10 * dp).toInt(), (7 * dp).toInt(), (10 * dp).toInt(), (7 * dp).toInt())
                    setBackgroundResource(R.drawable.bg_panel_subtle)
                    setTextColor(ContextCompat.getColor(this@GalleryActivity, if (h.isVictory) R.color.status_emerald_bright else R.color.text_muted_sand))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = (5 * dp).toInt() }
                })
            }
        }
    }

    override fun onStart() {
        super.onStart()
        BgmManager.onForeground()
        BgmManager.playTrack(this, "bgm_menu")
    }

    override fun onStop() {
        BgmManager.onBackground()
        super.onStop()
    }
}
