package com.example.spatial

data class Subject(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val tags: List<String>,
    val isActive: Boolean = false, // Only true for Human Anatomy initially
    val skyboxUri: String? = null // Path to the 360 environment GLB
)

data class SkyboxOption(
    val id: String,
    val name: String,
    val uri: String,
    val emoji: String
)

val AVAILABLE_SKYBOXES = listOf(
    SkyboxOption("lab",         "Science Lab",    "apk:///skybox.glb",             "🧪"),
    SkyboxOption("alt",         "Cosmic Void",    "apk:///skybox_alt.glb",         "🌌"),
    SkyboxOption("golden",      "Golden Valley",  "apk:///skybox_golden.glb",      "🌅"),
    SkyboxOption("city",        "City Night",     "apk:///skybox_city.glb",        "🏙️"),
    SkyboxOption("opensky",     "Open Sky",       "apk:///skybox_opensky.glb",     "☁️"),
    SkyboxOption("grasslands",  "Grasslands",     "apk:///skybox_grasslands.glb",  "🌿"),
    SkyboxOption("rainforest",  "Rainforest",     "apk:///skybox_rainforest.glb",  "🌿"),
)

val SUBJECT_CATEGORIES = listOf("Biology", "Physics", "Chemistry", "Math")

// Derived directly from the user's reference UI screenshots
val ALL_SUBJECTS = listOf(
    // ----- BIOLOGY -----
    Subject(
        id = "bio_1",
        title = "Human Anatomy — immersive explorer",
        subtitle = "Dissect and inspect muscular, skeletal, and cardiovascular layers",
        category = "Biology",
        tags = listOf("NEET"),
        isActive = true, // This is the currently working feature!
        skyboxUri = "apk:///skybox.glb"
    ),
    Subject(
        id = "bio_2",
        title = "DNA replication — helix unwind & copy",
        subtitle = "How a double helix physically unzips and copies itself",
        category = "Biology",
        tags = listOf("NEET"),
        skyboxUri = "apk:///skybox_alt.glb"
    ),
    Subject(
        id = "bio_3",
        title = "Mitosis — chromosome movement & spindle",
        subtitle = "The physical 3D choreography of cell division stages",
        category = "Biology",
        tags = listOf("NEET"),
        skyboxUri = "apk:///skybox.glb"
    ),
    Subject(
        id = "bio_4",
        title = "Heart — chambers, valves & blood flow",
        subtitle = "Dual circulation and the pressure mechanics that drive it",
        category = "Biology",
        tags = listOf("NEET"),
        skyboxUri = "apk:///skybox.glb"
    ),
    Subject(
        id = "bio_5",
        title = "Neuron — action potential wave",
        subtitle = "How depolarisation travels as a physical wave down an axon",
        category = "Biology",
        tags = listOf("NEET"),
        skyboxUri = "apk:///skybox.glb"
    ),

    // ----- PHYSICS -----
    Subject(
        id = "phy_1",
        title = "Lorentz force — right hand rule",
        subtitle = "Force perpendicular to velocity AND field — pure 3D vector geometry",
        category = "Physics",
        tags = listOf("JEE"),
        isActive = true, // Module 1 is ready!
        skyboxUri = "apk:///skybox.glb"
    ),
    Subject(
        id = "phy_2",
        title = "EM wave — E, B and propagation direction",
        subtitle = "Three mutually perpendicular vectors moving through space",
        category = "Physics",
        tags = listOf("JEE", "NEET"),
        skyboxUri = "apk:///skybox.glb"
    ),
    Subject(
        id = "phy_3",
        title = "Torque & angular momentum vectors",
        subtitle = "τ = r × F produces a vector pointing in a counterintuitive direction",
        category = "Physics",
        tags = listOf("JEE"),
        skyboxUri = "apk:///skybox.glb"
    ),

    // ----- CHEMISTRY -----
    Subject(
        id = "chm_1",
        title = "Stereochemistry — chirality & R/S config",
        subtitle = "Mirror-image molecules that cannot be superimposed",
        category = "Chemistry",
        tags = listOf("JEE", "NEET"),
        skyboxUri = "apk:///skybox.glb"
    ),
    Subject(
        id = "chm_2",
        title = "Molecular geometry — VSEPR & hybridisation",
        subtitle = "Why methane is tetrahedral, water bent, ammonia pyramidal",
        category = "Chemistry",
        tags = listOf("JEE", "NEET"),
        skyboxUri = "apk:///skybox.glb"
    ),
    Subject(
        id = "chm_3",
        title = "Orbital shapes — s, p, d probability clouds",
        subtitle = "The 3D space where electrons actually exist",
        category = "Chemistry",
        tags = listOf("JEE", "NEET"),
        skyboxUri = "apk:///skybox.glb"
    ),
    Subject(
        id = "chm_4",
        title = "SN2 backside attack — Walden inversion",
        subtitle = "Nucleophile attacks 180° opposite leaving group",
        category = "Chemistry",
        tags = listOf("JEE", "NEET"),
        skyboxUri = "apk:///skybox.glb"
    ),

    // ----- MATH -----
    Subject(
        id = "mth_1",
        title = "3D geometry — planes, lines & distances",
        subtitle = "The chapter that causes the most JEE marks to be dropped",
        category = "Math",
        tags = listOf("JEE"),
        skyboxUri = "apk:///skybox.glb"
    )
)
