package com.example.dadukronik.ui

import android.content.Context
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.dadukronik.R
import com.example.dadukronik.model.RollMode
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton

object TutorialDialog {
    fun show(context: Context, onFinished: () -> Unit = {}) {
        val dp = context.resources.displayMetrics.density
        val dialog = BottomSheetDialog(context, R.style.Theme_DaduKronik_BottomSheet)
        var step = 0

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(ContextCompat.getColor(context, R.color.surface_slate))
            setPadding((20 * dp).toInt(), (18 * dp).toInt(), (20 * dp).toInt(), (24 * dp).toInt())
        }
        val tvTitle = TextView(context).apply {
            setTextColor(ContextCompat.getColor(context, R.color.gold_bright))
            textSize = 19f
            setTypeface(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
        }
        val dice = D20DiceView(context).apply {
            layoutParams = LinearLayout.LayoutParams((130 * dp).toInt(), (92 * dp).toInt()).apply {
                topMargin = (10 * dp).toInt()
                bottomMargin = (8 * dp).toInt()
            }
        }
        val tvBody = TextView(context).apply {
            setTextColor(ContextCompat.getColor(context, R.color.text_parchment))
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, (14 * dp).toInt())
        }
        val btnNext = MaterialButton(context).apply {
            isAllCaps = false
            setTextColor(ContextCompat.getColor(context, R.color.bg_obsidian))
            setBackgroundColor(ContextCompat.getColor(context, R.color.gold_antique))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val btnSkip = MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Lewati Latihan"
            isAllCaps = false
            setTextColor(ContextCompat.getColor(context, R.color.text_muted_sand))
            setOnClickListener { dialog.dismiss(); onFinished() }
        }

        fun renderStep() {
            when (step) {
                0 -> {
                    tvTitle.text = "Latihan 1/3 • Peluang & Advantage"
                    tvBody.text = "Setiap tombol menampilkan peluang sukses eksak (~%). Saat musuh Buta/Lumpuh, kamu melempar 2d20 dan mengambil yang tertinggi!"
                    btnNext.text = "Coba Lempar Advantage!"
                    dice.setStaticResult(17, D20DiceView.DiceVisualState.SUCCESS, second = 6, mode = RollMode.ADVANTAGE)
                }
                1 -> {
                    tvTitle.text = "Latihan 2/3 • Reroll 1 Fokus"
                    tvBody.text = "Jika lemparan gagal (termasuk Natural 1!), kamu bisa menghabiskan 1 Fokus untuk melempar ulang dadu dan membalikkan takdir."
                    btnNext.text = "Coba Reroll Fokus!"
                    dice.setStaticResult(1, D20DiceView.DiceVisualState.CRIT_FAIL)
                }
                else -> {
                    tvTitle.text = "Latihan 3/3 • Aksi Bebas & Teman"
                    tvBody.text = "Ketuk 'Bebas' untuk menulis trikmu sendiri (offline/AI) atau ketuk potret teman untuk melancarkan Assist & obrolan Kemah!"
                    btnNext.text = "Siap Memulai Ekspedisi!"
                    dice.setStaticResult(20, D20DiceView.DiceVisualState.CRIT_SUCCESS)
                }
            }
        }

        btnNext.setOnClickListener {
            when (step) {
                0 -> {
                    dice.animateRoll(18, D20DiceView.DiceVisualState.SUCCESS, 450L, 7, RollMode.ADVANTAGE) {
                        step = 1; renderStep()
                    }
                }
                1 -> {
                    dice.animateRoll(19, D20DiceView.DiceVisualState.SUCCESS, 450L) {
                        step = 2; renderStep()
                    }
                }
                else -> {
                    dialog.dismiss()
                    onFinished()
                }
            }
        }

        root.addView(tvTitle); root.addView(dice); root.addView(tvBody); root.addView(btnNext); root.addView(btnSkip)
        renderStep()
        dialog.setContentView(root)
        dialog.show()
    }
}
