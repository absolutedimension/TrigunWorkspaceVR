"""
Export the animated goal tree from the current Blender scene.
Run headless:
  blender --background --python export_tree_goals.py
Or run from Scripting tab if scene is already open.
"""
import bpy, os

OUTPUT_PATH = "/Users/deepakkumarrai/Documents/VisualiseDataMR/VisualiseMyData/app/src/main/assets/other/tree_goals_animated.glb"

os.makedirs(os.path.dirname(OUTPUT_PATH), exist_ok=True)

# Select all mesh objects (the 3 tree parts)
bpy.ops.object.select_all(action='DESELECT')
for obj in bpy.context.scene.objects:
    if obj.type == 'MESH':
        obj.select_set(True)
        bpy.context.view_layer.objects.active = obj

selected = [o.name for o in bpy.context.selected_objects]
print(f"[INFO] Exporting {len(selected)} objects: {selected}")

bpy.ops.export_scene.gltf(
    filepath=OUTPUT_PATH,
    export_format='GLB',
    use_selection=True,
    export_apply=False,          # keep shape keys intact
    export_yup=True,
    export_animations=True,
    export_frame_range=True,
    export_frame_step=1,
    export_nla_strips=True,
    export_bake_animation=True,
    export_morph=True,           # shape keys → morph targets
    export_morph_normal=False,
    export_morph_tangent=False,
    export_materials='EXPORT',
    export_image_format='JPEG',
    export_jpeg_quality=85,
    export_cameras=False,
    export_lights=False,
)

size_mb = os.path.getsize(OUTPUT_PATH) / 1024 / 1024
print(f"\n✅ Exported → {OUTPUT_PATH}")
print(f"   Size: {size_mb:.2f} MB")
