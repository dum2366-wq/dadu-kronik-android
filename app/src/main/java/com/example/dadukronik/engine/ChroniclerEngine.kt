package com.example.dadukronik.engine

import android.content.Context
import org.json.JSONObject
import java.io.File

class ChroniclerEngine(private val linesByTrigger: Map<String, List<String>>) {
    private val lastIndexByTrigger = mutableMapOf<String, Int>()

    val totalLines: Int get() = linesByTrigger.values.sumOf { it.size }
    val triggers: Set<String> get() = linesByTrigger.keys

    fun pickLine(trigger: String): String {
        val list = linesByTrigger[trigger].orEmpty()
        if (list.isEmpty()) return "Kronik terus tertulis di balik kabut abu."
        val prev = lastIndexByTrigger[trigger] ?: -1
        val next = (prev + 1) % list.size
        lastIndexByTrigger[trigger] = next
        return list[next]
    }

    companion object {
        fun fromAssets(context: Context): ChroniclerEngine {
            val raw = context.assets.open("chronicler_lines.json").bufferedReader().use { it.readText() }
            return fromJson(raw)
        }

        fun fromFile(file: File): ChroniclerEngine = fromJson(file.readText())

        fun fromJson(raw: String): ChroniclerEngine {
            val root = JSONObject(raw).getJSONObject("triggers")
            val map = LinkedHashMap<String, List<String>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val arr = root.getJSONArray(k)
                map[k] = (0 until arr.length()).map { arr.getString(it) }
            }
            return ChroniclerEngine(map)
        }
    }
}
