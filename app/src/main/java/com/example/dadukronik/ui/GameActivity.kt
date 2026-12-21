package com.example.dadukronik.ui

import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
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
import com.example.dadukronik.engine.ChroniclerEngine
import com.example.dadukronik.engine.CodexData
import com.example.dadukronik.engine.ContentRepository
import com.example.dadukronik.engine.EndingCardMetaBuilder
import com.example.dadukronik.engine.EndingEvaluator
import com.example.dadukronik.engine.GamePacing
import com.example.dadukronik.engine.PacingPreset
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
import com.example.dadukronik.model.RollMode
import com.example.dadukronik.model.StatusType
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch
import kotlin.random.Random

class GameActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ROLE_ID = "extra_role_id"
        const val EXTRA_NEW_RUN = "extra_new_run"
        const val EXTRA_DAILY_SEED = "extra_daily_seed"
        const val EXTRA_BOSS_RUSH = "extra_boss_rush"
        const val EXTRA_CURSES = "extra_curses"
    }

    private lateinit var binding: ActivityGameBinding
    private lateinit var repo: ContentRepository
    private lateinit var chronicler: ChroniclerEngine
    private lateinit var ruleEngine: RuleEngine
    private lateinit var soundFx: SoundFx
    private val aiClient = HybridAiClient()

    private lateinit var settings: AiSettings
    private lateinit var state: GameState
    private var isBusy: Boolean = false
    private var endingRecorded: Boolean = false
    private var lastChapterSeen: Int = 1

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
        chronicler = ChroniclerEngine.fromAssets(this)
        settings = RunPersistence.loadSettings(this)
        soundFx = SoundFx(this, settings.mutedSfx, settings.sfxVolume)
        BgmManager.setVolumeAndMute(settings.bgmVolume, settings.mutedBgm)
        binding.d20DiceView.setSkin(settings.selectedDiceSkin)

        val dailySeed = intent.getStringExtra(EXTRA_DAILY_SEED)
        val isBossRush = intent.getBooleanExtra(EXTRA_BOSS_RUSH, false)
        val curses = intent.getStringArrayListExtra(EXTRA_CURSES)?.toSet().orEmpty()
        val roller = if (!dailySeed.isNullOrBlank()) RandomDiceRoller(Random(dailySeed.hashCode().toLong())) else RandomDiceRoller()
        ruleEngine = RuleEngine(repo, roller)

        val isNewRun = intent.getBooleanExtra(EXTRA_NEW_RUN, false)
        val roleId = intent.getStringExtra(EXTRA_ROLE_ID) ?: "pejuang"
        state = when {
            isNewRun && isBossRush -> ruleEngine.startBossRush(roleId, curses)
            isNewRun -> ruleEngine.startNewGame(roleId, settings.freeActionQuota, dailySeed, curses)
            else -> RunPersistence.loadGame(this) ?: ruleEngine.startNewGame("pejuang", settings.freeActionQuota)
        }
        lastChapterSeen = ruleEngine.getCurrentNode(state).chapter
        if (curses.isNotEmpty()) {
            state = state.copy(lastChroniclerLine = chronicler.pickLine("OATH_ACTIVE"))
        }
        RunPersistence.saveGame(this, state)
        RunPersistence.saveCheckpoint(this, state)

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
            InventoryBottomSheet.show(
                context = this, repo = repo, state = state,
                currentNodeType = ruleEngine.getCurrentNode(state).type,
                onUseItem = { soundFx.play(SoundFx.Sfx.HEAL); applyAndRender(ruleEngine.useItem(state, it)) },
                onBuyItem = { soundFx.play(SoundFx.Sfx.TAP); applyAndRender(ruleEngine.buyItem(state, it)) },
                onCraftRecipe = { soundFx.play(SoundFx.Sfx.LEVEL_UP); applyAndRender(ruleEngine.craftRecipe(state, it)) }
            )
        }
        binding.btnSettings.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            SettingsDialog.show(this, this, aiClient, settings) { updated ->
                settings = updated
                soundFx.isMuted = updated.mutedSfx
                soundFx.volume = updated.sfxVolume
                BgmManager.setVolumeAndMute(updated.bgmVolume, updated.mutedBgm)
                binding.d20DiceView.setSkin(updated.selectedDiceSkin)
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
        binding.btnShareEnding.text = "Bagikan Kartu"
        binding.btnShareEnding.setOnClickListener {
            val meta = try {
                EndingCardMetaBuilder.build(state, repo, settings.selectedFrameTheme)
            } catch (_: Exception) { null } ?: return@setOnClickListener
            EndingCardRenderer.renderAndShare(this, meta)
        }
        binding.btnPlayAgain.setOnClickListener {
            soundFx.play(SoundFx.Sfx.TAP)
            endingRecorded = false
            state = if (state.isBossRush) {
                ruleEngine.startBossRush(state.roleId, state.activeCurses)
            } else {
                ruleEngine.startNewGame(state.roleId, settings.freeActionQuota, state.dailySeed, state.activeCurses)
            }
            RunPersistence.saveGame(this, state)
            binding.d20DiceView.setStaticResult(20, D20DiceView.DiceVisualState.IDLE)
            renderState()
            updateAdaptiveBgm()
        }
        binding.btnBackHome.setOnClickListener { soundFx.play(SoundFx.Sfx.TAP); finish() }
    }

    private fun applyAndRender(nextState: GameState) {
        val prev = state
        state = updateChronicler(prev, nextState)
        val newChapter = ruleEngine.getCurrentNode(state).chapter
        if (newChapter != lastChapterSeen) {
            lastChapterSeen = newChapter
            RunPersistence.saveCheckpoint(this, state)
        }
        if (state.companions.size > prev.companions.size) soundFx.play(SoundFx.Sfx.RECRUIT)
        if (state.level > prev.level) soundFx.play(SoundFx.Sfx.LEVEL_UP)
        RunPersistence.saveGame(this, state)
        checkEndingRecorded()
        renderState()
        updateAdaptiveBgm()
        checkPendingLevelUp()
    }

    private fun updateChronicler(prev: GameState, next: GameState): GameState {
        val line = when {
            next.endingResult?.mainEnding?.id == "end_dikhianati_kawah" -> chronicler.pickLine("COMPANION_BETRAYAL")
            next.phase == GamePhase.VICTORY && prev.phase != GamePhase.VICTORY -> chronicler.pickLine("VICTORY")
            next.bossPhaseTwo && !prev.bossPhaseTwo -> chronicler.pickLine("BOSS_PHASE_2")
            next.companions.size > prev.companions.size && prev.companions.isEmpty() -> chronicler.pickLine("FIRST_COMPANION_JOIN")
            next.companions.any { it.loyalty >= 4 } && prev.companions.none { it.loyalty >= 4 } -> chronicler.pickLine("LOYALTY_HIGH")
            ruleEngine.getCurrentNode(next).chapter != ruleEngine.getCurrentNode(prev).chapter -> chronicler.pickLine("CHAPTER_ENTER")
            next.lastOutcome?.isCritSuccess == true && next.lastOutcome != prev.lastOutcome -> chronicler.pickLine("NAT_20")
            next.lastOutcome?.isCritFail == true && next.lastOutcome != prev.lastOutcome -> chronicler.pickLine("NAT_1")
            else -> next.lastChroniclerLine
        }
        return if (line != next.lastChroniclerLine) next.copy(lastChroniclerLine = line) else next
    }

    private fun handleAction(action: ActionOption) {
        if (isBusy || state.phase != GamePhase.ACTIVE) return
        soundFx.play(SoundFx.Sfx.TAP)
        val next = ruleEngine.executeAction(state, action)
        if (next.lastOutcome != null) animateTransition(next) else {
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
        val preset = PacingPreset.fromId(settings.pacingId)

        val visualState = when {
            outcome.isCritSuccess -> D20DiceView.DiceVisualState.CRIT_SUCCESS
            outcome.isCritFail -> D20DiceView.DiceVisualState.CRIT_FAIL
            outcome.isSuccess -> D20DiceView.DiceVisualState.SUCCESS
            else -> D20DiceView.DiceVisualState.FAIL
        }

        binding.d20DiceView.animateRoll(
            finalValue = outcome.rawRoll,
            visualState = visualState,
            durationMs = GamePacing.rollAnimMs(preset),
            secondFinal = outcome.secondRoll,
            mode = outcome.rollMode
        ) {
            isBusy = false
            val prev = state
            state = updateChronicler(prev, nextState)
            val newChapter = ruleEngine.getCurrentNode(state).chapter
            if (newChapter != lastChapterSeen) {
                lastChapterSeen = newChapter
                RunPersistence.saveCheckpoint(this, state)
            }
            if (state.level > prev.level) soundFx.play(SoundFx.Sfx.LEVEL_UP)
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
            state = state.copy(endingResult = end.copy(isNewEnding = !gallery.unlockedEndings.contains(end.mainEnding.id)))
            RunPersistence.saveGallery(this, ruleEngine.recordRunToGallery(gallery, state))

            // Offer Chapter Checkpoint retry once on defeat in normal campaign
            if (state.phase == GamePhase.DEFEAT && !state.isBossRush && state.activeCurses.isEmpty() && state.dailySeed == null && !state.chapterCheckpointUsed) {
                val cp = RunPersistence.loadCheckpoint(this)
                if (cp != null) {
                    AlertDialog.Builder(this)
                        .setTitle("Ulang dari Awal Bab ${repo.getNode(cp.currentNodeId).chapter}?")
                        .setMessage("Kamu bisa mencoba ulang 1x gratis dari checkpoint awal bab ini.")
                        .setPositiveButton("Ulang Bab") { _, _ ->
                            endingRecorded = false
                            state = cp.copy(chapterCheckpointUsed = true)
                            RunPersistence.saveGame(this, state)
                            renderState()
                            updateAdaptiveBgm()
                        }
                        .setNegativeButton("Terima Akhir", null)
                        .show()
                }
            }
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

    private fun playScreenShake() { ObjectAnimator.ofFloat(binding.cardScene, "translationX", 0f, -16f, 16f, -10f, 10f, 0f).setDuration(360L).start() }
    private fun playRedFlash() { binding.viewFlashOverlay.alpha = 0.34f; binding.viewFlashOverlay.animate().alpha(0f).setDuration(340L).start() }

    @SuppressLint("MissingPermission")
    private fun vibrate(pattern: LongArray) {
        try {
            val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else { @Suppress("DEPRECATION") getSystemService(VIBRATOR_SERVICE) as Vibrator }
            v.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } catch (_: Exception) {}
    }

    private fun renderState() {
        val node = ruleEngine.getCurrentNode(state)
        val role = ruleEngine.getRole(state)
        val textScale = if (settings.largeText) 1.18f else 1.0f
        binding.tvNarrative.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f * textScale)
        updateMuteIcon()

        binding.tvHpLabel.text = "HP ${state.hp}/${state.maxHp}"
        binding.pbPlayerHp.max = state.maxHp
        binding.pbPlayerHp.progress = state.hp
        val hpRatio = state.hp.toFloat() / state.maxHp.coerceAtLeast(1)
        binding.pbPlayerHp.progressTintList = ContextCompat.getColorStateList(
            this, when { hpRatio > 0.5f -> R.color.status_emerald_bright; hpRatio > 0.25f -> R.color.accent_amber; else -> R.color.status_crimson }
        )

        val nextXp = ruleEngine.getXpForNextLevel(state.level)
        binding.pbPlayerXp.max = nextXp.coerceAtLeast(1)
        binding.pbPlayerXp.progress = state.xp.coerceAtMost(nextXp)
        binding.tvFocusPips.text = (0 until state.maxFocus).joinToString(" ") { if (it < state.focus) "●" else "○" }
        binding.tvGold.text = "${state.gold}g"
        val tags = buildString {
            if (!state.dailySeed.isNullOrBlank()) append(" • Daily")
            if (state.isBossRush) append(" • Rush")
            if (state.activeCurses.isNotEmpty()) append(" • ☠${state.activeCurses.size}")
        }
        binding.tvNodeStep.text = "Bab ${node.chapter} • Lv ${state.level} • ${role.displayName}$tags"

        // GM Chronicler strip
        if (state.lastChroniclerLine.isNotBlank()) {
            binding.llChroniclerStrip.visibility = View.VISIBLE
            binding.tvChroniclerLine.text = state.lastChroniclerLine
        } else {
            binding.llChroniclerStrip.visibility = View.GONE
        }

        // Companion bar
        val dp = resources.displayMetrics.density
        if (state.companions.isEmpty()) {
            binding.llCompanionBar.visibility = View.GONE
        } else {
            binding.llCompanionBar.visibility = View.VISIBLE
            binding.llCompanionBar.removeAllViews()
            for (ac in state.companions) {
                val def = repo.getCompanion(ac.id) ?: continue
                val chip = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setBackgroundResource(if (ac.assistCooldownLeft == 0) R.drawable.bg_badge_gold else R.drawable.bg_panel_subtle)
                    setPadding((8 * dp).toInt(), (4 * dp).toInt(), (10 * dp).toInt(), (4 * dp).toInt())
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * dp).toInt() }
                    setOnClickListener {
                        if (isBusy || state.phase != GamePhase.ACTIVE) return@setOnClickListener
                        if (node.type == NodeType.CAMP && !state.chattedInNodes.contains(node.id)) {
                            AlertDialog.Builder(this@GameActivity)
                                .setTitle("Ngobrol dengan ${def.name}")
                                .setMessage("${def.name} tampak merenung di dekat api unggun. Bagaimana tanggapanmu?")
                                .setPositiveButton("Dukung & semangati (+1 Loyalitas)") { _, _ ->
                                    soundFx.play(SoundFx.Sfx.RECRUIT)
                                    applyAndRender(ruleEngine.chatWithCompanionAtCamp(state, ac.id, true))
                                }
                                .setNegativeButton("Tegur keras (-1 Loyalitas)") { _, _ ->
                                    applyAndRender(ruleEngine.chatWithCompanionAtCamp(state, ac.id, false))
                                }
                                .setNeutralButton("Tutup", null)
                                .show()
                        } else {
                            soundFx.play(SoundFx.Sfx.RECRUIT)
                            applyAndRender(ruleEngine.executeCompanionAssist(state, ac.id))
                        }
                    }
                }
                val pid = resources.getIdentifier(def.portraitRes, "drawable", packageName)
                if (pid != 0) chip.addView(ImageView(this).apply {
                    setImageResource(pid); layoutParams = LinearLayout.LayoutParams((24 * dp).toInt(), (24 * dp).toInt())
                })
                val hint = if (node.type == NodeType.CAMP && !state.chattedInNodes.contains(node.id)) "Ngobrol" else if (ac.assistCooldownLeft == 0) "Siap!" else "CD ${ac.assistCooldownLeft}"
                chip.addView(TextView(this).apply {
                    text = " ${def.name} ♥${ac.loyalty} • $hint"
                    setTextColor(ContextCompat.getColor(this@GameActivity, R.color.text_parchment)); textSize = 10.5f
                })
                binding.llCompanionBar.addView(chip)
            }
        }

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

        // Clickable status chips with exact mechanical tooltips
        binding.llStatusChips.removeAllViews()
        state.playerStatuses.forEach { st -> binding.llStatusChips.addView(makeChip("Kamu: ${st.type.label} (${st.turnsRemaining})", !st.type.isNegative, st.type, st.turnsRemaining, dp)) }
        state.enemyStatuses.forEach { st -> binding.llStatusChips.addView(makeChip("Lawan: ${st.type.label} (${st.turnsRemaining})", false, st.type, st.turnsRemaining, dp)) }

        val outcome = state.lastOutcome
        if (end != null) {
            val gallery = RunPersistence.loadGallery(this)
            binding.tvDiceBanner.text = "Kode Takdir: ${end.destinyCode} • Ending ${gallery.unlockedEndings.size}/12"
            binding.tvDiceBanner.setTextColor(ContextCompat.getColor(this, R.color.gold_bright))
            binding.tvNarrative.text = buildString {
                append(end.mainEnding.summary)
                append("\n\n— Epilog Negeri —\n"); end.biomeEpilogues.forEach { append("• $it\n") }
                append("\n— Peranmu —\n${end.roleEpilogue}")
                if (end.companionEpilogues.isNotEmpty()) {
                    append("\n\n— Rekan Perjalanan —\n"); end.companionEpilogues.forEach { (_, text) -> append("• $text\n") }
                }
            }
        } else if (outcome != null) {
            val bonusTotal = outcome.statBonus + outcome.situationalBonus
            val verdict = when { outcome.isCritSuccess -> "KRITIS 20!"; outcome.isCritFail -> "GAGAL 1!"; outcome.isSuccess -> "BERHASIL"; else -> "GAGAL" }
            val modeTxt = if (outcome.rollMode != RollMode.NORMAL) " ${outcome.rollMode.label}" else ""
            binding.tvDiceBanner.text = "d20: ${outcome.rawRoll}${modeTxt} ${outcome.stat.code} ${if (bonusTotal >= 0) "+$bonusTotal" else bonusTotal} = ${outcome.total} vs DC ${outcome.dc} • $verdict"
            binding.tvDiceBanner.setTextColor(ContextCompat.getColor(this, when { outcome.isCritSuccess -> R.color.gold_bright; outcome.isSuccess -> R.color.status_emerald_bright; else -> R.color.status_crimson }))
            binding.tvNarrative.text = state.lastNarrative.ifBlank { node.introText }
        } else {
            val rm = ruleEngine.resolveRollMode(state)
            binding.tvDiceBanner.text = if (rm != RollMode.NORMAL) "Kondisi Lemparan: ${rm.label} (2d20)" else "Pilih aksimu untuk melempar d20"
            binding.tvDiceBanner.setTextColor(ContextCompat.getColor(this, if (rm == RollMode.ADVANTAGE) R.color.status_emerald_bright else if (rm == RollMode.DISADVANTAGE) R.color.status_crimson else R.color.gold_bright))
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
            val rm = ruleEngine.resolveRollMode(state)
            for (action in node.actions) {
                val badge = when {
                    action.stat != null -> {
                        val dcEff = ruleEngine.getEffectiveDc(state, action.dc)
                        val pct = ruleEngine.getActionOddsPercent(state, action)
                        val modeIcon = when (rm) { RollMode.ADVANTAGE -> " ▲"; RollMode.DISADVANTAGE -> " ▼"; else -> "" }
                        " [${action.stat.code} DC $dcEff • ~$pct%$modeIcon]"
                    }
                    action.goldCost > 0 -> " [${action.goldCost}g]"
                    action.hpCost > 0 -> " [-${action.hpCost} HP]"
                    else -> ""
                }
                binding.llQuickActions.addView(MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = "${action.label}$badge"
                    isAllCaps = false; textSize = 11f * (if (settings.largeText) 1.08f else 1f)
                    isEnabled = !awaitingReroll
                    setTextColor(ContextCompat.getColor(this@GameActivity, R.color.text_parchment))
                    setBackgroundColor(ContextCompat.getColor(this@GameActivity, R.color.surface_slate_alt))
                    strokeColor = ContextCompat.getColorStateList(this@GameActivity, R.color.gold_dim)
                    strokeWidth = (1 * dp).toInt(); cornerRadius = (9 * dp).toInt()
                    insetTop = 0; insetBottom = 0
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = (4 * dp).toInt(); minimumHeight = (38 * dp).toInt()
                    }
                    setPadding((9 * dp).toInt(), (5 * dp).toInt(), (9 * dp).toInt(), (5 * dp).toInt())
                    setOnClickListener { handleAction(action) }
                })
            }
            binding.btnFreeAction.text = "✦ Bebas (${state.freeActionsRemaining}/${state.freeActionsMax})"
            binding.btnFreeAction.isEnabled = !awaitingReroll && state.freeActionsRemaining > 0
            binding.btnSkills.isEnabled = !awaitingReroll && inCombat
            binding.btnAssist.isEnabled = !awaitingReroll && state.companions.any { it.assistCooldownLeft == 0 }
            binding.btnAssist.text = if (state.companions.isEmpty()) "Teman (-)" else "Teman (${state.companions.count { it.assistCooldownLeft == 0 }})"
        }
    }

    private fun makeChip(label: String, isPositive: Boolean, type: StatusType, turns: Int, dp: Float): TextView = TextView(this).apply {
        text = label; textSize = 10f
        setPadding((7 * dp).toInt(), (2 * dp).toInt(), (7 * dp).toInt(), (2 * dp).toInt())
        setBackgroundResource(if (isPositive) R.drawable.bg_badge_gold else R.drawable.bg_badge_crimson)
        setTextColor(ContextCompat.getColor(this@GameActivity, R.color.text_parchment))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = (5 * dp).toInt() }
        setOnClickListener {
            val tip = CodexData.tooltipFor(type)
            AlertDialog.Builder(this@GameActivity)
                .setTitle("${tip.title} ($turns giliran)")
                .setMessage(tip.detail)
                .setPositiveButton("Mengerti", null)
                .show()
        }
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
