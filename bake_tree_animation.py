"""
Bake animated tree and export as GLB for Meta Spatial SDK.

Works for armature, shape key, and Geometry Nodes animations.

Run in Blender Scripting tab, or headless:
  blender file.blend --background --python bake_tree_animation.py
"""

import bpy
import os

# ── CONFIG ───────────────────────────────────────────────────────────────────
FRAME_START = 1
FRAME_END   = 250       # match your timeline End value
EXPORT_DIR  = "/Users/deepakkumarrai/Documents/VisualiseDataMR/VisualiseMyData/output"
OUTPUT_NAME = "tree_animated.glb"
# ─────────────────────────────────────────────────────────────────────────────


def inspect_scene():
    """Print what's in the scene so we know what we're working with."""
    print("\n── Scene objects ──────────────────────────────────────")
    for obj in bpy.context.scene.objects:
        mods = [m.type for m in obj.modifiers]
        has_action = obj.animation_data and obj.animation_data.action
        has_arm    = obj.find_armature() is not None
        print(f"  {obj.type:10s}  {obj.name:40s}  mods={mods}  action={has_action}  armature={has_arm}")
    print("───────────────────────────────────────────────────────\n")


def bake_object_animation(frame_start, frame_end):
    """Bake loc/rot/scale for every selected object — one keyframe per frame."""
    bpy.ops.nla.bake(
        frame_start=frame_start,
        frame_end=frame_end,
        step=1,                      # one keyframe EVERY frame
        only_selected=True,
        visual_keying=True,          # capture final evaluated transform
        clear_constraints=True,      # remove constraints after bake
        clear_parents=False,
        use_current_action=True,     # overwrite into current action
        bake_types={'OBJECT'},
    )
    print("[INFO] Object transform bake done.")


def bake_pose_animation(frame_start, frame_end):
    """Bake bone poses — one keyframe per frame."""
    bpy.ops.nla.bake(
        frame_start=frame_start,
        frame_end=frame_end,
        step=1,                      # one keyframe EVERY frame
        only_selected=True,
        visual_keying=True,
        clear_constraints=True,
        clear_parents=False,
        use_current_action=True,
        bake_types={'POSE'},
    )
    print("[INFO] Pose bake done.")


def decimate_meshes(ratio=0.15):
    """Add a Decimate modifier to all meshes to reduce poly count for VR."""
    for obj in bpy.context.scene.objects:
        if obj.type != 'MESH':
            continue
        # Remove any existing decimate modifier first
        for mod in list(obj.modifiers):
            if mod.type == 'DECIMATE':
                obj.modifiers.remove(mod)
        dec = obj.modifiers.new("Decimate_VR", 'DECIMATE')
        dec.ratio = ratio
        print(f"[INFO] Decimate {ratio*100:.0f}% added to: {obj.name}")
    print(f"[INFO] Decimate modifiers added (ratio={ratio}).")


def select_all_tree_objects():
    """Select all mesh and armature objects in the scene."""
    bpy.ops.object.select_all(action='DESELECT')
    selected = []
    for obj in bpy.context.scene.objects:
        if obj.type in ('MESH', 'ARMATURE', 'CURVE'):
            obj.select_set(True)
            bpy.context.view_layer.objects.active = obj
            selected.append(obj)
    return selected


def export_glb():
    out_path = os.path.join(EXPORT_DIR, OUTPUT_NAME)
    os.makedirs(EXPORT_DIR, exist_ok=True)

    # Select everything for export
    bpy.ops.object.select_all(action='SELECT')

    bpy.ops.export_scene.gltf(
        filepath=out_path,
        export_format='GLB',
        use_selection=True,
        export_apply=True,

        # Animation
        export_animations=True,
        export_frame_range=True,
        export_frame_step=1,
        export_nla_strips=True,
        export_bake_animation=True,    # samples every object even without keyframes
        export_anim_single_armature=False,
        export_reset_pose_bones=False,

        # Materials
        export_materials='EXPORT',
        export_image_format='AUTO',

        # Misc
        export_yup=True,
        export_cameras=False,
        export_lights=False,
    )

    size_mb = os.path.getsize(out_path) / 1024 / 1024
    print(f"[INFO] Exported → {out_path}  ({size_mb:.2f} MB)")
    return out_path


def main():
    scene = bpy.context.scene
    scene.frame_start = FRAME_START
    scene.frame_end   = FRAME_END

    # 1. Show what's in the scene
    inspect_scene()

    # 2. Select all relevant objects
    selected = select_all_tree_objects()
    print(f"[INFO] Selected {len(selected)} objects for baking.")

    # 3. Bake object transforms (handles GN drivers, constraints)
    bake_object_animation(FRAME_START, FRAME_END)

    # 4. Bake bone poses if any armature exists
    armatures = [o for o in selected if o.type == 'ARMATURE']
    if armatures:
        bpy.ops.object.select_all(action='DESELECT')
        for arm in armatures:
            arm.select_set(True)
            bpy.context.view_layer.objects.active = arm
        bake_pose_animation(FRAME_START, FRAME_END)
    else:
        print("[INFO] No armatures found — skipping pose bake.")

    # 5. Decimate meshes for VR performance (15% of original poly count)
    decimate_meshes(ratio=0.15)

    # 6. Export
    out = export_glb()

    print(f"\n✅ Done!  {out}")
    print("   In Meta Spatial SDK:")
    print("   val tree = Entity.create(GLTFNode(\"tree_animated.glb\"), Transform(...))")


main()
