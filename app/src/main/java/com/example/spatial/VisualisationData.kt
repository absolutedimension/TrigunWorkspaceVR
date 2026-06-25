package com.example.spatial

// ── Data Models ──────────────────────────────────────────────────────────────

data class VisNode(
    val id: Int,
    val label: String,
    val group: Int = 0,      // 0=Blue 1=Green 2=Yellow 3=Red 4=White
    val parent: Int? = null,
    val type: String = "data",  // data | goal | milestone | task | dependency
    val description: String = "",
    val complexity: Int = 1      // 1=Small, 3=Medium, 5=Large Building
)

data class VisEdge(
    val from: Int,
    val to: Int,
    val weight: Float = 1.0f,
    val label: String = ""
)

data class VisGraph(
    val nodes: List<VisNode>,
    val edges: List<VisEdge>,
    val title: String = "Untitled Graph"
)

enum class VisMode { FORCE_DIRECTED, HIERARCHICAL, ORBITAL, LEGO_TREE, LEGO_CITY, PROCEDURAL_CITY }

// ── New Data Models for Procedural City ─────────────────────────────────────

enum class BuildingType {
    SMALL_RESIDENTIAL,   // 1-2 floors — simple tasks
    MID_COMMERCIAL,      // 3-4 floors — milestones  
    TALL_TOWER,          // 5-8 floors — complex goals
    CORNER_BUILDING,     // Street corner wraps
    INFRASTRUCTURE       // Roads, utilities, foundations
}

enum class DistrictZone {
    FOUNDATION,    // Level 0: Core infrastructure
    OPERATIONS,    // Level 1: Business operations
    EXPERIENCE,    // Level 2: User-facing services
    GROWTH         // Level 3: Expansion & future
}

enum class GoalStatus { PLANNED, IN_PROGRESS, COMPLETED, BLOCKED }

data class CityNode(
    val id: Int,
    val label: String,
    val buildingType: BuildingType = BuildingType.SMALL_RESIDENTIAL,
    val district: DistrictZone = DistrictZone.OPERATIONS,
    val floorCount: Int = 1,        // BRiCKiTECT Height parameter
    val variant: Float = 0.5f,      // BRiCKiTECT Building Variant (0→A, 1→B)
    val seed: Int = 0,              // BRiCKiTECT Building Seed
    val hasExtras: Boolean = false, // Rooftop decorations
    val hasBillboard: Boolean = false,
    val hasLights: Boolean = true,
    val importance: Float = 1.0f,   // Affects visual prominence
    val description: String = "",
    val status: GoalStatus = GoalStatus.PLANNED,
    val parent: Int? = null
)

enum class StreetType { ROAD, BRIDGE, UNDERGROUND, DATA_PIPE }

data class StreetEdge(
    val from: Int,
    val to: Int,
    val streetType: StreetType = StreetType.ROAD,
    val label: String = ""
)

data class CityGraph(
    val name: String,
    val districts: List<CityNode>,
    val streets: List<StreetEdge>,
    val gridWidth: Int = 5,
    val gridDepth: Int = 4
)

enum class CityLayoutMode { STREET, BLOCK, RADIAL, TOWER }

// ── Sample Data: Procedural City ─────────────────────────────────────────────

val SAMPLE_PROCEDURAL_CITY = CityGraph(
    name = "Scalable AI Platform",
    gridWidth = 6,
    gridDepth = 5,
    districts = listOf(
        // Foundation Zone (Core Infra)
        CityNode(1, "Data Lake",       BuildingType.INFRASTRUCTURE, DistrictZone.FOUNDATION, 1, 0f, 10, false, false, true, 1.0f, "Central data repository"),
        CityNode(2, "Auth Service",    BuildingType.SMALL_RESIDENTIAL, DistrictZone.FOUNDATION, 2, 1f, 11, false, false, true, 0.8f, "User authentication & IAM", parent=1),
        CityNode(3, "Vector Store",    BuildingType.MID_COMMERCIAL,    DistrictZone.FOUNDATION, 3, 0.5f, 12, true, false, true, 1.2f, "High-performance vector DB", parent=1),
        
        // Operations Zone (Business Logic)
        CityNode(4, "API Gateway",     BuildingType.CORNER_BUILDING,   DistrictZone.OPERATIONS, 4, 0f, 20, false, true, true, 1.5f, "Main traffic routing"),
        CityNode(5, "Queue Worker",    BuildingType.SMALL_RESIDENTIAL, DistrictZone.OPERATIONS, 2, 1f, 21, false, false, true, 0.7f, "Async task processor", parent=4),
        CityNode(6, "LLM Router",      BuildingType.MID_COMMERCIAL,    DistrictZone.OPERATIONS, 4, 0.5f, 22, true, false, true, 1.3f, "Route to Claude/Gemini", parent=4),
        CityNode(7, "Cache Layer",     BuildingType.SMALL_RESIDENTIAL, DistrictZone.OPERATIONS, 1, 0f, 23, false, false, true, 0.6f, "Redis cluster", parent=6),
        
        // Experience Zone (User Facing)
        CityNode(8, "Web Dashboard",   BuildingType.TALL_TOWER,        DistrictZone.EXPERIENCE, 6, 0.2f, 30, true, true, true, 1.8f, "Main user interface"),
        CityNode(9, "Mobile App",      BuildingType.MID_COMMERCIAL,    DistrictZone.EXPERIENCE, 3, 0.8f, 31, false, true, true, 1.1f, "iOS/Android clients", parent=8),
        CityNode(10, "XR Client",      BuildingType.TALL_TOWER,        DistrictZone.EXPERIENCE, 5, 0.5f, 32, true, false, true, 1.6f, "Meta Quest immersive app", parent=8),
        CityNode(11, "Voice Agent",    BuildingType.CORNER_BUILDING,   DistrictZone.EXPERIENCE, 4, 1f, 33, true, true, true, 1.4f, "Conversational interface", parent=10),
        
        // Growth Zone (Future Expansion)
        CityNode(12, "Enterprise API", BuildingType.MID_COMMERCIAL,    DistrictZone.GROWTH,     3, 0f, 40, false, false, false, 1.0f, "B2B integrations", status=GoalStatus.IN_PROGRESS),
        CityNode(13, "Data Monetization",BuildingType.TALL_TOWER,      DistrictZone.GROWTH,     7, 0.5f, 41, true, true, false, 2.0f, "BI & Analytics products", status=GoalStatus.IN_PROGRESS),
        CityNode(14, "Global CDN",     BuildingType.SMALL_RESIDENTIAL, DistrictZone.GROWTH,     1, 1f, 42, false, false, false, 0.5f, "Edge delivery", status=GoalStatus.PLANNED)
    ),
    streets = listOf(
        StreetEdge(1, 2), StreetEdge(1, 3), StreetEdge(3, 4),
        StreetEdge(4, 5), StreetEdge(4, 6), StreetEdge(6, 7),
        StreetEdge(4, 8), StreetEdge(8, 9), StreetEdge(8, 10), StreetEdge(10, 11),
        StreetEdge(8, 12), StreetEdge(1, 13), StreetEdge(8, 14)
    )
)

// ── Sample Data: AI & Spatial Computing Knowledge Graph ──────────────────────
// 22 nodes, 28 edges across 5 concept groups — used when backend is offline

val SAMPLE_DATA_GRAPH = VisGraph(
    title = "AI & Spatial Computing",
    nodes = listOf(
        // Group 0 — Blue: AI Core
        VisNode(1,  "Neural Networks",     0, description = "Foundation of deep learning"),
        VisNode(2,  "Transformers",        0, description = "Attention mechanism architecture"),
        VisNode(3,  "Large Language Models", 0, description = "GPT, Claude, Gemini family"),
        VisNode(4,  "Embeddings",          0, description = "Semantic vector representations"),
        VisNode(5,  "RAG Systems",         0, description = "Retrieval-augmented generation"),

        // Group 1 — Green: Spatial & XR
        VisNode(6,  "Meta Quest 3",        1, description = "Mixed reality headset"),
        VisNode(7,  "Spatial SDK",         1, description = "Meta Spatial SDK for Android"),
        VisNode(8,  "SLAM",                1, description = "Simultaneous Localization & Mapping"),
        VisNode(9,  "Hand Tracking",       1, description = "Controller-free XR interaction"),
        VisNode(10, "Passthrough",         1, description = "AR see-through layer"),

        // Group 2 — Yellow: Data & Storage
        VisNode(11, "Vector Database",     2, description = "High-dimensional storage"),
        VisNode(12, "ChromaDB",            2, description = "Open-source vector store"),
        VisNode(13, "Embedding Store",     2, description = "Persistent embedding cache"),
        VisNode(14, "Knowledge Graph",     2, description = "Semantic node-edge data"),
        VisNode(15, "Time Series",         2, description = "Temporal data streams"),

        // Group 3 — Red: Hardware
        VisNode(16, "GPU Cluster",         3, description = "Parallel AI compute"),
        VisNode(17, "Edge TPU",            3, description = "On-device inference chip"),
        VisNode(18, "Neural Chip",         3, description = "Specialized AI silicon"),

        // Group 4 — White: Applications
        VisNode(19, "VR Education",        4, description = "Immersive learning platform"),
        VisNode(20, "Spatial Analytics",   4, description = "3D data intelligence"),
        VisNode(21, "Goal Visualizer",     4, description = "AI goal → 3D task tree"),
        VisNode(22, "AI Tutor",            4, description = "Adaptive voice teacher")
    ),
    edges = listOf(
        // AI Core connections
        VisEdge(1, 2), VisEdge(2, 3), VisEdge(3, 4), VisEdge(4, 5), VisEdge(4, 11),
        VisEdge(3, 11), VisEdge(5, 12), VisEdge(5, 13), VisEdge(4, 13),
        // Spatial connections
        VisEdge(7, 6), VisEdge(7, 9), VisEdge(7, 10), VisEdge(8, 6), VisEdge(9, 6),
        // Hardware connections
        VisEdge(1, 16), VisEdge(3, 16), VisEdge(16, 17), VisEdge(17, 18),
        // Data connections
        VisEdge(11, 12), VisEdge(11, 13), VisEdge(14, 11), VisEdge(15, 11),
        // App connections (cross-group)
        VisEdge(19, 7), VisEdge(19, 3), VisEdge(20, 11), VisEdge(20, 7),
        VisEdge(21, 14), VisEdge(21, 3), VisEdge(22, 3), VisEdge(22, 7)
    )
)

// ── Sample Data: Goal Task Tree ───────────────────────────────────────────────
// 15 nodes — hierarchical tree for "Build VisualiseMyData App"

val SAMPLE_GOALS_GRAPH = VisGraph(
    title = "Build VisualiseMyData App",
    nodes = listOf(
        // Root goal
        VisNode(1,  "Build VisualiseMyData",  0, null,  "goal",       "Spatial AI data visualization"),

        // Milestone 1
        VisNode(2,  "Data Pipeline",          1, 1,     "milestone",  "Vector DB ingestion layer"),
        VisNode(3,  "Setup ChromaDB",         2, 2,     "task",       "Vector store configuration"),
        VisNode(4,  "Embedding Pipeline",     2, 2,     "task",       "Document → vector pipeline"),
        VisNode(5,  "Query API",              2, 2,     "task",       "FastAPI query endpoint"),

        // Milestone 2
        VisNode(6,  "VR Engine",              1, 1,     "milestone",  "3D spatial rendering"),
        VisNode(7,  "Node GLB Assets",        2, 6,     "task",       "Generate colored sphere GLBs"),
        VisNode(8,  "Force Layout",           2, 6,     "task",       "Fruchterman-Reingold algo"),
        VisNode(9,  "Edge Rendering",         2, 6,     "task",       "Cylinder edge transforms"),

        // Milestone 3
        VisNode(10, "Control Panels",         1, 1,     "milestone",  "UI control points"),
        VisNode(11, "Data Panel UI",          2, 10,    "task",       "Compose control panel A"),
        VisNode(12, "Goals Panel UI",         2, 10,    "task",       "Compose control panel B"),
        VisNode(13, "Position Tracking",      2, 10,    "task",       "Draggable panel coords"),

        // Milestone 4
        VisNode(14, "AI Integration",         1, 1,     "milestone",  "OpenClaw connectivity"),
        VisNode(15, "OpenClaw Client",        2, 14,    "task",       "HTTP gateway client Kotlin")
    ),
    edges = listOf(
        VisEdge(1, 2), VisEdge(1, 6), VisEdge(1, 10), VisEdge(1, 14),
        VisEdge(2, 3), VisEdge(2, 4), VisEdge(2, 5),
        VisEdge(6, 7), VisEdge(6, 8), VisEdge(6, 9),
        VisEdge(10, 11), VisEdge(10, 12), VisEdge(10, 13),
        VisEdge(14, 15),
        // Cross-dependencies
        VisEdge(4, 8), VisEdge(5, 11), VisEdge(8, 9), VisEdge(11, 13)
    )
)

// ── Sample Data: Goal City Architecture (Building Mode) ──────────────────────
// 12 nodes representing a "Business City" with varying building complexities.

val SAMPLE_LEGO_CITY_GRAPH = VisGraph(
    title = "Goal City Architect",
    nodes = listOf(
        // Level 1: Foundation (Foundational Infrastructure)
        VisNode(1, "Cloud Core Infrastructure", 0, null, "infra", "The solid foundation of our city.", 5),
        VisNode(2, "Data Security Walls",     4, null, "infra", "Keeping our business safe.", 3),
        
        // Level 2: Mid-Tier (Operations)
        VisNode(3, "API Gateway Hub",          1, 1, "service", "Routing communication between buildings.", 3),
        VisNode(4, "User Authentication",    1, 1, "service", "The gateway to the city.", 1),
        VisNode(5, "Transaction Processor",   1, 1, "service", "Processing the business flow.", 3),
        
        // Level 3: High-Tier (User Experience)
        VisNode(6, "Mobile App District",      2, 3, "frontend", "A vibrant area for our users.", 3),
        VisNode(7, "Dashboard skyscraper",     2, 3, "frontend", "High-level visibility.", 5),
        VisNode(8, "AI Copilot Office",       2, 3, "ai", "Smart assistants everywhere.", 3),
        
        // Level 4: Future Growth (Expansion)
        VisNode(9, "Scale Factory",           3, 6, "infra", "Manufacturing growth.", 5),
        VisNode(10, "Partner Portal",         3, 6, "service", "Collaboration zone.", 1),
        VisNode(11, "Global Expansion",        3, 9, "goal", "Reaching the whole world.", 5),
        VisNode(12, "Customer Success",       3, 9, "goal", "The heart of our business city.", 1)
    ),
    edges = listOf(
        VisEdge(1, 3), VisEdge(1, 4), VisEdge(1, 5),
        VisEdge(3, 6), VisEdge(3, 7), VisEdge(3, 8),
        VisEdge(6, 9), VisEdge(6, 10),
        VisEdge(9, 11), VisEdge(9, 12)
    )
)

// ── Sample Data: XR B2B 3-Month Sales Goal ────────────────────────────────────
// Goal: Sell XR Content to B2B Customers — Interior Design, Real Estate & Education
// TOWER layout maps District → Floor level:
//   FOUNDATION = Ground floor  (Strategy & Setup)
//   OPERATIONS = Floor 1       (Month 1 — Interior Design)
//   EXPERIENCE = Floor 2       (Month 2 — Real Estate)
//   GROWTH     = Floor 3/Roof  (Month 3 — Education)

val SAMPLE_XR_B2B_CITY = CityGraph(
    name = "XR B2B Sales — 3 Month Plan",
    gridWidth = 4,
    gridDepth = 4,
    districts = listOf(

        // ── GROUND FLOOR: Strategy & Setup (Foundation) ──────────────────────
        CityNode(101, "ICP Research",
            BuildingType.INFRASTRUCTURE,  DistrictZone.FOUNDATION, 1, 0.0f, 10,
            false, false, true, 1.0f,
            "Define ideal B2B customer profiles for each vertical",
            GoalStatus.COMPLETED),
        CityNode(102, "XR Demo Kit",
            BuildingType.MID_COMMERCIAL,  DistrictZone.FOUNDATION, 3, 0.5f, 11,
            true,  false, true, 1.2f,
            "Build compelling XR demo package per industry",
            GoalStatus.COMPLETED),
        CityNode(103, "CRM & Lead DB",
            BuildingType.SMALL_RESIDENTIAL, DistrictZone.FOUNDATION, 2, 1.0f, 12,
            false, false, true, 0.8f,
            "Set up CRM pipeline and prospect tracking",
            GoalStatus.COMPLETED),
        CityNode(104, "Content Library",
            BuildingType.CORNER_BUILDING, DistrictZone.FOUNDATION, 2, 0.3f, 13,
            false, true,  true, 1.0f,
            "XR content samples — ID, RE and EDU showcase clips",
            GoalStatus.IN_PROGRESS),

        // ── FLOOR 1: Month 1 — Interior Design ───────────────────────────────
        CityNode(105, "ID Prospect List",
            BuildingType.SMALL_RESIDENTIAL, DistrictZone.OPERATIONS, 1, 0.0f, 20,
            false, false, true, 0.7f,
            "Build list of 50 Interior Design firms & studios",
            GoalStatus.IN_PROGRESS),
        CityNode(106, "ID Cold Outreach",
            BuildingType.MID_COMMERCIAL,  DistrictZone.OPERATIONS, 3, 0.5f, 21,
            false, true,  true, 1.0f,
            "Email + LinkedIn outreach campaign to ID prospects",
            GoalStatus.IN_PROGRESS),
        CityNode(107, "ID Demo Sessions",
            BuildingType.TALL_TOWER,      DistrictZone.OPERATIONS, 5, 0.7f, 22,
            true,  true,  true, 1.5f,
            "Live XR walkthroughs for shortlisted ID clients",
            GoalStatus.PLANNED),
        CityNode(108, "ID Pilot Close",
            BuildingType.CORNER_BUILDING, DistrictZone.OPERATIONS, 4, 0.3f, 23,
            true,  true,  true, 1.3f,
            "Close first paying pilot — 2 ID studio contracts",
            GoalStatus.PLANNED),

        // ── FLOOR 2: Month 2 — Real Estate ───────────────────────────────────
        CityNode(109, "RE Agency List",
            BuildingType.SMALL_RESIDENTIAL, DistrictZone.EXPERIENCE, 1, 0.0f, 30,
            false, false, true, 0.7f,
            "Target 40 RE agencies, developers & PropTech firms",
            GoalStatus.PLANNED),
        CityNode(110, "Virtual Tour Demo",
            BuildingType.MID_COMMERCIAL,  DistrictZone.EXPERIENCE, 4, 0.6f, 31,
            true,  true,  true, 1.3f,
            "Build RE-specific virtual property tour experience",
            GoalStatus.PLANNED),
        CityNode(111, "RE Presentations",
            BuildingType.TALL_TOWER,      DistrictZone.EXPERIENCE, 6, 0.4f, 32,
            true,  true,  true, 1.8f,
            "Present to RE decision-makers & procurement leads",
            GoalStatus.PLANNED),
        CityNode(112, "RE Deal Sign",
            BuildingType.CORNER_BUILDING, DistrictZone.EXPERIENCE, 4, 0.8f, 33,
            true,  true,  true, 1.4f,
            "Close 2 RE pilot contracts with measurable ROI metrics",
            GoalStatus.PLANNED),

        // ── FLOOR 3 / ROOF: Month 3 — Education ──────────────────────────────
        CityNode(113, "EdTech Research",
            BuildingType.SMALL_RESIDENTIAL, DistrictZone.GROWTH, 1, 0.0f, 40,
            false, false, false, 0.7f,
            "Map schools, universities & EdTech platform partners",
            GoalStatus.PLANNED),
        CityNode(114, "Education Demo",
            BuildingType.MID_COMMERCIAL,  DistrictZone.GROWTH, 3, 0.5f, 41,
            true,  false, false, 1.1f,
            "Immersive classroom experience — teacher & student view",
            GoalStatus.PLANNED),
        CityNode(115, "School Pitches",
            BuildingType.TALL_TOWER,      DistrictZone.GROWTH, 5, 0.6f, 42,
            true,  true,  false, 1.6f,
            "Present to school principals & procurement committees",
            GoalStatus.PLANNED),
        CityNode(116, "First EDU Contract",
            BuildingType.CORNER_BUILDING, DistrictZone.GROWTH, 4, 0.2f, 43,
            true,  true,  false, 2.0f,
            "Sign first paid education contract — proof of B2B model",
            GoalStatus.PLANNED)
    ),
    streets = listOf(
        // Strategy → Interior Design
        StreetEdge(101, 105), StreetEdge(102, 106), StreetEdge(103, 105), StreetEdge(104, 107),
        // Interior Design → Real Estate
        StreetEdge(105, 109), StreetEdge(106, 110), StreetEdge(107, 111), StreetEdge(108, 112),
        // Real Estate → Education
        StreetEdge(109, 113), StreetEdge(110, 114), StreetEdge(111, 115), StreetEdge(112, 116),
        // Within floors
        StreetEdge(105, 106), StreetEdge(106, 107), StreetEdge(107, 108),
        StreetEdge(109, 110), StreetEdge(110, 111), StreetEdge(111, 112)
    )
)
