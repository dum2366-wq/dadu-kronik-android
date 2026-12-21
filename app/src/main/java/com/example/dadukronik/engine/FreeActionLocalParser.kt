package com.example.dadukronik.engine

import com.example.dadukronik.model.FreeActionPlan
import com.example.dadukronik.model.StatType
import com.example.dadukronik.model.StatusType

object FreeActionLocalParser {
    private val IMPOSSIBLE_KEYWORDS = listOf(
        "ledakkan bos", "bunuh langsung", "instant kill", "cheat", "nuklir", "bom atom", "dewa", "hapus musuh"
    )
    private val SAND_KEYWORDS = listOf("pasir", "debu", "abu", "mata", "asap", "kilau", "silau", "buta")
    private val FIRE_KEYWORDS = listOf("api", "obor", "bakar", "bara", "panas", "minyak", "sulut", "ledak")
    private val POISON_KEYWORDS = listOf("racun", "bisa", "getah", "lumut", "kabut", "spora")
    private val ARMOR_BREAK_KEYWORDS = listOf("retak", "celah", "zirah", "armor", "palu", "pecah")
    private val COMPANION_KEYWORDS = listOf("teman", "raka", "mira", "sari", "gatra", "bima", "nadia", "bantu", "kombo", "serempak")
    private val FORCE_KEYWORDS = listOf("tendang", "dorong", "hantam", "banting", "dobrak", "pukul", "tebas", "tinju", "lempar batu")
    private val SOCIAL_KEYWORDS = listOf("gertak", "bujuk", "tipu", "tawar", "ancam", "rayu", "bicara", "negosiasi", "damai", "teriak")
    private val AGILE_KEYWORDS = listOf("lari", "hindar", "kabur", "sembunyi", "lompat", "guling", "selinap", "cepat", "sabet")
    private val HEAL_KEYWORDS = listOf("obat", "sembuh", "perban", "ramuan", "istirahat", "napas", "tenang", "pulih", "penawar")

    fun parse(input: String, inCombat: Boolean, isBossNode: Boolean): FreeActionPlan {
        val normalized = input.trim().lowercase()
        if (normalized.isEmpty()) {
            return FreeActionPlan(
                allowed = false, stat = StatType.CRD, dc = 11,
                damageEnemy = 0, healPlayer = 0, damagePlayerOnFail = 0,
                addEnemyStatus = null, addPlayerStatusOnSuccess = null, addPlayerStatusOnFail = null,
                goldDelta = 0, intentTag = "empty",
                shortReason = "Tuliskan dulu tindakanmu sebelum melempar dadu.",
                usedAi = false, rejectionMessage = "Tuliskan dulu tindakanmu sebelum melempar dadu."
            )
        }
        if (IMPOSSIBLE_KEYWORDS.any { normalized.contains(it) }) {
            return FreeActionPlan(
                allowed = false, stat = StatType.CRD, dc = 18,
                damageEnemy = 0, healPlayer = 0, damagePlayerOnFail = 0,
                addEnemyStatus = null, addPlayerStatusOnSuccess = null, addPlayerStatusOnFail = null,
                goldDelta = 0, intentTag = "impossible_rejected",
                shortReason = "Hukum Hutan Abu menolak keajaiban instan. Coba taktik yang lebih membumi.",
                usedAi = false, rejectionMessage = "Hukum Hutan Abu menolak keajaiban instan. Coba taktik yang lebih membumi."
            )
        }

        val maxDmg = if (isBossNode) 5 else 6
        return when {
            COMPANION_KEYWORDS.any { normalized.contains(it) } -> FreeActionPlan(
                allowed = true, stat = StatType.WBW, dc = 11,
                damageEnemy = if (inCombat) 4.coerceAtMost(maxDmg) else 0,
                healPlayer = 1, damagePlayerOnFail = 2,
                addEnemyStatus = if (inCombat) StatusType.RETAK else null,
                addPlayerStatusOnSuccess = StatusType.TERLINDUNGI, addPlayerStatusOnFail = null,
                goldDelta = 0, intentTag = "companion_combo",
                shortReason = "Memberi aba-aba serangan kombo bersama teman aktif."
            )
            POISON_KEYWORDS.any { normalized.contains(it) } -> FreeActionPlan(
                allowed = true, stat = StatType.CRD, dc = 12,
                damageEnemy = if (inCombat) 3.coerceAtMost(maxDmg) else 0,
                healPlayer = 0, damagePlayerOnFail = 2,
                addEnemyStatus = if (inCombat) StatusType.RACUN else null,
                addPlayerStatusOnSuccess = null, addPlayerStatusOnFail = StatusType.RACUN,
                goldDelta = 0, intentTag = "poison_trick",
                shortReason = "Mengoleskan racun rawa untuk menggerogoti tenaga lawan."
            )
            ARMOR_BREAK_KEYWORDS.any { normalized.contains(it) } -> FreeActionPlan(
                allowed = true, stat = StatType.TNG, dc = 12,
                damageEnemy = if (inCombat) 4.coerceAtMost(maxDmg) else 0,
                healPlayer = 0, damagePlayerOnFail = 3,
                addEnemyStatus = if (inCombat) StatusType.RETAK else null,
                addPlayerStatusOnSuccess = null, addPlayerStatusOnFail = null,
                goldDelta = 0, intentTag = "armor_crack",
                shortReason = "Membidik celah zirah untuk menciptakan status Retak."
            )
            SAND_KEYWORDS.any { normalized.contains(it) } -> FreeActionPlan(
                allowed = true, stat = StatType.KLC, dc = 11,
                damageEnemy = if (inCombat) 2.coerceAtMost(maxDmg) else 0,
                healPlayer = 0, damagePlayerOnFail = 2,
                addEnemyStatus = if (inCombat) StatusType.BUTA else null,
                addPlayerStatusOnSuccess = if (inCombat) null else StatusType.BENTENG,
                addPlayerStatusOnFail = null,
                goldDelta = 0, intentTag = "sand_throw",
                shortReason = "Melempar abu atau pasir untuk membutakan pandangan lawan."
            )
            FIRE_KEYWORDS.any { normalized.contains(it) } -> FreeActionPlan(
                allowed = true, stat = StatType.CRD, dc = 12,
                damageEnemy = if (inCombat) 4.coerceAtMost(maxDmg) else 0,
                healPlayer = 0, damagePlayerOnFail = 3,
                addEnemyStatus = if (inCombat) StatusType.TERBAKAR else null,
                addPlayerStatusOnSuccess = null, addPlayerStatusOnFail = StatusType.TERBAKAR,
                goldDelta = 0, intentTag = "fire_trick",
                shortReason = "Memanfaatkan api atau bara untuk memicu luka bakar."
            )
            FORCE_KEYWORDS.any { normalized.contains(it) } -> FreeActionPlan(
                allowed = true, stat = StatType.TNG, dc = 12,
                damageEnemy = if (inCombat) 4.coerceAtMost(maxDmg) else 0,
                healPlayer = 0, damagePlayerOnFail = 3,
                addEnemyStatus = if (inCombat) StatusType.LEMAH else null,
                addPlayerStatusOnSuccess = null, addPlayerStatusOnFail = null,
                goldDelta = if (inCombat) 0 else 2, intentTag = "force_strike",
                shortReason = "Melancarkan dorongan atau hantaman tenaga penuh."
            )
            SOCIAL_KEYWORDS.any { normalized.contains(it) } -> FreeActionPlan(
                allowed = true, stat = StatType.WBW, dc = 12,
                damageEnemy = if (inCombat) 2.coerceAtMost(maxDmg) else 0,
                healPlayer = 0, damagePlayerOnFail = 2,
                addEnemyStatus = if (inCombat) StatusType.LEMAH else null,
                addPlayerStatusOnSuccess = StatusType.BENTENG, addPlayerStatusOnFail = StatusType.LEMAH,
                goldDelta = if (inCombat) 0 else 4, intentTag = "persuade_intimidate",
                shortReason = "Menggunakan wibawa untuk menggertak atau bernegosiasi."
            )
            HEAL_KEYWORDS.any { normalized.contains(it) } -> FreeActionPlan(
                allowed = true, stat = StatType.CRD, dc = 10,
                damageEnemy = 0, healPlayer = 3, damagePlayerOnFail = 1,
                addEnemyStatus = null, addPlayerStatusOnSuccess = StatusType.BENTENG, addPlayerStatusOnFail = null,
                goldDelta = 0, intentTag = "quick_mend",
                shortReason = "Mencari celah sejenak untuk membalut luka dan mengatur napas."
            )
            AGILE_KEYWORDS.any { normalized.contains(it) } -> FreeActionPlan(
                allowed = true, stat = StatType.KLC, dc = 11,
                damageEnemy = if (inCombat) 2.coerceAtMost(maxDmg) else 0,
                healPlayer = 1, damagePlayerOnFail = 2,
                addEnemyStatus = null, addPlayerStatusOnSuccess = StatusType.BENTENG, addPlayerStatusOnFail = null,
                goldDelta = if (inCombat) 0 else 2, intentTag = "agile_evade",
                shortReason = "Manuver lincah untuk menghindar dan mengambil posisi aman."
            )
            else -> FreeActionPlan(
                allowed = true, stat = StatType.CRD, dc = 12,
                damageEnemy = if (inCombat) 3.coerceAtMost(maxDmg) else 0,
                healPlayer = 0, damagePlayerOnFail = 2,
                addEnemyStatus = null, addPlayerStatusOnSuccess = null, addPlayerStatusOnFail = null,
                goldDelta = 0, intentTag = "improvised_move",
                shortReason = "Trik improvisasi memanfaatkan lingkungan sekitar."
            )
        }
    }
}
