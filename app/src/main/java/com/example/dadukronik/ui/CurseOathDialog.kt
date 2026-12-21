package com.example.dadukronik.ui

import android.content.Context
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.dadukronik.R
import com.example.dadukronik.engine.ContentRepository
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton

object CurseOathDialog {
    fun show(
        context: Context,
        repo: ContentRepository,
        preselected: Set<String>,
        onConfirm: (Set<String>) -> Unit
    ) {
        val dp = context.resources.displayMetrics.density
        val dialog = BottomSheetDialog(context, R.style.Theme_DaduKronik_BottomSheet)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ContextCompat.getColor(context, R.color.surface_slate))
            setPadding((18 * dp).toInt(), (18 * dp).toInt(), (18 * dp).toInt(), (24 * dp).toInt())
        }
        val selected = preselected.toMutableSet()
        val tvMult = TextView(context).apply {
            setTextColor(ContextCompat.getColor(context, R.color.accent_amber))
            textSize = 12.5f
            setPadding(0, (4 * dp).toInt(), 0, (12 * dp).toInt())
        }
        fun refreshMult() {
            val pct = selected.size * 25
            tvMult.text = "Aktif: ${selected.size}/5 Sumpah • Bonus Skor: +$pct%"
        }
        refreshMult()

        root.addView(TextView(context).apply {
            text = "Sumpah Kutukan (Opsional)"
            setTextColor(ContextCompat.getColor(context, R.color.gold_bright))
            textSize = 20f
            setTypeface(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
        })
        root.addView(tvMult)

        for (curse in repo.curses) {
            root.addView(CheckBox(context).apply {
                text = "${curse.name} (+${curse.scoreBonusPct}%)\n${curse.desc}"
                isChecked = selected.contains(curse.id)
                setTextColor(ContextCompat.getColor(context, R.color.text_parchment))
                textSize = 12f
                buttonTintList = ContextCompat.getColorStateList(context, R.color.status_crimson)
                setPadding((6 * dp).toInt(), (6 * dp).toInt(), 0, (8 * dp).toInt())
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selected.add(curse.id) else selected.remove(curse.id)
                    refreshMult()
                }
            })
        }

        root.addView(MaterialButton(context).apply {
            text = "Mulai Ekspedisi"
            isAllCaps = false
            setTextColor(ContextCompat.getColor(context, R.color.bg_obsidian))
            setBackgroundColor(ContextCompat.getColor(context, R.color.gold_antique))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (10 * dp).toInt() }
            setOnClickListener { dialog.dismiss(); onConfirm(selected.toSet()) }
        })

        dialog.setContentView(ScrollView(context).apply { addView(root) })
        dialog.show()
    }
}
