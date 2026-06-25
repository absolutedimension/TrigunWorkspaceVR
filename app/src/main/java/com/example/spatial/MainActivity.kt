package com.example.spatial

import android.net.Uri
import android.os.Bundle
import android.view.InputDevice
import android.view.MotionEvent
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.ui.platform.ComposeView
// import androidx.compose.foundation.Canvas  // removed (mesh-based vignette)
// import androidx.compose.ui.graphics.BlendMode  // removed (mesh-based vignette)
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.meta.spatial.toolkit.AppSystemActivity
import com.meta.spatial.toolkit.Grabbable
import com.meta.spatial.toolkit.Hittable
import com.meta.spatial.toolkit.Mesh
import com.meta.spatial.toolkit.MeshCollision
import com.meta.spatial.toolkit.Panel
import com.meta.spatial.toolkit.PanelRegistration
import com.meta.spatial.toolkit.ScenePlane
import com.meta.spatial.toolkit.SupportsLocomotion
import com.meta.spatial.toolkit.UIPanelSettings
import com.meta.spatial.toolkit.UIPanelRenderOptions

import com.meta.spatial.toolkit.Transform
import com.meta.spatial.toolkit.ViewPanelRegistration
import com.meta.spatial.toolkit.Scale
import com.meta.spatial.toolkit.Visible
import com.meta.spatial.toolkit.Box as SpatialBox
import com.meta.spatial.toolkit.Material
import com.meta.spatial.toolkit.Named
import com.meta.spatial.toolkit.Animated
import com.meta.spatial.toolkit.Controller
import com.meta.spatial.core.Hand
import com.meta.spatial.core.Query
import com.meta.spatial.vr.VRFeature
import com.meta.spatial.vr.LocomotionControls
import com.meta.spatial.vr.LocomoteState
import com.meta.spatial.vr.VrInputSystemType
import com.meta.spatial.debugtools.HotReloadFeature
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.atan2
import com.meta.spatial.runtime.ReferenceSpace
import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Quaternion
import com.meta.spatial.core.SpatialFeature
import com.meta.spatial.core.Vector3
import com.meta.spatial.core.PerformanceLevel
import com.meta.spatial.runtime.RenderConfiguration
import com.meta.spatial.core.SpatialSDKExperimentalAPI
import com.meta.spatial.vr.LocomotionSystem
import android.media.MediaPlayer
import kotlin.OptIn

class MainActivity : AppSystemActivity(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    // Sphere-based comfort vignette entity (inverted sphere with radial alpha)
    private var lastViewOrigin: Vector3 = Vector3(0f, 0f, 0f)
    
    // Vignette state
    private var lastYaw: Float = 0f  // For vignette on rotation
    private var vignetteTimer: Int = 0 // Frames to keep vignette active
    
    private val mLifecycleRegistry = LifecycleRegistry(this)
    private val mViewModelStore = ViewModelStore()
    private val mSavedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = mLifecycleRegistry
    override val viewModelStore: ViewModelStore get() = mViewModelStore
    override val savedStateRegistry: SavedStateRegistry get() = mSavedStateRegistryController.savedStateRegistry

    // Shared state reactive across all panels
    private var selectedLayer by mutableStateOf<String?>(null)
    private var lastAction by mutableStateOf("App launched")
    private var rotationY by mutableStateOf(0f)
    private var headPosition by mutableStateOf(Triple(0f, 0f, 0f))
    private var liveTransform by mutableStateOf("Grab model to read...")
    private var isVRMode by mutableStateOf(true) // starts true: passthrough OFF at launch
    private var activeCourse by mutableStateOf<Subject?>(ALL_SUBJECTS.find { it.isActive })

    // Physics module state
    private var activePhysicsModule by mutableStateOf<PhysicsModule?>(null)
    private var currentPhysicsStep by mutableStateOf(0)
    private val physicsEntities = mutableMapOf<String, Entity>()
    
    // Interactive Physics Simulation State
    private var physicsV = 1.0f
    private var physicsB = 1.0f
    private var physicsQ = 1
    private var particleAnimationJob: kotlinx.coroutines.Job? = null


    private val layerEntities = mutableMapOf<String, Entity>()
    private val layers = listOf("cc5/abusha-256.glb")

    // Fixed spawn coordinates (positioned by setViewOrigin offset -1.5m behind user)
    private val ANATOMY_POS = Vector3(0f, 0.05f, -0.6f)    // Anatomy models (origin at feet)
    private val PHYSICS_POS = Vector3(0f, 1.1f, -0.7f)     // Physics models (origin at center, chest height)
    private val MENU_POS = Vector3(-0.9f, 1.0f, -0.4f)    // Left & 50% closer (1.1m away)
    private val DEBUG_POS = Vector3(1.0f, 1.6f, -0.5f)    // Right & closer (1.0m away)

    // Highlight constants
    private val HIGHLIGHT_SCALE = Vector3(1f, 1f, 1f)
    private val NORMAL_SCALE = Vector3(1f, 1f, 1f)
    private val HIGHLIGHT_POS = Vector3(0f, 0.05f, -0.9f) // Very close (0.6m away), center
    private val SIDE_POS = Vector3(1.4f, 0.05f, 0f)       // Pushed right and back

    // Telemetry proved Identity (w=1) is already upright!
    // We just need to spin it 180° on Y to face the user.
    private var currentSpawnRotation = Quaternion(0f, 0f, 1f, 0f)
    private var currentSpawnPos = Triple(ANATOMY_POS.x, ANATOMY_POS.y, ANATOMY_POS.z)

    private var menuEntity: Entity? = null
    private var debugEntity: Entity? = null
    private var environmentEntity: Entity? = null
    private var skyboxEntity: Entity? = null
    private var animatedSkyEntity: Entity? = null
    private val skyboxEntityMap = mutableMapOf<String, Entity>() // id → pre-loaded entity
    private var sunOrbitEntity: Entity? = null   // rainforest sun orbit
    private var activeSkyboxId = "rainforest"
    private var cloudEntity: Entity? = null
    private var abstractEntity: Entity? = null
    private var legendEntity: Entity? = null
    private var voiceEntity: Entity? = null
    private var audioSettingsEntity: Entity? = null
    // Sphere-based comfort vignette: single inverted sphere with radial alpha gradient
    private var vignetteEntity: Entity? = null
    private var toggleEntity: Entity? = null
    private var panelsVisible by mutableStateOf(false)
    private var hutEntity: Entity? = null
    private var gardenBaseEntity: Entity? = null  // default standing base (roof_small_garden)
    private var islandEntity: Entity? = null       // grasslands environment base (island_new)

    // Water animation state
    private val waterEntities = mutableListOf<Entity>()
    private var waterAnimationTimer = 0f
    
    // Ambient Life (Phase 2) & Audio Reactivity (Phase 3)
    private val glowOrbEntities = mutableListOf<Entity>()
    private val particleEntities = mutableListOf<Entity>()
    private var ambientTimer = 0f
    private var mediaPlayer: MediaPlayer? = null
    private val audioReactiveManager = AudioReactiveManager()
    
    // Audio Settings State
    private var audioPulseGain by mutableStateOf(2.5f)
    private var baseRotationSpeed by mutableStateOf(0.02f)
    private var audioSyncEnabled by mutableStateOf(true)
    private var isAudioPlaying by mutableStateOf(true)
    private var currentSong by mutableStateOf("begin-song.mp3")
    private val availableSongs = listOf("begin-song.mp3", "HYPNOTIC SWARM - Techno Sample Pack.mp3", "Shri Ram Ram Ram.mp3")
    private val treeParticleEntities = mutableListOf<Entity>()
    private var cylinderEntity: Entity? = null
    private var towerEntity: Entity? = null
    private var waveEntity: Entity? = null
    private var curveEntity: Entity? = null
    private var lightEntity: Entity? = null
    private var trappedCloudEntity: Entity? = null
    private val treeRayEntities = mutableListOf<Entity>()
    private val skyRayEntities  = mutableListOf<Entity>()
    
    // AI Voice Teacher Client
    private val voiceAgentClient by lazy {
        VoiceAgentClient(this)
    }

    // Current subject label displayed on the voice panel
    private var currentSubjectLabel by mutableStateOf("")

    // Visualisation Engines
    private val visClient = VisualisationClient()
    private var visDataIsConnected by mutableStateOf(false)
    private var visGoalsIsConnected by mutableStateOf(false)
    private var openClawChatIsConnected by mutableStateOf(false)
    private var visDataUrl by mutableStateOf("https://20.163.1.31:8443")
    private var visGoalsUrl by mutableStateOf("https://20.163.1.31:8443")
    private var openClawChatUrl by mutableStateOf("https://20.163.1.31:8443")
    
    private var visDataEngine: VisualisationEngine? by mutableStateOf(null)
    private var visGoalsEngine: ProceduralCityEngine? by mutableStateOf(null)
    
    // City Controls State
    private var cityHeightVariation by mutableStateOf(0.5f)
    private var citySeed by mutableStateOf(42)
    private var cityVariantMix by mutableStateOf(0.5f)
    private var cityLayoutMode by mutableStateOf(CityLayoutMode.STREET)
    private var showCityLights by mutableStateOf(true)
    private var showCityExtras by mutableStateOf(false)
    private var showCityBillboards by mutableStateOf(true)
    
    private var visDataState by mutableStateOf(EngineState.IDLE)
    private var visDataProgress by mutableStateOf(0f)
    private var visGoalsState by mutableStateOf(EngineState.IDLE)
    private var visGoalsProgress by mutableStateOf(0f)
    
    // Panel Entities
    private var visDataPanelEntity: Entity? = null
    private var visGoalsPanelEntity: Entity? = null
    private var openClawChatPanelEntity: Entity? = null
    
    private var visDataPosStr by mutableStateOf("Loading...")
    private var visGoalsPosStr by mutableStateOf("Loading...")
    private var openClawChatPosStr by mutableStateOf("Loading...")
    
    // Dynamic Lego Built Tooltip State
    private var currentLegoNode by mutableStateOf<CityNode?>(null)
    private var legoTooltipEntity: Entity? = null

    // ── Goal Tree (Apple Tree Visualiser) ─────────────────────────────────────
    private var goalTreeEngine: GoalTreeEngine? = null
    private var goalTreePanelEntity: Entity? = null
    private var selectedGoalTreeNode by mutableStateOf<CityNode?>(null)

    companion object {
        const val PANEL_MENU_ID = 111
        const val PANEL_DEBUG_ID = 222
        const val PANEL_LEGEND_ID = 333
        const val PANEL_VOICE_ID = 444
        const val PANEL_TOGGLE_ID = 666
        const val PANEL_AUDIO_SETTINGS_ID = 777
        const val PANEL_VIS_DATA_ID = 888
        const val PANEL_VIS_GOALS_ID = 999
        const val PANEL_OPENCLAW_CHAT_ID = 1000
        const val PANEL_LEGO_TOOLTIP_ID = 2000
        const val PANEL_GOAL_TREE_ID    = 3000
    }

    override fun registerFeatures(): List<SpatialFeature> {
        return listOf(
            VRFeature(this, LocomotionControls.LeftAndRight, true, VrInputSystemType.SIMPLE_CONTROLLER),
            HotReloadFeature(this)
        )
    }

    override fun renderConfiguration(): RenderConfiguration {
        return RenderConfiguration(0.85f) // Slightly reduced for smoother frame rates and less dizziness
    }

    override fun registerPanels(): List<PanelRegistration> {
        return listOf(
            ViewPanelRegistration(
                PANEL_MENU_ID,
                { _, context ->
                    androidx.compose.ui.platform.ComposeView(context).also { cv ->
                        cv.setViewTreeLifecycleOwner(this@MainActivity)
                        cv.setViewTreeViewModelStoreOwner(this@MainActivity)
                        cv.setViewTreeSavedStateRegistryOwner(this@MainActivity)
                        cv.setContent {
                            WristMenuPanel(
                                activeCourse = activeCourse,
                                selectedLayer = selectedLayer,
                                onSelectPart = { part ->
                                    if (part.glbLayer != null) {
                                        highlightLayer(part.glbLayer)
                                        lastAction = "Selected: ${part.label}"
                                    } else {
                                        lastAction = "Coming soon: ${part.label}"
                                    }
                                },
                                rotationY = rotationY,
                                onRotate = { deg ->
                                    rotationY = deg
                                    updateRotation(deg)
                                },
                                // Physics callbacks
                                physicsModule = activePhysicsModule,
                                currentPhysicsStep = currentPhysicsStep,
                                onPhysicsStepChange = { step ->
                                    currentPhysicsStep = step
                                    updatePhysicsStep(step)
                                },
                                onBackToMenu = {
                                    unloadPhysicsModule()
                                },
                                onPhysicsParamChange = { v, b, q ->
                                    physicsV = v
                                    physicsB = b
                                    physicsQ = q
                                    updatePhysicsVectors()
                                    pushContextToVoiceAgent()
                                }
                                )
                        }
                    }
                },
                settingsCreator = { _ ->
                    UIPanelSettings()
                },
                panelSetupWithRootView = { _, _, _ -> }
            ),
            ViewPanelRegistration(
                PANEL_DEBUG_ID,
                { _, context ->
                    androidx.compose.ui.platform.ComposeView(context).also { cv ->
                        cv.setViewTreeLifecycleOwner(this@MainActivity)
                        cv.setViewTreeViewModelStoreOwner(this@MainActivity)
                        cv.setViewTreeSavedStateRegistryOwner(this@MainActivity)
                        cv.setContent {
                            SubjectMenuPanel(
                                onSelectSubject = { subject ->
                                    if (subject.isActive) {
                                        activeCourse = subject
                                        currentSubjectLabel = "📚 ${subject.category} — ${subject.title.split("—").first().trim()}"
                                        
                                        // Reset specific states on subject change
                                        selectedLayer = null
                                        
                                        // Check if this is a physics course
                                        val phyModule = PHYSICS_MODULES[subject.id]
                                        if (phyModule != null) {
                                            loadPhysicsModule(phyModule)
                                        } else {
                                            // Non-physics course (e.g., Biology)
                                            unloadPhysicsModule()
                                            showAnatomyModels()
                                        }
                                        
                                        // Update Environment (Skybox)
                                        updateEnvironment(subject.skyboxUri)
                                        
                                        lastAction = "Opened: ${subject.title}"
                                    }
                                },
                                isVRMode = isVRMode,
                                onToggleVR = {
                                    isVRMode = !isVRMode
                                    scene.enablePassthrough(!isVRMode)
                                    // Show/hide environment when toggling VR mode
                                    val scaleTarget = if (isVRMode) Vector3(1f, 1f, 1f) else Vector3(0f, 0f, 0f)
                                    environmentEntity?.setComponent(com.meta.spatial.toolkit.Scale(scaleTarget))
                                    abstractEntity?.setComponent(com.meta.spatial.toolkit.Scale(scaleTarget))
                                    // Show only the active skybox, hide rest
                                    skyboxEntityMap.forEach { (id, ent) ->
                                        val s = if (isVRMode && id == activeSkyboxId) Vector3(1f,1f,1f) else Vector3(0f,0f,0f)
                                        ent.setComponent(com.meta.spatial.toolkit.Scale(s))
                                    }
                                    
                                    lastAction = if (isVRMode) "Entered Virtual Lab" else "Restored Passthrough"
                                    pushContextToVoiceAgent()
                                },
                                onUpdateSkybox = { uri ->
                                    updateEnvironment(uri)
                                }
                            )
                        }
                    }
                },
                settingsCreator = { _ -> UIPanelSettings() },
                panelSetupWithRootView = { _, _, _ -> }
            ),
            ViewPanelRegistration(
                PANEL_LEGEND_ID,
                { _, context ->
                    androidx.compose.ui.platform.ComposeView(context).also { cv ->
                        cv.setViewTreeLifecycleOwner(this@MainActivity)
                        cv.setViewTreeViewModelStoreOwner(this@MainActivity)
                        cv.setViewTreeSavedStateRegistryOwner(this@MainActivity)
                        cv.setContent {
                            PhysicsLegendPanel()
                        }
                    }
                },
                settingsCreator = { _ -> UIPanelSettings() },
                panelSetupWithRootView = { _, _, _ -> }
            ),
            ViewPanelRegistration(
                PANEL_VOICE_ID,
                { _, context ->
                    androidx.compose.ui.platform.ComposeView(context).also { cv ->
                        cv.setViewTreeLifecycleOwner(this@MainActivity)
                        cv.setViewTreeViewModelStoreOwner(this@MainActivity)
                        cv.setViewTreeSavedStateRegistryOwner(this@MainActivity)
                        cv.setContent {
                            VoiceAgentPanel(
                                voiceClient = voiceAgentClient,
                                currentSubjectLabel = currentSubjectLabel
                            )
                        }
                    }
                },
                settingsCreator = { _ -> UIPanelSettings() },
                panelSetupWithRootView = { _, _, _ -> }
            ),
            ViewPanelRegistration(
                PANEL_TOGGLE_ID,
                { _, context ->
                    androidx.compose.ui.platform.ComposeView(context).also { cv ->
                        cv.setViewTreeLifecycleOwner(this@MainActivity)
                        cv.setViewTreeViewModelStoreOwner(this@MainActivity)
                        cv.setViewTreeSavedStateRegistryOwner(this@MainActivity)
                        cv.setContent {
                            MenuTogglePanel(
                                panelsVisible = panelsVisible,
                                onTogglePanels = { togglePanels() }
                            )
                        }
                    }
                },
                settingsCreator = { _ ->
                    UIPanelSettings(
                        com.meta.spatial.toolkit.QuadShapeOptions(),
                        com.meta.spatial.toolkit.DpDisplayOptions(200f, 200f, 160),
                        com.meta.spatial.toolkit.UIPanelRenderOptions(),
                        com.meta.spatial.toolkit.PanelStyleOptions(),
                        com.meta.spatial.toolkit.PanelInputOptions()
                    )
                },
                panelSetupWithRootView = { _, _, _ -> }
            ),
            ViewPanelRegistration(
                PANEL_AUDIO_SETTINGS_ID,
                { _, context ->
                    androidx.compose.ui.platform.ComposeView(context).also { cv ->
                        cv.setViewTreeLifecycleOwner(this@MainActivity)
                        cv.setViewTreeViewModelStoreOwner(this@MainActivity)
                        cv.setViewTreeSavedStateRegistryOwner(this@MainActivity)
                        cv.setContent {
                            AudioSettingsPanel(
                                audioPulseGain = audioPulseGain,
                                baseRotationSpeed = baseRotationSpeed,
                                audioSyncEnabled = audioSyncEnabled,
                                isAudioPlaying = isAudioPlaying,
                                currentSong = currentSong,
                                availableSongs = availableSongs,
                                onGainChange = { audioPulseGain = it },
                                onSpeedChange = { baseRotationSpeed = it },
                                onSyncToggle = { audioSyncEnabled = it },
                                onPlayPauseToggle = { togglePlayPause(it) },
                                onSongSelect = { playSong(it) }
                            )
                        }
                    }
                },
                settingsCreator = { _ -> UIPanelSettings() },
                panelSetupWithRootView = { _, _, _ -> }
            ),
            ViewPanelRegistration(
                PANEL_VIS_DATA_ID,
                { _, context ->
                    androidx.compose.ui.platform.ComposeView(context).also { cv ->
                        cv.setViewTreeLifecycleOwner(this@MainActivity)
                        cv.setViewTreeViewModelStoreOwner(this@MainActivity)
                        cv.setViewTreeSavedStateRegistryOwner(this@MainActivity)
                        cv.setContent {
                            VisualiseMyDataPanel(
                                panelPosition = visDataPosStr,
                                engineState = visDataState,
                                engineProgress = visDataProgress,
                                nodeCount = visDataEngine?.nodeEntities?.size ?: 0,
                                edgeCount = visDataEngine?.edgeEntities?.size ?: 0,
                                openClawUrl = visDataUrl,
                                isConnected = visDataIsConnected,
                                onUrlChange = { visDataUrl = it; visClient.baseUrl = it },
                                onSpawnSample = { visDataEngine?.loadGraph(SAMPLE_DATA_GRAPH, VisMode.FORCE_DIRECTED) },
                                onSpawnQuery = { q, mode -> 
                                    CoroutineScope(Dispatchers.Main).launch {
                                        val g = visClient.queryKnowledgeGraph(q)
                                        if (g != null) visDataEngine?.loadGraph(g, mode)
                                    }
                                },
                                onPause = { visDataEngine?.pause() },
                                onResume = { visDataEngine?.resume() },
                                onReLayout = { visDataEngine?.reLayout() },
                                onClear = { visDataEngine?.clearAll() },
                                onPingOpenClaw = { 
                                    CoroutineScope(Dispatchers.Main).launch {
                                        visDataIsConnected = visClient.ping()
                                    }
                                }
                            )
                        }
                    }
                },
                settingsCreator = { _ -> 
                    UIPanelSettings(
                        com.meta.spatial.toolkit.QuadShapeOptions(),
                        com.meta.spatial.toolkit.DpDisplayOptions(
                            width = 600f,
                            height = 400f,
                            dpi = 160
                        )
                    )
                },
                panelSetupWithRootView = { _, _, _ -> }
            ),
            ViewPanelRegistration(
                PANEL_VIS_GOALS_ID,
                { _, context ->
                    androidx.compose.ui.platform.ComposeView(context).also { cv ->
                        cv.setViewTreeLifecycleOwner(this@MainActivity)
                        cv.setViewTreeViewModelStoreOwner(this@MainActivity)
                        cv.setViewTreeSavedStateRegistryOwner(this@MainActivity)
                        cv.setContent {
                            VisualiseMyGoalsPanel(
                                panelPosition = visGoalsPosStr,
                                engineState = visGoalsState,
                                engineProgress = visGoalsProgress,
                                nodeCount = visGoalsEngine?.nodeEntities?.size ?: 0,
                                edgeCount = visGoalsEngine?.edgeEntities?.size ?: 0,
                                openClawUrl = visGoalsUrl,
                                isConnected = visGoalsIsConnected,
                                
                                cityHeightVariation = cityHeightVariation,
                                onHeightVariationChange = { v -> 
                                    cityHeightVariation = v
                                    visGoalsEngine?.heightVariationFactor = v
                                },
                                citySeed = citySeed,
                                onSeedChange = { v -> 
                                    citySeed = v
                                    visGoalsEngine?.globalBuildingSeed = v
                                },
                                cityVariantMix = cityVariantMix,
                                onVariantMixChange = { v -> 
                                    cityVariantMix = v
                                    visGoalsEngine?.globalVariantMix = v
                                },
                                cityLayoutMode = cityLayoutMode,
                                onLayoutModeChange = { v -> 
                                    cityLayoutMode = v
                                },
                                showLights = showCityLights,
                                onShowLightsToggle = { v -> 
                                    showCityLights = v
                                    visGoalsEngine?.showLights = v
                                },
                                showExtras = showCityExtras,
                                onShowExtrasToggle = { v -> 
                                    showCityExtras = v
                                    visGoalsEngine?.showExtras = v
                                },
                                showBillboards = showCityBillboards,
                                onShowBillboardsToggle = { v -> 
                                    showCityBillboards = v
                                    visGoalsEngine?.showBillboards = v
                                },
                                
                                onUrlChange = { visGoalsUrl = it; visClient.baseUrl = it },
                                onSpawnSample = { visGoalsEngine?.loadGraph(SAMPLE_PROCEDURAL_CITY, cityLayoutMode) },
                                onSpawnXRB2B = {
                                    visGoalsEngine?.loadGraph(SAMPLE_XR_B2B_CITY, CityLayoutMode.TOWER)
                                    cityLayoutMode = CityLayoutMode.TOWER
                                },
                                onSpawnGoal = { q -> 
                                    CoroutineScope(Dispatchers.Main).launch {
                                        val g = visClient.planGoalAsCity(q)
                                        if (g != null) visGoalsEngine?.loadGraph(g, cityLayoutMode)
                                    }
                                },
                                onPause = { visGoalsEngine?.pause() },
                                onResume = { visGoalsEngine?.resume() },
                                onReLayout = { visGoalsEngine?.reLayout() },
                                onClear = { visGoalsEngine?.clearAll() },
                                onPingOpenClaw = { 
                                    CoroutineScope(Dispatchers.Main).launch {
                                        visGoalsIsConnected = visClient.ping()
                                    }
                                }
                            )
                        }
                    }
                },
                settingsCreator = { _ -> 
                    UIPanelSettings(
                        com.meta.spatial.toolkit.QuadShapeOptions(),
                        com.meta.spatial.toolkit.DpDisplayOptions(
                            width = 600f,
                            height = 400f,
                            dpi = 160
                        )
                    )
                },
                panelSetupWithRootView = { _, _, _ -> }
            ),
            ViewPanelRegistration(
                PANEL_OPENCLAW_CHAT_ID,
                { _, context ->
                    androidx.compose.ui.platform.ComposeView(context).also { cv ->
                        cv.setViewTreeLifecycleOwner(this@MainActivity)
                        cv.setViewTreeViewModelStoreOwner(this@MainActivity)
                        cv.setViewTreeSavedStateRegistryOwner(this@MainActivity)
                        cv.setContent {
                            OpenClawChatPanel(
                                panelPosition = openClawChatPosStr,
                                openClawUrl = openClawChatUrl,
                                isConnected = openClawChatIsConnected,
                                visClient = visClient,
                                onUrlChange = { openClawChatUrl = it },
                                onPingOpenClaw = {
                                    CoroutineScope(Dispatchers.Main).launch {
                                        openClawChatIsConnected = visClient.ping()
                                    }
                                }
                            )
                        }
                    }
                },
                settingsCreator = { _ -> 
                    UIPanelSettings(
                        com.meta.spatial.toolkit.QuadShapeOptions(),
                        com.meta.spatial.toolkit.DpDisplayOptions(
                            width = 600f,
                            height = 500f, // Slightly taller for chat
                            dpi = 160
                        )
                    )
                },
                panelSetupWithRootView = { _, _, _ -> }
            ),
            ViewPanelRegistration(
                PANEL_LEGO_TOOLTIP_ID,
                { _, context ->
                    androidx.compose.ui.platform.ComposeView(context).also { cv ->
                        cv.setViewTreeLifecycleOwner(this@MainActivity)
                        cv.setViewTreeViewModelStoreOwner(this@MainActivity)
                        cv.setViewTreeSavedStateRegistryOwner(this@MainActivity)
                        cv.setContent {
                            LegoTooltipPanel(
                                node = currentLegoNode
                            )
                        }
                    }
                },
                settingsCreator = { _ -> 
                    UIPanelSettings(
                        com.meta.spatial.toolkit.QuadShapeOptions(),
                        com.meta.spatial.toolkit.DpDisplayOptions(
                            width = 350f,
                            height = 180f,
                            dpi = 160
                        )
                    )
                },
                panelSetupWithRootView = { _, _, _ -> }
            ),
            // ── Goal Tree Panel ───────────────────────────────────────────────
            ViewPanelRegistration(
                PANEL_GOAL_TREE_ID,
                { _, context ->
                    androidx.compose.ui.platform.ComposeView(context).also { cv ->
                        cv.setViewTreeLifecycleOwner(this@MainActivity)
                        cv.setViewTreeViewModelStoreOwner(this@MainActivity)
                        cv.setViewTreeSavedStateRegistryOwner(this@MainActivity)
                        cv.setContent {
                            GoalTreePanel(
                                selectedGoal = selectedGoalTreeNode,
                                allGoals     = goalTreeEngine?.goalNodes?.values?.toList()
                                               ?: emptyList(),
                                onClose      = {
                                    goalTreePanelEntity?.setComponent(
                                        Scale(Vector3(0f, 0f, 0f))
                                    )
                                },
                                onGoalSelect = { node ->
                                    selectedGoalTreeNode = node
                                },
                                onLoadGoal   = { query ->
                                    CoroutineScope(Dispatchers.Main).launch {
                                        val g = visClient.planGoalAsCity(query)
                                        if (g != null) goalTreeEngine?.loadGraph(g)
                                    }
                                }
                            )
                        }
                    }
                },
                settingsCreator = { _ ->
                    UIPanelSettings(
                        com.meta.spatial.toolkit.QuadShapeOptions(),
                        com.meta.spatial.toolkit.DpDisplayOptions(
                            width  = 450f,
                            height = 620f,
                            dpi    = 160
                        )
                    )
                },
                panelSetupWithRootView = { _, _, _ -> }
            )
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        mSavedStateRegistryController.performRestore(savedInstanceState)
        super.onCreate(savedInstanceState)
        mLifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 1001)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1001 && grantResults.isNotEmpty() && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
             android.util.Log.i("MainActivity", "Microphone permission granted by user.")
             // Re-initialize any audio-reliant components if needed
        }
    }

    @OptIn(SpatialSDKExperimentalAPI::class)
    override fun onSceneTick() {
        super.onSceneTick()

        // --- COMFORT VIGNETTE (Tunnel Vision) ---
        val headPose2 = scene.getViewerPose()
        
        // Manual Yaw Tracking for backup comfort detection
        val currentYaw = atan2(
            2.0f * (headPose2.q.w * headPose2.q.y + headPose2.q.x * headPose2.q.z),
            1.0f - 2.0f * (headPose2.q.y * headPose2.q.y + headPose2.q.z * headPose2.q.z)
        )
        val yawDelta = kotlin.math.abs(currentYaw - lastYaw)
        lastYaw = currentYaw

        // --- SPHERE-BASED VIGNETTE (inverted sphere with radial alpha gradient) ---
        run {
            val headPose = scene.getViewerPose()
            val viewOrigin = scene.getViewOrigin()
            
            // Locomotion state check
            val loco = systemManager.tryFindSystem(LocomotionSystem::class)
            val state = loco?.locomoteState ?: LocomoteState.None
            val isMoving = state != LocomoteState.None
            val isRotating = yawDelta > 0.04f
            val distMoved = viewOrigin.minus(lastViewOrigin).length()
            lastViewOrigin = viewOrigin
            val hasTeleported = distMoved > 0.05f
            
            if (isMoving || isRotating || hasTeleported) {
                vignetteTimer = 30
            }
            
            val showVignette = vignetteTimer > 0
            if (showVignette && !isMoving && !isRotating) {
                vignetteTimer--
            }
            
            // Position the vignette ring in front of the user's eyes
            // The ring must be OFFSET forward past the VR near clip plane to be visible
            val flipY = Quaternion(0f, 1f, 0f, 0f) // 180° around Y axis
            vignetteEntity?.let { sphere ->
                if (showVignette) {
                    val correctedQ = headPose.q * flipY
                    // Offset 0.15m forward along the user's gaze direction
                    val fwd = headPose.q * Vector3(0f, 0f, 1f) // +Z is forward in Meta SDK
                    val vignettePos = Vector3(
                        headPose.t.x + fwd.x * 0.15f,
                        headPose.t.y + fwd.y * 0.15f,
                        headPose.t.z + fwd.z * 0.15f
                    )
                    sphere.setComponent(Transform(Pose(vignettePos, correctedQ)))
                    sphere.setComponent(com.meta.spatial.toolkit.Visible(true))
                } else {
                    sphere.setComponent(com.meta.spatial.toolkit.Visible(false))
                }
            }
            // Debug: log vignette state
            if (System.currentTimeMillis() % 2000 < 50) {
                android.util.Log.d("VIGNETTE", "show=$showVignette timer=$vignetteTimer moving=$isMoving rotating=$isRotating")
            }
        }

        // --- WATER ANIMATION ---
        if (waterEntities.isNotEmpty()) {
            waterAnimationTimer += 0.005f
            for (entity in waterEntities) {
                val mat = entity.tryGetComponent<Material>() ?: Material().also { 
                    it.shader = "pbr"
                    entity.setComponent(it)
                }
                mat.offsetU = waterAnimationTimer * 0.5f
                mat.offsetV = waterAnimationTimer * 0.3f
                entity.markComponentChanged<Material>()
            }
        }

        // --- AMBIENT LIFE & AUDIO REACTIVITY (Phase 3) ---
        val audioMidNorm = if (audioSyncEnabled) audioReactiveManager.audioMid else 0f
        val audioBassNorm = if (audioSyncEnabled) audioReactiveManager.audioBass else 0f
        val audioTrebleNorm = if (audioSyncEnabled) audioReactiveManager.audioTreble else 0f

        // --- ABSTRACT SPHERE ANIMATION (Phase 13) ---
        abstractEntity?.let { sphere ->
            // Relocated base closer to Infinite Perspective
            val spinAngle = ambientTimer * 0.08f
            val pulse = 3.0f + (audioBassNorm * audioPulseGain * 1.5f) // Scaled pulse for 3x base
            val rotQ = Quaternion(kotlin.math.cos(spinAngle.toDouble()).toFloat(), 0f, kotlin.math.sin(spinAngle.toDouble()).toFloat(), 0f)
            
            sphere.setComponent(Transform(Pose(Vector3(15f, 15f, 45f), rotQ)))
            sphere.setComponent(com.meta.spatial.toolkit.Scale(Vector3(pulse, pulse, pulse)))
        }

        // Base time increment + audio reactive speed boost from mid frequencies
        val speedBoost = audioMidNorm * baseRotationSpeed * 5.0f
        ambientTimer += baseRotationSpeed + speedBoost

        // --- CYLINDER & TRAPPED CLOUD (Phase 11 Final Polishing) ---
        cylinderEntity?.let { cylinder ->
            val slowAngle = ambientTimer * 0.002f 
            val slowRot = Quaternion(kotlin.math.cos(slowAngle).toFloat(), 0f, kotlin.math.sin(slowAngle).toFloat(), 0f)
            cylinder.setComponent(Transform(Pose(Vector3(15f, 25f, 75f), slowRot))) 
        }
        
        trappedCloudEntity?.let { cloud ->
            val spinAngle = ambientTimer * 0.1f 
            val bobOffset = sin(ambientTimer * 0.05f).toFloat() * 1.0f
            val rotQ = Quaternion(kotlin.math.cos(spinAngle).toFloat(), 0f, kotlin.math.sin(spinAngle).toFloat(), 0f)
            val pulse = 1.0f + (audioBassNorm * audioPulseGain * 0.4f)
            
            cloud.setComponent(Transform(Pose(Vector3(15f, 25f + bobOffset, 75f), rotQ)))
            cloud.setComponent(com.meta.spatial.toolkit.Scale(Vector3(pulse * 1.5f, pulse * 1.5f, pulse * 1.5f)))
        }
        
        // --- HIGH TOWER — landmark at (9.19, 0.13, 10.14), scale x20 ---
        towerEntity?.let { tower ->
            val slowAngle = ambientTimer * 0.001f
            val baseRot180 = Quaternion(0f, 0f, 1f, 0f)
            val spinRot = Quaternion(kotlin.math.cos(slowAngle).toFloat(), 0f, kotlin.math.sin(slowAngle).toFloat(), 0f)
            val finalRot = baseRot180 * spinRot
            tower.setComponent(Transform(Pose(Vector3(9.19f, 0.13f, 10.14f), finalRot)))
            tower.setComponent(com.meta.spatial.toolkit.Scale(Vector3(20f, 20f, 20f)))
        }
        
        waveEntity?.let { wave ->
            // Scaled pulse (additional 10% increase)
            val pulse = 1.0f + (audioMidNorm * audioPulseGain * 0.5f)
            wave.setComponent(Transform(Pose(Vector3(-30f, -1f, 45f), Quaternion(1f, 0f, 0f, 0f))))
            wave.setComponent(com.meta.spatial.toolkit.Scale(Vector3(pulse * 0.484f, pulse * 0.363f, pulse * 0.484f)))
        }
        
        curveEntity?.let { curve ->
            // Scaled pulse (additional 10% increase)
            val rotAngle = ambientTimer * 0.5f
            val pulse = 1.0f + (audioTrebleNorm * audioPulseGain * 0.3f)
            val rotQ = Quaternion(kotlin.math.cos(rotAngle).toFloat(), 0f, kotlin.math.sin(rotAngle).toFloat(), 0f)
            curve.setComponent(Transform(Pose(Vector3(-30f, 3f, 45f), rotQ)))
            curve.setComponent(com.meta.spatial.toolkit.Scale(Vector3(pulse * 0.363f, pulse * 0.363f, pulse * 0.363f)))
        }
        
        lightEntity?.let { light ->
            // Scaled pulse (additional 10% increase)
            val pulse = 1.0f + (audioBassNorm * audioPulseGain * 0.6f)
            light.setComponent(Transform(Pose(Vector3(-30f, 8f, 45f), Quaternion(1f, 0f, 0f, 0f))))
            light.setComponent(com.meta.spatial.toolkit.Scale(Vector3(pulse * 0.484f, pulse * 0.484f, pulse * 0.484f)))
        }

        // --- TREE RAYS (Phase 11 - Still Filtered) ---
        val treeBasePos = Vector3(-15f, 9f, -25f)
        for ((i, ray) in treeRayEntities.withIndex()) {
            val drift = sin(ambientTimer * 0.06f + i).toFloat() * 0.5f
            val px = treeBasePos.x + (i - 1.5f) * 2.5f + drift
            
            val xAngle = 30f * Math.PI.toFloat() / 180f
            val zAngle = (i - 1.5f) * 0.2f 
            
            val c1 = kotlin.math.cos(xAngle/2)
            val s1 = kotlin.math.sin(xAngle/2)
            val c3 = kotlin.math.cos(zAngle/2)
            val s3 = kotlin.math.sin(zAngle/2)
            val qw = (c1 * c3).toFloat()
            val qx = (s1 * c3).toFloat()
            val qy = (-s1 * s3).toFloat()
            val qz = (c1 * s3).toFloat()
            
            ray.setComponent(Transform(Pose(Vector3(px, treeBasePos.y, treeBasePos.z), Quaternion(qw, qx, qy, qz))))
            val rayPulse = 0.8f + (audioBassNorm * audioPulseGain * 0.3f)
            ray.setComponent(com.meta.spatial.toolkit.Scale(Vector3(rayPulse*1.5f, rayPulse*0.8f, rayPulse*1.5f)))
        }
        
        // SKY GOD RAYS — disabled until proper tapered cone GLB is created
        // skyRayEntities is empty so this loop is a no-op

        // Emissive Orbs: Revolve and pulse with bass
        val bassPulse = audioBassNorm * audioPulseGain
        for ((i, orb) in glowOrbEntities.withIndex()) {
            val baseScale = 3.0f + sin(ambientTimer * 0.5f + i).toFloat() * 0.2f
            val totalPulse = baseScale + bassPulse
            orb.setComponent(com.meta.spatial.toolkit.Scale(Vector3(totalPulse, totalPulse, totalPulse)))
            
            // Re-calculate position to rotate around user in the sky
            val angle = (i.toFloat() / 6f) * 2 * Math.PI + (ambientTimer * 0.05f)
            val r = 5.0f
            val h = 3.0f + sin(ambientTimer * 0.3f + i).toFloat() * 0.5f
            
            val headPose = scene.getViewerPose()
            val px = headPose.t.x + (r * Math.cos(angle)).toFloat()
            val pz = headPose.t.z + (r * Math.sin(angle)).toFloat()
            orb.setComponent(Transform(Pose(Vector3(px, h, pz), Quaternion(1f, 0f, 0f, 0f))))
        }
        
        // Particle drift: Revolve with audio reactivity
        for ((i, particle) in particleEntities.withIndex()) {
            // Revolving around user
            val baseAngle = (i.toFloat() / 35f) * 2 * Math.PI
            val currentAngle = baseAngle - (ambientTimer * 0.1f)
            val r = 3.0f + sin(i.toFloat()).toFloat() * 2.0f
            val h = 2.0f + ((i % 5).toFloat() * 0.8f) + sin(ambientTimer * 0.2f + i).toFloat() * 0.5f
            
            val headPose = scene.getViewerPose()
            val px = headPose.t.x + (r * Math.cos(currentAngle)).toFloat()
            val pz = headPose.t.z + (r * Math.sin(currentAngle)).toFloat()

            particle.setComponent(Transform(Pose(Vector3(px, h, pz), Quaternion(1f, 0f, 0f, 0f))))
            
            // Audio reactive scale for particles (pulse on mid/treble)
            val pScale = 3.0f + audioTrebleNorm * audioPulseGain
            particle.setComponent(com.meta.spatial.toolkit.Scale(Vector3(pScale, pScale, pScale)))
        }

        // --- GIANT TREE PARTICLES (Phase 6) ---
        for ((i, treeParticle) in treeParticleEntities.withIndex()) {
            val baseAngle = (i.toFloat() / 40f) * 2 * Math.PI
            val currentAngle = baseAngle + (ambientTimer * 0.15f) // rotating rapidly around the tree
            val r = 2.0f + (i % 5).toFloat() * 1.5f // spread out among the massive leaves
            val h = 6.0f + sin(ambientTimer * 0.2f + i).toFloat() * 2.0f + (i % 8).toFloat() * 0.8f 
            
            // Massive tree fixed at X=-15, Z=-25
            val px = -15.0f + (r * Math.cos(currentAngle)).toFloat()
            val pz = -25.0f + (r * Math.sin(currentAngle)).toFloat()

            treeParticle.setComponent(Transform(Pose(Vector3(px, h, pz), Quaternion(1f, 0f, 0f, 0f))))
            val ptScale = 4.0f + audioTrebleNorm * audioPulseGain * 1.8f
            treeParticle.setComponent(com.meta.spatial.toolkit.Scale(Vector3(ptScale, ptScale, ptScale)))
        }

        // --- VISUALISATION ENGINES ---
        visDataEngine?.tick()
        visDataEngine?.let {
            visDataState = it.state
            visDataProgress = it.progress
        }

        visGoalsEngine?.tick()
        visGoalsEngine?.let {
            visGoalsState = it.state
            visGoalsProgress = it.progress
        }

        // ── Goal Tree: apple hit detection ───────────────────────────────────
        // TODO: Wire up once the Meta Spatial SDK controller-hit API is confirmed.
        // Pattern will be:
        //   1. Query controller entities each tick
        //   2. On trigger-down, call goalTreeEngine?.handleHit(hitEntity)
        // For now goals are selectable from the GoalTreePanel list (tap a row).

        // Update Panel Positioning Strings for UI Tracking
        visDataPanelEntity?.let { entity ->
            if (entity.hasComponent<Transform>()) {
                val p = entity.getComponent<Transform>().transform.t
                visDataPosStr = "X:${fmt(p.x)} Y:${fmt(p.y)} Z:${fmt(p.z)}"
            }
        }
        visGoalsPanelEntity?.let { entity ->
            if (entity.hasComponent<Transform>()) {
                val p = entity.getComponent<Transform>().transform.t
                visGoalsPosStr = "X:${fmt(p.x)} Y:${fmt(p.y)} Z:${fmt(p.z)}"
            }
        }
        openClawChatPanelEntity?.let { entity ->
            if (entity.hasComponent<Transform>()) {
                val p = entity.getComponent<Transform>().transform.t
                openClawChatPosStr = "X:${fmt(p.x)} Y:${fmt(p.y)} Z:${fmt(p.z)}"
            }
        }

        // Periodic debug log
        if (System.currentTimeMillis() % 1000 < 50) {
            val loco = systemManager.tryFindSystem(LocomotionSystem::class)
            android.util.Log.d("VR_MOVE", "LocoState: ${loco?.locomoteState} Timer: $vignetteTimer Origin: ${scene.getViewOrigin()}")
        }

        val firstEntity = layerEntities.values.firstOrNull()
        if (firstEntity != null && firstEntity.hasComponent<Transform>()) {
            val q = firstEntity.getComponent<Transform>().transform.q
            liveTransform = "W:${fmt(q.w)} X:${fmt(q.x)}\nY:${fmt(q.y)} Z:${fmt(q.z)}"
        }
    }

    @OptIn(SpatialSDKExperimentalAPI::class)
    override fun onSceneReady() {
        super.onSceneReady()
        android.util.Log.e("ANTIGRAVITY_HINT", "onSceneReady triggered!")        // 6. Set STAGE for room-scale movement
        scene.setReferenceSpace(ReferenceSpace.LOCAL_FLOOR)
        scene.setViewOrigin(0.0f, 0.0f, -1.5f, 0.0f)

        android.util.Log.i("VR_LOG", "Scene ready with LOCAL_FLOOR ReferenceSpace")
        scene.enablePassthrough(false)
        
        // Explicitly enable the locomotion system — let it manage its own state
        systemManager.tryFindSystem(LocomotionSystem::class)?.apply {
            enableLocomotion(true)
            android.util.Log.i("VR_LOCO", "Locomotion enabled. Initial state: $locomoteState")
        }

        // Push the world origin 1.5m behind the user.
        scene.setViewOrigin(0.0f, 0.0f, -1.5f, 0.0f)

        // Body model pose: at fixed position, with upright pitch rotation
        val bodyPose = Pose(ANATOMY_POS, currentSpawnRotation)

        CoroutineScope(Dispatchers.Main).launch {

            // Base environment — infinite prospective model
            val envEntity = Entity.create()
            safeMesh("apk:///infinit_prospective.glb")?.let { envEntity.setComponent(it) }
            envEntity.setComponent(Transform(Pose(Vector3(0.0f, -1.5f, 0.0f), Quaternion(1f, 0f, 0f, 0f))))
            envEntity.setComponent(com.meta.spatial.toolkit.Scale(Vector3(1f, 1f, 1f)))
            envEntity.setComponent(Hittable(MeshCollision.LineTest))
            envEntity.setComponent(SupportsLocomotion())
            environmentEntity = envEntity

            // Pre-load ALL skyboxes as separate entities — show/hide with scale, no mesh swapping
            // Rainforest is the default environment shown on launch
            for (skybox in AVAILABLE_SKYBOXES) {
                val sEnt = Entity.create()
                safeMesh(skybox.uri)?.let { sEnt.setComponent(it) }
                sEnt.setComponent(Transform(Pose(Vector3(0f, -1.5f, 0f), Quaternion(1f, 0f, 0f, 0f))))
                val startScale = if (skybox.id == "rainforest") Vector3(1f, 1f, 1f) else Vector3(0f, 0f, 0f)
                sEnt.setComponent(com.meta.spatial.toolkit.Scale(startScale))
                if (skybox.id == "animated") sEnt.setComponent(Animated())
                skyboxEntityMap[skybox.id] = sEnt
            }
            skyboxEntity = skyboxEntityMap["rainforest"]

            // Rainforest sun orbit — visible on launch since rainforest is default
            // Sun orbit removed per user request

            // Cylinder Trap (Phase 11)
            val cylEnt = Entity.create()
            cylEnt.setComponent(Mesh(Uri.parse("apk:///cloud_trap_cylinder.glb")))
            cylEnt.setComponent(Transform(Pose(Vector3(15f, 25f, 75f), Quaternion(1f, 0f, 0f, 0f))))
            cylinderEntity = cylEnt
            
            val cloudEnt = Entity.create()
            cloudEnt.setComponent(Mesh(Uri.parse("apk:///rainbow_cloud.glb")))
            cloudEnt.setComponent(Transform(Pose(Vector3(15f, 25f, 75f), Quaternion(1f, 0f, 0f, 0f))))
            cloudEnt.setComponent(com.meta.spatial.toolkit.Scale(Vector3(1.5f, 1.5f, 1.5f)))
            trappedCloudEntity = cloudEnt

            // High Tower & Reactive Assets (Phase 12)
            val towerEnt = Entity.create()
            safeMesh("apk:///other/high_tower.glb")?.let { towerEnt.setComponent(it) }
            towerEnt.setComponent(Transform(Pose(Vector3(9.19f, 0.13f, 10.14f), Quaternion(1f, 0f, 0f, 0f))))
            towerEnt.setComponent(com.meta.spatial.toolkit.Scale(Vector3(20f, 20f, 20f)))
            towerEntity = towerEnt
            
            val waveEnt = Entity.create()
            safeMesh("apk:///other/particle_wave.glb")?.let { waveEnt.setComponent(it) }
            waveEnt.setComponent(Transform(Pose(Vector3(-30f, -1f, 45f), Quaternion(1f, 0f, 0f, 0f))))
            waveEnt.setComponent(com.meta.spatial.toolkit.Scale(Vector3(0.484f, 0.363f, 0.484f)))
            waveEntity = waveEnt
            
            val curveEnt = Entity.create()
            safeMesh("apk:///other/curve_gemert_nodes.glb")?.let { curveEnt.setComponent(it) }
            curveEnt.setComponent(Transform(Pose(Vector3(-30f, 3f, 45f), Quaternion(1f, 0f, 0f, 0f))))
            curveEnt.setComponent(com.meta.spatial.toolkit.Scale(Vector3(0.363f, 0.363f, 0.363f)))
            curveEntity = curveEnt
            
            val lightEnt = Entity.create()
            safeMesh("apk:///other/string_light.glb")?.let { lightEnt.setComponent(it) }
            lightEnt.setComponent(Transform(Pose(Vector3(-30f, 8f, 45f), Quaternion(1f, 0f, 0f, 0f))))
            lightEnt.setComponent(com.meta.spatial.toolkit.Scale(Vector3(0.484f, 0.484f, 0.484f)))
            lightEntity = lightEnt
            
            // Fake God Rays - Filtering through Giant Tree
            for (i in 0 until 4) {
                val ray = Entity.create()
                safeMesh("apk:///god_ray_beam.glb")?.let { ray.setComponent(it) }
                ray.setComponent(Transform(Pose(Vector3(0f, 0f, 0f), Quaternion(1f, 0f, 0f, 0f))))
                ray.setComponent(com.meta.spatial.toolkit.Scale(Vector3(1f, 1f, 1f)))
                treeRayEntities.add(ray)
            }
            
            // Sky God Rays — disabled: god_ray_beam.glb is opaque yellow, wrong for sky
            // TODO: create a proper tapered cone GLB with white/grey low-emission material

            // Procedural cloud removed as per user request


            // Garden, hut and separate island entities removed — island_new.glb is now
            // the permanent base loaded above as environmentEntity

            // NEW: Giant Floating Tree next to abstract perspective
            val treePos = Vector3(-15.0f, 6.0f, -25.0f) // High in air
            val treeEntity = Entity.create()
            safeMesh("apk:///tree.glb")?.let { treeEntity.setComponent(it) }
            treeEntity.setComponent(Transform(Pose(treePos, Quaternion(1f, 0f, 0f, 0f))))
            treeEntity.setComponent(com.meta.spatial.toolkit.Scale(Vector3(12f, 12f, 12f))) // Made HUGE
            // No locomotion on the floating tree
            
            lastAction = "Rooftop mesh queued"

            // Find water entities for animation
            CoroutineScope(Dispatchers.Main).launch {
                delay(1000) // Wait for GLB child entities to be spawned
                val waterNodes = setOf("Infinite Perspective.015", "Infinite Perspective.016")
                val found = com.meta.spatial.core.Query.where { has(Named.id) }.eval()
                    .filter { it.getComponent<Named>().name in waterNodes }
                waterEntities.clear()
                waterEntities.addAll(found.toList())
                if (waterEntities.isNotEmpty()) {
                    android.util.Log.i("WATER_ANIM", "Found ${waterEntities.size} water entities")
                }
            }

            // GPU Performance Optimization: Set to sustained high for stable framerates
            spatialContext.spatial.setPerformanceLevel(PerformanceLevel.SUSTAINED_HIGH)

            // Sphere-based comfort vignette: inverted sphere with physical hole for clear center
            val vEntity2 = Entity.create()
            safeMesh("apk:///vignette_sphere.glb")?.let { vEntity2.setComponent(it) }
            vEntity2.setComponent(Transform(Pose(Vector3(0f, -100f, 0f), Quaternion(1f, 0f, 0f, 0f))))
            vEntity2.setComponent(com.meta.spatial.toolkit.Scale(Vector3(0.30f, 0.30f, 0.30f))) // Tunnel vignette sphere around head
            vEntity2.setComponent(com.meta.spatial.toolkit.Visible(false))
            vignetteEntity = vEntity2

            // --- AMBIENT LIFE SPAWNING (Phase 3) ---
            // 35 Particle Motes
            for (i in 0 until 35) {
                val pEntity = Entity.create()
                safeMesh("apk:///particle_mote.glb")?.let { pEntity.setComponent(it) }
                pEntity.setComponent(Transform(Pose(Vector3(0f, 0f, 0f), Quaternion(1f, 0f, 0f, 0f))))
                pEntity.setComponent(com.meta.spatial.toolkit.Scale(Vector3(3f, 3f, 3f)))
                particleEntities.add(pEntity)
            }
            
            // 6 Glow Orbs
            for (i in 0 until 6) {
                val orbEntity = Entity.create()
                safeMesh("apk:///glow_orb.glb")?.let { orbEntity.setComponent(it) }
                orbEntity.setComponent(Transform(Pose(Vector3(0f, 0f, 0f), Quaternion(1f, 0f, 0f, 0f))))
                orbEntity.setComponent(com.meta.spatial.toolkit.Scale(Vector3(3f, 3f, 3f)))
                glowOrbEntities.add(orbEntity)
            }

            // Swarm of tree particles
            for (i in 0 until 40) {
                val pt = Entity.create()
                safeMesh("apk:///particle_mote.glb")?.let { pt.setComponent(it) }
                pt.setComponent(Transform(Pose(Vector3(0f, 0f, 0f), Quaternion(1f, 0f, 0f, 0f))))
                pt.setComponent(com.meta.spatial.toolkit.Scale(Vector3(4f, 4f, 4f)))
                treeParticleEntities.add(pt)
            }

            // --- AUDIO SETUP ---
            try {
                val afd = assets.openFd("audio/$currentSong")
                mediaPlayer = android.media.MediaPlayer().apply {
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    isLooping = true
                    prepare()
                    start()
                }
                afd.close()
                mediaPlayer?.let {
                    audioReactiveManager.attachToAudioSession(it.audioSessionId)
                }
            } catch (e: Exception) {
                android.util.Log.e("AudioReactive", "Failed to start music: \${e.message}")
            }

            // Wrist-style menu panel — left of center, starts HIDDEN
            val mEntity = Entity.create()
            mEntity.setComponent(Panel(PANEL_MENU_ID))
            mEntity.setComponent(Transform(Pose(MENU_POS, Quaternion(1f, 0f, 0f, 0f))))
            mEntity.setComponent(Grabbable())
            mEntity.setComponent(com.meta.spatial.toolkit.Scale(Vector3(0f, 0f, 0f)))
            menuEntity = mEntity

            // Debug HUD panel — right side, starts HIDDEN
            val dEntity = Entity.create()
            dEntity.setComponent(Panel(PANEL_DEBUG_ID))
            dEntity.setComponent(Transform(Pose(DEBUG_POS, Quaternion(1f, 0f, 0f, 0f))))
            dEntity.setComponent(Grabbable())
            dEntity.setComponent(com.meta.spatial.toolkit.Scale(Vector3(0f, 0f, 0f)))
            debugEntity = dEntity

            // Physics Legend panel — spawned instantly but scaled to 0 initially
            val lEntity = Entity.create()
            lEntity.setComponent(Panel(PANEL_LEGEND_ID))
            // Place it to the right of the physics model
            val legendPos = Vector3(PHYSICS_POS.x + 0.8f, PHYSICS_POS.y, PHYSICS_POS.z)
            lEntity.setComponent(Transform(Pose(legendPos, Quaternion(1f, 0f, 0f, 0f))))
            lEntity.setComponent(Grabbable())
            lEntity.setComponent(com.meta.spatial.toolkit.Scale(Vector3(0f, 0f, 0f)))
            legendEntity = lEntity

            // Voice Agent Panel — starts HIDDEN
            val voicePos = Vector3(1.0f, 1.0f, -0.4f)
            val vEntity = Entity.create()
            vEntity.setComponent(Panel(PANEL_VOICE_ID))
            vEntity.setComponent(Transform(Pose(voicePos, Quaternion(1f, 0f, 0f, 0f))))
            vEntity.setComponent(Grabbable())
            vEntity.setComponent(com.meta.spatial.toolkit.Scale(Vector3(0f, 0f, 0f)))
            voiceEntity = vEntity

            // Toggle Menu Button — always visible, positioned in front of user
            val tEntity = Entity.create()
            tEntity.setComponent(Panel(PANEL_TOGGLE_ID))
            tEntity.setComponent(Transform(Pose(Vector3(0f, 1.2f, -0.5f), Quaternion(1f, 0f, 0f, 0f))))
            tEntity.setComponent(Grabbable())
            toggleEntity = tEntity

            // Audio Settings Panel — physically under the main menu
            val audioSettingsPos = Vector3(MENU_POS.x, MENU_POS.y - 0.45f, MENU_POS.z)
            val audioEntity = Entity.create()
            audioEntity.setComponent(Panel(PANEL_AUDIO_SETTINGS_ID))
            audioEntity.setComponent(Transform(Pose(audioSettingsPos, Quaternion(1f, 0f, 0f, 0f))))
            audioEntity.setComponent(Grabbable())
            audioEntity.setComponent(com.meta.spatial.toolkit.Scale(Vector3(0f, 0f, 0f))) // Starts hidden
            audioSettingsEntity = audioEntity

            // Panel A — Visualise My Data
            val visDataEntity = Entity.create()
            visDataEntity.setComponent(Panel(PANEL_VIS_DATA_ID))
            // Start right in front of user a bit to the left so it's easily reachable, draggable to position
            visDataEntity.setComponent(Transform(Pose(Vector3(-0.6f, 1.3f, -0.6f), Quaternion(1f, 0f, 0f, 0f))))
            visDataEntity.setComponent(com.meta.spatial.toolkit.Scale(Vector3(1f, 1f, 1f))) // Normal UI scale
            visDataEntity.setComponent(Grabbable())
            visDataPanelEntity = visDataEntity

            // Panel B — Visualise My Goals
            val visGoalsEntity = Entity.create()
            visGoalsEntity.setComponent(Panel(PANEL_VIS_GOALS_ID))
            visGoalsEntity.setComponent(Transform(Pose(Vector3(0.6f, 1.3f, -0.6f), Quaternion(1f, 0f, 0f, 0f))))
            visGoalsEntity.setComponent(com.meta.spatial.toolkit.Scale(Vector3(1f, 1f, 1f)))
            visGoalsEntity.setComponent(Grabbable())
            visGoalsPanelEntity = visGoalsEntity

            // Panel C — OpenClaw Chat Terminal
            val openClawChatEntity = Entity.create()
            openClawChatEntity.setComponent(Panel(PANEL_OPENCLAW_CHAT_ID))
            // Center floating panel
            openClawChatEntity.setComponent(Transform(Pose(Vector3(0f, 1.1f, -0.7f), Quaternion(1f, 0f, 0f, 0f))))
            openClawChatEntity.setComponent(com.meta.spatial.toolkit.Scale(Vector3(1.2f, 1.2f, 1.2f))) // Slightly larger scale
            openClawChatEntity.setComponent(Grabbable())
            openClawChatPanelEntity = openClawChatEntity

            // Initialize Engines
            visDataEngine = VisualisationEngine(
                assetLoader = { path -> safeMesh(path) },
                center = Vector3(-4f, 2.5f, -2f), 
                spreadRadius = 3.5f
            )
            visGoalsEngine = ProceduralCityEngine(
                assetLoader = { path -> safeMesh(path) },
                center = Vector3(0f, -1.5f, -4f)
            )

            // --- Lego Builder Tooltip --- 
            // Single floating panel that teleports to each block as it snaps in
            val tooltipEntity = Entity.create()
            tooltipEntity.setComponent(Panel(PANEL_LEGO_TOOLTIP_ID))
            // Park far below the scene — hidden until a build starts
            tooltipEntity.setComponent(Transform(Pose(Vector3(0f, -200f, 0f), Quaternion(1f, 0f, 0f, 0f))))
            tooltipEntity.setComponent(Scale(Vector3(0f, 0f, 0f)))
            tooltipEntity.setComponent(Grabbable())
            tooltipEntity.setComponent(Named("lego_builder_tooltip"))
            legoTooltipEntity = tooltipEntity

            // Wire up the callback: each time a Lego block snaps into place,
            // teleport the tooltip and refresh its text content.
            visGoalsEngine?.onNodeSpawned = { node, pos ->
                CoroutineScope(Dispatchers.Main).launch {
                    if (node.id == -1) {
                        // Clear signal — hide the tooltip
                        currentLegoNode = null
                        legoTooltipEntity?.setComponent(Scale(Vector3(0f, 0f, 0f)))
                    } else {
                        currentLegoNode = node
                        // Float tooltip slightly to the right and above the block so it
                        // never overlaps the mesh, and rotates slightly toward the user.
                        val offsetX = pos.x + 1.0f
                        val offsetY = pos.y + 0.15f
                        val offsetZ = pos.z + 0.05f
                        // Rotate ~-20° around Y so the label faces the user standing in default position
                        val yAngle = -0.175f // -10 degrees in radians
                        val q = Quaternion(
                            kotlin.math.cos(yAngle / 2f),
                            0f,
                            kotlin.math.sin(yAngle / 2f),
                            0f
                        )
                        legoTooltipEntity?.setComponent(
                            Transform(Pose(Vector3(offsetX, offsetY, offsetZ), q))
                        )
                        legoTooltipEntity?.setComponent(Scale(Vector3(1f, 1f, 1f)))
                    }
                }
            }

            // ── Goal Tree Engine + Panel ──────────────────────────────────────
            // Placed to the right of the existing city visualiser so they
            // don't overlap. Tree origin matches GoalTreeEngine default.
            goalTreeEngine = GoalTreeEngine(
                assetLoader = { path -> safeMesh(path) },
                treeOrigin  = Vector3(2.5f, -1.5f, -4f)
            )
            goalTreeEngine?.onGoalSelected = { node ->
                selectedGoalTreeNode = node
                // Reveal the panel the first time an apple is clicked
                goalTreePanelEntity?.let { panel ->
                    val s = panel.tryGetComponent<Scale>()?.scale ?: Vector3(0f, 0f, 0f)
                    if (s.x == 0f) panel.setComponent(Scale(Vector3(1f, 1f, 1f)))
                }
                android.util.Log.d("GoalTree", "Selected goal: ${node.label}")
            }
            // Pre-load the sample city graph so the tree is populated on launch.
            // Swap with a live API call via onLoadGoal in the panel whenever ready.
            goalTreeEngine?.loadGraph(SAMPLE_PROCEDURAL_CITY)

            // Goal Tree Panel — starts visible, grabbable, to the right of Goals panel
            val gtPanelEnt = Entity.create()
            gtPanelEnt.setComponent(Panel(PANEL_GOAL_TREE_ID))
            gtPanelEnt.setComponent(
                Transform(Pose(Vector3(1.6f, 1.3f, -0.6f), Quaternion(1f, 0f, 0f, 0f)))
            )
            gtPanelEnt.setComponent(Scale(Vector3(1f, 1f, 1f)))
            gtPanelEnt.setComponent(Grabbable())
            goalTreePanelEntity = gtPanelEnt

        }
    }

    private fun togglePanels() {
        panelsVisible = !panelsVisible
        val targetScale = if (panelsVisible) Vector3(1f, 1f, 1f) else Vector3(0f, 0f, 0f)
        CoroutineScope(Dispatchers.Main).launch {
            menuEntity?.setComponent(com.meta.spatial.toolkit.Scale(targetScale))
            debugEntity?.setComponent(com.meta.spatial.toolkit.Scale(targetScale))
            voiceEntity?.setComponent(com.meta.spatial.toolkit.Scale(targetScale))
            audioSettingsEntity?.setComponent(com.meta.spatial.toolkit.Scale(targetScale))
            lastAction = if (panelsVisible) "Panels opened" else "Panels closed"
        }
    }

    private fun togglePlayPause(play: Boolean) {
        isAudioPlaying = play
        if (play) {
            mediaPlayer?.start()
        } else {
            mediaPlayer?.pause()
        }
    }

    private fun playSong(song: String) {
        currentSong = song
        isAudioPlaying = true
        CoroutineScope(Dispatchers.Main).launch {
            try {
                mediaPlayer?.stop()
                mediaPlayer?.release()
                audioReactiveManager.release()
                
                val afd = assets.openFd("audio/$song")
                val mp = android.media.MediaPlayer()
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                mp.isLooping = true
                mp.prepare()
                mp.start()
                afd.close()
                mediaPlayer = mp
                audioReactiveManager.attachToAudioSession(mp.audioSessionId)
            } catch (e: Exception) {
                android.util.Log.e("AudioReactive", "Failed to switch song: \${e.message}")
            }
        }
    }

    private fun highlightLayer(targetLayer: String) {
        selectedLayer = targetLayer
        CoroutineScope(Dispatchers.Main).launch {
            for ((layerName, entity) in layerEntities) {
                if (layerName == targetLayer) {
                    // Selected: Scale 5x, Move to Center Stage, Rotate upright
                    val currentTransform = entity.getComponent<Transform>()
                    entity.setComponent(Transform(Pose(HIGHLIGHT_POS, currentTransform.transform.q)))
                    entity.setComponent(com.meta.spatial.toolkit.Scale(HIGHLIGHT_SCALE))
                } else {
                    // Unselected: Scale to Normal, Move to Side
                    val currentTransform = entity.getComponent<Transform>()
                    entity.setComponent(Transform(Pose(SIDE_POS, currentTransform.transform.q)))
                    entity.setComponent(com.meta.spatial.toolkit.Scale(NORMAL_SCALE))
                }
            }
            lastAction = "Highlighted & Scaled: $targetLayer"
            pushContextToVoiceAgent()
        }
    }

    private fun updateRotation(deg: Float) {
        val rad = Math.toRadians(deg.toDouble()).toFloat()
        val s = sin(rad / 2f)
        val c = cos(rad / 2f)
        val rotationQ = Quaternion(c, 0f, s, 0f) // (w, x, y, z)
        
        // Combine with the base 0.7071 pitch (X-axis rotation)
        // Original spawnRotation is Quaternion(0.7071f, 0f, 0f, 0.7071f) -> w=0.7071, x=0, y=0, z=0.7071? 
        val finalQ = rotationQ * currentSpawnRotation

        CoroutineScope(Dispatchers.Main).launch {
            for (entity in layerEntities.values) {
                val currentTransform = entity.getComponent<Transform>()
                entity.setComponent(Transform(Pose(currentTransform.transform.t, finalQ)))
            }
            lastAction = "Rotated to ${deg.toInt()}°"
        }
    }

    private fun recenterLab() {
        // At runtime, tracking is reliable, so getViewerPose() works
        val headPose = scene.getViewerPose()
        val forward = headPose.q * Vector3(0f, 0f, 1f) // +Z is forward in Meta SDK
        val right = headPose.q * Vector3(1f, 0f, 0f)

        // Place models 0.9m in front, 0.8m below head (closer to floor)
        val sx = headPose.t.x + forward.x * 0.9f
        val sy = headPose.t.y - 0.8f
        val sz = headPose.t.z + forward.z * 0.9f
        currentSpawnPos = Triple(sx, sy, sz)

        // Face toward user using lookRotationAroundY
        val dirToUser = Vector3(headPose.t.x - sx, 0f, headPose.t.z - sz)
        val panelYawQ = Quaternion.lookRotationAroundY(dirToUser)
        currentSpawnRotation = Quaternion(0f, 0f, 1f, 0f) // 180° Y rotation to face user
        rotationY = 0f

        CoroutineScope(Dispatchers.Main).launch {
            for ((layerName, entity) in layerEntities) {
                entity.setComponent(Transform(Pose(
                    Vector3(sx, sy, sz),
                    currentSpawnRotation
                )))
            }

            // Menu: Left & 1.1m in front
            menuEntity?.setComponent(Transform(Pose(
                Vector3(
                    headPose.t.x + forward.x * 1.1f - right.x * 0.9f,
                    headPose.t.y - 0.2f,
                    headPose.t.z + forward.z * 1.1f - right.z * 0.9f
                ),
                panelYawQ
            )))

            // Audio Settings: Below Menu
            audioSettingsEntity?.setComponent(Transform(Pose(
                Vector3(
                    headPose.t.x + forward.x * 1.1f - right.x * 0.9f,
                    headPose.t.y - 0.65f, // 0.45m below Menu
                    headPose.t.z + forward.z * 1.1f - right.z * 0.9f
                ),
                panelYawQ
            )))

            // Debug HUD: Right & 1.0m in front
            debugEntity?.setComponent(Transform(Pose(
                Vector3(
                    headPose.t.x + forward.x * 1.0f + right.x * 1.0f,
                    headPose.t.y + 0.2f,
                    headPose.t.z + forward.z * 1.0f + right.z * 1.0f
                ),
                panelYawQ
            )))

            // Legend Panel: Keep relative to new spawn pos
            legendEntity?.setComponent(Transform(Pose(
                Vector3(sx + 0.8f, PHYSICS_POS.y, sz),
                currentSpawnRotation
            )))

            lastAction = "Lab recentered"
        }
    }

    private fun alignToWall() {
        CoroutineScope(Dispatchers.Main).launch {
            val wallEntities = com.meta.spatial.core.Query.where { has(ScenePlane.id) }.eval().filter { 
                it.getComponent<ScenePlane>().type.lowercase().contains("wall")
            }

            if (wallEntities.count() == 0) {
                lastAction = "No wall detected in room setup!"
                return@launch
            }

            // Pick the first detected wall for now
            val firstWall = wallEntities.first()
            val wallPlane = firstWall.getComponent<ScenePlane>()
            val wallTransform = firstWall.getComponent<Transform>()
            
            // Move all layers to be in front of the wall
            // The wall's transform pose.t is the center of the plane
            val targetPos = wallTransform.transform.t + (wallTransform.transform.q * Vector3(0f, 0f, 0.1f)) // 10cm offset from wall

            for (entity in layerEntities.values) {
                entity.setComponent(Transform(Pose(targetPos, wallTransform.transform.q * currentSpawnRotation)))
            }
            lastAction = "Aligned to wall: ${wallPlane.name}"
        }
    }

    private fun fmt(f: Float) = "%.2f".format(f)

    // ── Physics Module Management ──

    private fun loadPhysicsModule(module: PhysicsModule) {
        // Hide anatomy models
        hideAnatomyModels()
        // Unload any previous physics module
        clearPhysicsEntities()

        activePhysicsModule = module
        currentPhysicsStep = 0

        CoroutineScope(Dispatchers.Main).launch {
            val phyPose = Pose(PHYSICS_POS, Quaternion(1f, 0f, 0f, 0f))
            var loadedCount = 0
            for (asset in module.allAssets) {
                val entity = Entity.create()
                safeMesh("apk:///$asset")?.let { entity.setComponent(it) }
                entity.setComponent(Transform(phyPose))
                entity.setComponent(com.meta.spatial.toolkit.Grabbable(type = com.meta.spatial.toolkit.GrabbableType.PIVOT_Y))
                // Start hidden — step navigation controls visibility
                entity.setComponent(com.meta.spatial.toolkit.Scale(Vector3(0f, 0f, 0f)))
                physicsEntities[asset] = entity
                loadedCount++
            }
            // Show Legend Panel
            legendEntity?.setComponent(com.meta.spatial.toolkit.Scale(Vector3(1f, 1f, 1f)))
            
            // Show assets for step 0
            updatePhysicsStep(0)
            lastAction = "Loaded ${module.name} ($loadedCount/${module.allAssets.size} assets)"
            pushContextToVoiceAgent()
        }
    }

    private fun unloadPhysicsModule() {
        clearPhysicsEntities()
        activePhysicsModule = null
        currentPhysicsStep = 0
        voiceAgentClient.disconnect()
        // Hide Legend Panel
        legendEntity?.setComponent(com.meta.spatial.toolkit.Scale(Vector3(0f, 0f, 0f)))
        // Restore anatomy view
        showAnatomyModels()
        // Go back to Biology default
        activeCourse = ALL_SUBJECTS.find { it.isActive && it.category == "Biology" }
        lastAction = "Returned to menu"
    }

    private fun clearPhysicsEntities() {
        for (entity in physicsEntities.values) {
            entity.setComponent(com.meta.spatial.toolkit.Scale(Vector3(0f, 0f, 0f)))
        }
        physicsEntities.clear()
    }

    private fun updatePhysicsStep(step: Int) {
        val module = activePhysicsModule ?: return
        if (step < 0 || step >= module.steps.size) return

        val visibleAssets = module.steps[step].visibleAssets

        CoroutineScope(Dispatchers.Main).launch {
            for ((asset, entity) in physicsEntities) {
                // Determine visibility scale first
                val baseScale = if (asset in visibleAssets) {
                    if (asset == "teaching_avatar.glb") Vector3(0.9f, 0.9f, 0.9f) else Vector3(1f, 1f, 1f)
                } else {
                    Vector3(0f, 0f, 0f)
                }
                
                // Determine position
                val targetPose = com.meta.spatial.core.Pose(PHYSICS_POS, com.meta.spatial.core.Quaternion(0f, 0f, 0f, 1f))

                // If it's the interactive lab mode, scale based on parameters (done in updatePhysicsVectors later)
                // but for now, just set the base bounds and transforms cleanly here.
                entity.setComponent(com.meta.spatial.toolkit.Scale(baseScale))
                entity.setComponent(com.meta.spatial.toolkit.Transform(targetPose))
            }
            
            // Start or stop simulation loop based on step
            if (module.id == "phy_1" && step == module.steps.size - 1) {
                updatePhysicsVectors()
                startParticleAnimation()
            } else {
                particleAnimationJob?.cancel()
                // Reset particle to origin if not in sim
                physicsEntities["phy01_particle.glb"]?.setComponent(Transform(Pose(PHYSICS_POS, Quaternion(0f, 0f, 0f, 1f))))
            }
            
            lastAction = "Step ${step + 1}: ${module.steps[step].title}"
            pushContextToVoiceAgent()
        }
    }

    private fun updatePhysicsVectors() {
        CoroutineScope(Dispatchers.Main).launch {
            val entityV = physicsEntities["phy01_arrow_v.glb"]
            val entityB = physicsEntities["phy01_arrow_b.glb"]
            val entityBGrid = physicsEntities["phy01_bfield.glb"]
            val entityF = physicsEntities["phy01_arrow_f.glb"]

            // Scale Velocity (+X direction)
            entityV?.setComponent(com.meta.spatial.toolkit.Scale(Vector3(physicsV, 1f, 1f)))

            // Scale B-Field (+Y direction) for both the single arrow and the 5x5 grid
            entityB?.setComponent(com.meta.spatial.toolkit.Scale(Vector3(1f, physicsB, 1f)))
            entityBGrid?.setComponent(com.meta.spatial.toolkit.Scale(Vector3(1f, physicsB, 1f)))

            // Scale Force (+Z direction)
            val forceMag = physicsV * physicsB
            entityF?.setComponent(com.meta.spatial.toolkit.Scale(Vector3(1f, 1f, forceMag)))
            
            // Flip Force arrow if charge is negative (180deg around Y axis)
            if (entityF != null && entityF.hasComponent<Transform>()) {
                val baseQ = Quaternion(0f, 0f, 0f, 1f)
                val flippedQ = Quaternion(0f, 1f, 0f, 0f) // 180 on Y
                val targetQ = if (physicsQ < 0) flippedQ else baseQ
                entityF.setComponent(Transform(Pose(PHYSICS_POS, targetQ)))
            }
        }
    }

    private fun startParticleAnimation() {
        particleAnimationJob?.cancel()
        particleAnimationJob = CoroutineScope(Dispatchers.Main).launch {
            val particle = physicsEntities["phy01_particle.glb"] ?: return@launch
            var t = 0f
            while (true) {
                // Radius r = m * v / (q * B). Arbitrary mass=0.5
                val r = 0.5f * physicsV / physicsB
                val omega = (physicsQ * physicsB) / 0.5f 
                
                // Particle paths in X-Z plane (since v is X, B is Y, Force is Z)
                val x = r * kotlin.math.sin(omega * t)
                val z = r * (1f - kotlin.math.cos(omega * t))
                val y = 0f 
                
                val pos = Vector3(
                    PHYSICS_POS.x + x,
                    PHYSICS_POS.y + y,
                    PHYSICS_POS.z + z
                )
                
                particle.setComponent(Transform(Pose(pos, Quaternion(0f, 0f, 0f, 1f))))
                
                t += 0.016f // ~60fps step
                delay(16)
            }
        }
    }



    private fun updateEnvironment(skyboxUri: String?) {
        val uri = skyboxUri ?: return
        // Find which skybox id matches this uri
        val newId = AVAILABLE_SKYBOXES.find { it.uri == uri }?.id ?: return
        CoroutineScope(Dispatchers.Main).launch {
            // Hide the currently active skybox
            skyboxEntityMap[activeSkyboxId]?.setComponent(com.meta.spatial.toolkit.Scale(Vector3(0f, 0f, 0f)))
            // Show the new one — no mesh swapping, entity was pre-loaded at startup
            skyboxEntityMap[newId]?.setComponent(com.meta.spatial.toolkit.Scale(Vector3(1f, 1f, 1f)))
            activeSkyboxId = newId
            skyboxEntity = skyboxEntityMap[newId]
            lastAction = "Env: $newId"

            // Show sun orbit only for rainforest skybox
            if (newId == "rainforest") {
                sunOrbitEntity?.setComponent(com.meta.spatial.toolkit.Scale(Vector3(1f, 1f, 1f)))
            } else {
                sunOrbitEntity?.setComponent(com.meta.spatial.toolkit.Scale(Vector3(0f, 0f, 0f)))
            }

            // Base model (island_new.glb) is always visible — no swap needed
        }
    }

    private fun hideAnatomyModels() {
        CoroutineScope(Dispatchers.Main).launch {
            for (entity in layerEntities.values) {
                entity.setComponent(com.meta.spatial.toolkit.Scale(Vector3(0f, 0f, 0f)))
            }
        }
    }

    private fun showAnatomyModels() {
        CoroutineScope(Dispatchers.Main).launch {
            for (entity in layerEntities.values) {
                entity.setComponent(com.meta.spatial.toolkit.Scale(NORMAL_SCALE))
            }
        }
    }

    private fun pushContextToVoiceAgent() {
        val course = activeCourse ?: return
        
        val contextBuilder = StringBuilder()
        contextBuilder.append("Environment: ${if (isVRMode) "Fully Immersive VR Simulation" else "Mixed Reality Passthrough"}. ")
        contextBuilder.append("Activity: ${course.title}. ")
        
        when (course.category) {
            "Biology" -> {
                if (!selectedLayer.isNullOrEmpty()) {
                    val partLabel = ALL_BODY_PARTS.find { it.glbLayer == selectedLayer }?.label ?: selectedLayer
                    contextBuilder.append("Student is currently holding and inspecting: the $partLabel. Focus your explanation on this specific anatomical structure.")
                } else {
                    contextBuilder.append("Student is viewing the full 3D human body model. They have not selected a specific organ yet.")
                }
            }
            "Physics" -> {
                val module = activePhysicsModule
                if (module != null) {
                    val stepIndex = currentPhysicsStep
                    if (stepIndex in module.steps.indices) {
                        val step = module.steps[stepIndex]
                        contextBuilder.append("Current lesson step: '${step.title}'. Objective: '${step.caption}'. Formula displayed: '${step.formula}'. ")
                        
                        // If it's the interactive lab step
                        if (module.id == "phy_1" && stepIndex == module.steps.size - 1) {
                            contextBuilder.append("Student is using sliders. Current live values: ")
                            contextBuilder.append("Particle Velocity (v) = $physicsV m/s, ")
                            contextBuilder.append("Magnetic Field (B) = $physicsB Tesla, ")
                            contextBuilder.append("Particle Charge (q) = ${if (physicsQ > 0) "Positive (+1)" else "Negative (-1)"}. ")
                            val force = physicsV * physicsB * physicsQ
                            contextBuilder.append("Resulting simulated force is ${force} N. Explain what happens to the particle trail based on these exact values.")
                        }
                    }
                }
            }
        }
        
        voiceAgentClient.updateContext(course.category, contextBuilder.toString())
    }

    override fun onStart() { super.onStart(); mLifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START) }
    override fun onResume() { super.onResume(); mLifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME) }
    override fun onPause() { super.onPause(); mLifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE) }
    override fun onStop() { super.onStop(); mLifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP) }
    override fun onDestroy() { 
        audioReactiveManager.release()
        mediaPlayer?.release()
        super.onDestroy() 
        mLifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        mViewModelStore.clear()
        voiceAgentClient.disconnect() 
    }
    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); mSavedStateRegistryController.performSave(outState) }

    /**
     * Safely load a mesh component only if the asset exists.
     * Prevents 'Native Assert' fatal crashes from Meta Spatial SDK.
     */
    private fun safeMesh(path: String): Mesh? {
        val assetPath = path.removePrefix("apk:///")
        return try {
            assets.open(assetPath).close()
            Mesh(Uri.parse(path))
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "Missing GLB asset: $path - Skipping to prevent crash")
            null
        }
    }
}
