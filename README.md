# TrigunWorkspaceVR — Spatial Data Visualization in Mixed Reality

**A mixed reality workspace for Meta Quest 3** — visualize goals, data, and physics simulations as living 3D objects in your physical room. Animated charts, procedural city environments, and an AI chat panel float around you in MR.

**Status: Alpha on Meta Horizon Store** — built with Meta Spatial SDK 0.9.2 (Android-native XR).

Built by [Deepak Kumar](https://github.com/absolutedimension), Founder-CTO, TrigunAI Innovations.

---

## What It Does

```
User puts on Quest 3 (passthrough MR mode)
        │
        ▼
Wrist menu → choose visualization mode
        │
        ├── VisualiseMyData   — 3D animated data charts + physics sims
        ├── VisualiseMyGoals  — Goal tree visualization (goal as 3D node graph)
        ├── PhysicsCourse     — Interactive physics lessons in MR
        └── ProceduralCity    — City environment that reacts to your data
```

- **Goal Tree** — your goals rendered as a living node graph in 3D space, branches animate as you complete milestones
- **Data charts** — import data, see it as animated 3D bar/scatter/flow charts floating at desk height
- **Physics Course** — physics concepts visualized with real-time simulation (rigid body, fluid, waves)
- **Dancing Cubes** — audio-reactive 3D cubes synchronized to music, baked and exported from Blender
- **OpenClaw AI Chat** — AI assistant panel accessible any time via wrist menu (like a floating phone)
- **Procedural City** — city meshes generated and animated to reflect your productivity data

---

## Architecture

```
MainActivity (Meta Spatial SDK AppSystemActivity)
      │
      ├── WristMenuPanel          — always-on VR wrist interface
      ├── SubjectMenuPanel        — main navigation hub
      │
      ├── VisualiseMyDataPanel    — 3D data chart visualization
      ├── VisualiseMyGoalsPanel   — goal node graph
      ├── GoalTreePanel           — interactive goal tree editor
      │
      ├── PhysicsCoursePanel      — physics simulation lessons
      ├── PhysicsLegendPanel      — legend + controls for physics sims
      │
      ├── OpenClawChatPanel       — AI chat overlay (always accessible)
      │
      └── VisualisationEngine     — entity lifecycle, animation, LOD management
            │
            └── ProceduralCityEngine — generates city mesh from data metrics
```

**Stack:** Kotlin · Meta Spatial SDK 0.9.2 · Android Compose · Gradle Kotlin DSL

---

## Key Files

| File | Purpose |
|------|---------|
| `VisualiseMyDataPanel.kt` | Data chart visualization — 3D bars, scatter, flow |
| `VisualiseMyGoalsPanel.kt` | Goal node graph — milestones as 3D nodes |
| `GoalTreePanel.kt` | Interactive goal tree editor in MR |
| `PhysicsCoursePanel.kt` | Physics simulations (rigid body, fluid, waves) |
| `OpenClawChatPanel.kt` | Wrist-accessible AI chat panel |
| `ProceduralCityEngine.kt` | Generates animated city mesh from data |
| `VisualisationEngine.kt` | Entity lifecycle, LOD, animation system |
| `WristMenuPanel.kt` | Always-on wrist navigation |
| `bake_dancing_cubes.py` | Blender: bakes audio-reactive cube animation to keyframes |
| `bake_tree_animation.py` | Blender: bakes goal tree growth animation |
| `animate_water.py` | Blender: procedural water surface for physics lessons |

---

## 3D Asset Pipeline

```
Blender Python (headless bpy)
      │
      ├── bake_dancing_cubes.py    → dancing_cubes.glb  (audio-reactive)
      ├── bake_tree_animation.py   → goal_tree.glb      (growth animation)
      ├── animate_water.py         → water_sim.glb      (fluid surface)
      ├── blender_physics_generator.py → physics_objs.glb
      └── create_proxy_city.py     → city_base.glb      (procedural city)
                    │
                    ▼
              /app/src/main/assets/
                    │
                    ▼
           GLXFManager.loadGLXF()    (Quest runtime)
```

---

## Build & Deploy

### Prerequisites
- Android Studio Hedgehog or later  
- Meta Quest 3 with developer mode enabled
- Meta Spatial SDK 0.9.2 (local dependencies included)

### Build
```bash
git clone https://github.com/absolutedimension/TrigunWorkspaceVR
cd TrigunWorkspaceVR

# Open in Android Studio → Build → Make Project
# Run → select Quest device
```

Or via Gradle:
```bash
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

### Deploy to Meta Alpha
```bash
export META_APP_ID=your_app_id
export META_APP_SECRET=your_app_secret

ovr-platform-util upload-quest-build \
  --app-id "$META_APP_ID" \
  --app-secret "$META_APP_SECRET" \
  --apk app/build/outputs/apk/release/app-release.apk \
  --channel ALPHA
```

---

## Related Projects

| Repo | Connection |
|------|-----------|
| [TrigunImmerseLearn](https://github.com/absolutedimension/TrigunImmerseLearn) | Sister VR education app (same SDK, same Blender pipeline) |
| [Blender-Antigravity](https://github.com/absolutedimension/Blender-Antigravity) | Shared Blender Python asset pipeline |
| [NvidiaSimSetup](https://github.com/absolutedimension/NvidiaSimSetup) | Physics sim → Isaac Lab → VR deployment pipeline |
| [ShaderStudio](https://github.com/absolutedimension/ShaderStudio) | Audio-reactive WebGL (web counterpart to dancing cubes VR) |

---

## Author

**Deepak Kumar** — Founder-CTO, TrigunAI Innovations · NVIDIA Inception Member  
[github.com/absolutedimension](https://github.com/absolutedimension) · dkrai.action@gmail.com
