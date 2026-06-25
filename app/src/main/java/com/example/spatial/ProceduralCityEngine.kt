package com.example.spatial

import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Quaternion
import com.meta.spatial.core.Vector3
import com.meta.spatial.toolkit.Mesh
import com.meta.spatial.toolkit.Named
import com.meta.spatial.toolkit.Scale
import com.meta.spatial.toolkit.Transform
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * ProceduralCityEngine
 *
 * Replaces VisualisationEngine for Goal City architect scenarios.
 * Generates modular building layouts based on BRiCKiTECT principles.
 */
// Fixed miniature scale — uniform tiny size, no dynamic floor-count or importance scaling
// At 0.1f: a 1.8-unit wide GLB building becomes ~18cm wide — visible tabletop diorama size
private const val MINIATURE_SCALE = 0.1f

class ProceduralCityEngine(
    private val assetLoader: (String) -> Mesh?,
    var center: Vector3 = Vector3(0f, -1.5f, 0f),
    var streetWidth: Float = 0.22f,   // ~22cm gap — just wider than a scaled building footprint
    var blockDepth: Float = 0.22f
) {
    val nodeEntities = mutableMapOf<Int, Entity>()
    val edgeEntities = mutableListOf<Entity>()
    val nodePositions = mutableMapOf<Int, Vector3>()

    var onNodeSpawned: ((CityNode, Vector3) -> Unit)? = null

    var state: EngineState = EngineState.IDLE
        private set
    var progress: Float = 0f
        private set

    // Control Sliders mapping to BRiCKiTECT parameters
    var heightVariationFactor: Float = 0.5f // 0 to 1
    var globalBuildingSeed: Int = 42
    var globalVariantMix: Float = 0.5f      // 0 = A only, 1 = B only
    var showLights: Boolean = true
    var showExtras: Boolean = false
    var showBillboards: Boolean = true

    // TOWER layout: height step per district floor (metres at miniature scale)
    var towerFloorHeight: Float = 0.28f

    // Callback: slot index (0-based), node, world position — used to create floating text labels
    var labelSlotCallback: ((Int, CityNode, Vector3) -> Unit)? = null
    private var buildingSlotCounter = 0

    private var currentGraph: CityGraph? = null
    private var currentMode: CityLayoutMode = CityLayoutMode.STREET

    // Pre-computed per-district index maps for TOWER layout
    private val districtIndexMap = mutableMapOf<Int, Int>()   // nodeId → index within its district
    private val districtSizeMap  = mutableMapOf<DistrictZone, Int>() // district → total count

    // Build Animation Queue
    private val spawnQueue = mutableListOf<CityNode>()
    private val pendingEdges = mutableListOf<StreetEdge>()
    private var spawnTimer = 0
    private val FRAMES_PER_BUILDING = 30

    private val random = Random(globalBuildingSeed)

    fun loadGraph(graph: CityGraph, mode: CityLayoutMode = CityLayoutMode.STREET) {
        clearAll()
        currentGraph = graph
        currentMode = mode
        
        state = EngineState.LOADING
        progress = 0f

        // Pre-compute per-district indices (needed by TOWER layout)
        districtIndexMap.clear()
        districtSizeMap.clear()
        DistrictZone.entries.forEach { zone ->
            val zoneNodes = graph.districts.filter { it.district == zone }
            districtSizeMap[zone] = zoneNodes.size
            zoneNodes.forEachIndexed { idx, n -> districtIndexMap[n.id] = idx }
        }

        // Reset label slot counter for this new graph
        buildingSlotCounter = 0

        // Queue all nodes for phased construction
        // Sort by district level (Foundation first)
        spawnQueue.clear()
        spawnQueue.addAll(graph.districts.sortedBy { it.district.ordinal })
        
        pendingEdges.clear()
        pendingEdges.addAll(graph.streets)
        
        spawnTimer = 0
        state = EngineState.SETTLING
    }

    fun tick() {
        if (state == EngineState.PAUSED || state == EngineState.IDLE || state == EngineState.STABLE) return

        if (state == EngineState.SETTLING) {
            spawnTimer++
            if (spawnTimer >= FRAMES_PER_BUILDING) {
                spawnTimer = 0
                if (spawnQueue.isNotEmpty()) {
                    val node = spawnQueue.removeAt(0)
                    spawnNextBuilding(node)
                    
                    val total = currentGraph?.districts?.size ?: 1
                    val built = total - spawnQueue.size
                    progress = built.toFloat() / total.toFloat()
                } else {
                    spawnAllPendingStreets()
                    state = EngineState.STABLE
                    progress = 1.0f
                }
            }
        }
    }

    private fun spawnNextBuilding(node: CityNode) {
        val totalNodes = currentGraph?.districts?.size ?: 1
        val builtSoFar = totalNodes - spawnQueue.size
        
        // Calculate position based on layout mode
        val pos = when (currentMode) {
            CityLayoutMode.STREET -> calculateStreetPosition(node, builtSoFar)
            CityLayoutMode.BLOCK  -> calculateBlockPosition(node, builtSoFar, currentGraph?.gridWidth ?: 4)
            CityLayoutMode.RADIAL -> calculateRadialPosition(node, builtSoFar, totalNodes)
            CityLayoutMode.TOWER  -> calculateTowerPosition(node)
        }

        // Apply global seed and variation
        val r = Random(globalBuildingSeed + node.id)
        val heightOffset = if (r.nextFloat() < heightVariationFactor) r.nextInt(-1, 2) else 0
        val finalFloorCount = (node.floorCount + heightOffset).coerceAtLeast(1)
        
        // Determine Variant (A vs B)
        val variantStr = if (r.nextFloat() > globalVariantMix) "A" else "B"

        val glbPath = when (node.buildingType) {
            BuildingType.SMALL_RESIDENTIAL -> "city/building_small_$variantStr.glb"
            BuildingType.MID_COMMERCIAL -> "city/building_mid_$variantStr.glb"
            BuildingType.TALL_TOWER -> "city/building_tall_$variantStr.glb"
            BuildingType.CORNER_BUILDING -> "city/building_corner_$variantStr.glb"
            BuildingType.INFRASTRUCTURE -> "city/building_small_$variantStr.glb" // Fallback
        }

        val mesh = assetLoader(glbPath) ?: assetLoader("vis_node_${node.district.ordinal}.glb")
        
        if (mesh != null) {
            val entity = Entity.create()
            entity.setComponent(mesh)
            
            // Miniature fixed scale — no dynamic floor-count or importance scaling
            entity.setComponent(Scale(Vector3(MINIATURE_SCALE, MINIATURE_SCALE, MINIATURE_SCALE)))
            
            // Rotate corners to face streets (simplified)
            val rotQ = if (node.buildingType == BuildingType.CORNER_BUILDING) {
                // 90 deg rotation
                Quaternion(0.707f, 0f, 0.707f, 0f) 
            } else {
                Quaternion(1f, 0f, 0f, 0f)
            }
            
            entity.setComponent(Transform(Pose(pos, rotQ)))
            entity.setComponent(Named("city_bldg_${node.id}"))
            
            nodeEntities[node.id] = entity
            nodePositions[node.id] = pos

            // Notify tooltip (moves floating detail card to this building)
            onNodeSpawned?.invoke(node, pos)

            // Notify label system — each building gets a unique slot for its floating name tag
            labelSlotCallback?.invoke(buildingSlotCounter, node, pos)
            buildingSlotCounter++
        }
    }
    
    // --- Layout Algorithms ---
    
    private fun calculateStreetPosition(node: CityNode, index: Int): Vector3 {
        // Line them up along X axis
        val xOffset = index * streetWidth
        return Vector3(center.x + xOffset, center.y, center.z)
    }
    
    private fun calculateBlockPosition(node: CityNode, index: Int, width: Int): Vector3 {
        // Perimeter of a rectangle
        val w = width.coerceAtLeast(2)
        val d = currentGraph?.gridDepth?.coerceAtLeast(2) ?: 3
        val perimeter = (w * 2) + ((d - 2) * 2)
        
        val posIndex = index % perimeter
        
        val (x, z) = if (posIndex < w) {
            Pair(posIndex, 0) // Front edge
        } else if (posIndex < w + d - 1) {
            Pair(w - 1, posIndex - w + 1) // Right edge
        } else if (posIndex < (w * 2) + d - 2) {
            Pair((w - 1) - (posIndex - (w + d - 2)), d - 1) // Back edge
        } else {
            Pair(0, d - 1 - (posIndex - ((w * 2) + d - 3))) // Left edge
        }
        
        return Vector3(
            center.x + (x * streetWidth),
            center.y,
            center.z - (z * blockDepth)
        )
    }
    
    private fun calculateRadialPosition(node: CityNode, index: Int, total: Int): Vector3 {
        // Concentric rings based on district
        val radius = node.district.ordinal * streetWidth * 1.5f
        if (radius == 0f) return center // Foundation in center
        
        // Count how many in this district to spread them evenly
        val districtNodes = currentGraph?.districts?.filter { it.district == node.district } ?: listOf()
        val districtIndex = districtNodes.indexOfFirst { it.id == node.id }.coerceAtLeast(0)
        
        val angle = (districtIndex.toFloat() / districtNodes.size.toFloat().coerceAtLeast(1f)) * 2 * Math.PI.toFloat()
        
        return Vector3(
            center.x + (radius * cos(angle)),
            center.y,
            center.z + (radius * sin(angle))
        )
    }

    /**
     * TOWER layout — each DistrictZone becomes a floor level stacked on the Y axis.
     *   FOUNDATION = ground floor  (Y + 0 * towerFloorHeight)
     *   OPERATIONS = 1st floor     (Y + 1 * towerFloorHeight)
     *   EXPERIENCE = 2nd floor     (Y + 2 * towerFloorHeight)
     *   GROWTH     = roof/3rd floor(Y + 3 * towerFloorHeight)
     * Within each floor, nodes are spread symmetrically along X.
     */
    private fun calculateTowerPosition(node: CityNode): Vector3 {
        val floorY = center.y + (node.district.ordinal * towerFloorHeight)

        val districtIdx   = districtIndexMap[node.id] ?: 0
        val districtTotal = (districtSizeMap[node.district] ?: 1).coerceAtLeast(1)

        // Centre the row of buildings symmetrically around center.x
        val totalRowWidth = (districtTotal - 1) * streetWidth
        val xOffset = districtIdx * streetWidth - totalRowWidth / 2f

        return Vector3(center.x + xOffset, floorY, center.z)
    }

    private fun spawnAllPendingStreets() {
        // Simplified street edge spawner
        for (edge in pendingEdges) {
            val fromP = nodePositions[edge.from]
            val toP = nodePositions[edge.to]
            if (fromP != null && toP != null) {
                // Midpoint
                val midX = (fromP.x + toP.x) / 2f
                val midY = center.y + 0.01f // slightly above ground
                val midZ = (fromP.z + toP.z) / 2f
                
                // Spawn street segment or simply a visual link
                val mesh = assetLoader("vis_edge.glb") 
                if (mesh != null) {
                    val dx = toP.x - fromP.x
                    val dz = toP.z - fromP.z
                    val xzDist = kotlin.math.sqrt(dx * dx + dz * dz)

                    // Skip zero-length edges (e.g. cross-floor TOWER connections at same X/Z)
                    if (xzDist < 0.001f) continue

                    val e = Entity.create()
                    e.setComponent(mesh)

                    e.setComponent(Scale(Vector3(0.01f, xzDist * 0.5f, 0.01f))) // Miniature street edge

                    // Simple Y-axis rotation logic for road connection
                    val angle = kotlin.math.atan2(dx.toDouble(), dz.toDouble()).toFloat()
                    val q = Quaternion(cos(angle / 2), 0f, sin(angle / 2), 0f)

                    // The edge needs to be rotated 90 deg on X to lay flat
                    val flatQ = Quaternion(0.707f, 0.707f, 0f, 0f)

                    e.setComponent(Transform(Pose(Vector3(midX, midY, midZ), q * flatQ)))
                    edgeEntities.add(e)
                }
            }
        }
    }

    fun clearAll() {
        nodeEntities.values.forEach { it.destroy() }
        nodeEntities.clear()
        edgeEntities.forEach { it.destroy() }
        edgeEntities.clear()
        nodePositions.clear()

        spawnQueue.clear()
        pendingEdges.clear()

        // Reset label slot counter so next graph starts fresh from slot 0
        buildingSlotCounter = 0
        districtIndexMap.clear()
        districtSizeMap.clear()

        // Clear signal for tooltip
        onNodeSpawned?.invoke(CityNode(-1, ""), Vector3(0f, 0f, 0f))

        state = EngineState.IDLE
        progress = 0f
    }

    fun pause() { if (state == EngineState.SETTLING) state = EngineState.PAUSED }
    
    fun resume() { if (state == EngineState.PAUSED) state = EngineState.SETTLING }
    
    fun reLayout() {
        currentGraph?.let {
            loadGraph(it, currentMode)
        }
    }
}
