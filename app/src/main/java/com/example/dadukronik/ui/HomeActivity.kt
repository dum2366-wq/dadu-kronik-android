package com.example.dadukronik.ui

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.dadukronik.R
import com.example.dadukronik.ai.HybridAiClient
import com.example.dadukronik.audio.SoundFx
import com.example.dadukronik.databinding.ActivityHomeBinding
import com.example.dadukronik.engine.ItemCatalog
import com.example.dadukronik.engine.RunPersistence
import com.example.dadukronik.model.AiSettings
import com.example.dadukronik.model.CharacterClass
import com.example.dadukronik.model.GamePhase
import com.example.dadukronik.model.StatType

class HomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding
    private lateinit var soundFx: SoundFx
    private val aiClient = HybridAiClient()
    private var settings: AiSettings = AiSettings()
    private var selectedClass: CharacterClass = CharacterClass.PEJUANG

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.contentHome) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val dp = resources.displayMetrics.density
            v.setPadding(
                (18 * dp).toInt() + bars.left,
                (20 * dp).toInt() + bars.top,
                (18 * dp).toInt() + bars.right,
                (20 * dp).toInt() + bars.bottom
            )
            insets
        }

        settings = RunPersistence.loadSettings(this)
        soundFx = SoundFx(this, settings.muted)

        renderClassCards()
        refreshUi()

        binding.btnStartNewRun.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            val intent = Intent(this, GameActivity::class.java).apply {
                putExtra(GameActivity.EXTRA_CLASS_ID, selectedClass.id)
                putExtra(GameActivity.EXTRA_NEW_RUN, true)
            }
            startActivity(intent)
        }

        binding.btnContinueRun.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            val intent = Intent(this, GameActivity::class.java).apply {
                putExtra(GameActivity.EXTRA_NEW_RUN, false)
            }
            startActivity(intent)
        }

        binding.btnHomeSettings.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            SettingsDialog.show(this, this, aiClient, settings) { updated ->
                settings = updated
                soundFx.isMuted = updated.muted
                refreshUi()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        settings = RunPersistence.loadSettings(this)
        soundFx.isMuted = settings.muted
        refreshUi()
    }

    private fun refreshUi() {
        binding.tvAiModeBadge.text = "Mode: ${settings.mode.displayName}"
        val saved = RunPersistence.loadGame(this)
        val canContinue = saved != null && saved.phase == GamePhase.ACTIVE
        binding.btnContinueRun.visibility = if (canContinue) View.VISIBLE else View.GONE
        if (canContinue && saved != null) {
            binding.btnContinueRun.text =
                "Lanjutkan (${saved.characterClass.displayName} • HP ${saved.hp}/${saved.maxHp})"
        }
    }

    private fun renderClassCards() {
        binding.llClassCards.removeAllViews()
        val dp = resources.displayMetrics.density

        for (clazz in CharacterClass.entries) {
            val isSelected = clazz == selectedClass
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(if (isSelected) R.drawable.bg_card_gold else R.drawable.bg_panel_subtle)
                setPadding((14 * dp).toInt(), (12 * dp).toInt(), (14 * dp).toInt(), (12 * dp).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (10 * dp).toInt() }
                setOnClickListener {
                    soundFx.play(SoundFx.Sfx.TAP)
                    selectedClass = clazz
                    renderClassCards()
                }
            }

            val iconRes = when (clazz) {
                CharacterClass.PEJUANG -> R.drawable.ic_class_pejuang
                CharacterClass.PEMBURU -> R.drawable.ic_class_pemburu
                CharacterClass.CENDEKIA -> R.drawable.ic_class_cendekia
            }
            card.addView(ImageView(this).apply {
                setImageResource(iconRes)
                layoutParams = LinearLayout.LayoutParams((44 * dp).toInt(), (44 * dp).toInt())
            })

            val info = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = (12 * dp).toInt()
                }
            }

            info.addView(TextView(this).apply {
                text = "${clazz.displayName}  •  HP ${clazz.baseHp} • ${clazz.baseGold}g"
                setTextColor(ContextCompat.getColor(this@HomeActivity, if (isSelected) R.color.gold_bright else R.color.text_parchment))
                textSize = 15f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })

            val statsLine = StatType.entries.joinToString("  ") { st ->
                val v = clazz.stats[st] ?: 0
                val sign = if (v >= 0) "+$v" else "$v"
                "${st.code} $sign"
            }
            info.addView(TextView(this).apply {
                text = statsLine
                setTextColor(ContextCompat.getColor(this@HomeActivity, R.color.accent_amber))
                textSize = 11.5f
            })

            val startItemName = ItemCatalog.get(clazz.startingItemId)?.name ?: clazz.startingItemId
            info.addView(TextView(this).apply {
                text = "${clazz.passiveDesc}\nItem awal: $startItemName"
                setTextColor(ContextCompat.getColor(this@HomeActivity, R.color.text_muted_sand))
                textSize = 11f
                setLineSpacing(0f, 1.15f)
            })

            card.addView(info)
            binding.llClassCards.addView(card)
        }
    }

    override fun onDestroy() {
        soundFx.release()
        super.onDestroy()
    }
}
