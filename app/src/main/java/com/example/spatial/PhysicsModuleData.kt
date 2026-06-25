package com.example.spatial

/**
 * Step-by-step data for each physics module.
 * Each step controls which GLB assets are visible and what text is displayed.
 */
data class PhysicsStep(
    val title: String,
    val formula: String,
    val caption: String,
    val visibleAssets: List<String> // GLB filenames to show during this step
)

data class PhysicsModule(
    val id: String,
    val name: String,
    val allAssets: List<String>,  // Every GLB this module uses
    val steps: List<PhysicsStep>
)

/**
 * Module 1: Lorentz Force — F = q(v × B)
 * Assets: particle + helix, B field grid, velocity/B-field/force arrows, RHR hand
 */
val LORENTZ_MODULE = PhysicsModule(
    id = "phy_1",
    name = "Lorentz Force",
    allAssets = listOf(
        "phy01_particle.glb",
        "phy01_bfield.glb",
        "phy01_arrow_v.glb",
        "phy01_arrow_b.glb",
        "phy01_arrow_f.glb",
        "phy01_rhr_hand.glb"
    ),
    steps = listOf(
        PhysicsStep(
            title = "Charged Particle in Magnetic Field",
            formula = "F = q(v × B)",
            caption = "A positive charge moves through a uniform magnetic field B pointing upward.",
            visibleAssets = listOf("phy01_particle.glb", "phy01_bfield.glb")
        ),
        PhysicsStep(
            title = "Velocity & Magnetic Field Vectors",
            formula = "F = q(v × B)",
            caption = "The velocity v (green) is perpendicular to the field B (blue). Their cross product determines the force.",
            visibleAssets = listOf("phy01_particle.glb", "phy01_bfield.glb", "phy01_arrow_v.glb", "phy01_arrow_b.glb")
        ),
        PhysicsStep(
            title = "The Lorentz Force",
            formula = "F = q(v × B)  →  F ⊥ v, F ⊥ B",
            caption = "The force F (red) is always perpendicular to BOTH v and B. This causes circular motion!",
            visibleAssets = listOf("phy01_particle.glb", "phy01_bfield.glb", "phy01_arrow_v.glb", "phy01_arrow_b.glb", "phy01_arrow_f.glb")
        ),
        PhysicsStep(
            title = "Right Hand Rule",
            formula = "Point fingers along v, curl toward B → thumb = F",
            caption = "Index finger → velocity direction. Curl fingers → B field direction. Thumb → force direction!",
            visibleAssets = listOf("phy01_particle.glb", "phy01_arrow_v.glb", "phy01_arrow_b.glb", "phy01_arrow_f.glb", "phy01_rhr_hand.glb")
        ),
        PhysicsStep(
            title = "Interactive Lab Mode",
            formula = "F = q(v × B)",
            caption = "Drag the sliders below to dynamically change the velocity, magnetic field, and particle charge. Watch the vectors scale in real-time!",
            // Show particle, field grid, the 3 vectors, and the teacher avatar. Hide hand.
            visibleAssets = listOf("phy01_particle.glb", "phy01_bfield.glb", "phy01_arrow_v.glb", "phy01_arrow_b.glb", "phy01_arrow_f.glb")
        )
    )
)

/**
 * Module 2: EM Wave — direction = E × B
 */
val EM_WAVE_MODULE = PhysicsModule(
    id = "phy_2",
    name = "EM Wave Propagation",
    allAssets = listOf(
        "phy02_ewave.glb",
        "phy02_bwave.glb",
        "phy02_arrow_k.glb"
    ),
    steps = listOf(
        PhysicsStep(
            title = "Electric Field Oscillation",
            formula = "E(x,t) = E₀ sin(kx − ωt)",
            caption = "The electric field E oscillates in one plane as the wave travels forward.",
            visibleAssets = listOf("phy02_ewave.glb")
        ),
        PhysicsStep(
            title = "Magnetic Field — 90° Offset",
            formula = "B ⊥ E  (always)",
            caption = "The magnetic field B oscillates perpendicular to E, creating a self-sustaining wave.",
            visibleAssets = listOf("phy02_ewave.glb", "phy02_bwave.glb")
        ),
        PhysicsStep(
            title = "Propagation Direction = E × B",
            formula = "k = E × B",
            caption = "The wave travels in the direction given by the cross product E × B. All three are mutually perpendicular!",
            visibleAssets = listOf("phy02_ewave.glb", "phy02_bwave.glb", "phy02_arrow_k.glb")
        )
    )
)

/**
 * Module 3: Torque & Angular Momentum — τ = r × F
 */
val TORQUE_MODULE = PhysicsModule(
    id = "phy_3",
    name = "Torque & Angular Momentum",
    allAssets = listOf(
        "phy03_rod.glb",
        "phy03_arrow_r.glb",
        "phy03_arrow_f.glb",
        "phy03_arrow_tau.glb"
    ),
    steps = listOf(
        PhysicsStep(
            title = "Rigid Rod with Applied Force",
            formula = "τ = r × F",
            caption = "A rod is pinned at one end. A force F is applied at the other end.",
            visibleAssets = listOf("phy03_rod.glb", "phy03_arrow_f.glb")
        ),
        PhysicsStep(
            title = "The Moment Arm",
            formula = "|τ| = |r| × |F| × sin θ",
            caption = "The moment arm r (gold) extends from the pivot to the point where force is applied.",
            visibleAssets = listOf("phy03_rod.glb", "phy03_arrow_r.glb", "phy03_arrow_f.glb")
        ),
        PhysicsStep(
            title = "Torque = Cross Product",
            formula = "τ = r × F  →  τ ⊥ plane(r, F)",
            caption = "Torque τ (teal) points OUT of the plane formed by r and F — same right hand rule!",
            visibleAssets = listOf("phy03_rod.glb", "phy03_arrow_r.glb", "phy03_arrow_f.glb", "phy03_arrow_tau.glb")
        )
    )
)

/** Map subject IDs to their physics modules */
val PHYSICS_MODULES = mapOf(
    "phy_1" to LORENTZ_MODULE,
    "phy_2" to EM_WAVE_MODULE,
    "phy_3" to TORQUE_MODULE
)
