package com.example.dadukronik.ui

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.example.dadukronik.R
import com.example.dadukronik.ai.HybridAiClient
import com.example.dadukronik.audio.BgmManager
import com.example.dadukronik.engine.RunPersistence
import com.example.dadukronik.engine.SkinCatalog
import com.example.dadukronik.model.AiMode
import com.example.dadukronik.model.AiSettings
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch

object SettingsDialog {
    fun show(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        aiClient: HybridAiClient,
        currentSettings: AiSettings,
        onExportBackup: (() -> Unit)? = null,
        onImportBackup: (() -> Unit)? = null,
        onSaved: (AiSettings) -> Unit
    ) {
        val dialog = BottomSheetDialog(context, R.style.Theme_DaduKronik_BottomSheet)
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_settings, null)

        val rgMode = view.findViewById<RadioGroup>(R.id.rgAiMode)
        val rbOffline = view.findViewById<RadioButton>(R.id.rbOffline)
        val rbGemini = view.findViewById<RadioButton>(R.id.rbGemini)
        val rbProxy = view.findViewById<RadioButton>(R.id.rbProxy)
        val llGemini = view.findViewById<LinearLayout>(R.id.llGeminiFields)
        val llProxy = view.findViewById<LinearLayout>(R.id.llProxyFields)
        val etGeminiKey = view.findViewById<TextInputEditText>(R.id.etGeminiKey)
        val etGeminiModel = view.findViewById<TextInputEditText>(R.id.etGeminiModel)
        val etProxyUrl = view.findViewById<TextInputEditText>(R.id.etProxyUrl)
        val etProxyToken = view.findViewById<TextInputEditText>(R.id.etProxyToken)
        val swNarrator = view.findViewById<MaterialSwitch>(R.id.swAiNarrator)
        val swQaUnlock = view.findViewById<MaterialSwitch>(R.id.swQaUnlockAll)
        val swLargeText = view.findViewById<MaterialSwitch>(R.id.swLargeText)
        val rbSantai = view.findViewById<RadioButton>(R.id.rbPacingSantai)
        val rbNormal = view.findViewById<RadioButton>(R.id.rbPacingNormal)
        val rbCepat = view.findViewById<RadioButton>(R.id.rbPacingCepat)
        val previewDice = view.findViewById<D20DiceView>(R.id.previewDiceSkin)
        val llSkins = view.findViewById<LinearLayout>(R.id.llSkinChoices)
        val btnExport = view.findViewById<MaterialButton>(R.id.btnExportBackup)
        val btnImport = view.findViewById<MaterialButton>(R.id.btnImportBackup)
        val sbBgm = view.findViewById<SeekBar>(R.id.sbBgmVolume)
        val swMuteBgm = view.findViewById<MaterialSwitch>(R.id.swMuteBgm)
        val sbSfx = view.findViewById<SeekBar>(R.id.sbSfxVolume)
        val swMuteSfx = view.findViewById<MaterialSwitch>(R.id.swMuteAudio)
        val etQuota = view.findViewById<TextInputEditText>(R.id.etFreeQuota)
        val llBgmList = view.findViewById<LinearLayout>(R.id.llBgmStatusList)
        val tvResult = view.findViewById<TextView>(R.id.tvTestResult)
        val btnTest = view.findViewById<MaterialButton>(R.id.btnTestConnection)
        val btnSave = view.findViewById<MaterialButton>(R.id.btnSaveSettings)

        when (currentSettings.mode) {
            AiMode.OFFLINE -> rbOffline.isChecked = true
            AiMode.BYOK_GEMINI -> rbGemini.isChecked = true
            AiMode.CUSTOM_PROXY -> rbProxy.isChecked = true
        }
        etGeminiKey.setText(currentSettings.geminiApiKey)
        etGeminiModel.setText(currentSettings.geminiModel)
        etProxyUrl.setText(currentSettings.proxyUrl)
        etProxyToken.setText(currentSettings.proxyBearerToken)
        swNarrator.isChecked = currentSettings.useAiNarrator
        swQaUnlock.isChecked = currentSettings.qaUnlockAllRoles
        swLargeText.isChecked = currentSettings.largeText
        when (currentSettings.pacingId) {
            "santai" -> rbSantai.isChecked = true
            "cepat" -> rbCepat.isChecked = true
            else -> rbNormal.isChecked = true
        }
        sbBgm.progress = (currentSettings.bgmVolume * 100).toInt()
        swMuteBgm.isChecked = currentSettings.mutedBgm
        sbSfx.progress = (currentSettings.sfxVolume * 100).toInt()
        swMuteSfx.isChecked = currentSettings.mutedSfx
        etQuota.setText(currentSettings.freeActionQuota.toString())

        var chosenSkin = currentSettings.selectedDiceSkin
        var chosenFrame = currentSettings.selectedFrameTheme
        val gallery = RunPersistence.loadGallery(context)
        val dp = context.resources.displayMetrics.density

        fun renderSkinPicker() {
            previewDice.setSkin(chosenSkin)
            previewDice.setStaticResult(20, D20DiceView.DiceVisualState.IDLE)
            llSkins.removeAllViews()
            val unlockedSkins = SkinCatalog.getUnlockedDiceSkins(gallery, swQaUnlock.isChecked)
            for (skin in SkinCatalog.DICE_SKINS) {
                val ok = unlockedSkins.contains(skin.id)
                llSkins.addView(TextView(context).apply {
                    val mark = if (skin.id == chosenSkin) "● " else if (ok) "○ " else "🔒 "
                    text = "$mark${skin.name}" + if (!ok) " — ${skin.unlockHint}" else ""
                    textSize = 11f
                    setPadding((8 * dp).toInt(), (4 * dp).toInt(), (8 * dp).toInt(), (4 * dp).toInt())
                    setTextColor(ContextCompat.getColor(context, if (skin.id == chosenSkin) R.color.gold_bright else if (ok) R.color.text_parchment else R.color.text_muted_sand))
                    if (ok) setOnClickListener { chosenSkin = skin.id; renderSkinPicker() }
                })
            }
            val unlockedFrames = SkinCatalog.getUnlockedFrameThemes(gallery, swQaUnlock.isChecked)
            for (ft in SkinCatalog.FRAME_THEMES) {
                val ok = unlockedFrames.contains(ft.id)
                llSkins.addView(TextView(context).apply {
                    val mark = if (ft.id == chosenFrame) "■ " else if (ok) "□ " else "🔒 "
                    text = "Bingkai: $mark${ft.name}" + if (!ok) " — ${ft.unlockHint}" else ""
                    textSize = 11f
                    setPadding((8 * dp).toInt(), (3 * dp).toInt(), (8 * dp).toInt(), (3 * dp).toInt())
                    setTextColor(ContextCompat.getColor(context, if (ft.id == chosenFrame) R.color.accent_amber else if (ok) R.color.text_parchment else R.color.text_muted_sand))
                    if (ok) setOnClickListener { chosenFrame = ft.id; renderSkinPicker() }
                })
            }
        }
        renderSkinPicker()
        swQaUnlock.setOnCheckedChangeListener { _, _ -> renderSkinPicker() }

        btnExport.visibility = if (onExportBackup != null) View.VISIBLE else View.GONE
        btnImport.visibility = if (onImportBackup != null) View.VISIBLE else View.GONE
        btnExport.setOnClickListener { dialog.dismiss(); onExportBackup?.invoke() }
        btnImport.setOnClickListener { dialog.dismiss(); onImportBackup?.invoke() }

        for ((trackId, label, installed) in BgmManager.getInstalledStatuses(context)) {
            llBgmList.addView(TextView(context).apply {
                text = "$trackId ($label) — ${if (installed) "● Terpasang" else "○ Belum diunggah"}"
                textSize = 11f
                setTextColor(ContextCompat.getColor(context, if (installed) R.color.status_emerald_bright else R.color.text_muted_sand))
            })
        }

        fun refreshVisibility() {
            llGemini.visibility = if (rbGemini.isChecked) View.VISIBLE else View.GONE
            llProxy.visibility = if (rbProxy.isChecked) View.VISIBLE else View.GONE
        }
        refreshVisibility()
        rgMode.setOnCheckedChangeListener { _, _ -> refreshVisibility() }

        fun readForm(): AiSettings {
            val mode = when {
                rbGemini.isChecked -> AiMode.BYOK_GEMINI
                rbProxy.isChecked -> AiMode.CUSTOM_PROXY
                else -> AiMode.OFFLINE
            }
            val pacing = when {
                rbSantai.isChecked -> "santai"
                rbCepat.isChecked -> "cepat"
                else -> "normal"
            }
            return AiSettings(
                mode = mode,
                geminiApiKey = etGeminiKey.text?.toString()?.trim().orEmpty(),
                geminiModel = etGeminiModel.text?.toString()?.trim().orEmpty().ifBlank { "gemini-2.5-flash" },
                proxyUrl = etProxyUrl.text?.toString()?.trim().orEmpty(),
                proxyBearerToken = etProxyToken.text?.toString()?.trim().orEmpty(),
                useAiNarrator = swNarrator.isChecked,
                freeActionQuota = etQuota.text?.toString()?.toIntOrNull()?.coerceIn(1, 20) ?: 5,
                mutedSfx = swMuteSfx.isChecked,
                mutedBgm = swMuteBgm.isChecked,
                sfxVolume = sbSfx.progress / 100f,
                bgmVolume = sbBgm.progress / 100f,
                qaUnlockAllRoles = swQaUnlock.isChecked,
                selectedDiceSkin = chosenSkin,
                selectedFrameTheme = chosenFrame,
                largeText = swLargeText.isChecked,
                pacingId = pacing,
                tutorialSeen = currentSettings.tutorialSeen
            )
        }

        btnTest.setOnClickListener {
            val draft = readForm()
            btnTest.isEnabled = false
            tvResult.visibility = View.VISIBLE
            tvResult.setTextColor(ContextCompat.getColor(context, R.color.gold_bright))
            tvResult.text = "Menguji koneksi..."
            lifecycleOwner.lifecycleScope.launch {
                val (ok, msg) = aiClient.testConnection(draft)
                tvResult.setTextColor(ContextCompat.getColor(context, if (ok) R.color.status_emerald_bright else R.color.status_crimson))
                tvResult.text = msg
                btnTest.isEnabled = true
            }
        }

        btnSave.setOnClickListener {
            val saved = readForm()
            RunPersistence.saveSettings(context, saved)
            BgmManager.setVolumeAndMute(saved.bgmVolume, saved.mutedBgm)
            onSaved(saved)
            dialog.dismiss()
        }

        dialog.setContentView(view)
        dialog.show()
    }
}
