package com.example.dadukronik.ui

import android.content.Context
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.dadukronik.R
import com.example.dadukronik.engine.ContentRepository
import com.example.dadukronik.model.GameState
import com.google.android.material.bottomsheet.BottomSheetDialog

object NodeMapBottomSheet {
    fun show(context: Context, repository: ContentRepository, state: GameState) {
        val dialog = BottomSheetDialog(context, R.style.Theme_DaduKronik_BottomSheet)
        val view = LayoutInflater.from(context).inflate(R.layout.sheet_node_map, null)
        val container = view.findViewById<LinearLayout>(R.id.llMapNodes)
        val dp = context.resources.displayMetrics.density

        val grouped = repository.allNodes.groupBy { it.chapter }
        for ((ch, nodes) in grouped.toSortedMap()) {
            container.addView(TextView(context).apply {
                text = repository.chapterTitles[ch] ?: "Bab $ch"
                setTextColor(ContextCompat.getColor(context, R.color.accent_amber))
                textSize = 13.5f
                setTypeface(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
                setPadding(0, (10 * dp).toInt(), 0, (4 * dp).toInt())
            })
            for (node in nodes) {
                val isCurrent = node.id == state.currentNodeId
                val isVisited = state.visitedNodeIds.contains(node.id)
                container.addView(TextView(context).apply {
                    val badge = when {
                        isCurrent -> "● [DI SINI]"
                        isVisited -> "✓"
                        else -> "○"
                    }
                    text = "${node.stepIndex}. ${node.title}  $badge"
                    textSize = 12f
                    setPadding((12 * dp).toInt(), (7 * dp).toInt(), (12 * dp).toInt(), (7 * dp).toInt())
                    setBackgroundResource(if (isCurrent) R.drawable.bg_badge_gold else R.drawable.bg_panel_subtle)
                    setTextColor(
                        ContextCompat.getColor(
                            context,
                            when {
                                isCurrent -> R.color.gold_bright
                                isVisited -> R.color.status_emerald_bright
                                else -> R.color.text_muted_sand
                            }
                        )
                    )
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = (5 * dp).toInt() }
                })
            }
        }

        dialog.setContentView(ScrollView(context).apply { addView(view) })
        dialog.show()
    }
}
