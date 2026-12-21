package com.example.dadukronik.engine

import android.content.Context
import com.example.dadukronik.model.ActionOption
import com.example.dadukronik.model.CompanionDef
import com.example.dadukronik.model.EffectSpec
import com.example.dadukronik.model.EnemyIntent
import com.example.dadukronik.model.ItemDef
import com.example.dadukronik.model.ItemType
import com.example.dadukronik.model.LevelChoice
import com.example.dadukronik.model.LevelReward
import com.example.dadukronik.model.MainEndingDef
import com.example.dadukronik.model.NodeDef
import com.example.dadukronik.model.NodeType
import com.example.dadukronik.model.RecipeDef
import com.example.dadukronik.model.RelicDef
import com.example.dadukronik.model.RoleDef
import com.example.dadukronik.model.SkillDef
import com.example.dadukronik.model.SpecializationDef
import com.example.dadukronik.model.StatType
import com.example.dadukronik.model.StatusType
import org.json.JSONObject
import java.io.File

class ContentRepository(
    val roles: Map<String, RoleDef>,
    val items: Map<String, ItemDef>,
    val relics: Map<String, RelicDef>,
    val recipes: List<RecipeDef>,
    val xpCurve: List<Int>,
    val levelRewards: Map<Int, LevelReward>,
    val skills: List<SkillDef>,
    val specializations: List<SpecializationDef>,
    val companions: Map<String, CompanionDef>,
    val nodesById: Map<String, NodeDef>,
    val chapterTitles: Map<Int, String>,
    val mainEndings: List<MainEndingDef>,
    val layerB: Map<String, Map<String, String>>,
    val roleEpilogues: Map<String, String>,
    val companionEpilogues: Map<String, String>,
    val curses: List<com.example.dadukronik.model.CurseDef> = emptyList()
) {
    val allRoles: List<RoleDef> get() = roles.values.toList()
    val allNodes: List<NodeDef> get() = nodesById.values.sortedWith(compareBy({ it.chapter }, { it.stepIndex }, { it.id }))
    val allCompanions: List<CompanionDef> get() = companions.values.toList()

    fun getRole(id: String): RoleDef = roles[id] ?: roles["pejuang"] ?: roles.values.first()
    fun getItem(id: String?): ItemDef? = id?.let { items[it] }
    fun getRelic(id: String?): RelicDef? = id?.let { relics[it] }
    fun getCompanion(id: String?): CompanionDef? = id?.let { companions[it] }
    fun getNode(id: String): NodeDef = nodesById[id] ?: error("Node tidak ditemukan: $id")
    fun firstNode(): NodeDef = nodesById["ch1_n1_gerbang"] ?: allNodes.first()
    fun getSkillsForRole(roleId: String): List<SkillDef> = skills.filter { it.roleId == roleId }.sortedBy { it.tier }
    fun getSpecializationsForRole(roleId: String): List<SpecializationDef> = specializations.filter { it.roleId == roleId }
    fun getSpecialization(id: String?): SpecializationDef? = id?.let { sid -> specializations.firstOrNull { it.id == sid } }

    fun getUnlockedRoleIds(gallery: com.example.dadukronik.model.GalleryProgress, qaUnlockAll: Boolean): Set<String> {
        if (qaUnlockAll) return roles.keys
        val unlocked = roles.values.filter { it.unlockedByDefault }.map { it.id }.toMutableSet()
        if (gallery.unlockedEndings.isNotEmpty() || gallery.quietChapter2Clear) unlocked.add("bayangan")
        if (gallery.unlockedEndings.contains("end_raja_bara") || gallery.totalEnemiesDefeated >= 8) unlocked.add("pawang_bara")
        if (gallery.discoveredItems.size + gallery.discoveredRelics.size >= 5 || gallery.unlockedEndings.contains("end_penguasa_benteng")) unlocked.add("pandai_besi")
        return unlocked
    }

    companion object {
        fun fromAssets(context: Context): ContentRepository {
            fun read(path: String) = context.assets.open(path).bufferedReader().use { it.readText() }
            val cursesJson = try { read("curses.json") } catch (_: Exception) { null }
            return fromJsonStrings(
                rolesJson = read("roles.json"),
                itemsJson = read("items.json"),
                skillsJson = read("skills.json"),
                companionsJson = read("companions.json"),
                chaptersJson = listOf(
                    read("chapters/chapter_1.json"),
                    read("chapters/chapter_2.json"),
                    read("chapters/chapter_3.json"),
                    read("chapters/chapter_4.json")
                ),
                endingsJson = read("endings.json"),
                cursesJson = cursesJson
            )
        }

        fun fromDirectory(assetsDir: File): ContentRepository {
            val cursesFile = File(assetsDir, "curses.json")
            return fromJsonStrings(
                rolesJson = File(assetsDir, "roles.json").readText(),
                itemsJson = File(assetsDir, "items.json").readText(),
                skillsJson = File(assetsDir, "skills.json").readText(),
                companionsJson = File(assetsDir, "companions.json").readText(),
                chaptersJson = (1..4).map { File(assetsDir, "chapters/chapter_$it.json").readText() },
                endingsJson = File(assetsDir, "endings.json").readText(),
                cursesJson = if (cursesFile.exists()) cursesFile.readText() else null
            )
        }

        fun fromJsonStrings(
            rolesJson: String,
            itemsJson: String,
            skillsJson: String,
            companionsJson: String,
            chaptersJson: List<String>,
            endingsJson: String,
            cursesJson: String? = null
        ): ContentRepository {
            val roles = parseRoles(rolesJson)
            val (items, relics, recipes) = parseItems(itemsJson)
            val (xpCurve, rewards, skills, specs) = parseSkills(skillsJson)
            val companions = parseCompanions(companionsJson)
            val (nodes, chapterTitles) = parseChapters(chaptersJson)
            val (mainEndings, layerB, roleEpilogues, compEpilogues) = parseEndings(endingsJson)
            val curses = parseCurses(cursesJson)
            return ContentRepository(
                roles = roles,
                items = items,
                relics = relics,
                recipes = recipes,
                xpCurve = xpCurve,
                levelRewards = rewards,
                skills = skills,
                specializations = specs,
                companions = companions,
                nodesById = nodes,
                chapterTitles = chapterTitles,
                mainEndings = mainEndings,
                layerB = layerB,
                roleEpilogues = roleEpilogues,
                companionEpilogues = compEpilogues,
                curses = curses
            )
        }

        private fun parseCurses(raw: String?): List<com.example.dadukronik.model.CurseDef> {
            if (raw.isNullOrBlank()) return emptyList()
            val arr = JSONObject(raw).getJSONArray("curses")
            return (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                com.example.dadukronik.model.CurseDef(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    desc = o.getString("desc"),
                    scoreBonusPct = o.optInt("scoreBonusPct", 25)
                )
            }
        }

        private fun parseRoles(raw: String): Map<String, RoleDef> {
            val arr = JSONObject(raw).getJSONArray("roles")
            val map = LinkedHashMap<String, RoleDef>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val stObj = o.getJSONObject("stats")
                val stats = StatType.entries.associateWith { stObj.optInt(it.code, 0) }
                val role = RoleDef(
                    id = o.getString("id"),
                    displayName = o.getString("displayName"),
                    subtitle = o.optString("subtitle", ""),
                    baseHp = o.getInt("baseHp"),
                    baseFocus = o.getInt("baseFocus"),
                    baseGold = o.getInt("baseGold"),
                    stats = stats,
                    passiveDesc = o.optString("passiveDesc", ""),
                    startingItemId = o.getString("startingItemId"),
                    iconResName = o.optString("iconResName", "ic_class_pejuang"),
                    unlockedByDefault = o.optBoolean("unlockedByDefault", true),
                    unlockHint = o.optString("unlockHint", "")
                )
                map[role.id] = role
            }
            return map
        }

        private fun parseItems(raw: String): Triple<Map<String, ItemDef>, Map<String, RelicDef>, List<RecipeDef>> {
            val root = JSONObject(raw)
            val items = LinkedHashMap<String, ItemDef>()
            val itemsArr = root.getJSONArray("items")
            for (i in 0 until itemsArr.length()) {
                val o = itemsArr.getJSONObject(i)
                val item = ItemDef(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    type = ItemType.valueOf(o.getString("type").uppercase()),
                    price = o.getInt("price"),
                    description = o.getString("description"),
                    statBonus = StatType.fromCode(o.optString("statBonus", "")),
                    bonusValue = o.optInt("bonusValue", 0)
                )
                items[item.id] = item
            }

            val relics = LinkedHashMap<String, RelicDef>()
            val relicsArr = root.getJSONArray("relics")
            for (i in 0 until relicsArr.length()) {
                val o = relicsArr.getJSONObject(i)
                val relic = RelicDef(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    description = o.getString("description"),
                    statBonus = StatType.fromCode(o.optString("statBonus", "")),
                    bonusValue = o.optInt("bonusValue", 0),
                    damageBonus = o.optInt("damageBonus", 0),
                    healBonus = o.optInt("healBonus", 0),
                    maxHpBonus = o.optInt("maxHpBonus", 0),
                    goldBonus = o.optInt("goldBonus", 0),
                    allStatBonus = o.optInt("allStatBonus", 0)
                )
                relics[relic.id] = relic
            }

            val recipes = mutableListOf<RecipeDef>()
            val recArr = root.getJSONArray("recipes")
            for (i in 0 until recArr.length()) {
                val o = recArr.getJSONObject(i)
                recipes.add(
                    RecipeDef(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        ingredientA = o.getString("ingredientA"),
                        ingredientB = o.getString("ingredientB"),
                        goldCost = o.getInt("goldCost"),
                        resultItemId = o.getString("resultItemId"),
                        desc = o.getString("desc")
                    )
                )
            }
            return Triple(items, relics, recipes)
        }

        private data class SkillPack(
            val xpCurve: List<Int>,
            val rewards: Map<Int, LevelReward>,
            val skills: List<SkillDef>,
            val specs: List<SpecializationDef>
        )

        private fun parseSkills(raw: String): SkillPack {
            val root = JSONObject(raw)
            val xpArr = root.getJSONArray("xpCurve")
            val xpCurve = (0 until xpArr.length()).map { xpArr.getInt(it) }

            val rewards = LinkedHashMap<Int, LevelReward>()
            val rewArr = root.getJSONArray("levelRewards")
            for (i in 0 until rewArr.length()) {
                val o = rewArr.getJSONObject(i)
                val choices = mutableListOf<LevelChoice>()
                val chArr = o.optJSONArray("choices")
                if (chArr != null) {
                    for (j in 0 until chArr.length()) {
                        val c = chArr.getJSONObject(j)
                        choices.add(
                            LevelChoice(
                                id = c.getString("id"),
                                label = c.getString("label"),
                                hpBonus = c.optInt("hpBonus", 0),
                                focusMaxBonus = c.optInt("focusMaxBonus", 0),
                                mainStatBonus = c.optInt("mainStatBonus", 0),
                                damageBonus = c.optInt("damageBonus", 0)
                            )
                        )
                    }
                }
                val lv = o.getInt("level")
                rewards[lv] = LevelReward(
                    level = lv,
                    hpGain = o.optInt("hpGain", 2),
                    choices = choices,
                    unlockTier = o.optInt("unlockTier", 0),
                    passiveUpgrade = o.optBoolean("passiveUpgrade", false),
                    unlockSpecialization = o.optBoolean("unlockSpecialization", false),
                    unlockUltimate = o.optBoolean("unlockUltimate", false)
                )
            }

            val skills = mutableListOf<SkillDef>()
            val skArr = root.getJSONArray("skills")
            for (i in 0 until skArr.length()) {
                val o = skArr.getJSONObject(i)
                skills.add(
                    SkillDef(
                        id = o.getString("id"),
                        roleId = o.getString("roleId"),
                        tier = o.getInt("tier"),
                        name = o.getString("name"),
                        stat = StatType.fromCode(o.optString("stat", "TNG")) ?: StatType.TNG,
                        focusCost = o.optInt("focusCost", 0),
                        cooldown = o.optInt("cooldown", 2),
                        damage = o.optInt("damage", 0),
                        heal = o.optInt("heal", 0),
                        cleansePoison = o.optBoolean("cleansePoison", false),
                        playerStatus = StatusType.fromCode(o.optString("playerStatus", "")),
                        enemyStatus = StatusType.fromCode(o.optString("enemyStatus", "")),
                        isUltimate = o.optBoolean("isUltimate", false),
                        desc = o.optString("desc", "")
                    )
                )
            }

            val specs = mutableListOf<SpecializationDef>()
            val spArr = root.getJSONArray("specializations")
            for (i in 0 until spArr.length()) {
                val o = spArr.getJSONObject(i)
                specs.add(
                    SpecializationDef(
                        id = o.getString("id"),
                        roleId = o.getString("roleId"),
                        name = o.getString("name"),
                        damageBonus = o.optInt("damageBonus", 0),
                        mitigationBonus = o.optInt("mitigationBonus", 0),
                        healBonus = o.optInt("healBonus", 0),
                        focusMaxBonus = o.optInt("focusMaxBonus", 0),
                        statBonus = StatType.fromCode(o.optString("statBonus", "")),
                        statBonusValue = o.optInt("statBonusValue", 0),
                        desc = o.optString("desc", "")
                    )
                )
            }
            return SkillPack(xpCurve, rewards, skills, specs)
        }

        private fun parseCompanions(raw: String): Map<String, CompanionDef> {
            val arr = JSONObject(raw).getJSONArray("companions")
            val map = LinkedHashMap<String, CompanionDef>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val c = CompanionDef(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    title = o.optString("title", ""),
                    faction = o.optString("faction", ""),
                    chapter = o.optInt("chapter", 1),
                    portraitRes = o.optString("portraitRes", "portrait_raka"),
                    auraDesc = o.optString("auraDesc", ""),
                    statBonus = StatType.fromCode(o.optString("statBonus", "")),
                    statBonusValue = o.optInt("statBonusValue", 0),
                    damageMitigation = o.optInt("damageMitigation", 0),
                    poisonResistance = o.optInt("poisonResistance", 0),
                    killGoldBonus = o.optInt("killGoldBonus", 0),
                    assistName = o.getString("assistName"),
                    assistDesc = o.optString("assistDesc", ""),
                    assistCooldown = o.optInt("assistCooldown", 2),
                    assistHeal = o.optInt("assistHeal", 0),
                    assistDamage = o.optInt("assistDamage", 0),
                    assistFocus = o.optInt("assistFocus", 0),
                    assistCleansePoison = o.optBoolean("assistCleansePoison", false),
                    assistPlayerStatus = StatusType.fromCode(o.optString("assistPlayerStatus", "")),
                    assistEnemyStatus = StatusType.fromCode(o.optString("assistEnemyStatus", "")),
                    assistSecondaryEnemyStatus = StatusType.fromCode(o.optString("assistSecondaryEnemyStatus", "")),
                    conflictWith = o.optString("conflictWith", "")
                )
                map[c.id] = c
            }
            return map
        }

        private fun parseChapters(chaptersRaw: List<String>): Pair<Map<String, NodeDef>, Map<Int, String>> {
            val nodes = LinkedHashMap<String, NodeDef>()
            val titles = LinkedHashMap<Int, String>()
            for (raw in chaptersRaw) {
                val root = JSONObject(raw)
                val ch = root.getInt("chapter")
                titles[ch] = root.getString("title")
                val arr = root.getJSONArray("nodes")
                for (i in 0 until arr.length()) {
                    val node = parseNode(arr.getJSONObject(i), ch)
                    nodes[node.id] = node
                }
            }
            return nodes to titles
        }

        private fun parseNode(o: JSONObject, chapter: Int): NodeDef {
            val intents = mutableListOf<EnemyIntent>()
            val ia = o.optJSONArray("enemyIntents")
            if (ia != null) {
                for (i in 0 until ia.length()) {
                    val it = ia.getJSONObject(i)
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
            val campComps = mutableListOf<String>()
            val ca = o.optJSONArray("campCompanions")
            if (ca != null) for (i in 0 until ca.length()) campComps.add(ca.getString(i))

            val actions = mutableListOf<ActionOption>()
            val aa = o.optJSONArray("actions")
            if (aa != null) for (i in 0 until aa.length()) actions.add(parseAction(aa.getJSONObject(i)))

            return NodeDef(
                id = o.getString("id"),
                chapter = o.optInt("chapter", chapter),
                stepIndex = o.getInt("stepIndex"),
                title = o.getString("title"),
                type = NodeType.valueOf(o.getString("type").uppercase()),
                artworkRes = o.getString("artworkRes"),
                introText = o.getString("introText"),
                enemyName = o.optString("enemyName").takeIf { it.isNotBlank() },
                enemyMaxHp = o.optInt("enemyMaxHp", 0),
                enemyBaseDamage = o.optInt("enemyBaseDamage", 0),
                xpReward = o.optInt("xpReward", 40),
                enemyIntents = intents,
                campCompanions = campComps,
                nextNodeId = o.optString("nextNodeId").takeIf { it.isNotBlank() },
                actions = actions
            )
        }

        private fun parseAction(o: JSONObject) = ActionOption(
            id = o.getString("id"),
            label = o.getString("label"),
            stat = StatType.fromCode(o.optString("stat", "")),
            dc = o.optInt("dc", 0),
            goldCost = o.optInt("goldCost", 0),
            hpCost = o.optInt("hpCost", 0),
            onSuccess = o.optJSONObject("onSuccess")?.let(::parseEffect) ?: EffectSpec(),
            onFail = o.optJSONObject("onFail")?.let(::parseEffect) ?: EffectSpec()
        )

        private fun parseEffect(o: JSONObject): EffectSpec {
            val fd = mutableMapOf<String, Int>()
            val fObj = o.optJSONObject("factionDeltas")
            if (fObj != null) {
                val keys = fObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    fd[k] = fObj.optInt(k, 0)
                }
            }
            return EffectSpec(
                damageEnemy = o.optInt("damageEnemy", 0),
                healPlayer = o.optInt("healPlayer", 0),
                damagePlayer = o.optInt("damagePlayer", 0),
                goldDelta = o.optInt("goldDelta", 0),
                focusDelta = o.optInt("focusDelta", 0),
                xpGain = o.optInt("xpGain", 0),
                addEnemyStatus = StatusType.fromCode(o.optString("addEnemyStatus", "")),
                addPlayerStatus = StatusType.fromCode(o.optString("addPlayerStatus", "")),
                statusTurns = o.optInt("statusTurns", 2),
                grantItemId = o.optString("grantItemId").takeIf { it.isNotBlank() },
                grantRelicId = o.optString("grantRelicId").takeIf { it.isNotBlank() },
                recruitCompanionId = o.optString("recruitCompanionId").takeIf { it.isNotBlank() },
                addFlag = o.optString("addFlag").takeIf { it.isNotBlank() },
                factionDeltas = fd,
                loyaltyAllDelta = o.optInt("loyaltyAllDelta", 0),
                nextNodeId = o.optString("nextNodeId").takeIf { it.isNotBlank() },
                damageBuffBonus = o.optInt("damageBuffBonus", 0),
                dcReductionNext = o.optInt("dcReductionNext", 0),
                narrativeText = o.optString("narrativeText", "")
            )
        }

        private data class EndingsPack(
            val mainEndings: List<MainEndingDef>,
            val layerB: Map<String, Map<String, String>>,
            val roleEpilogues: Map<String, String>,
            val compEpilogues: Map<String, String>
        )

        private fun parseEndings(raw: String): EndingsPack {
            val root = JSONObject(raw)
            val main = mutableListOf<MainEndingDef>()
            val ma = root.getJSONArray("mainEndings")
            for (i in 0 until ma.length()) {
                val o = ma.getJSONObject(i)
                main.add(
                    MainEndingDef(
                        id = o.getString("id"),
                        title = o.getString("title"),
                        isBad = o.optBoolean("isBad", false),
                        isSecret = o.optBoolean("isSecret", false),
                        artworkRes = o.optString("artworkRes", "node_victory"),
                        hint = o.optString("hint", ""),
                        summary = o.getString("summary")
                    )
                )
            }
            val lb = LinkedHashMap<String, Map<String, String>>()
            val lbObj = root.getJSONObject("layerB")
            val lk = lbObj.keys()
            while (lk.hasNext()) {
                val k = lk.next()
                val inner = lbObj.getJSONObject(k)
                val map = LinkedHashMap<String, String>()
                val ik = inner.keys()
                while (ik.hasNext()) {
                    val v = ik.next()
                    map[v] = inner.getString(v)
                }
                lb[k] = map
            }
            val re = LinkedHashMap<String, String>()
            val reObj = root.getJSONObject("roleEpilogues")
            val rk = reObj.keys()
            while (rk.hasNext()) {
                val k = rk.next()
                re[k] = reObj.getString(k)
            }
            val ce = LinkedHashMap<String, String>()
            val ceObj = root.getJSONObject("companionEpilogues")
            val ck = ceObj.keys()
            while (ck.hasNext()) {
                val k = ck.next()
                ce[k] = ceObj.getString(k)
            }
            return EndingsPack(main, lb, re, ce)
        }
    }
}
