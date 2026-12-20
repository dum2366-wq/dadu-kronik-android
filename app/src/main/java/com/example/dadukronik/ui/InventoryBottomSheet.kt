package com.example.dadukronik.ui

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.dadukronik.R
import com.example.dadukronik.engine.ItemCatalog
import com.example.dadukronik.engine.RuleEngine
import com.example.dadukronik.model.GameState
import com.example.dadukronik.model.ItemType
import com.example.dadukronik.model.NodeType
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton

object InventoryBottomSheet {
    fun show(
        context: Context,
        state: GameState,
        currentNodeType: NodeType,
        onUseItem: (String) -> Unit,
        onBuyItem: (String) -> Unit
    ) {
        val dialog = BottomSheetDialog(context, R.style.Theme_DaduKronik_BottomSheet)
        val view = LayoutInflater.from(context).inflate(R.layout.sheet_inventory, null)
        val tvGold = view.findViewById<TextView>(R.id.tvInvGold)
        val llInv = view.findViewById<LinearLayout>(R.id.llInventoryList)
        val tvShopHeader = view.findViewById<TextView>(R.id.tvShopHeader)
        val llShop = view.findViewById<LinearLayout>(R.id.llShopList)
        val dp = context.resources.displayMetrics.density

        tvGold.text = "Emas: ${state.gold}g • Slot terpakai: ${state.inventory.size}/${RuleEngine.MAX_INVENTORY_SLOTS}"

        if (state.inventory.isEmpty()) {
            llInv.addView(TextView(context).apply {
                text = "Tas kosong."
                setTextColor(ContextCompat.getColor(context, R.color.text_muted_sand))
                textSize = 13f
            })
        } else {
            for (itemId in state.inventory) {
                val def = ItemCatalog.get(itemId) ?: continue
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
                info.addView(TextView(context).apply {
                    text = def.name
                    setTextColor(ContextCompat.getColor(context, R.color.gold_bright))
                    textSize = 14f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                })
                info.addView(TextView(context).apply {
                    text = def.description
                    setTextColor(ContextCompat.getColor(context, R.color.text_muted_sand))
                    textSize = 11.5f
                })
                card.addView(info)

                if (def.type == ItemType.CONSUMABLE) {
                    card.addView(MaterialButton(context).apply {
                        text = "Pakai"
                        isAllCaps = false
                        textSize = 12f
                        setTextColor(ContextCompat.getColor(context, R.color.bg_obsidian))
                        setBackgroundColor(ContextCompat.getColor(context, R.color.gold_antique))
                        setOnClickListener {
                            dialog.dismiss()
                            onUseItem(def.id)
                        }
                    })
                }
                llInv.addView(card)
            }
        }

        if (currentNodeType == NodeType.CAMP) {
            tvShopHeader.visibility = View.VISIBLE
            val stock = listOf("ramuan_penyembuh", "bom_bara", "jimat_besi")
            for (itemId in stock) {
                val def = ItemCatalog.get(itemId) ?: continue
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
                info.addView(TextView(context).apply {
                    text = "${def.name} (${def.price}g)"
                    setTextColor(ContextCompat.getColor(context, R.color.text_parchment))
                    textSize = 13.5f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                })
                info.addView(TextView(context).apply {
                    text = def.description
                    setTextColor(ContextCompat.getColor(context, R.color.text_muted_sand))
                    textSize = 11f
                })
                card.addView(info)
                card.addView(MaterialButton(context).apply {
                    text = "Beli"
                    isAllCaps = false
                    textSize = 12f
                    isEnabled = state.gold >= def.price && state.inventory.size < RuleEngine.MAX_INVENTORY_SLOTS
                    setTextColor(ContextCompat.getColor(context, R.color.bg_obsidian))
                    setBackgroundColor(ContextCompat.getColor(context, R.color.accent_amber))
                    setOnClickListener {
                        dialog.dismiss()
                        onBuyItem(def.id)
                    }
                })
                llShop.addView(card)
            }
        }

        dialog.setContentView(view)
        dialog.show()
    }
}
