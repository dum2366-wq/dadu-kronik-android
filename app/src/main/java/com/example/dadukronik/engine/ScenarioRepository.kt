package com.example.dadukronik.engine

import android.content.Context
import com.example.dadukronik.model.ActionOption
import com.example.dadukronik.model.EffectSpec
import com.example.dadukronik.model.EnemyIntent
import com.example.dadukronik.model.NodeDef
import com.example.dadukronik.model.NodeType
import com.example.dadukronik.model.StatType
import com.example.dadukronik.model.StatusType
import org.json.JSONObject

class ScenarioRepository(private val nodesById: Map<String, NodeDef>) {

    val allNodes: List<NodeDef>
        get() = nodesById.values.sortedWith(compareBy({ it.stepIndex }, { it.id }))

    fun getNode(id: String): NodeDef =
        nodesById[id] ?: error("Node tidak ditemukan: $id")

    fun firstNode(): NodeDef =
        nodesById["node_1_gerbang"] ?: allNodes.first()

    companion object {
        fun fromAssets(context: Context, fileName: String = "scenarios.json"): ScenarioRepository {
            val json = context.assets.open(fileName).bufferedReader().use { it.readText() }
            return fromJsonString(json)
        }

        fun fromJsonString(jsonString: String): ScenarioRepository {
            val root = JSONObject(jsonString)
            val arr = root.getJSONArray("nodes")
            val map = LinkedHashMap<String, NodeDef>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val node = parseNode(obj)
                map[node.id] = node
            }
            return ScenarioRepository(map)
        }

        private fun parseNode(obj: JSONObject): NodeDef {
            val intents = mutableListOf<EnemyIntent>()
            val intentsArr = obj.optJSONArray("enemyIntents")
            if (intentsArr != null) {
                for (i in 0 until intentsArr.length()) {
                    val it = intentsArr.getJSONObject(i)
                    intents.add(
                        EnemyIntent(
                            title = it.getString("title"),
                            damage = it.getInt("damage"),
                            isHeavy = it.optBoolean("isHeavy", false),
                            statusToApply = StatusType.fromCode(it.optString("statusToApply", ""))
                        )
                    )
                }
            }

            val actions = mutableListOf<ActionOption>()
            val actionsArr = obj.optJSONArray("actions")
            if (actionsArr != null) {
                for (i in 0 until actionsArr.length()) {
                    actions.add(parseAction(actionsArr.getJSONObject(i)))
                }
            }

            return NodeDef(
                id = obj.getString("id"),
                stepIndex = obj.getInt("stepIndex"),
                title = obj.getString("title"),
                type = NodeType.valueOf(obj.getString("type").uppercase()),
                artworkRes = obj.getString("artworkRes"),
                introText = obj.getString("introText"),
                enemyName = obj.optString("enemyName").takeIf { it.isNotBlank() },
                enemyMaxHp = obj.optInt("enemyMaxHp", 0),
                enemyBaseDamage = obj.optInt("enemyBaseDamage", 0),
                enemyIntents = intents,
                nextNodeId = obj.optString("nextNodeId").takeIf { it.isNotBlank() },
                actions = actions
            )
        }

        private fun parseAction(obj: JSONObject): ActionOption {
            return ActionOption(
                id = obj.getString("id"),
                label = obj.getString("label"),
                stat = StatType.fromCode(obj.optString("stat", "")),
                dc = obj.optInt("dc", 0),
                goldCost = obj.optInt("goldCost", 0),
                hpCost = obj.optInt("hpCost", 0),
                onSuccess = obj.optJSONObject("onSuccess")?.let(::parseEffect) ?: EffectSpec(),
                onFail = obj.optJSONObject("onFail")?.let(::parseEffect) ?: EffectSpec(),
                onCritSuccessText = obj.optString("onCritSuccessText", ""),
                onCritFailText = obj.optString("onCritFailText", "")
            )
        }

        private fun parseEffect(obj: JSONObject): EffectSpec {
            return EffectSpec(
                damageEnemy = obj.optInt("damageEnemy", 0),
                healPlayer = obj.optInt("healPlayer", 0),
                damagePlayer = obj.optInt("damagePlayer", 0),
                goldDelta = obj.optInt("goldDelta", 0),
                focusDelta = obj.optInt("focusDelta", 0),
                addEnemyStatus = StatusType.fromCode(obj.optString("addEnemyStatus", "")),
                addPlayerStatus = StatusType.fromCode(obj.optString("addPlayerStatus", "")),
                statusTurns = obj.optInt("statusTurns", 2),
                grantItemId = obj.optString("grantItemId").takeIf { it.isNotBlank() },
                nextNodeId = obj.optString("nextNodeId").takeIf { it.isNotBlank() },
                damageBuffBonus = obj.optInt("damageBuffBonus", 0),
                dcReductionNext = obj.optInt("dcReductionNext", 0),
                narrativeText = obj.optString("narrativeText", "")
            )
        }
    }
}
