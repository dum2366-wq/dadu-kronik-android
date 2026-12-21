package com.example.dadukronik.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.dadukronik.R
import com.example.dadukronik.ai.HybridAiClient
import com.example.dadukronik.audio.BgmManager
import com.example.dadukronik.audio.SoundFx
import com.example.dadukronik.databinding.ActivityHomeBinding
import com.example.dadukronik.engine.ContentRepository
import com.example.dadukronik.engine.RunPersistence
import com.example.dadukronik.engine.SaveBackupManager
import com.example.dadukronik.model.AiSettings
import com.example.dadukronik.model.GalleryProgress
import com.example.dadukronik.model.GamePhase
import com.example.dadukronik.model.StatType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding
    private lateinit var repo: ContentRepository
    private lateinit var soundFx: SoundFx
    private val aiClient = HybridAiClient()
    private var settings: AiSettings = AiSettings()
    private var gallery: GalleryProgress = GalleryProgress()
    private var selectedRoleId: String = "pejuang"
    private var selectedCurses: Set<String> = emptySet()

    private val exportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        try {
            val json = SaveBackupManager.exportJson(gallery, settings)
            contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            Toast.makeText(this, "Cadangan progres berhasil diekspor!", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Gagal mengekspor cadangan.", Toast.LENGTH_SHORT).show()
        }
    }

    private val importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        try {
            val raw = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            val payload = SaveBackupManager.importJson(raw)
            if (payload == null) {
                Toast.makeText(this, "File cadangan tidak valid.", Toast.LENGTH_SHORT).show()
                return@registerForActivityResult
            }
            AlertDialog.Builder(this)
                .setTitle("Impor Cadangan?")
                .setMessage("Timpa progres Galeri & preferensi lokal dengan file ini? (API key tidak diubah.)")
                .setPositiveButton("Impor") { _, _ ->
                    gallery = payload.gallery
                    settings = settings.copy(
                        selectedDiceSkin = payload.selectedDiceSkin,
                        selectedFrameTheme = payload.selectedFrameTheme,
                        largeText = payload.largeText,
                        pacingId = payload.pacingId
                    )
                    RunPersistence.saveGallery(this, gallery)
                    RunPersistence.saveSettings(this, settings)
                    renderRoleCards()
                    refreshUi()
                    Toast.makeText(this, "Cadangan berhasil diimpor!", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Batal", null)
                .show()
        } catch (_: Exception) {
            Toast.makeText(this, "Gagal membaca file cadangan.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.contentHome) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val dp = resources.displayMetrics.density
            v.setPadding(
                (16 * dp).toInt() + bars.left,
                (18 * dp).toInt() + bars.top,
                (16 * dp).toInt() + bars.right,
                (20 * dp).toInt() + bars.bottom
            )
            insets
        }

        repo = ContentRepository.fromAssets(this)
        settings = RunPersistence.loadSettings(this)
        gallery = RunPersistence.loadGallery(this)
        soundFx = SoundFx(this, settings.mutedSfx, settings.sfxVolume)
        BgmManager.setVolumeAndMute(settings.bgmVolume, settings.mutedBgm)

        renderRoleCards()
        refreshUi()

        if (!settings.tutorialSeen) {
            TutorialDialog.show(this) {
                settings = settings.copy(tutorialSeen = true)
                RunPersistence.saveSettings(this, settings)
            }
        }

        binding.btnStartNewRun.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            startActivity(Intent(this, GameActivity::class.java).apply {
                putExtra(GameActivity.EXTRA_ROLE_ID, selectedRoleId)
                putExtra(GameActivity.EXTRA_NEW_RUN, true)
                putStringArrayListExtra(GameActivity.EXTRA_CURSES, ArrayList(selectedCurses))
            })
        }

        binding.btnDailyRun.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            val today = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
            startActivity(Intent(this, GameActivity::class.java).apply {
                putExtra(GameActivity.EXTRA_ROLE_ID, selectedRoleId)
                putExtra(GameActivity.EXTRA_NEW_RUN, true)
                putExtra(GameActivity.EXTRA_DAILY_SEED, today)
                putStringArrayListExtra(GameActivity.EXTRA_CURSES, ArrayList(selectedCurses))
            })
        }

        binding.btnBossRush.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            val unlocked = settings.qaUnlockAllRoles || gallery.roleWins.values.sum() >= 1
            if (!unlocked) {
                Toast.makeText(this, "Boss Rush terbuka setelah 1 kemenangan campaign (atau aktifkan Mode Uji).", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            startActivity(Intent(this, GameActivity::class.java).apply {
                putExtra(GameActivity.EXTRA_ROLE_ID, selectedRoleId)
                putExtra(GameActivity.EXTRA_NEW_RUN, true)
                putExtra(GameActivity.EXTRA_BOSS_RUSH, true)
                putStringArrayListExtra(GameActivity.EXTRA_CURSES, ArrayList(selectedCurses))
            })
        }

        binding.btnCurses.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            val unlocked = settings.qaUnlockAllRoles || gallery.roleWins.values.sum() >= 1
            if (!unlocked) {
                Toast.makeText(this, "Sumpah Kutukan terbuka setelah 1 kemenangan campaign (atau aktifkan Mode Uji).", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            CurseOathDialog.show(this, repo, selectedCurses) { chosen ->
                selectedCurses = chosen
                refreshUi()
            }
        }

        binding.btnTutorial.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            TutorialDialog.show(this)
        }

        binding.btnGallery.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            startActivity(Intent(this, GalleryActivity::class.java))
        }

        binding.btnContinueRun.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            startActivity(Intent(this, GameActivity::class.java).apply {
                putExtra(GameActivity.EXTRA_NEW_RUN, false)
            })
        }

        binding.btnHomeSettings.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            SettingsDialog.show(
                context = this,
                lifecycleOwner = this,
                aiClient = aiClient,
                currentSettings = settings,
                onExportBackup = { exportLauncher.launch("dadu_kronik_backup.json") },
                onImportBackup = { importLauncher.launch(arrayOf("application/json")) }
            ) { updated ->
                settings = updated
                soundFx.isMuted = updated.mutedSfx
                soundFx.volume = updated.sfxVolume
                BgmManager.setVolumeAndMute(updated.bgmVolume, updated.mutedBgm)
                renderRoleCards()
                refreshUi()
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

    override fun onResume() {
        super.onResume()
        settings = RunPersistence.loadSettings(this)
        gallery = RunPersistence.loadGallery(this)
        soundFx.isMuted = settings.mutedSfx
        soundFx.volume = settings.sfxVolume
        renderRoleCards()
        refreshUi()
    }

    private fun refreshUi() {
        binding.tvAiModeBadge.text = "Mode: ${settings.mode.displayName}" +
            if (settings.qaUnlockAllRoles) " • QA Buka Semua" else ""
        binding.btnGallery.text = "Galeri (${gallery.unlockedEndings.size}/${repo.mainEndings.size})"
        binding.btnCurses.text = "☠ Sumpah (${selectedCurses.size})"
        binding.tvDailyBest.text = if (gallery.dailyBestScore > 0) {
            "Skor Harian Terbaik: ${gallery.dailyBestScore} (${gallery.dailyBestDate})"
        } else {
            "Skor Harian Terbaik: —"
        }

        val saved = RunPersistence.loadGame(this)
        val canContinue = saved != null && saved.phase == GamePhase.ACTIVE
        binding.btnContinueRun.visibility = if (canContinue) View.VISIBLE else View.GONE
        if (canContinue && saved != null) {
            val roleName = repo.getRole(saved.roleId).displayName
            binding.btnContinueRun.text = "Lanjutkan ($roleName Lv${saved.level} • HP ${saved.hp}/${saved.maxHp})"
        }
    }

    private fun renderRoleCards() {
        binding.llClassCards.removeAllViews()
        val dp = resources.displayMetrics.density
        val unlockedIds = repo.getUnlockedRoleIds(gallery, settings.qaUnlockAllRoles)
        if (!unlockedIds.contains(selectedRoleId)) selectedRoleId = "pejuang"

        for (role in repo.allRoles) {
            val isUnlocked = unlockedIds.contains(role.id)
            val isSelected = role.id == selectedRoleId && isUnlocked
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                alpha = if (isUnlocked) 1f else 0.58f
                setBackgroundResource(if (isSelected) R.drawable.bg_card_gold else R.drawable.bg_panel_subtle)
                setPadding((12 * dp).toInt(), (10 * dp).toInt(), (12 * dp).toInt(), (10 * dp).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (8 * dp).toInt() }
                if (isUnlocked) {
                    setOnClickListener {
                        soundFx.play(SoundFx.Sfx.TAP)
                        selectedRoleId = role.id
                        renderRoleCards()
                    }
                }
            }
            val iconId = resources.getIdentifier(role.iconResName, "drawable", packageName)
            card.addView(ImageView(this).apply {
                if (iconId != 0) setImageResource(iconId)
                layoutParams = LinearLayout.LayoutParams((40 * dp).toInt(), (40 * dp).toInt())
            })
            val info = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = (10 * dp).toInt()
                }
            }
            info.addView(TextView(this).apply {
                text = "${role.displayName}${if (isUnlocked) "" else " 🔒"}  •  HP ${role.baseHp} • ${role.baseGold}g"
                setTextColor(ContextCompat.getColor(this@HomeActivity, if (isSelected) R.color.gold_bright else R.color.text_parchment))
                textSize = 14f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            val statsLine = StatType.entries.joinToString("  ") { st ->
                val v = role.stats[st] ?: 0
                "${st.code} ${if (v >= 0) "+$v" else "$v"}"
            }
            info.addView(TextView(this).apply {
                text = statsLine; setTextColor(ContextCompat.getColor(this@HomeActivity, R.color.accent_amber)); textSize = 11f
            })
            info.addView(TextView(this).apply {
                text = if (isUnlocked) role.passiveDesc else role.unlockHint
                setTextColor(ContextCompat.getColor(this@HomeActivity, R.color.text_muted_sand)); textSize = 10.5f
            })
            card.addView(info)
            binding.llClassCards.addView(card)
        }
    }

    override fun onDestroy() { soundFx.release(); super.onDestroy() }
}
