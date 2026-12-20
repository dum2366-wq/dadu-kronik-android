package com.example.dadukronik.ui

import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.dadukronik.R
import com.example.dadukronik.ai.HybridAiClient
import com.example.dadukronik.audio.SoundFx
import com.example.dadukronik.databinding.ActivityGameBinding
import com.example.dadukronik.engine.RuleEngine
import com.example.dadukronik.engine.RunPersistence
import com.example.dadukronik.engine.ScenarioRepository
import com.example.dadukronik.model.ActionOption
import com.example.dadukronik.model.AiSettings
import com.example.dadukronik.model.CharacterClass
import com.example.dadukronik.model.DiceOutcome
import com.example.dadukronik.model.GamePhase
import com.example.dadukronik.model.GameState
import com.example.dadukronik.model.NodeType
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch

class GameActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_CLASS_ID = "extra_class_id"
        const val EXTRA_NEW_RUN = "extra_new_run"
    }

    private lateinit var binding: ActivityGameBinding
    private lateinit var repository: ScenarioRepository
    private lateinit var ruleEngine: RuleEngine
    private lateinit var soundFx: SoundFx
    private val aiClient = HybridAiClient()

    private lateinit var settings: AiSettings
    private lateinit var state: GameState
    private var isBusy: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityGameBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.llGameContainer) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val dp = resources.displayMetrics.density
            v.setPadding(
                (12 * dp).toInt() + bars.left,
                (6 * dp).toInt() + bars.top,
                (12 * dp).toInt() + bars.right,
                (8 * dp).toInt() + bars.bottom
            )
            insets
        }

        repository = ScenarioRepository.fromAssets(this)
        ruleEngine = RuleEngine(repository)
        settings = RunPersistence.loadSettings(this)
        soundFx = SoundFx(this, settings.muted)

        val isNewRun = intent.getBooleanExtra(EXTRA_NEW_RUN, false)
        state = if (isNewRun) {
            val clazz = CharacterClass.fromId(intent.getStringExtra(EXTRA_CLASS_ID))
            ruleEngine.startNewGame(clazz, settings.freeActionQuota)
        } else {
            RunPersistence.loadGame(this)
                ?: ruleEngine.startNewGame(CharacterClass.PEJUANG, settings.freeActionQuota)
        }
        RunPersistence.saveGame(this, state)

        bindControls()
        renderState()
    }

    private fun bindControls() {
        binding.btnMap.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            NodeMapBottomSheet.show(this, repository, state)
        }

        binding.btnBag.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            val node = ruleEngine.getCurrentNode(state)
            InventoryBottomSheet.show(
                context = this,
                state = state,
                currentNodeType = node.type,
                onUseItem = { itemId ->
                    soundFx.play(SoundFx.Sfx.HEAL)
                    state = ruleEngine.useItem(state, itemId)
                    RunPersistence.saveGame(this, state)
                    renderState()
                },
                onBuyItem = { itemId ->
                    soundFx.play(SoundFx.Sfx.TAP)
                    state = ruleEngine.buyItem(state, itemId)
                    RunPersistence.saveGame(this, state)
                    renderState()
                }
            )
        }

        binding.btnSettings.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            SettingsDialog.show(this, this, aiClient, settings) { updated ->
                settings = updated
                soundFx.isMuted = updated.muted
                renderState()
            }
        }

        binding.btnMute.setOnClickListener {
            settings = settings.copy(muted = !settings.muted)
            soundFx.isMuted = settings.muted
            RunPersistence.saveSettings(this, settings)
            updateMuteIcon()
            if (!settings.muted) soundFx.play(SoundFx.Sfx.TAP)
        }

        binding.btnFreeAction.setOnClickListener {
            if (isBusy || state.phase != GamePhase.ACTIVE) return@setOnClickListener
            soundFx.play(SoundFx.Sfx.TAP)
            FreeActionBottomSheet.show(this, state, settings) { userInput ->
                handleFreeAction(userInput)
            }
        }

        binding.btnReroll.setOnClickListener {
            if (isBusy || !state.canReroll) return@setOnClickListener
            val prevState = state
            val nextState = ruleEngine.rerollWithFocus(prevState)
            animateTransition(nextState)
        }

        binding.btnAcceptFail.setOnClickListener {
            if (isBusy) return@setOnClickListener
            soundFx.play(SoundFx.Sfx.TAP)
            val nextState = ruleEngine.acceptFailedRoll(state)
            state = nextState
            RunPersistence.saveGame(this, state)
            triggerOutcomeFeedback(state.lastOutcome)
            renderState()
            maybeFetchAiNarration(state.lastOutcome)
        }

        binding.btnPlayAgain.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            state = ruleEngine.startNewGame(state.characterClass, settings.freeActionQuota)
            RunPersistence.saveGame(this, state)
            binding.d20DiceView.setStaticResult(20, D20DiceView.DiceVisualState.IDLE)
            renderState()
        }

        binding.btnBackHome.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            finish()
        }
    }

    private fun handleAction(action: ActionOption) {
        if (isBusy || state.phase != GamePhase.ACTIVE) return
        soundFx.play(SoundFx.Sfx.TAP)
        val nextState = ruleEngine.executeAction(state, action)
        if (nextState.lastOutcome != null) {
            animateTransition(nextState)
        } else {
            // Auto-success action (Camp / Altar / Gold error)
            soundFx.play(SoundFx.Sfx.HEAL)
            state = nextState
            RunPersistence.saveGame(this, state)
            renderState()
        }
    }

    private fun handleFreeAction(userInput: String) {
        if (isBusy || state.phase != GamePhase.ACTIVE) return
        isBusy = true
        binding.tvDiceBanner.text = "Menilai aksi bebas…"
        binding.btnFreeAction.isEnabled = false
        val node = ruleEngine.getCurrentNode(state)
        lifecycleScope.launch {
            val plan = aiClient.evaluateFreeAction(settings, state, node, userInput)
            val nextState = ruleEngine.executeFreeAction(state, plan)
            isBusy = false
            binding.btnFreeAction.isEnabled = true
            if (!plan.allowed) {
                state = nextState
                RunPersistence.saveGame(this@GameActivity, state)
                binding.tvDiceBanner.text = "Aksi ditolak wasit"
                renderState()
            } else {
                animateTransition(nextState)
            }
        }
    }

    private fun animateTransition(nextState: GameState) {
        val outcome = nextState.lastOutcome ?: return
        isBusy = true
        setActionButtonsEnabled(false)
        soundFx.play(SoundFx.Sfx.DICE_ROLL)

        val visualState = when {
            outcome.isCritSuccess -> D20DiceView.DiceVisualState.CRIT_SUCCESS
            outcome.isCritFail -> D20DiceView.DiceVisualState.CRIT_FAIL
            outcome.isSuccess -> D20DiceView.DiceVisualState.SUCCESS
            else -> D20DiceView.DiceVisualState.FAIL
        }

        binding.d20DiceView.animateRoll(outcome.rawRoll, visualState) {
            isBusy = false
            state = nextState
            RunPersistence.saveGame(this, state)
            triggerOutcomeFeedback(outcome)
            renderState()
            // Only fetch AI narration once the roll is committed (not paused for reroll)
            if (outcome.pendingEffect == null) {
                maybeFetchAiNarration(outcome)
            }
        }
    }

    private fun maybeFetchAiNarration(outcome: DiceOutcome?) {
        if (outcome == null || !settings.useAiNarrator || settings.mode == com.example.dadukronik.model.AiMode.OFFLINE) return
        lifecycleScope.launch {
            val narration = aiClient.narrateOutcome(settings, state, outcome) ?: return@launch
            if (state.lastOutcome?.rawRoll == outcome.rawRoll && state.lastOutcome?.actionId == outcome.actionId) {
                state = state.copy(lastNarrative = narration)
                binding.tvNarrative.text = narration
                RunPersistence.saveGame(this@GameActivity, state)
            }
        }
    }

    private fun triggerOutcomeFeedback(outcome: DiceOutcome?) {
        if (outcome == null) return
        when {
            outcome.isCritSuccess -> {
                soundFx.play(SoundFx.Sfx.CRIT_SUCCESS)
                vibrate(longArrayOf(0, 45, 30, 80))
            }
            outcome.isCritFail -> {
                soundFx.play(SoundFx.Sfx.CRIT_FAIL)
                vibrate(longArrayOf(0, 120))
                playScreenShake()
                playRedFlash()
            }
            outcome.isSuccess -> {
                soundFx.play(SoundFx.Sfx.DICE_HIT)
                if (outcome.enemyDamageDealt > 0) soundFx.play(SoundFx.Sfx.ATTACK)
                if (outcome.playerHealed > 0) soundFx.play(SoundFx.Sfx.HEAL)
            }
            else -> {
                soundFx.play(SoundFx.Sfx.DICE_HIT)
                if (outcome.playerDamageTaken > 0) {
                    vibrate(longArrayOf(0, 50))
                    playRedFlash()
                }
            }
        }
    }

    private fun playScreenShake() {
        ObjectAnimator.ofFloat(
            binding.cardScene,
            "translationX",
            0f, -18f, 18f, -12f, 12f, -6f, 6f, 0f
        ).apply {
            duration = 380L
            start()
        }
    }

    private fun playRedFlash() {
        binding.viewFlashOverlay.alpha = 0.36f
        binding.viewFlashOverlay.animate().alpha(0f).setDuration(360L).start()
    }

    @SuppressLint("MissingPermission")
    private fun vibrate(pattern: LongArray) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(VIBRATOR_SERVICE) as Vibrator
            }
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } catch (_: Exception) {
            // Safe ignore on devices without vibrator
        }
    }

    private fun renderState() {
        val node = ruleEngine.getCurrentNode(state)
        updateMuteIcon()

        // Top HUD
        binding.tvHpLabel.text = "HP ${state.hp}/${state.maxHp}"
        binding.pbPlayerHp.max = state.maxHp
        binding.pbPlayerHp.progress = state.hp
        val hpRatio = state.hp.toFloat() / state.maxHp.coerceAtLeast(1)
        binding.pbPlayerHp.progressTintList = ContextCompat.getColorStateList(
            this,
            when {
                hpRatio > 0.5f -> R.color.status_emerald_bright
                hpRatio > 0.25f -> R.color.accent_amber
                else -> R.color.status_crimson
            }
        )
        binding.tvFocusPips.text = (0 until state.maxFocus).joinToString(" ") { idx ->
            if (idx < state.focus) "●" else "○"
        }
        binding.tvGold.text = "${state.gold}g"
        binding.tvNodeStep.text = "Node ${node.stepIndex}/6 • ${state.characterClass.displayName}" +
            if (state.permanentDamageBuff > 0) " • +${state.permanentDamageBuff} Dmg" else ""

        // Scene Art & Title
        val artResName = when (state.phase) {
            GamePhase.VICTORY -> "node_victory"
            GamePhase.DEFEAT -> "node_defeat"
            else -> node.artworkRes
        }
        val artId = resources.getIdentifier(artResName, "drawable", packageName)
        if (artId != 0) binding.ivSceneArt.setImageResource(artId)

        binding.tvNodeTitle.text = when (state.phase) {
            GamePhase.VICTORY -> "Kemenangan — Gerbang Fajar"
            GamePhase.DEFEAT -> "Gugur di Hutan Abu"
            else -> node.title + if (state.bossPhaseTwo && node.type == NodeType.BOSS) " (Fase 2)" else ""
        }

        // Enemy HP & Intent
        val inCombat = (node.type == NodeType.COMBAT || node.type == NodeType.BOSS) &&
            state.phase == GamePhase.ACTIVE && state.enemyHp > 0
        binding.llEnemyBar.visibility = if (inCombat) View.VISIBLE else View.GONE
        if (inCombat) {
            binding.tvEnemyHp.text = "${state.enemyName ?: "Lawan"} • HP ${state.enemyHp}/${state.enemyMaxHp}"
            binding.pbEnemyHp.max = state.enemyMaxHp.coerceAtLeast(1)
            binding.pbEnemyHp.progress = state.enemyHp
            val intent = ruleEngine.getNextEnemyIntent(state)
            if (intent != null) {
                binding.tvEnemyIntent.visibility = View.VISIBLE
                val prefix = if (intent.isHeavy) "⚠ " else "• "
                binding.tvEnemyIntent.text = "$prefix${intent.title} (${intent.damage} dmg)"
            } else {
                binding.tvEnemyIntent.visibility = View.GONE
            }
        } else {
            binding.tvEnemyIntent.visibility = View.GONE
        }

        // Status Chips
        binding.llStatusChips.removeAllViews()
        val dp = resources.displayMetrics.density
        for (st in state.playerStatuses) {
            binding.llStatusChips.addView(makeChip("Kamu: ${st.type.label} (${st.turnsRemaining})", !st.type.isNegative, dp))
        }
        for (st in state.enemyStatuses) {
            binding.llStatusChips.addView(makeChip("Lawan: ${st.type.label} (${st.turnsRemaining})", false, dp))
        }

        // Dice Banner & Narrative
        val outcome = state.lastOutcome
        if (outcome != null) {
            val bonusTotal = outcome.statBonus + outcome.itemBonus + outcome.situationalBonus
            val sign = if (bonusTotal >= 0) "+$bonusTotal" else "$bonusTotal"
            val verdict = when {
                outcome.isCritSuccess -> "KRITIS 20!"
                outcome.isCritFail -> "GAGAL 1!"
                outcome.isSuccess -> "BERHASIL"
                else -> "GAGAL"
            }
            binding.tvDiceBanner.text = "d20: ${outcome.rawRoll} ${outcome.stat.code} $sign = ${outcome.total} vs DC ${outcome.dc} • $verdict"
            binding.tvDiceBanner.setTextColor(
                ContextCompat.getColor(
                    this,
                    when {
                        outcome.isCritSuccess -> R.color.gold_bright
                        outcome.isSuccess -> R.color.status_emerald_bright
                        else -> R.color.status_crimson
                    }
                )
            )
            val vs = when {
                outcome.isCritSuccess -> D20DiceView.DiceVisualState.CRIT_SUCCESS
                outcome.isCritFail -> D20DiceView.DiceVisualState.CRIT_FAIL
                outcome.isSuccess -> D20DiceView.DiceVisualState.SUCCESS
                else -> D20DiceView.DiceVisualState.FAIL
            }
            binding.d20DiceView.setStaticResult(outcome.rawRoll, vs)
        } else {
            binding.tvDiceBanner.text = "Pilih aksimu untuk melempar d20"
            binding.tvDiceBanner.setTextColor(ContextCompat.getColor(this, R.color.gold_bright))
        }

        binding.tvNarrative.text = state.lastNarrative.ifBlank { node.introText }

        // Reroll Bar
        val awaitingReroll = state.canReroll && state.lastOutcome?.pendingEffect != null
        binding.llRerollBar.visibility = if (awaitingReroll) View.VISIBLE else View.GONE

        // Quick Actions vs End Game
        val isEnded = state.phase == GamePhase.VICTORY || state.phase == GamePhase.DEFEAT
        binding.llQuickActions.visibility = if (isEnded) View.GONE else View.VISIBLE
        binding.btnFreeAction.visibility = if (isEnded) View.GONE else View.VISIBLE
        binding.llEndGameActions.visibility = if (isEnded) View.VISIBLE else View.GONE

        if (!isEnded) {
            binding.llQuickActions.removeAllViews()
            for (action in node.actions) {
                val badge = when {
                    action.stat != null -> {
                        val dcEff = (action.dc - state.nextNodeDcReduction).coerceIn(8, 18)
                        " [${action.stat.code} • DC $dcEff]"
                    }
                    action.goldCost > 0 -> " [${action.goldCost}g]"
                    action.hpCost > 0 -> " [-${action.hpCost} HP]"
                    else -> " [Pasti]"
                }
                val btn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = "${action.label}$badge"
                    isAllCaps = false
                    textSize = 12f
                    isEnabled = !awaitingReroll
                    setTextColor(ContextCompat.getColor(this@GameActivity, R.color.text_parchment))
                    setBackgroundColor(ContextCompat.getColor(this@GameActivity, R.color.surface_slate_alt))
                    strokeColor = ContextCompat.getColorStateList(this@GameActivity, R.color.gold_dim)
                    strokeWidth = (1 * dp).toInt()
                    cornerRadius = (10 * dp).toInt()
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = (4 * dp).toInt()
                        minimumHeight = (40 * dp).toInt()
                    }
                    insetTop = 0
                    insetBottom = 0
                    setPadding((10 * dp).toInt(), (6 * dp).toInt(), (10 * dp).toInt(), (6 * dp).toInt())
                    setOnClickListener { handleAction(action) }
                }
                binding.llQuickActions.addView(btn)
            }
            binding.btnFreeAction.isEnabled = !awaitingReroll && state.freeActionsRemaining > 0
            val modeShort = when (settings.mode) {
                com.example.dadukronik.model.AiMode.OFFLINE -> "Offline"
                com.example.dadukronik.model.AiMode.BYOK_GEMINI -> "Gemini"
                com.example.dadukronik.model.AiMode.CUSTOM_PROXY -> "Proxy"
            }
            binding.btnFreeAction.text = "✦ Aksi Bebas (Sisa ${state.freeActionsRemaining}/${state.freeActionsMax} • $modeShort)"
        }
    }

    private fun makeChip(label: String, isPositive: Boolean, dp: Float): TextView = TextView(this).apply {
        text = label
        textSize = 10.5f
        setPadding((8 * dp).toInt(), (3 * dp).toInt(), (8 * dp).toInt(), (3 * dp).toInt())
        setBackgroundResource(if (isPositive) R.drawable.bg_badge_gold else R.drawable.bg_badge_crimson)
        setTextColor(ContextCompat.getColor(this@GameActivity, R.color.text_parchment))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = (6 * dp).toInt() }
    }

    private fun setActionButtonsEnabled(enabled: Boolean) {
        for (i in 0 until binding.llQuickActions.childCount) {
            binding.llQuickActions.getChildAt(i).isEnabled = enabled
        }
        binding.btnFreeAction.isEnabled = enabled && state.freeActionsRemaining > 0
    }

    private fun updateMuteIcon() {
        binding.btnMute.setImageResource(if (settings.muted) R.drawable.ic_sound_off else R.drawable.ic_sound_on)
    }

    override fun onDestroy() {
        soundFx.release()
        super.onDestroy()
    }
}
