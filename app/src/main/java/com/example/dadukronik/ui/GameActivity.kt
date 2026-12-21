package com.example.dadukronik.ui

import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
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
import androidx.lifecycle.lifecycleScope
import com.example.dadukronik.R
import com.example.dadukronik.ai.HybridAiClient
import com.example.dadukronik.audio.BgmManager
import com.example.dadukronik.audio.SoundFx
import com.example.dadukronik.databinding.ActivityGameBinding
import com.example.dadukronik.engine.ContentRepository
import com.example.dadukronik.engine.EndingEvaluator
import com.example.dadukronik.engine.RandomDiceRoller
import com.example.dadukronik.engine.RuleEngine
import com.example.dadukronik.engine.RunPersistence
import com.example.dadukronik.model.ActionOption
import com.example.dadukronik.model.AiMode
import com.example.dadukronik.model.AiSettings
import com.example.dadukronik.model.DiceOutcome
import com.example.dadukronik.model.GamePhase
import com.example.dadukronik.model.GameState
import com.example.dadukronik.model.NodeType
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch
import kotlin.random.Random

class GameActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ROLE_ID = "extra_role_id"
        const val EXTRA_NEW_RUN = "extra_new_run"
        const val EXTRA_DAILY_SEED = "extra_daily_seed"
    }

    private lateinit var binding: ActivityGameBinding
    private lateinit var repo: ContentRepository
    private lateinit var ruleEngine: RuleEngine
    private lateinit var soundFx: SoundFx
    private val aiClient = HybridAiClient()

    private lateinit var settings: AiSettings
    private lateinit var state: GameState
    private var isBusy: Boolean = false
    private var endingRecorded: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityGameBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.llGameContainer) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val dp = resources.displayMetrics.density
            v.setPadding(
                (10 * dp).toInt() + bars.left,
                (6 * dp).toInt() + bars.top,
                (10 * dp).toInt() + bars.right,
                (8 * dp).toInt() + bars.bottom
            )
            insets
        }

        repo = ContentRepository.fromAssets(this)
        settings = RunPersistence.loadSettings(this)
        soundFx = SoundFx(this, settings.mutedSfx, settings.sfxVolume)
        BgmManager.setVolumeAndMute(settings.bgmVolume, settings.mutedBgm)

        val dailySeed = intent.getStringExtra(EXTRA_DAILY_SEED)
        val roller = if (!dailySeed.isNullOrBlank()) RandomDiceRoller(Random(dailySeed.hashCode().toLong())) else RandomDiceRoller()
        ruleEngine = RuleEngine(repo, roller)

        val isNewRun = intent.getBooleanExtra(EXTRA_NEW_RUN, false)
        state = if (isNewRun) {
            val roleId = intent.getStringExtra(EXTRA_ROLE_ID) ?: "pejuang"
            ruleEngine.startNewGame(roleId, settings.freeActionQuota, dailySeed)
        } else {
            RunPersistence.loadGame(this) ?: ruleEngine.startNewGame("pejuang", settings.freeActionQuota)
        }
        RunPersistence.saveGame(this, state)

        bindControls()
        renderState()
        updateAdaptiveBgm()
        checkPendingLevelUp()
    }

    private fun bindControls() {
        binding.btnMap.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            NodeMapBottomSheet.show(this, repo, state)
        }
        binding.btnBag.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            val node = ruleEngine.getCurrentNode(state)
            InventoryBottomSheet.show(
                context = this,
                repo = repo,
                state = state,
                currentNodeType = node.type,
                onUseItem = { itemId ->
                    soundFx.play(SoundFx.Sfx.HEAL)
                    applyAndRender(ruleEngine.useItem(state, itemId))
                },
                onBuyItem = { itemId ->
                    soundFx.play(SoundFx.Sfx.TAP)
                    applyAndRender(ruleEngine.buyItem(state, itemId))
                },
                onCraftRecipe = { recipeId ->
                    soundFx.play(SoundFx.Sfx.LEVEL_UP)
                    applyAndRender(ruleEngine.craftRecipe(state, recipeId))
                }
            )
        }
        binding.btnSettings.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            SettingsDialog.show(this, this, aiClient, settings) { updated ->
                settings = updated
                soundFx.isMuted = updated.mutedSfx
                soundFx.volume = updated.sfxVolume
                BgmManager.setVolumeAndMute(updated.bgmVolume, updated.mutedBgm)
                renderState()
            }
        }
        binding.btnMute.setOnClickListener {
            val muteAll = !(settings.mutedSfx && settings.mutedBgm)
            settings = settings.copy(mutedSfx = muteAll, mutedBgm = muteAll)
            soundFx.isMuted = muteAll
            BgmManager.setVolumeAndMute(settings.bgmVolume, muteAll)
            RunPersistence.saveSettings(this, settings)
            updateMuteIcon()
        }
        binding.btnSkills.setOnClickListener {
            if (isBusy || state.phase != GamePhase.ACTIVE) return@setOnClickListener
            soundFx.play(SoundFx.Sfx.TAP)
            SkillsBottomSheet.show(this, ruleEngine, state) { skill ->
                val next = ruleEngine.executeSkill(state, skill)
                if (next.lastOutcome != null) animateTransition(next) else applyAndRender(next)
            }
        }
        binding.btnAssist.setOnClickListener {
            if (isBusy || state.phase != GamePhase.ACTIVE) return@setOnClickListener
            val ready = state.companions.firstOrNull { it.assistCooldownLeft == 0 } ?: state.companions.firstOrNull()
            if (ready == null) {
                binding.tvNarrative.text = "Belum ada teman aktif. Rekrut di node Kemah!"
                return@setOnClickListener
            }
            soundFx.play(SoundFx.Sfx.RECRUIT)
            applyAndRender(ruleEngine.executeCompanionAssist(state, ready.id))
        }
        binding.btnFreeAction.setOnClickListener {
            if (isBusy || state.phase != GamePhase.ACTIVE) return@setOnClickListener
            soundFx.play(SoundFx.Sfx.TAP)
            FreeActionBottomSheet.show(this, state, settings) { userInput -> handleFreeAction(userInput) }
        }
        binding.btnReroll.setOnClickListener {
            if (isBusy || !state.canReroll) return@setOnClickListener
            animateTransition(ruleEngine.rerollWithFocus(state))
        }
        binding.btnAcceptFail.setOnClickListener {
            if (isBusy) return@setOnClickListener
            soundFx.play(SoundFx.Sfx.TAP)
            applyAndRender(ruleEngine.acceptFailedRoll(state))
            maybeFetchAiNarration(state.lastOutcome)
        }
        binding.btnShareEnding.setOnClickListener {
            val end = state.endingResult ?: return@setOnClickListener
            val shareText = "Dadu Kronik v2.0.0 — ${end.mainEnding.title} (${end.destinyCode})\n" +
                "Role: ${ruleEngine.getRole(state).displayName} Lv${state.level} | Skor: ${state.score}\n" +
                end.mainEnding.summary
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }, "Bagikan Kronik"))
        }
        binding.btnPlayAgain.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            endingRecorded = false
            state = ruleEngine.startNewGame(state.roleId, settings.freeActionQuota, state.dailySeed)
            RunPersistence.saveGame(this, state)
            binding.d20DiceView.setStaticResult(20, D20DiceView.DiceVisualState.IDLE)
            renderState()
            updateAdaptiveBgm()
        }
        binding.btnBackHome.setOnClickListener { soundFx.play(SoundFx.Sfx.TAP); finish() }
    }

    private fun applyAndRender(nextState: GameState) {
        val prevComps = state.companions.size
        val prevLevel = state.level
        state = nextState
        if (state.companions.size > prevComps) soundFx.play(SoundFx.Sfx.RECRUIT)
        if (state.level > prevLevel) soundFx.play(SoundFx.Sfx.LEVEL_UP)
        RunPersistence.saveGame(this, state)
        checkEndingRecorded()
        renderState()
        updateAdaptiveBgm()
        checkPendingLevelUp()
    }

    private fun handleAction(action: ActionOption) {
        if (isBusy || state.phase != GamePhase.ACTIVE) return
        soundFx.play(SoundFx.Sfx.TAP)
        val next = ruleEngine.executeAction(state, action)
        if (next.lastOutcome != null) {
            animateTransition(next)
        } else {
            soundFx.play(SoundFx.Sfx.HEAL)
            applyAndRender(next)
        }
    }

    private fun handleFreeAction(userInput: String) {
        if (isBusy || state.phase != GamePhase.ACTIVE) return
        isBusy = true
        binding.tvDiceBanner.text = "Menilai aksi bebas…"
        binding.btnFreeAction.isEnabled = false
        val node = ruleEngine.getCurrentNode(state)
        lifecycleScope.launch {
            val plan = aiClient.evaluateFreeAction(settings, state, node, userInput, repo)
            val next = ruleEngine.executeFreeAction(state, plan)
            isBusy = false
            binding.btnFreeAction.isEnabled = true
            if (!plan.allowed) {
                applyAndRender(next)
                binding.tvDiceBanner.text = "Aksi ditolak wasit"
            } else {
                animateTransition(next)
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
            val prevLevel = state.level
            state = nextState
            if (state.level > prevLevel) soundFx.play(SoundFx.Sfx.LEVEL_UP)
            RunPersistence.saveGame(this, state)
            triggerOutcomeFeedback(outcome)
            checkEndingRecorded()
            renderState()
            updateAdaptiveBgm()
            if (outcome.pendingEffect == null) {
                maybeFetchAiNarration(outcome)
                checkPendingLevelUp()
            }
        }
    }

    private fun checkEndingRecorded() {
        if ((state.phase == GamePhase.VICTORY || state.phase == GamePhase.DEFEAT) && !endingRecorded) {
            endingRecorded = true
            soundFx.play(SoundFx.Sfx.ENDING)
            val gallery = RunPersistence.loadGallery(this)
            val end = state.endingResult ?: EndingEvaluator.evaluate(state, repo, gallery.unlockedEndings)
            val withNewFlag = end.copy(isNewEnding = !gallery.unlockedEndings.contains(end.mainEnding.id))
            state = state.copy(endingResult = withNewFlag)
            RunPersistence.saveGallery(this, ruleEngine.recordRunToGallery(gallery, state))
        }
    }

    private fun checkPendingLevelUp() {
        if (state.phase != GamePhase.ACTIVE || state.pendingLevelUps.isEmpty() || isBusy) return
        val nextLv = state.pendingLevelUps.first()
        LevelUpBottomSheet.show(this, repo, state, nextLv) { choiceId ->
            soundFx.play(SoundFx.Sfx.LEVEL_UP)
            state = ruleEngine.applyLevelChoice(state, nextLv, choiceId)
            RunPersistence.saveGame(this, state)
            renderState()
            checkPendingLevelUp()
        }
    }

    private fun updateAdaptiveBgm() {
        val node = ruleEngine.getCurrentNode(state)
        val track = when {
            state.phase == GamePhase.VICTORY || state.phase == GamePhase.DEFEAT -> "bgm_ending"
            node.type == NodeType.BOSS -> "bgm_boss_final"
            node.type == NodeType.COMBAT -> "bgm_battle"
            node.type == NodeType.CAMP -> "bgm_kemah"
            node.chapter == 2 -> "bgm_rawa_kabut"
            node.chapter == 3 -> "bgm_benteng_besi"
            node.chapter == 4 -> "bgm_boss_final"
            else -> "bgm_hutan_abu"
        }
        BgmManager.playTrack(this, track, loop = track != "bgm_ending")
    }

    private fun maybeFetchAiNarration(outcome: DiceOutcome?) {
        if (outcome == null || !settings.useAiNarrator || settings.mode == AiMode.OFFLINE) return
        val chapter = ruleEngine.getCurrentNode(state).chapter
        lifecycleScope.launch {
            val narration = aiClient.narrateOutcome(settings, state, outcome, chapter, repo) ?: return@launch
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
            outcome.isCritSuccess -> { soundFx.play(SoundFx.Sfx.CRIT_SUCCESS); vibrate(longArrayOf(0, 45, 30, 80)) }
            outcome.isCritFail -> { soundFx.play(SoundFx.Sfx.CRIT_FAIL); vibrate(longArrayOf(0, 120)); playScreenShake(); playRedFlash() }
            outcome.isSuccess -> {
                soundFx.play(SoundFx.Sfx.DICE_HIT)
                if (outcome.enemyDamageDealt > 0) soundFx.play(SoundFx.Sfx.ATTACK)
                if (outcome.playerHealed > 0) soundFx.play(SoundFx.Sfx.HEAL)
            }
            else -> {
                soundFx.play(SoundFx.Sfx.DICE_HIT)
                if (outcome.playerDamageTaken > 0) { vibrate(longArrayOf(0, 50)); playRedFlash() }
            }
        }
    }

    private fun playScreenShake() {
        ObjectAnimator.ofFloat(binding.cardScene, "translationX", 0f, -16f, 16f, -10f, 10f, 0f).setDuration(360L).start()
    }

    private fun playRedFlash() {
        binding.viewFlashOverlay.alpha = 0.34f
        binding.viewFlashOverlay.animate().alpha(0f).setDuration(340L).start()
    }

    @SuppressLint("MissingPermission")
    private fun vibrate(pattern: LongArray) {
        try {
            val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION") getSystemService(VIBRATOR_SERVICE) as Vibrator
            }
            v.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } catch (_: Exception) {}
    }

    private fun renderState() {
        val node = ruleEngine.getCurrentNode(state)
        val role = ruleEngine.getRole(state)
        updateMuteIcon()

        binding.tvHpLabel.text = "HP ${state.hp}/${state.maxHp}"
        binding.pbPlayerHp.max = state.maxHp
        binding.pbPlayerHp.progress = state.hp
        val hpRatio = state.hp.toFloat() / state.maxHp.coerceAtLeast(1)
        binding.pbPlayerHp.progressTintList = ContextCompat.getColorStateList(
            this,
            when { hpRatio > 0.5f -> R.color.status_emerald_bright; hpRatio > 0.25f -> R.color.accent_amber; else -> R.color.status_crimson }
        )

        val nextXp = ruleEngine.getXpForNextLevel(state.level)
        binding.pbPlayerXp.max = nextXp.coerceAtLeast(1)
        binding.pbPlayerXp.progress = state.xp.coerceAtMost(nextXp)

        binding.tvFocusPips.text = (0 until state.maxFocus).joinToString(" ") { if (it < state.focus) "●" else "○" }
        binding.tvGold.text = "${state.gold}g"
        val dailyTag = if (!state.dailySeed.isNullOrBlank()) " • Daily" else ""
        binding.tvNodeStep.text = "Bab ${node.chapter} • Lv ${state.level} • ${role.displayName}$dailyTag"

        // Companion Mini Bar
        val dp = resources.displayMetrics.density
        if (state.companions.isEmpty()) {
            binding.llCompanionBar.visibility = View.GONE
        } else {
            binding.llCompanionBar.visibility = View.VISIBLE
            binding.llCompanionBar.removeAllViews()
            for (ac in state.companions) {
                val def = repo.getCompanion(ac.id) ?: continue
                val chip = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setBackgroundResource(if (ac.assistCooldownLeft == 0) R.drawable.bg_badge_gold else R.drawable.bg_panel_subtle)
                    setPadding((8 * dp).toInt(), (4 * dp).toInt(), (10 * dp).toInt(), (4 * dp).toInt())
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = (6 * dp).toInt() }
                    setOnClickListener {
                        if (isBusy || state.phase != GamePhase.ACTIVE) return@setOnClickListener
                        soundFx.play(SoundFx.Sfx.RECRUIT)
                        applyAndRender(ruleEngine.executeCompanionAssist(state, ac.id))
                    }
                }
                val pid = resources.getIdentifier(def.portraitRes, "drawable", packageName)
                if (pid != 0) chip.addView(ImageView(this).apply {
                    setImageResource(pid)
                    layoutParams = LinearLayout.LayoutParams((24 * dp).toInt(), (24 * dp).toInt())
                })
                chip.addView(TextView(this).apply {
                    val ready = if (ac.assistCooldownLeft == 0) "Siap!" else "CD ${ac.assistCooldownLeft}"
                    text = " ${def.name} ♥${ac.loyalty} • $ready"
                    setTextColor(ContextCompat.getColor(this@GameActivity, R.color.text_parchment))
                    textSize = 10.5f
                })
                binding.llCompanionBar.addView(chip)
            }
        }

        // Scene art
        val end = state.endingResult
        val artName = when {
            end != null -> end.mainEnding.artworkRes
            state.phase == GamePhase.VICTORY -> "node_victory"
            state.phase == GamePhase.DEFEAT -> "node_defeat"
            else -> node.artworkRes
        }
        val artId = resources.getIdentifier(artName, "drawable", packageName)
        if (artId != 0) binding.ivSceneArt.setImageResource(artId)

        binding.tvNodeTitle.text = when {
            end != null -> end.mainEnding.title + if (end.isNewEnding) " ★ BARU" else ""
            else -> node.title + if (state.bossPhaseTwo && node.type == NodeType.BOSS) " (Fase 2)" else ""
        }

        val inCombat = (node.type == NodeType.COMBAT || node.type == NodeType.BOSS) && state.phase == GamePhase.ACTIVE && state.enemyHp > 0
        binding.llEnemyBar.visibility = if (inCombat) View.VISIBLE else View.GONE
        if (inCombat) {
            binding.tvEnemyHp.text = "${state.enemyName ?: "Lawan"} • HP ${state.enemyHp}/${state.enemyMaxHp}"
            binding.pbEnemyHp.max = state.enemyMaxHp.coerceAtLeast(1)
            binding.pbEnemyHp.progress = state.enemyHp
            val intent = ruleEngine.getNextEnemyIntent(state)
            if (intent != null) {
                binding.tvEnemyIntent.visibility = View.VISIBLE
                binding.tvEnemyIntent.text = "${if (intent.isHeavy) "⚠ " else "• "}${intent.title} (${intent.damage} dmg)"
            } else binding.tvEnemyIntent.visibility = View.GONE
        } else {
            binding.tvEnemyIntent.visibility = View.GONE
        }

        binding.llStatusChips.removeAllViews()
        state.playerStatuses.forEach { binding.llStatusChips.addView(makeChip("Kamu: ${it.type.label} (${it.turnsRemaining})", !it.type.isNegative, dp)) }
        state.enemyStatuses.forEach { binding.llStatusChips.addView(makeChip("Lawan: ${it.type.label} (${it.turnsRemaining})", false, dp)) }

        val outcome = state.lastOutcome
        if (end != null) {
            val gallery = RunPersistence.loadGallery(this)
            binding.tvDiceBanner.text = "Kode Takdir: ${end.destinyCode} • Ending ${gallery.unlockedEndings.size}/12"
            binding.tvDiceBanner.setTextColor(ContextCompat.getColor(this, R.color.gold_bright))
            binding.tvNarrative.text = buildString {
                append(end.mainEnding.summary)
                append("\n\n— Epilog Negeri —\n")
                end.biomeEpilogues.forEach { append("• $it\n") }
                append("\n— Peranmu —\n${end.roleEpilogue}")
                if (end.companionEpilogues.isNotEmpty()) {
                    append("\n\n— Rekan Perjalanan —\n")
                    end.companionEpilogues.forEach { (_, text) -> append("• $text\n") }
                }
            }
        } else if (outcome != null) {
            val bonusTotal = outcome.statBonus + outcome.situationalBonus
            val verdict = when { outcome.isCritSuccess -> "KRITIS 20!"; outcome.isCritFail -> "GAGAL 1!"; outcome.isSuccess -> "BERHASIL"; else -> "GAGAL" }
            binding.tvDiceBanner.text = "d20: ${outcome.rawRoll} ${outcome.stat.code} ${if (bonusTotal >= 0) "+$bonusTotal" else bonusTotal} = ${outcome.total} vs DC ${outcome.dc} • $verdict"
            binding.tvDiceBanner.setTextColor(ContextCompat.getColor(this, when { outcome.isCritSuccess -> R.color.gold_bright; outcome.isSuccess -> R.color.status_emerald_bright; else -> R.color.status_crimson }))
            binding.tvNarrative.text = state.lastNarrative.ifBlank { node.introText }
        } else {
            binding.tvDiceBanner.text = "Pilih aksimu untuk melempar d20"
            binding.tvDiceBanner.setTextColor(ContextCompat.getColor(this, R.color.gold_bright))
            binding.tvNarrative.text = state.lastNarrative.ifBlank { node.introText }
        }

        val awaitingReroll = state.canReroll && state.lastOutcome?.pendingEffect != null
        binding.llRerollBar.visibility = if (awaitingReroll) View.VISIBLE else View.GONE

        val isEnded = state.phase == GamePhase.VICTORY || state.phase == GamePhase.DEFEAT
        binding.llQuickActions.visibility = if (isEnded) View.GONE else View.VISIBLE
        binding.llUtilityRow.visibility = if (isEnded) View.GONE else View.VISIBLE
        binding.llEndGameActions.visibility = if (isEnded) View.VISIBLE else View.GONE

        if (!isEnded) {
            binding.llQuickActions.removeAllViews()
            for (action in node.actions) {
                val badge = when {
                    action.stat != null -> " [${action.stat.code} • DC ${(action.dc - state.nextNodeDcReduction).coerceIn(8, 18)}]"
                    action.goldCost > 0 -> " [${action.goldCost}g]"
                    action.hpCost > 0 -> " [-${action.hpCost} HP]"
                    else -> ""
                }
                binding.llQuickActions.addView(MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = "${action.label}$badge"
                    isAllCaps = false
                    textSize = 11.5f
                    isEnabled = !awaitingReroll
                    setTextColor(ContextCompat.getColor(this@GameActivity, R.color.text_parchment))
                    setBackgroundColor(ContextCompat.getColor(this@GameActivity, R.color.surface_slate_alt))
                    strokeColor = ContextCompat.getColorStateList(this@GameActivity, R.color.gold_dim)
                    strokeWidth = (1 * dp).toInt()
                    cornerRadius = (9 * dp).toInt()
                    insetTop = 0; insetBottom = 0
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = (4 * dp).toInt(); minimumHeight = (38 * dp).toInt() }
                    setPadding((9 * dp).toInt(), (5 * dp).toInt(), (9 * dp).toInt(), (5 * dp).toInt())
                    setOnClickListener { handleAction(action) }
                })
            }
            binding.btnFreeAction.text = "✦ Bebas (${state.freeActionsRemaining}/${state.freeActionsMax})"
            binding.btnFreeAction.isEnabled = !awaitingReroll && state.freeActionsRemaining > 0
            binding.btnSkills.isEnabled = !awaitingReroll && inCombat
            val hasReadyComp = state.companions.any { it.assistCooldownLeft == 0 }
            binding.btnAssist.isEnabled = !awaitingReroll && hasReadyComp
            binding.btnAssist.text = if (state.companions.isEmpty()) "Teman (-)" else "Teman (${state.companions.count { it.assistCooldownLeft == 0 }})"
        }
    }

    private fun makeChip(label: String, isPositive: Boolean, dp: Float): TextView = TextView(this).apply {
        text = label; textSize = 10f
        setPadding((7 * dp).toInt(), (2 * dp).toInt(), (7 * dp).toInt(), (2 * dp).toInt())
        setBackgroundResource(if (isPositive) R.drawable.bg_badge_gold else R.drawable.bg_badge_crimson)
        setTextColor(ContextCompat.getColor(this@GameActivity, R.color.text_parchment))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = (5 * dp).toInt() }
    }

    private fun setActionButtonsEnabled(enabled: Boolean) {
        for (i in 0 until binding.llQuickActions.childCount) binding.llQuickActions.getChildAt(i).isEnabled = enabled
        binding.btnFreeAction.isEnabled = enabled && state.freeActionsRemaining > 0
        binding.btnSkills.isEnabled = enabled
        binding.btnAssist.isEnabled = enabled
    }

    private fun updateMuteIcon() {
        binding.btnMute.setImageResource(if (settings.mutedSfx && settings.mutedBgm) R.drawable.ic_sound_off else R.drawable.ic_sound_on)
    }

    override fun onStart() { super.onStart(); BgmManager.onForeground() }
    override fun onStop() { BgmManager.onBackground(); super.onStop() }
    override fun onDestroy() { soundFx.release(); super.onDestroy() }
}
