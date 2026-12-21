package com.example.dadukronik.engine

import com.example.dadukronik.model.GalleryProgress

data class DiceSkinDef(
    val id: String,
    val name: String,
    val fillHex: String,
    val facetHex: String,
    val edgeHex: String,
    val textHex: String,
    val glowHex: String,
    val unlockHint: String
)

data class FrameThemeDef(
    val id: String,
    val name: String,
    val bgHex: String,
    val borderHex: String,
    val accentHex: String,
    val unlockHint: String
)

object SkinCatalog {
    val DICE_SKINS: List<DiceSkinDef> = listOf(
        DiceSkinDef("klasik_emas", "Klasik Emas", "#241F30", "#362E46", "#C9A24B", "#EDE2CC", "#33C9A24B", "Terbuka sejak awal."),
        DiceSkinDef("obsidien_kelam", "Obsidien Kelam", "#0E0D12", "#1B1924", "#8D84A8", "#F1EDF7", "#338D84A8", "Menangkan 1 campaign."),
        DiceSkinDef("tulang_pucat", "Tulang Pucat", "#D9CCB2", "#C4B497", "#6B5B45", "#241E16", "#33D9CCB2", "Buka 3 Ending berbeda."),
        DiceSkinDef("bara_kawah", "Bara Kawah", "#3A1612", "#692319", "#FF8A3D", "#FFE6CC", "#44FF6B2B", "Raih Ending Bara atau kalahkan Raksasa Mahkota Bara."),
        DiceSkinDef("zamrud_rawa", "Zamrud Rawa", "#122B23", "#1F4B3C", "#5CE1A8", "#E6FFF3", "#4443A97C", "Raih total 15 Natural 20."),
        DiceSkinDef("giok_kerajaan", "Giok Kerajaan", "#162A26", "#254942", "#E4C373", "#FFF6DC", "#44E4C373", "Tamatkan Boss Rush atau menang dengan ≥2 Sumpah Kutukan.")
    )

    val FRAME_THEMES: List<FrameThemeDef> = listOf(
        FrameThemeDef("perkamen_gelap", "Perkamen Gelap", "#1E1A28", "#C9A24B", "#E4C373", "Terbuka sejak awal."),
        FrameThemeDef("perunggu_retak", "Perunggu Retak", "#241B17", "#B87C4C", "#E0A872", "Buka 3 Ending berbeda."),
        FrameThemeDef("tinta_perak", "Tinta Perak", "#171C24", "#9FB0C4", "#DCE6F2", "Buka 6 Ending berbeda.")
    )

    fun getDiceSkin(id: String?): DiceSkinDef =
        DICE_SKINS.firstOrNull { it.id == id } ?: DICE_SKINS.first()

    fun getFrameTheme(id: String?): FrameThemeDef =
        FRAME_THEMES.firstOrNull { it.id == id } ?: FRAME_THEMES.first()

    fun getUnlockedDiceSkins(gallery: GalleryProgress, qaUnlockAll: Boolean = false): Set<String> {
        if (qaUnlockAll) return DICE_SKINS.map { it.id }.toSet()
        val out = mutableSetOf("klasik_emas")
        val totalWins = gallery.roleWins.values.sum()
        if (totalWins >= 1) out.add("obsidien_kelam")
        if (gallery.unlockedEndings.size >= 3) out.add("tulang_pucat")
        if (gallery.unlockedEndings.contains("end_raja_bara") || (gallery.bestiaryWins["ch4_boss_bara"] ?: 0) >= 1) {
            out.add("bara_kawah")
        }
        if (gallery.totalCrits >= 15) out.add("zamrud_rawa")
        if (gallery.bossRushClears >= 1 || gallery.highestOathCount >= 2) out.add("giok_kerajaan")
        return out
    }

    fun getUnlockedFrameThemes(gallery: GalleryProgress, qaUnlockAll: Boolean = false): Set<String> {
        if (qaUnlockAll) return FRAME_THEMES.map { it.id }.toSet()
        val out = mutableSetOf("perkamen_gelap")
        if (gallery.unlockedEndings.size >= 3) out.add("perunggu_retak")
        if (gallery.unlockedEndings.size >= 6) out.add("tinta_perak")
        return out
    }
}
