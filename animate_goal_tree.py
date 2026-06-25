"""
Animate Apple Tree for Goal Visualiser.
Adds gentle wind sway (shape keys) + exports branch zone markers.

Steps:
  1. File → Import → glTF 2.0 → tree_goals.glb
  2. Scripting → Open this file → Run Script
  3. Press SPACE to preview sway
  4. File → Export → glTF 2.0
     GLB, Apply Modifiers=ON, Shape Keys=ON, Sampling Rate=1
"""

import bpy, math, os

# ── CONFIG ────────────────────────────────────────────────────────────────────
FRAME_START   = 1
FRAME_END     = 120           # 5 sec loop at 24fps — slow, peaceful sway
BAKE_STEP     = 3             # every 3rd frame → 40 shape keys

# Wind sway — very gentle for a goal tree, not stormy
SWAY_ANGLE_DEG  = 1.8        # max lean angle in degrees
SWAY_SPEED      = 0.8        # oscillations per second

# Apple glow markers — world positions for goal node anchors on the tree
# These match the tree_goals.glb scale (1 unit ≈ 1 metre)
# Zones map to DistrictZone: FOUNDATION=bottom, GROWTH=top
BRANCH_ZONES = {
    "FOUNDATION":  [            # lower branches
        ( 0.6,  2.0,  0.2),
        (-0.5,  1.8,  0.4),
        ( 0.3,  2.3, -0.5),
        (-0.7,  2.1, -0.2),
    ],
    "OPERATIONS":  [            # mid branches
        ( 1.0,  3.2,  0.5),
        (-0.8,  3.5,  0.3),
        ( 0.2,  3.8, -0.7),
        (-0.3,  3.1, -0.5),
        ( 0.9,  3.6, -0.2),
    ],
    "EXPERIENCE":  [            # upper-mid branches
        ( 0.5,  4.8,  0.6),
        (-0.6,  5.0,  0.4),
        ( 0.8,  4.5, -0.3),
        (-0.4,  4.9, -0.6),
    ],
    "GROWTH":  [                # top canopy
        ( 0.3,  6.0,  0.2),
        (-0.4,  6.3,  0.5),
        ( 0.6,  5.8, -0.4),
        (-0.2,  6.1, -0.3),
    ],
}
# ──────────────────────────────────────────────────────────────────────────────


def find_tree_mesh():
    """Find the main tree mesh object."""
    for obj in bpy.context.scene.objects:
        if obj.type == 'MESH' and len(obj.data.vertices) > 100:
            print(f"[OK] Tree mesh: {obj.name}  ({len(obj.data.vertices)} verts)")
            return obj
    print("[ERR] No tree mesh found. Import tree_goals.glb first.")
    return None


def bake_wind_sway(obj):
    """
    Gentle sinusoidal sway around Z-axis — simulates a light breeze.
    Baked into shape keys so it works in GLB.
    """
    scene = bpy.context.scene
    scene.frame_start = FRAME_START
    scene.frame_end   = FRAME_END

    # Store original rotation
    orig_rot = obj.rotation_euler.copy()

    # Clear old shape keys
    if obj.data.shape_keys:
        obj.shape_key_clear()
    obj.shape_key_add(name="Basis", from_mix=False)

    frames = list(range(FRAME_START, FRAME_END + 1, BAKE_STEP))
    shape_keys = []

    print(f"[..] Baking {len(frames)} wind frames ...")

    for frame in frames:
        # Sinusoidal sway: primary X sway + small Z twist
        t = (frame / 24.0) * SWAY_SPEED
        angle_x = math.radians(SWAY_ANGLE_DEG * math.sin(2 * math.pi * t))
        angle_z = math.radians(SWAY_ANGLE_DEG * 0.3 * math.sin(2 * math.pi * t * 1.3 + 0.5))

        obj.rotation_euler.x = orig_rot.x + angle_x
        obj.rotation_euler.z = orig_rot.z + angle_z
        obj.data.update()

        scene.frame_set(frame)
        bpy.context.view_layer.update()
        depsgraph = bpy.context.evaluated_depsgraph_get()

        eval_obj  = obj.evaluated_get(depsgraph)
        eval_mesh = bpy.data.meshes.new_from_object(eval_obj)

        sk = obj.shape_key_add(name=f"wind_{frame:03d}", from_mix=False)
        if len(eval_mesh.vertices) == len(sk.data):
            co = [0.0] * (len(eval_mesh.vertices) * 3)
            eval_mesh.vertices.foreach_get("co", co)
            sk.data.foreach_set("co", co)
        bpy.data.meshes.remove(eval_mesh)
        shape_keys.append((frame, sk))

        if len(shape_keys) % 5 == 0:
            print(f"  ... {len(shape_keys)}/{len(frames)} done")

    # Restore original rotation
    obj.rotation_euler = orig_rot

    # Animate shape key weights — smooth triangle wave
    n = len(shape_keys)
    for _, sk in shape_keys:
        sk.value = 0.0
        sk.keyframe_insert("value", frame=FRAME_START - 1)
        sk.keyframe_insert("value", frame=FRAME_END   + 1)

    for i, (frame, sk) in enumerate(shape_keys):
        prev = shape_keys[i-1][0]   if i > 0   else FRAME_START
        nxt  = shape_keys[(i+1)%n][0] if i < n-1 else FRAME_END
        sk.value = 0.0; sk.keyframe_insert("value", frame=prev)
        sk.value = 1.0; sk.keyframe_insert("value", frame=frame)
        sk.value = 0.0; sk.keyframe_insert("value", frame=nxt)

    # Linear interpolation for smooth sway
    if obj.data.shape_keys.animation_data:
        act = obj.data.shape_keys.animation_data.action
        if act:
            for fc in act.fcurves:
                for kp in fc.keyframe_points:
                    kp.interpolation = 'LINEAR'

    print(f"[OK] Wind sway baked: {len(shape_keys)} shape keys")
    return shape_keys


def create_branch_markers():
    """
    Create small visible sphere markers at each branch zone position.
    These show where goal apple entities will be placed in Meta Spatial SDK.
    They will NOT be exported — they're for reference only.
    Color-coded by zone.
    """
    zone_colors = {
        "FOUNDATION": (0.2, 0.8, 0.2, 1.0),   # green
        "OPERATIONS": (0.2, 0.4, 1.0, 1.0),   # blue
        "EXPERIENCE": (1.0, 0.8, 0.1, 1.0),   # gold
        "GROWTH":     (1.0, 0.3, 0.2, 1.0),   # red
    }

    markers = []
    for zone, positions in BRANCH_ZONES.items():
        color = zone_colors.get(zone, (1,1,1,1))
        mat = bpy.data.materials.new(f"Marker_{zone}")
        mat.use_nodes = True
        for node in mat.node_tree.nodes:
            if node.type == 'BSDF_PRINCIPLED':
                node.inputs['Base Color'].default_value = color
                node.inputs['Emission Color'].default_value = color
                node.inputs['Emission Strength'].default_value = 2.0

        for j, pos in enumerate(positions):
            bpy.ops.mesh.primitive_uv_sphere_add(radius=0.08, location=pos, segments=8, ring_count=6)
            marker = bpy.context.active_object
            marker.name = f"BranchMarker_{zone}_{j}"
            marker.data.materials.append(mat)
            markers.append(marker)

    print(f"[OK] {len(markers)} branch markers created (visible in viewport, not exported)")
    return markers


def print_branch_positions():
    """Print Kotlin code for branch positions — paste into GoalTreeEngine.kt"""
    print("\n── Kotlin Branch Positions ──────────────────────────────────")
    print("// Paste into GoalTreeEngine.kt → BRANCH_POSITIONS map")
    print("val BRANCH_POSITIONS = mapOf(")
    print('    DistrictZone.FOUNDATION to listOf(')
    for p in BRANCH_ZONES["FOUNDATION"]:
        print(f'        Vector3({p[0]}f, {p[1]}f, {p[2]}f),')
    print('    ),')
    print('    DistrictZone.OPERATIONS to listOf(')
    for p in BRANCH_ZONES["OPERATIONS"]:
        print(f'        Vector3({p[0]}f, {p[1]}f, {p[2]}f),')
    print('    ),')
    print('    DistrictZone.EXPERIENCE to listOf(')
    for p in BRANCH_ZONES["EXPERIENCE"]:
        print(f'        Vector3({p[0]}f, {p[1]}f, {p[2]}f),')
    print('    ),')
    print('    DistrictZone.GROWTH to listOf(')
    for p in BRANCH_ZONES["GROWTH"]:
        print(f'        Vector3({p[0]}f, {p[1]}f, {p[2]}f),')
    print('    ),')
    print(')')
    print("─────────────────────────────────────────────────────────────\n")


def main():
    tree = find_tree_mesh()
    if not tree:
        return

    # 1. Bake wind sway
    bake_wind_sway(tree)

    # 2. Create branch zone markers (viewport reference only)
    create_branch_markers()

    # 3. Print Kotlin positions
    print_branch_positions()

    bpy.context.scene.frame_set(1)

    print("""
✅ Tree wind animation baked!

Next steps:
  1. Press SPACE to preview the gentle sway
  2. Delete the coloured sphere markers (they're just reference)
  3. File → Export → glTF 2.0
       Format         : GLB
       Apply Modifiers: ON
       Shape Keys     : ON  ← CRITICAL
       Animation      : ON, Sampling Rate=1
       Save as        : tree_goals_animated.glb
  4. Copy to: app/src/main/assets/other/tree_goals.glb
""")


main()
