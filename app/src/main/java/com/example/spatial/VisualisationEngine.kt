package com.example.spatial

import android.content.res.AssetManager
import android.net.Uri
import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Quaternion
import com.meta.spatial.core.Vector3
import com.meta.spatial.toolkit.Mesh
import com.meta.spatial.toolkit.Named
import com.meta.spatial.toolkit.Scale
import com.meta.spatial.toolkit.Transform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.*

enum class EngineState { IDLE, LOADING, SETTLING, STABLE, PAUSED }

/**
 * VisualisationEngine
 *
 * Manages the full lifecycle of a 3D force-directed or hierarchical graph
 * rendered as GLB entities scattered across the VR scene.
 *
 * Call [tick] from onSceneTick() every frame.
 * Call [loadGraph] to spawn a new graph.
 * Call [clearAll] to remove all entities.
 */
class VisualisationEngine(
    private val assetLoader: (String) -> Mesh?,       // e.g. { path -> safeMesh(path) }
    var center: Vector3 = Vector3(0f, 2.5f, 10f),
    var spreadRadius: Float = 5.5f,
    private val MAX_SETTLE_FRAMES: Int = 180
) {
    val nodeEntities   = mutableMapOf<Int, Entity>()
    val edgeEntities   = mutableListOf<Entity>()
    val nodePositions  = mutableMapOf<Int, Vector3>()
    private val nodeVelocities = mutableMapOf<Int, Vector3>()
    private val edgePairs = mutableListOf<Pair<Int, Int>>()

    var onNodeSpawned: ((VisNode, Vector3) -> Unit)? = null

    var state: EngineState = EngineState.IDLE
        private set

    private var settleFrame = 0
    private var currentGraph: VisGraph? = null
    private var currentMode: VisMode = VisMode.FORCE_DIRECTED

    // Readable progress 0..1 for UI progress bars
    var progress: Float = 0f
        private set

    // ─── Public API ─────────────────────────────────────────────────────────

    fun loadGraph(graph: VisGraph, mode: VisMode = VisMode.FORCE_DIRECTED) {
        clearAll()
        currentGraph = graph
        currentMode  = mode
        state = EngineState.LOADING
        progress = 0f

        initPositions(graph, mode)

        CoroutineScope(Dispatchers.Main).launch {
            spawnEntities(graph)
            settleFrame = 0
            state = EngineState.SETTLING
        }
    }

    /** Call every frame from onSceneTick(). */
    fun tick() {
        val graph = currentGraph ?: return
        when (state) {
            EngineState.SETTLING -> {
                if (settleFrame < MAX_SETTLE_FRAMES) {
                if (currentMode != VisMode.LEGO_TREE && currentMode != VisMode.LEGO_CITY) {
                        val temp = 1f - (settleFrame.toFloat() / MAX_SETTLE_FRAMES)
                        forceDirectedStep(graph, temp)
                        applyPositionsToEntities()
                        updateEdgeTransforms(graph)
                    }
                    settleFrame++
                    progress = settleFrame.toFloat() / MAX_SETTLE_FRAMES
                } else {
                    state = EngineState.STABLE
                    progress = 1f
                }
            }
            EngineState.STABLE -> {
                if (currentMode != VisMode.LEGO_TREE && currentMode != VisMode.LEGO_CITY) {
                    updateEdgeTransforms(graph)
                }
            }
            else -> {}
        }
    }

    fun pause() {
        if (state == EngineState.SETTLING || state == EngineState.STABLE)
            state = EngineState.PAUSED
    }

    fun resume() {
        if (state == EngineState.PAUSED)
            state = if (settleFrame < MAX_SETTLE_FRAMES) EngineState.SETTLING else EngineState.STABLE
    }

    fun reLayout() {
        val graph = currentGraph ?: return
        initPositions(graph, currentMode)
        settleFrame = 0
        state = EngineState.SETTLING
        progress = 0f
    }

    fun clearAll() {
        nodeEntities.values.forEach { it.setComponent(Scale(Vector3(0f, 0f, 0f))) }
        edgeEntities.forEach      { it.setComponent(Scale(Vector3(0f, 0f, 0f))) }
        nodeEntities.clear()
        edgeEntities.clear()
        nodePositions.clear()
        nodeVelocities.clear()
        edgePairs.clear()
        onNodeSpawned?.invoke(VisNode(-1, "", -1, null, "clear", ""), center) // Send clear signal
        state = EngineState.IDLE
        progress = 0f
    }

    // ─── Position Init ───────────────────────────────────────────────────────

    private fun initPositions(graph: VisGraph, mode: VisMode) {
        nodePositions.clear()
        nodeVelocities.clear()
        when (mode) {
            VisMode.FORCE_DIRECTED -> initForcedRandom(graph)
            VisMode.HIERARCHICAL   -> initHierarchical(graph)
            VisMode.ORBITAL        -> initOrbital(graph)
            VisMode.LEGO_TREE      -> initLegoTree(graph)
            VisMode.LEGO_CITY      -> initLegoCity(graph)
            VisMode.PROCEDURAL_CITY -> { /* Engine handled separately */ }
        }
    }

    private fun initForcedRandom(graph: VisGraph) {
        graph.nodes.forEach { node ->
            // seed near group's arc position so same-group nodes start closer
            val gAngle = node.group * (2 * PI.toFloat() / 5)
            val r = spreadRadius * (0.3f + Math.random().toFloat() * 0.5f)
            val theta = gAngle + (Math.random().toFloat() - 0.5f) * 1.2f
            val phi   = (PI.toFloat() / 2) + (Math.random().toFloat() - 0.5f) * 1.0f
            nodePositions[node.id]  = Vector3(
                center.x + r * sin(phi) * cos(theta),
                center.y + r * cos(phi),
                center.z + r * sin(phi) * sin(theta)
            )
            nodeVelocities[node.id] = Vector3(0f, 0f, 0f)
        }
    }

    private fun initHierarchical(graph: VisGraph) {
        // BFS level assignment
        val levelOf = mutableMapOf<Int, Int>()
        val roots   = graph.nodes.filter { it.parent == null }
        val queue   = ArrayDeque<Pair<Int, Int>>()
        roots.forEach { queue.add(it.id to 0) }
        while (queue.isNotEmpty()) {
            val (id, lvl) = queue.removeFirst()
            levelOf[id] = lvl
            graph.nodes.filter { it.parent == id }.forEach { queue.add(it.id to lvl + 1) }
        }
        val maxLvl = levelOf.values.maxOrNull() ?: 0
        val byLevel = levelOf.entries.groupBy({ it.value }, { it.key })
        byLevel.forEach { (lvl, ids) ->
            val y   = center.y + (maxLvl - lvl) * 2.2f
            val cnt = ids.size
            ids.forEachIndexed { i, id ->
                val angle = if (cnt > 1) (i.toFloat() / cnt) * 2 * PI.toFloat() else 0f
                val r = max(1.0f, cnt * 0.55f)
                nodePositions[id]  = Vector3(
                    center.x + r * cos(angle),
                    y,
                    center.z + r * sin(angle)
                )
                nodeVelocities[id] = Vector3(0f, 0f, 0f)
            }
        }
    }

    private fun initOrbital(graph: VisGraph) {
        // Root at center, others on concentric shells by degree
        nodePositions[graph.nodes.first().id] = Vector3(center.x, center.y, center.z)
        nodeVelocities[graph.nodes.first().id] = Vector3(0f, 0f, 0f)
        graph.nodes.drop(1).forEachIndexed { i, node ->
            val theta = (i.toFloat() / (graph.nodes.size - 1)) * 2 * PI.toFloat()
            val r = spreadRadius * 0.5f + (i % 3) * spreadRadius * 0.2f
            val y = center.y + sin(theta * 2) * 1.5f
            nodePositions[node.id]  = Vector3(center.x + r * cos(theta), y, center.z + r * sin(theta))
            nodeVelocities[node.id] = Vector3(0f, 0f, 0f)
        }
    }

    private fun initLegoTree(graph: VisGraph) {
        // 3D Grid Pipeline Layout (Bottom-up)
        val levelOf = mutableMapOf<Int, Int>()
        val roots = graph.nodes.filter { node -> graph.edges.none { it.to == node.id } }
        val queue = ArrayDeque<Pair<Int, Int>>()
        roots.forEach { queue.add(it.id to 0) }
        while (queue.isNotEmpty()) {
            val (id, lvl) = queue.removeFirst()
            val existing = levelOf.getOrDefault(id, -1)
            if (lvl > existing) {
                levelOf[id] = lvl
                graph.edges.filter { it.from == id }.forEach { queue.add(it.to to lvl + 1) }
            }
        }

        val byLevel = levelOf.entries.groupBy({ it.value }, { it.key })
        val layerHeight = 0.6f 
        val blockWidth = 1.0f  

        byLevel.forEach { (lvl, ids) ->
            val y = center.y + (lvl * layerHeight) - 2.0f
            val cnt = ids.size
            ids.sortedBy { it }.forEachIndexed { i, id ->
                val xOffset = (i - (cnt - 1) / 2f) * blockWidth
                nodePositions[id] = Vector3(center.x + xOffset, y, center.z)
                nodeVelocities[id] = Vector3(0f, 0f, 0f)
            }
        }
    }

    private fun initLegoCity(graph: VisGraph) {
        // 2D Ground Grid Layout
        // Row = Level, Column = Position in Row (Front to Back)
        val levelOf = mutableMapOf<Int, Int>()
        val roots = graph.nodes.filter { node -> graph.edges.none { it.to == node.id } }
        val queue = ArrayDeque<Pair<Int, Int>>()
        roots.forEach { queue.add(it.id to 0) }
        while (queue.isNotEmpty()) {
            val (id, lvl) = queue.removeFirst()
            val existing = levelOf.getOrDefault(id, -1)
            if (lvl > existing) {
                levelOf[id] = lvl
                graph.edges.filter { it.from == id }.forEach { queue.add(it.to to lvl + 1) }
            }
        }

        val byLevel = levelOf.entries.groupBy({ it.value }, { it.key })
        val rowSpacing = 3.5f // More space for buildings
        val colSpacing = 2.5f

        byLevel.forEach { (lvl, ids) ->
            // Depth increases with level (Z axis), starting from a baseline
            val z = center.z + (lvl * rowSpacing) - 4.0f
            val y = -1.5f // Ground level for Quest 3
            val cnt = ids.size
            ids.sortedBy { it }.forEachIndexed { i, id ->
                val xOffset = (i - (cnt - 1) / 2f) * colSpacing
                nodePositions[id] = Vector3(center.x + xOffset, y, z)
                nodeVelocities[id] = Vector3(0f, 0f, 0f)
            }
        }
    }

    // ─── Entity Spawning ─────────────────────────────────────────────────────

    private suspend fun spawnEntities(graph: VisGraph) {
        val isLego = currentMode == VisMode.LEGO_TREE
        val isCity = currentMode == VisMode.LEGO_CITY

        // Sort nodes so they appear sequentially (Level-order)
        val sortedNodes = if (isLego || isCity) {
            graph.nodes.sortedBy { nodePositions[it.id]?.z ?: (nodePositions[it.id]?.y ?: 0f) }
        } else {
            graph.nodes
        }

        for (node in sortedNodes) {
            val e = Entity.create()
            
            // Choose GLB based on mode and complexity
            val glb = when {
                isCity -> {
                    when (node.complexity) {
                        5 -> "apk:///vis_lego_4.glb" // Red Skyscraper placeholder
                        3 -> "apk:///vis_lego_2.glb" // Yellow Mid-tier placeholder
                        else -> "apk:///vis_lego_0.glb" // Blue Small placeholder
                    }
                }
                isLego -> "apk:///vis_lego_${node.group.coerceIn(0, 4)}.glb"
                else -> "apk:///vis_node_${node.group.coerceIn(0, 4)}.glb"
            }
                      
            assetLoader(glb)?.let { e.setComponent(it) }
            val targetPos = nodePositions[node.id] ?: center
            
            if (isLego || isCity) {
                // Determine scale based on complexity in City mode
                val targetScale = if (isCity) {
                    when (node.complexity) {
                        5 -> Vector3(1.2f, 5.0f, 1.2f) // Tall complex building
                        3 -> Vector3(1.0f, 2.5f, 1.0f) // Medium Building
                        else -> Vector3(0.6f, 1.0f, 0.6f) // Simple Goal
                    }
                } else {
                    Vector3(1f, 1f, 1f)
                }
                
                // Animate drop or rise
                val startY = if (isCity) targetPos.y - 5f else targetPos.y + 10f
                e.setComponent(Transform(Pose(Vector3(targetPos.x, startY, targetPos.z), Quaternion(1f, 0f, 0f, 0f))))
                e.setComponent(Scale(targetScale))
                e.setComponent(Named("vis_city_${node.id}"))
                nodeEntities[node.id] = e
                
                val frames = 25
                for (f in 0..frames) {
                    val t = f.toFloat() / frames
                    val currentY = if (isCity) {
                        // Rising from ground effect
                        startY + ((targetPos.y - startY) * sin(t * Math.PI / 2).toFloat())
                    } else {
                        // Falling from sky effect (LEGO_TREE)
                        startY - ((startY - targetPos.y) * sin(t * Math.PI / 2).toFloat())
                    }
                    e.setComponent(Transform(Pose(Vector3(targetPos.x, currentY, targetPos.z), Quaternion(1f, 0f, 0f, 0f))))
                    delay(16)
                }
                onNodeSpawned?.invoke(node, targetPos) 
                delay(if (isCity) 500 else 300) 
            } else {
                e.setComponent(Transform(Pose(targetPos, Quaternion(1f, 0f, 0f, 0f))))
                e.setComponent(Scale(Vector3(1f, 1f, 1f)))
                e.setComponent(Named("vis_n_${node.id}"))
                nodeEntities[node.id] = e
                delay(4)  // stagger to avoid spike
            }
        }

        if (!isLego) {
            edgePairs.clear()
            for (edge in graph.edges) {
                val e = Entity.create()
                assetLoader("apk:///vis_edge.glb")?.let { e.setComponent(it) }
                e.setComponent(Transform(Pose(Vector3(0f, -200f, 0f), Quaternion(1f, 0f, 0f, 0f))))
                e.setComponent(Scale(Vector3(1f, 0.01f, 1f)))
                edgeEntities.add(e)
                edgePairs.add(edge.from to edge.to)
                delay(2)
            }
        }
    }

    // ─── Layout Physics ──────────────────────────────────────────────────────

    private fun forceDirectedStep(graph: VisGraph, temperature: Float) {
        val k = spreadRadius * 0.38f
        val disp = mutableMapOf<Int, Triple<Float, Float, Float>>()
        graph.nodes.forEach { disp[it.id] = Triple(0f, 0f, 0f) }

        // Repulsion between ALL pairs
        for (i in graph.nodes.indices) {
            for (j in i + 1 until graph.nodes.size) {
                val uId = graph.nodes[i].id
                val vId = graph.nodes[j].id
                val pu  = nodePositions[uId] ?: continue
                val pv  = nodePositions[vId] ?: continue
                val dx = pu.x - pv.x
                val dy = pu.y - pv.y
                val dz = pu.z - pv.z
                val d  = max(sqrt(dx * dx + dy * dy + dz * dz), 0.15f)
                val f  = k * k / d
                val du = disp[uId]!!; disp[uId] = Triple(du.first + dx/d*f, du.second + dy/d*f*0.5f, du.third + dz/d*f)
                val dv = disp[vId]!!; disp[vId] = Triple(dv.first - dx/d*f, dv.second - dy/d*f*0.5f, dv.third - dz/d*f)
            }
        }

        // Attraction along edges
        for (edge in graph.edges) {
            val pu = nodePositions[edge.from] ?: continue
            val pv = nodePositions[edge.to]   ?: continue
            val dx = pu.x - pv.x
            val dy = pu.y - pv.y
            val dz = pu.z - pv.z
            val d  = max(sqrt(dx * dx + dy * dy + dz * dz), 0.15f)
            val f  = d * d / k * edge.weight
            val du = disp[edge.from]!!; disp[edge.from] = Triple(du.first - dx/d*f, du.second - dy/d*f*0.5f, du.third - dz/d*f)
            val dv = disp[edge.to]!!;   disp[edge.to]   = Triple(dv.first + dx/d*f, dv.second + dy/d*f*0.5f, dv.third + dz/d*f)
        }

        // Apply — clamp by temperature-derived max displacement
        val maxD = spreadRadius * temperature * 0.08f
        for (node in graph.nodes) {
            val (fx, fy, fz) = disp[node.id] ?: continue
            val dmag  = max(sqrt(fx * fx + fy * fy + fz * fz), 0.001f)
            val scale = min(dmag, maxD) / dmag
            val old   = nodePositions[node.id] ?: continue
            nodePositions[node.id] = Vector3(old.x + fx*scale, old.y + fy*scale, old.z + fz*scale)
        }
    }

    // ─── Entity Transform Updates ────────────────────────────────────────────

    private fun applyPositionsToEntities() {
        nodePositions.forEach { (id, pos) ->
            nodeEntities[id]?.setComponent(Transform(Pose(pos, Quaternion(1f, 0f, 0f, 0f))))
        }
    }

    private fun updateEdgeTransforms(graph: VisGraph) {
        edgePairs.forEachIndexed { i, (fromId, toId) ->
            val entity = edgeEntities.getOrNull(i) ?: return@forEachIndexed
            val pA = nodePositions[fromId] ?: return@forEachIndexed
            val pB = nodePositions[toId]   ?: return@forEachIndexed

            val dx = pB.x - pA.x; val dy = pB.y - pA.y; val dz = pB.z - pA.z
            val length = max(sqrt(dx*dx + dy*dy + dz*dz), 0.01f)
            val nx = dx/length; val ny = dy/length; val nz = dz/length

            // Rotation: Y-axis (0,1,0) → direction (nx,ny,nz) via half-vector
            val q = if (ny > 0.9999f) {
                Quaternion(1f, 0f, 0f, 0f)
            } else if (ny < -0.9999f) {
                Quaternion(0f, 1f, 0f, 0f)  // 180° flip
            } else {
                val cx = ny + 1f; val cy = -nx;  val cz = 0f   // cross of (0,1,0)×dir + half-angle trick
                // Simple approach: (0,1,0) × dir = (nz, 0, -nx)
                val crossX = nz; val crossZ = -nx
                val w = 1f + ny  // dot(Y, dir) + 1
                val mag = sqrt(w*w + crossX*crossX + crossZ*crossZ)
                Quaternion(w/mag, crossX/mag, 0f, crossZ/mag)
            }

            val mid = Vector3((pA.x+pB.x)/2f, (pA.y+pB.y)/2f, (pA.z+pB.z)/2f)
            entity.setComponent(Transform(Pose(mid, q)))
            entity.setComponent(Scale(Vector3(1f, length, 1f)))
        }
    }
}
