package com.example.dadukronik.ui

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.dadukronik.R
import com.example.dadukronik.engine.ContentRepository
import com.example.dadukronik.engine.RuleEngine
import com.example.dadukronik.model.GameState
import com.example.dadukronik.model.ItemType
import com.example.dadukronik.model.NodeType
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton

object InventoryBottomSheet {
    fun show(
        context: Context,
        repo: ContentRepository,
        state: GameState,
        currentNodeType: NodeType,
        onUseItem: (String) -> Unit,
        onBuyItem: (String) -> Unit,
        onCraftRecipe: (String) -> Unit
    ) {
        val dialog = BottomSheetDialog(context, R.style.Theme_DaduKronik_BottomSheet)
        val view = LayoutInflater.from(context).inflate(R.layout.sheet_inventory, null)
        val tvGold = view.findViewById<TextView>(R.id.tvInvGold)
        val llInv = view.findViewById<LinearLayout>(R.id.llInventoryList)
        val llRelic = view.findViewById<LinearLayout>(R.id.llRelicList)
        val tvShopHeader = view.findViewById<TextView>(R.id.tvShopHeader)
        val llShop = view.findViewById<LinearLayout>(R.id.llShopList)
        val llCraft = view.findViewById<LinearLayout>(R.id.llCraftList)
        val dp = context.resources.displayMetrics.density

        tvGold.text = "Emas: ${state.gold}g • Tas: ${state.inventory.size}/${RuleEngine.MAX_INVENTORY_SLOTS} • Relik: ${state.relics.size}/10"

        if (state.inventory.isEmpty()) {
            llInv.addView(TextView(context).apply { text = "Tas kosong."; setTextColor(ContextCompat.getColor(context, R.color.text_muted_sand)) })
        } else {
            for (itemId in state.inventory) {
                val def = repo.getItem(itemId) ?: continue
                llInv.addView(makeActionRow(context, def.name, def.description, if (def.type == ItemType.CONSUMABLE) "Pakai" else null, true, dp) {
                    dialog.dismiss(); onUseItem(def.id)
                })
            }
        }

        if (state.relics.isEmpty()) {
            llRelic.addView(TextView(context).apply { text = "Belum ada relik."; setTextColor(ContextCompat.getColor(context, R.color.text_muted_sand)); textSize = 12f })
        } else {
            for (rid in state.relics) {
                val r = repo.getRelic(rid) ?: continue
                llRelic.addView(makeActionRow(context, "✦ ${r.name}", r.description, null, false, dp) {})
            }
        }

        if (currentNodeType == NodeType.CAMP) {
            tvShopHeader.visibility = View.VISIBLE
            val discount = if (state.companions.any { it.id == "nadia" }) 2 else 0
            for (itemId in listOf("ramuan_penyembuh", "penawar_kabut", "bom_bara", "jimat_besi")) {
                val def = repo.getItem(itemId) ?: continue
                val price = (def.price - discount).coerceAtLeast(2)
                val enabled = state.gold >= price && state.inventory.size < RuleEngine.MAX_INVENTORY_SLOTS
                llShop.addView(makeActionRow(context, "${def.name} (${price}g)", def.description, "Beli", enabled, dp) {
                    dialog.dismiss(); onBuyItem(def.id)
                })
            }

            llCraft.addView(TextView(context).apply {
                text = "Tempa / Gabung Item"
                setTextColor(ContextCompat.getColor(context, R.color.gold_bright))
                textSize = 13.5f
                setTypeface(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
                setPadding(0, (8 * dp).toInt(), 0, (4 * dp).toInt())
            })
            val craftDisc = (if (state.roleId == "pandai_besi") 2 else 0) + (if (state.companions.any { it.id == "bima" }) 1 else 0)
            for (r in repo.recipes) {
                val cost = (r.goldCost - craftDisc).coerceAtLeast(1)
                val invCopy = state.inventory.toMutableList()
                val hasBoth = invCopy.remove(r.ingredientA) && invCopy.remove(r.ingredientB)
                val canCraft = hasBoth && state.gold >= cost
                llCraft.addView(makeActionRow(context, "⚒ ${r.name} (${cost}g)", r.desc, "Tempa", canCraft, dp) {
                    dialog.dismiss(); onCraftRecipe(r.id)
                })
            }
        }

        dialog.setContentView(view)
        dialog.show()
    }

    private fun makeActionRow(
        context: Context,
        title: String,
        desc: String,
        buttonText: String?,
        enabled: Boolean,
        dp: Float,
        onClick: () -> Unit
    ): LinearLayout {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundResource(R.drawable.bg_panel_subtle)
            setPadding((10 * dp).toInt(), (8 * dp).toInt(), (10 * dp).toInt(), (8 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = (6 * dp).toInt() }
        }
        val info = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        info.addView(TextView(context).apply {
            text = title
            setTextColor(ContextCompat.getColor(context, R.color.gold_bright))
            textSize = 13f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        info.addView(TextView(context).apply {
            text = desc
            setTextColor(ContextCompat.getColor(context, R.color.text_muted_sand))
            textSize = 10.5f
        })
        card.addView(info)
        if (buttonText != null) {
            card.addView(MaterialButton(context).apply {
                text = buttonText
                isAllCaps = false
                textSize = 11f
                isEnabled = enabled
                setTextColor(ContextCompat.getColor(context, R.color.bg_obsidian))
                setBackgroundColor(ContextCompat.getColor(context, R.color.gold_antique))
                setOnClickListener { onClick() }
            })
        }
        return card
    }
}
