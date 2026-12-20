package com.example.dadukronik.engine

import com.example.dadukronik.model.ItemDef
import com.example.dadukronik.model.ItemType
import com.example.dadukronik.model.StatType

object ItemCatalog {
    val ALL_ITEMS: Map<String, ItemDef> = listOf(
        ItemDef(
            id = "perban_kasar",
            name = "Perban Kasar",
            type = ItemType.CONSUMABLE,
            price = 5,
            description = "Pakai: Pulihkan +4 HP dan hapus status Lemah."
        ),
        ItemDef(
            id = "ramuan_penyembuh",
            name = "Ramuan Penyembuh",
            type = ItemType.CONSUMABLE,
            price = 8,
            description = "Pakai: Pulihkan +7 HP seketika."
        ),
        ItemDef(
            id = "bubuk_asap",
            name = "Bubuk Asap",
            type = ItemType.CONSUMABLE,
            price = 6,
            description = "Pakai: Lawan terkena Buta (2 giliran) & kamu +1 Fokus."
        ),
        ItemDef(
            id = "bom_bara",
            name = "Bom Bara",
            type = ItemType.CONSUMABLE,
            price = 9,
            description = "Pakai: Ledakan 5 damage (maks 4 ke Bos) + status Terbakar."
        ),
        ItemDef(
            id = "jimat_besi",
            name = "Jimat Besi",
            type = ItemType.PASSIVE,
            price = 10,
            description = "Pasif: +1 WBW & kurangi 1 damage yang diterima saat gagal.",
            statBonus = StatType.WBW,
            bonusValue = 1
        ),
        ItemDef(
            id = "lentera_kuno",
            name = "Lentera Kuno",
            type = ItemType.PASSIVE,
            price = 10,
            description = "Pasif: +1 CRD untuk membaca jebakan, rune, dan siasat.",
            statBonus = StatType.CRD,
            bonusValue = 1
        ),
        ItemDef(
            id = "belati_tajam",
            name = "Belati Tajam",
            type = ItemType.PASSIVE,
            price = 10,
            description = "Pasif: +1 KLC & +1 damage saat serangan berhasil.",
            statBonus = StatType.KLC,
            bonusValue = 1
        )
    ).associateBy { it.id }

    fun get(id: String?): ItemDef? = id?.let { ALL_ITEMS[it] }
}
