package com.example.spatial

import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Quaternion
import com.meta.spatial.core.Vector3
import com.meta.spatial.toolkit.Animated
import com.meta.spatial.toolkit.Hittable
import com.meta.spatial.toolkit.MeshCollision
import com.meta.spatial.toolkit.Mesh
import com.meta.spatial.toolkit.Scale
import com.meta.spatial.toolkit.Transform
import android.net.Uri
import kotlin.math.max
import kotlin.math.min

/**
 * GoalTreeEngine
 *
 * Visualises a CityGraph (goals) as an Apple Tree in VR.
 * - Tree trunk + canopy = animated GLB (wind sway)
 * - Each goal = glowing apple sphere placed on a branch zone
 * - Color = GoalStatus  (green=done, yellow=in_progress, red=blocked, grey=planned)
 * - Size  = priority (0.06f – 0.14f metres radius)
 * - Click = shows GoalTreeDetailPanel with goal info
 *
 * Branch zones map DistrictZone → world positions relative to tree origin.
 * Positions baked from Blender animate_goal_tree.py output.
 */
class GoalTreeEngine(
    private val assetLoader: (String) -> Mesh?,
    var treeOrigin: Vector3 = Vector3(0f, -1.5f, -3f)
) {

    // ── Branch positions per zone (from Blender) ─────────────────────────────
    val BRANCH_POSITIONS = mapOf(
        DistrictZone.FOUNDATION to listOf(
            Vector3( 0.6f,  2.0f,  0.2f),
            Vector3(-0.5f,  1.8f,  0.4f),
            Vector3( 0.3f,  2.3f, -0.5f),
            Vector3(-0.7f,  2.1f, -0.2f),
        ),
        DistrictZone.OPERATIONS to listOf(
            Vector3( 1.0f,  3.2f,  0.5f),
            Vector3(-0.8f,  3.5f,  0.3f),
            Vector3( 0.2f,  3.8f, -0.7f),
            Vector3(-0.3f,  3.1f, -0.5f),
            Vector3( 0.9f,  3.6f, -0.2f),
        ),
        DistrictZone.EXPERIENCE to listOf(
            Vector3( 0.5f,  4.8f,  0.6f),
            Vector3(-0.6f,  5.0f,  0.4f),
            Vector3( 0.8f,  4.5f, -0.3f),
            Vector3(-0.4f,  4.9f, -0.6f),
        ),
        DistrictZone.GROWTH to listOf(
            Vector3( 0.3f,  6.0f,  0.2f),
            Vector3(-0.4f,  6.3f,  0.5f),
            Vector3( 0.6f,  5.8f, -0.4f),
            Vector3(-0.2f,  6.1f, -0.3f),
        ),
    )

    // ── State ─────────────────────────────────────────────────────────────────
    val goalEntities   = mutableMapOf<Int, Entity>()   // nodeId → apple entity
    val goalNodes      = mutableMapOf<Int, CityNode>() // nodeId → data
    private var treeEntity: Entity? = null
    private var currentGraph: CityGraph? = null

    /** Called when user clicks a goal apple — supply your own handler */
    var onGoalSelected: ((CityNode) -> Unit)? = null

    // ── Public API ────────────────────────────────────────────────────────────

    fun loadGraph(graph: CityGraph) {
        clearAll()
        currentGraph = graph

        // 1. Spawn the animated tree base
        spawnTree()

        // 2. Place goal apples on branches
        val allNodes = graph.districts
        allNodes.forEach { node -> spawnGoalApple(node) }

        android.util.Log.d("GoalTree", "Loaded ${allNodes.size} goals on tree")
    }

    fun clearAll() {
        goalEntities.values.forEach { it.destroy() }
        goalEntities.clear()
        goalNodes.clear()
        treeEntity?.destroy()
        treeEntity = null
    }

    /** Call from MainActivity's raycast/hit handler */
    fun handleHit(entity: Entity) {
        val nodeId = goalEntities.entries.find { it.value == entity }?.key ?: return
        val node   = goalNodes[nodeId] ?: return
        onGoalSelected?.invoke(node)
        pulseApple(entity, node)
    }

    fun setVisible(visible: Boolean) {
        val scale = if (visible) Vector3(1f, 1f, 1f) else Vector3(0f, 0f, 0f)
        treeEntity?.setComponent(Scale(scale))
        goalEntities.values.forEach { it.setComponent(Scale(scale)) }
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private fun spawnTree() {
        val ent = Entity.create()
        assetLoader("apk:///other/tree_goals.glb")?.let { ent.setComponent(it) }
        ent.setComponent(Transform(Pose(treeOrigin, Quaternion(1f, 0f, 0f, 0f))))
        ent.setComponent(Scale(Vector3(1f, 1f, 1f)))
        ent.setComponent(Animated())   // play wind sway animation
        treeEntity = ent
    }

    private fun spawnGoalApple(node: CityNode) {
        val zone      = node.district
        val positions = BRANCH_POSITIONS[zone] ?: return
        val posIndex  = node.id % positions.size
        val localPos  = positions[posIndex]

        // World position = tree origin + branch local position
        val worldPos  = Vector3(
            treeOrigin.x + localPos.x,
            treeOrigin.y + localPos.y,
            treeOrigin.z + localPos.z
        )

        // Apple size = priority mapped to 0.06–0.14m radius
        val appleScale = 0.06f + (node.importance.coerceIn(0f, 1f) * 0.08f)

        // Pick GLB by status
        val glbUri = appleGlbUri(node.status)

        val ent = Entity.create()
        assetLoader(glbUri)?.let { ent.setComponent(it) }
        ent.setComponent(Transform(Pose(worldPos, Quaternion(1f, 0f, 0f, 0f))))
        ent.setComponent(Scale(Vector3(appleScale, appleScale, appleScale)))
        ent.setComponent(Hittable(MeshCollision.LineTest))

        goalEntities[node.id] = ent
        goalNodes[node.id]    = node
    }

    private fun appleGlbUri(status: GoalStatus): String = when (status) {
        GoalStatus.COMPLETED    -> "apk:///glow_orb.glb"   // bright green glow
        GoalStatus.IN_PROGRESS  -> "apk:///glow_orb.glb"   // yellow (tint via material)
        GoalStatus.BLOCKED      -> "apk:///glow_orb.glb"   // red
        GoalStatus.PLANNED      -> "apk:///glow_orb.glb"   // grey/white
    }

    private fun pulseApple(entity: Entity, node: CityNode) {
        // Simple pulse: scale up briefly then back
        // (In production, drive this with an animation system or coroutine)
        val base = 0.06f + (node.importance.coerceIn(0f, 1f) * 0.08f)
        entity.setComponent(Scale(Vector3(base * 1.5f, base * 1.5f, base * 1.5f)))
        // Reset after delay — call from your update loop
    }
}
