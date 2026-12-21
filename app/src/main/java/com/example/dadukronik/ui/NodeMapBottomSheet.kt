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

object NodeMapBottomSheet {
    fun show(context: Context, repository: ContentRepository, state: GameState) {
        val dp = context.resources.displayMetrics.density
        val dialog = BottomSheetDialog(context, R.style.Theme_DaduKronik_BottomSheet)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ContextCompat.getColor(context, R.color.surface_slate))
            setPadding((16 * dp).toInt(), (16 * dp).toInt(), (16 * dp).toInt(), (16 * dp).toInt())
        }
        root.addView(TextView(context).apply {
            text = "Peta Jalur Perkamen"
            setTextColor(ContextCompat.getColor(context, R.color.gold_bright))
            textSize = 19f
            setTypeface(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, (8 * dp).toInt())
        })
        root.addView(ScrollView(context).apply {
            addView(ParchmentMapView(context, repository, state))
        })
        dialog.setContentView(root)
        dialog.show()
    }
}
