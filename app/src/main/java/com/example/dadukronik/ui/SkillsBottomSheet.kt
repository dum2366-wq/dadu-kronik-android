package com.example.dadukronik.ui

import android.content.Context
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.dadukronik.R
import com.example.dadukronik.engine.RuleEngine
import com.example.dadukronik.model.GameState
import com.example.dadukronik.model.SkillDef
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton

object SkillsBottomSheet {
    fun show(
        context: Context,
        ruleEngine: RuleEngine,
        state: GameState,
        onCastSkill: (SkillDef) -> Unit
    ) {
        val dp = context.resources.displayMetrics.density
        val dialog = BottomSheetDialog(context, R.style.Theme_DaduKronik_BottomSheet)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ContextCompat.getColor(context, R.color.surface_slate))
            setPadding((20 * dp).toInt(), (20 * dp).toInt(), (20 * dp).toInt(), (24 * dp).toInt())
        }

        val role = ruleEngine.getRole(state)
        root.addView(TextView(context).apply {
            text = "Jurus ${role.displayName} (Lv ${state.level})"
            setTextColor(ContextCompat.getColor(context, R.color.gold_bright))
            textSize = 19f
            setTypeface(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
        })
        root.addView(TextView(context).apply {
            text = "Fokus: ${state.focus}/${state.maxFocus}" +
                (ruleEngine.repository.getSpecialization(state.specializationId)?.let { " • ${it.name}" } ?: "")
            setTextColor(ContextCompat.getColor(context, R.color.text_muted_sand))
            textSize = 12f
            setPadding(0, (4 * dp).toInt(), 0, (12 * dp).toInt())
        })

        for (skill in ruleEngine.getUnlockedSkills(state)) {
            val cd = state.skillCooldowns[skill.id] ?: 0
            val ultLocked = skill.isUltimate && state.ultimateUsedThisFight
            val canUse = cd == 0 && !ultLocked && state.focus >= skill.focusCost

            val card = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                setBackgroundResource(R.drawable.bg_panel_subtle)
                setPadding((12 * dp).toInt(), (10 * dp).toInt(), (12 * dp).toInt(), (10 * dp).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (8 * dp).toInt() }
            }
            val info = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val tag = if (skill.isUltimate) "★ PUNCAK" else "T${skill.tier} • ${skill.stat.code}"
            info.addView(TextView(context).apply {
                text = "${skill.name} [$tag]"
                setTextColor(ContextCompat.getColor(context, if (skill.isUltimate) R.color.accent_amber else R.color.gold_bright))
                textSize = 13.5f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            val statusTxt = when {
                ultLocked -> "Sudah dipakai di pertarungan ini"
                cd > 0 -> "Cooldown: $cd giliran"
                else -> "Biaya: ${skill.focusCost} Fokus"
            }
            info.addView(TextView(context).apply {
                text = "${skill.desc}\n$statusTxt"
                setTextColor(ContextCompat.getColor(context, R.color.text_muted_sand))
                textSize = 11f
            })
            card.addView(info)
            card.addView(MaterialButton(context).apply {
                text = "Pakai"
                isAllCaps = false
                isEnabled = canUse
                setTextColor(ContextCompat.getColor(context, R.color.bg_obsidian))
                setBackgroundColor(ContextCompat.getColor(context, R.color.gold_antique))
                setOnClickListener { dialog.dismiss(); onCastSkill(skill) }
            })
            root.addView(card)
        }

        dialog.setContentView(ScrollView(context).apply { addView(root) })
        dialog.show()
    }
}
