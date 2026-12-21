package com.example.dadukronik.engine

import android.content.Context

@Deprecated("Gunakan ContentRepository untuk data modular v2.0.0")
object ScenarioRepository {
    fun fromAssets(context: Context): ContentRepository = ContentRepository.fromAssets(context)
}
