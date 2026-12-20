package com.example.dadukronik.ui

import android.content.Context
import android.view.LayoutInflater
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.dadukronik.R
import com.example.dadukronik.model.AiSettings
import com.example.dadukronik.model.GameState
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.textfield.TextInputEditText

object FreeActionBottomSheet {
    private val SUGGESTIONS = listOf(
        "Lempar pasir ke matanya",
        "Sulut obor dan lempar api",
        "Tendang lututnya dengan keras",
        "Gertak agar ia ragu",
        "Menghindar dan atur napas"
    )

    fun show(
        context: Context,
        state: GameState,
        settings: AiSettings,
        onSubmit: (String) -> Unit
    ) {
        val dialog = BottomSheetDialog(context, R.style.Theme_DaduKronik_BottomSheet)
        val view = LayoutInflater.from(context).inflate(R.layout.sheet_free_action, null)
        val tvQuota = view.findViewById<TextView>(R.id.tvFreeQuotaInfo)
        val etInput = view.findViewById<TextInputEditText>(R.id.etFreeAction)
        val cgSuggestions = view.findViewById<ChipGroup>(R.id.cgSuggestions)
        val btnSubmit = view.findViewById<MaterialButton>(R.id.btnSubmitFreeAction)

        tvQuota.text = "Sisa kuota: ${state.freeActionsRemaining}/${state.freeActionsMax} • Mode: ${settings.mode.displayName}"
        btnSubmit.isEnabled = state.freeActionsRemaining > 0

        for (hint in SUGGESTIONS) {
            val chip = Chip(context).apply {
                text = hint
                setChipBackgroundColorResource(R.color.surface_slate_alt)
                setTextColor(ContextCompat.getColor(context, R.color.text_parchment))
                setChipStrokeColorResource(R.color.gold_dim)
                chipStrokeWidth = 1.5f
                textSize = 11.5f
                setOnClickListener { etInput.setText(hint) }
            }
            cgSuggestions.addView(chip)
        }

        btnSubmit.setOnClickListener {
            val text = etInput.text?.toString()?.trim().orEmpty()
            if (text.isNotEmpty()) {
                dialog.dismiss()
                onSubmit(text)
            } else {
                etInput.error = "Tuliskan aksimu dulu"
            }
        }

        dialog.setContentView(view)
        dialog.show()
    }
}
