package com.example.dadukronik.ui

import android.content.Context
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.dadukronik.R
import com.example.dadukronik.engine.ContentRepository
import com.example.dadukronik.model.GameState
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton

object LevelUpBottomSheet {
    fun show(
        context: Context,
        repo: ContentRepository,
        state: GameState,
        level: Int,
        onChoiceSelected: (choiceId: String) -> Unit
    ) {
        val rew = repo.levelRewards[level] ?: return
        val dp = context.resources.displayMetrics.density
        val dialog = BottomSheetDialog(context, R.style.Theme_DaduKronik_BottomSheet)
        dialog.setCancelable(false)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ContextCompat.getColor(context, R.color.surface_slate))
            setPadding((20 * dp).toInt(), (20 * dp).toInt(), (20 * dp).toInt(), (24 * dp).toInt())
        }

        root.addView(TextView(context).apply {
            text = if (rew.unlockSpecialization) "Lv $level — Pilih Spesialisasi!" else "Naik ke Level $level!"
            setTextColor(ContextCompat.getColor(context, R.color.gold_bright))
            textSize = 20f
            setTypeface(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
        })
        root.addView(TextView(context).apply {
            text = "HP Maks +${rew.hpGain} otomatis aktif. Pilih peningkatanmu:"
            setTextColor(ContextCompat.getColor(context, R.color.text_muted_sand))
            textSize = 12.5f
            setPadding(0, (4 * dp).toInt(), 0, (14 * dp).toInt())
        })

        if (rew.unlockSpecialization) {
            for (spec in repo.getSpecializationsForRole(state.roleId)) {
                root.addView(MaterialButton(context).apply {
                    text = "${spec.name}\n${spec.desc}"
                    isAllCaps = false
                    textSize = 13f
                    setTextColor(ContextCompat.getColor(context, R.color.bg_obsidian))
                    setBackgroundColor(ContextCompat.getColor(context, R.color.gold_antique))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = (10 * dp).toInt() }
                    setOnClickListener { dialog.dismiss(); onChoiceSelected(spec.id) }
                })
            }
        } else {
            for (ch in rew.choices) {
                root.addView(MaterialButton(context).apply {
                    text = ch.label
                    isAllCaps = false
                    textSize = 13.5f
                    setTextColor(ContextCompat.getColor(context, R.color.bg_obsidian))
                    setBackgroundColor(ContextCompat.getColor(context, R.color.accent_amber))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = (10 * dp).toInt() }
                    setOnClickListener { dialog.dismiss(); onChoiceSelected(ch.id) }
                })
            }
        }

        dialog.setContentView(ScrollView(context).apply { addView(root) })
        dialog.show()
    }
}
