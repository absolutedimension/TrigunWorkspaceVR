import bpy
import sys

# 1. Clear scene
bpy.ops.object.select_all(action='SELECT')
bpy.ops.object.delete()

# 2. Import GLB
model_path = "/Users/deepakkumarrai/Documents/VisualiseDataMR/VisualiseMyData/app/src/main/assets/cc5/abusha-256.glb"
print(f"Importing {model_path}...")
try:
    bpy.ops.import_scene.gltf(filepath=model_path)
except Exception as e:
    print(f"Error importing model: {e}")
    sys.exit(1)

# 3. Export GLB
glb_path = "/Users/deepakkumarrai/Documents/VisualiseDataMR/VisualiseMyData/app/src/main/assets/teaching_avatar.glb"
print(f"Exporting to {glb_path}...")
try:
    bpy.ops.export_scene.gltf(
        filepath=glb_path,
        export_format='GLB',
        use_selection=False,
        export_materials='NONE',
        export_animations=True,
        export_nla_strips=False,
        export_morph=False
    )
    print("Successfully converted CC5 FBX to GLB!")
except Exception as e:
    print(f"Error exporting GLB: {e}")
    sys.exit(1)
