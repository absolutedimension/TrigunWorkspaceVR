"""
Bake Dancing Cubes (Geometry Nodes instances) → animated GLB for Meta Spatial SDK.

Strategy:
  1. At FRAME_START, collect all GN instances via depsgraph → create one real
     mesh object per instance (DancingCube_0000, DancingCube_0001, …)
  2. Walk every frame, read each instance's world matrix, write loc/rot/scale keyframes
  3. Hide the original GN source objects
  4. Export selected baked objects as GLB with embedded animation

Run in Blender Scripting tab, or headless:
  blender file.blend --background --python bake_dancing_cubes.py
"""

import bpy
import os

# ── CONFIG ───────────────────────────────────────────────────────────────────
BLEND_FILE   = ""
FRAME_START  = 1
FRAME_END    = 1000
BAKE_STEP    = 1        # 1 = every frame; 2 = every other frame (faster, smaller file)
MAX_CUBES    = 0        # 0 = all instances; set e.g. 200 to cap for performance
EXPORT_DIR   = "/Users/deepakkumarrai/Documents/VisualiseDataMR/VisualiseMyData/output"
OUTPUT_NAME  = "dancing_cubes.glb"
# ─────────────────────────────────────────────────────────────────────────────


# ── helpers ──────────────────────────────────────────────────────────────────

def set_frame(frame):
    bpy.context.scene.frame_set(frame)
    bpy.context.view_layer.update()


def get_all_instances(frame):
    """
    Return a list of (world_matrix, mesh_name) for every GN instance in the scene
    at the given frame.
    """
    set_frame(frame)
    depsgraph = bpy.context.evaluated_depsgraph_get()
    results = []
    for inst in depsgraph.object_instances:
        if inst.is_instance:
            results.append((inst.matrix_world.copy(),
                            inst.object.data.name if inst.object and inst.object.data else None))
    return results


def make_real_cube(index, mesh_name, matrix):
    """
    Create a real Blender object from a mesh data-block name and a world matrix.
    Falls back to an empty cube mesh if the mesh isn't found.
    """
    mesh = bpy.data.meshes.get(mesh_name)
    if mesh is None:
        # Create a minimal stand-in cube mesh
        mesh = bpy.data.meshes.new(f"cube_mesh_{index}")
        import bmesh as _bm
        bm = _bm.new()
        _bm.ops.create_cube(bm, size=1.0)
        bm.to_mesh(mesh)
        bm.free()

    obj = bpy.data.objects.new(f"DancingCube_{index:04d}", mesh)
    bpy.context.scene.collection.objects.link(obj)
    obj.matrix_world = matrix
    return obj


# ── main bake ────────────────────────────────────────────────────────────────

def bake():
    scene = bpy.context.scene
    scene.frame_start = FRAME_START
    scene.frame_end   = FRAME_END

    # ── 1. Discover instances at the first frame ──────────────────────────
    print(f"[INFO] Scanning frame {FRAME_START} for GN instances …")
    first_frame_instances = get_all_instances(FRAME_START)

    if not first_frame_instances:
        print("[ERROR] No GN instances found at frame 1.")
        print("        Make sure the Geometry Nodes object is visible and generating instances.")
        return []

    n = len(first_frame_instances)
    if MAX_CUBES and n > MAX_CUBES:
        print(f"[INFO] Capping instances: {n} → {MAX_CUBES}")
        first_frame_instances = first_frame_instances[:MAX_CUBES]
        n = MAX_CUBES

    print(f"[INFO] {n} instances found. Creating real objects …")

    # ── 2. Create one persistent object per instance slot ─────────────────
    cube_objects = []
    for i, (mat, mesh_name) in enumerate(first_frame_instances):
        obj = make_real_cube(i, mesh_name, mat)
        cube_objects.append(obj)

    # ── 3. Walk frames and write keyframes ────────────────────────────────
    frames = range(FRAME_START, FRAME_END + 1, BAKE_STEP)
    print(f"[INFO] Baking {len(cube_objects)} cubes across {len(list(frames))} frames …")

    for frame in frames:
        instances = get_all_instances(frame)
        # Pad or trim to match our fixed slot count
        while len(instances) < n:
            instances.append((cube_objects[len(instances)].matrix_world.copy(), None))
        instances = instances[:n]

        for i, (mat, _) in enumerate(instances):
            obj = cube_objects[i]
            obj.matrix_world = mat
            obj.keyframe_insert("location",       frame=frame)
            obj.keyframe_insert("rotation_euler", frame=frame)
            obj.keyframe_insert("scale",          frame=frame)

        if frame % 100 == 0 or frame == FRAME_END:
            print(f"  … frame {frame}/{FRAME_END}")

    print(f"[INFO] Keyframing complete.")

    # ── 4. Hide original GN source objects from export ────────────────────
    for obj in scene.objects:
        if any(m.type == 'NODES' for m in obj.modifiers):
            obj.hide_render   = True
            obj.hide_viewport = True
            print(f"[INFO] Hidden GN source: {obj.name}")

    return cube_objects


def export_glb(baked_objects):
    out_path = os.path.join(EXPORT_DIR, OUTPUT_NAME)
    os.makedirs(EXPORT_DIR, exist_ok=True)

    bpy.ops.object.select_all(action='DESELECT')
    for obj in baked_objects:
        obj.select_set(True)
    bpy.context.view_layer.objects.active = baked_objects[0]

    bpy.ops.export_scene.gltf(
        filepath=out_path,
        export_format='GLB',
        use_selection=True,
        export_apply=True,
        export_animations=True,
        export_frame_range=True,
        export_frame_step=1,
        export_nla_strips=True,
        export_bake_animation=True,
        export_anim_single_armature=False,
        export_materials='EXPORT',
        export_image_format='AUTO',
        export_yup=True,
        export_cameras=False,
        export_lights=False,
    )
    size_mb = os.path.getsize(out_path) / 1024 / 1024
    print(f"[INFO] Exported → {out_path}  ({size_mb:.1f} MB)")


# ── entry point ──────────────────────────────────────────────────────────────

def main():
    if BLEND_FILE and os.path.isfile(BLEND_FILE):
        bpy.ops.wm.open_mainfile(filepath=BLEND_FILE)

    baked = bake()
    if not baked:
        return

    export_glb(baked)
    print(f"\n✅ Done! {len(baked)} animated cubes in {OUTPUT_NAME}")
    print("   Load in Meta Spatial SDK with GLTFNode and play animation index 0.")


main()
