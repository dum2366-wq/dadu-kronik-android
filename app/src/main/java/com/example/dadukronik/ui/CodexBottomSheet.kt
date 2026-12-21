package com.example.dadukronik.ui

import android.content.Context
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.dadukronik.R
import com.example.dadukronik.engine.CodexData
import com.example.dadukronik.engine.ContentRepository
import com.example.dadukronik.model.GalleryProgress
import com.google.android.material.bottomsheet.BottomSheetDialog

object CodexBottomSheet {
    fun show(context: Context, repo: ContentRepository, gallery: GalleryProgress) {
        val dp = context.resources.displayMetrics.density
        val dialog = BottomSheetDialog(context, R.style.Theme_DaduKronik_BottomSheet)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ContextCompat.getColor(context, R.color.surface_slate))
            setPadding((18 * dp).toInt(), (18 * dp).toInt(), (18 * dp).toInt(), (24 * dp).toInt())
        }

        root.addView(TextView(context).apply {
            text = "Catatan Dunia (Codex)"
            setTextColor(ContextCompat.getColor(context, R.color.gold_bright))
            textSize = 20f
            setTypeface(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
        })
        root.addView(TextView(context).apply {
            text = "Advantage (▲): lempar 2d20 ambil tertinggi. Disadvantage (▼): ambil terendah. Keduanya saling meniadakan. Natural 20 selalu berhasil; Natural 1 selalu gagal."
            setTextColor(ContextCompat.getColor(context, R.color.text_muted_sand))
            textSize = 11.5f
            setPadding(0, (6 * dp).toInt(), 0, (12 * dp).toInt())
        })

        root.addView(TextView(context).apply {
            text = "Glosarium Status Efek"
            setTextColor(ContextCompat.getColor(context, R.color.accent_amber))
            textSize = 15f
            setTypeface(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, (6 * dp).toInt())
        })
        for ((_, tip) in CodexData.STATUS_TOOLTIPS) {
            root.addView(TextView(context).apply {
                text = "• ${tip.title}: ${tip.detail}"
                setTextColor(ContextCompat.getColor(context, R.color.text_parchment))
                textSize = 11.5f
                setPadding(0, 0, 0, (4 * dp).toInt())
            })
        }

        root.addView(TextView(context).apply {
            text = "Bestiary (Lawan yang Dihadapi)"
            setTextColor(ContextCompat.getColor(context, R.color.accent_amber))
            textSize = 15f
            setTypeface(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
            setPadding(0, (12 * dp).toInt(), 0, (6 * dp).toInt())
        })
        for (node in repo.allNodes.filter { it.enemyName != null }) {
            val w = gallery.bestiaryWins[node.id] ?: 0
            val l = gallery.bestiaryLosses[node.id] ?: 0
            val seen = w + l > 0
            root.addView(TextView(context).apply {
                text = if (seen) {
                    "✓ ${node.enemyName} (HP ${node.enemyMaxHp}) — Menang $w / Kalah $l"
                } else {
                    "🔒 ??? (Bab ${node.chapter})"
                }
                setTextColor(ContextCompat.getColor(context, if (seen) R.color.text_parchment else R.color.text_muted_sand))
                textSize = 11.5f
                setPadding(0, 0, 0, (4 * dp).toInt())
            })
        }

        dialog.setContentView(ScrollView(context).apply { addView(root) })
        dialog.show()
    }
}
