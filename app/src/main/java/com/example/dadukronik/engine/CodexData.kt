package com.example.dadukronik.engine

import com.example.dadukronik.model.StatusType

data class StatusTooltip(val type: StatusType, val title: String, val detail: String)

object CodexData {
    val STATUS_TOOLTIPS: Map<StatusType, StatusTooltip> = mapOf(
        StatusType.BUTA to StatusTooltip(StatusType.BUTA, "Buta", "Menyerang musuh Buta memberi Advantage (2d20 ambil tertinggi) dan +2 bonus situasional."),
        StatusType.TERBAKAR to StatusTooltip(StatusType.TERBAKAR, "Terbakar", "Menerima 2 damage api/giliran (musuh) atau 1 damage/giliran (pemain)."),
        StatusType.BENTENG to StatusTooltip(StatusType.BENTENG, "Benteng", "+1 bonus cek & +1 mitigasi damage fisik saat bertahan."),
        StatusType.TERLINDUNGI to StatusTooltip(StatusType.TERLINDUNGI, "Terlindungi", "+1 bonus cek & +1 mitigasi damage fisik."),
        StatusType.LEMAH to StatusTooltip(StatusType.LEMAH, "Lemah", "-1 penalti cek & serangan musuh melemah (-1 damage). Memicu Disadvantage pada pemain."),
        StatusType.LUMPUH to StatusTooltip(StatusType.LUMPUH, "Lumpuh", "-1 penalti cek. Menyerang musuh Lumpuh memberi Advantage."),
        StatusType.RACUN to StatusTooltip(StatusType.RACUN, "Racun", "Menerima 2 damage racun/giliran. Dapat dikurangi Tabib Rimba / Sari / Penawar."),
        StatusType.RETAK to StatusTooltip(StatusType.RETAK, "Retak", "Menerima +1 damage fisik tambahan (+2 dengan Pelat Baja Retak).")
    )

    fun tooltipFor(type: StatusType): StatusTooltip =
        STATUS_TOOLTIPS[type] ?: StatusTooltip(type, type.label, "Efek status sementara.")
}
