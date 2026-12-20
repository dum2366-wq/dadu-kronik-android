package com.example.dadukronik.ui

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.example.dadukronik.R
import com.example.dadukronik.ai.HybridAiClient
import com.example.dadukronik.engine.RunPersistence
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
        val swMute = view.findViewById<MaterialSwitch>(R.id.swMuteAudio)
        val etQuota = view.findViewById<TextInputEditText>(R.id.etFreeQuota)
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
        swMute.isChecked = currentSettings.muted
        etQuota.setText(currentSettings.freeActionQuota.toString())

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
            val quota = etQuota.text?.toString()?.toIntOrNull()?.coerceIn(1, 20) ?: 5
            return AiSettings(
                mode = mode,
                geminiApiKey = etGeminiKey.text?.toString()?.trim().orEmpty(),
                geminiModel = etGeminiModel.text?.toString()?.trim().orEmpty().ifBlank { "gemini-2.5-flash" },
                proxyUrl = etProxyUrl.text?.toString()?.trim().orEmpty(),
                proxyBearerToken = etProxyToken.text?.toString()?.trim().orEmpty(),
                useAiNarrator = swNarrator.isChecked,
                freeActionQuota = quota,
                muted = swMute.isChecked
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
                tvResult.setTextColor(
                    ContextCompat.getColor(context, if (ok) R.color.status_emerald_bright else R.color.status_crimson)
                )
                tvResult.text = msg
                btnTest.isEnabled = true
            }
        }

        btnSave.setOnClickListener {
            val saved = readForm()
            RunPersistence.saveSettings(context, saved)
            onSaved(saved)
            dialog.dismiss()
        }

        dialog.setContentView(view)
        dialog.show()
    }
}
