package com.example.dadukronik.ui

import android.content.Context
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.dadukronik.R
import com.example.dadukronik.engine.ScenarioRepository
import com.example.dadukronik.model.GameState
import com.google.android.material.bottomsheet.BottomSheetDialog

object NodeMapBottomSheet {
    fun show(context: Context, repository: ScenarioRepository, state: GameState) {
        val dialog = BottomSheetDialog(context, R.style.Theme_DaduKronik_BottomSheet)
        val view = LayoutInflater.from(context).inflate(R.layout.sheet_node_map, null)
        val container = view.findViewById<LinearLayout>(R.id.llMapNodes)
        val dp = context.resources.displayMetrics.density

        for (node in repository.allNodes) {
            val isCurrent = node.id == state.currentNodeId
            val isVisited = state.visitedNodeIds.contains(node.id)
            val row = TextView(context).apply {
                val badge = when {
                    isCurrent -> "● [DI SINI]"
                    isVisited -> "✓ [DILEWATI]"
                    else -> "○"
                }
                text = "Node ${node.stepIndex}: ${node.title}  $badge"
                textSize = 13.5f
                setPadding((14 * dp).toInt(), (10 * dp).toInt(), (14 * dp).toInt(), (10 * dp).toInt())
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
                ).apply {
                    bottomMargin = (8 * dp).toInt()
                }
            }
            container.addView(row)
        }

        dialog.setContentView(view)
        dialog.show()
    }
}
