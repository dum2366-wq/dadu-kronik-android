package com.example.dadukronik.engine

import com.example.dadukronik.model.AiSettings
import com.example.dadukronik.model.GalleryProgress
import org.json.JSONObject

data class BackupPayload(
    val gallery: GalleryProgress,
    val selectedDiceSkin: String,
    val selectedFrameTheme: String,
    val largeText: Boolean,
    val pacingId: String
)

object SaveBackupManager {
    const val BACKUP_VERSION = 1

    /**
     * Exports progress & non-secret preferences to JSON.
     * IMPORTANT: BYOK API keys and proxy bearer tokens are NEVER included!
     */
    fun exportJson(gallery: GalleryProgress, settings: AiSettings): String {
        val o = JSONObject()
        o.put("backupVersion", BACKUP_VERSION)
        o.put("app", "Dadu Kronik")
        o.put("gallery", JSONObject(RunPersistence.galleryToJson(gallery)))
        o.put("preferences", JSONObject().apply {
            put("selectedDiceSkin", settings.selectedDiceSkin)
            put("selectedFrameTheme", settings.selectedFrameTheme)
            put("largeText", settings.largeText)
            put("pacingId", settings.pacingId)
            put("mutedSfx", settings.mutedSfx)
            put("mutedBgm", settings.mutedBgm)
        })
        return o.toString(2)
    }

    fun importJson(raw: String): BackupPayload? {
        return try {
            val o = JSONObject(raw)
            if (o.optString("app") != "Dadu Kronik") return null
            if (o.optInt("backupVersion", 0) < 1) return null
            val gObj = o.optJSONObject("gallery") ?: return null
            val gallery = RunPersistence.galleryFromJson(gObj.toString())
            val pObj = o.optJSONObject("preferences") ?: JSONObject()
            BackupPayload(
                gallery = gallery,
                selectedDiceSkin = pObj.optString("selectedDiceSkin", "klasik_emas"),
                selectedFrameTheme = pObj.optString("selectedFrameTheme", "perkamen_gelap"),
                largeText = pObj.optBoolean("largeText", false),
                pacingId = pObj.optString("pacingId", "normal")
            )
        } catch (_: Exception) {
            null
        }
    }
}
