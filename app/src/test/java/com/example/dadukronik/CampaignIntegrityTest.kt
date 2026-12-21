package com.example.dadukronik

import com.example.dadukronik.engine.ContentRepository
import com.example.dadukronik.model.NodeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class CampaignIntegrityTest {

    private lateinit var repo: ContentRepository

    @Before
    fun setup() {
        val dir = File("src/main/assets").takeIf { it.exists() } ?: File("app/src/main/assets")
        repo = ContentRepository.fromDirectory(dir)
    }

    @Test
    fun allFourChapters_haveExpectedNodeCountsAndNoBrokenLinks() {
        val byCh = repo.allNodes.groupBy { it.chapter }
        assertEquals(7, byCh[1]?.size)
        assertEquals(6, byCh[2]?.size)
        assertEquals(6, byCh[3]?.size)
        assertEquals(7, byCh[4]?.size)
        assertEquals(26, repo.allNodes.size)

        val allIds = repo.nodesById.keys
        val reachable = mutableSetOf("ch1_n1_gerbang")
        val queue = ArrayDeque<String>().apply { add("ch1_n1_gerbang") }
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            val node = repo.getNode(id)
            val targets = mutableListOf<String>()
            node.nextNodeId?.let { targets.add(it) }
            node.actions.forEach { a ->
                a.onSuccess.nextNodeId?.let { targets.add(it) }
                a.onFail.nextNodeId?.let { targets.add(it) }
            }
            if (node.type != NodeType.BOSS) {
                assertTrue("Node $id tidak boleh dead-end", targets.isNotEmpty())
            }
            for (t in targets) {
                assertTrue("Broken nextNodeId '$t' di node $id", allIds.contains(t))
                if (reachable.add(t)) queue.add(t)
            }
        }
        assertEquals("Semua node harus bisa dicapai (no orphans)", allIds, reachable)
    }

    @Test
    fun allReferences_rolesItemsRelicsRecipesCompanionsAndEndingsValid() {
        assertEquals(8, repo.allRoles.size)
        assertEquals(10, repo.relics.size)
        assertEquals(6, repo.recipes.size)
        assertEquals(6, repo.allCompanions.size)
        assertEquals(12, repo.mainEndings.size)
        assertEquals(16, repo.specializations.size)

        for (role in repo.allRoles) {
            assertNotNull("Starting item invalid untuk ${role.id}", repo.getItem(role.startingItemId))
            assertEquals(4, repo.getSkillsForRole(role.id).size)
            assertEquals(2, repo.getSpecializationsForRole(role.id).size)
        }
        for (r in repo.recipes) {
            assertNotNull(repo.getItem(r.ingredientA))
            assertNotNull(repo.getItem(r.ingredientB))
            assertNotNull(repo.getItem(r.resultItemId))
        }
        for (node in repo.allNodes) {
            node.campCompanions.forEach { assertNotNull(repo.getCompanion(it)) }
            node.actions.forEach { a ->
                a.onSuccess.grantItemId?.let { assertNotNull("Invalid item $it", repo.getItem(it)) }
                a.onSuccess.grantRelicId?.let { assertNotNull("Invalid relic $it", repo.getRelic(it)) }
                a.onSuccess.recruitCompanionId?.let { assertNotNull("Invalid comp $it", repo.getCompanion(it)) }
            }
        }
    }
}
