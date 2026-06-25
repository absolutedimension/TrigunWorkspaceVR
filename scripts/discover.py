import bpy
import json
import os
import sys

def main():
    fbx_path = os.path.abspath('app/src/main/assets/cc5/Daphne_Blender.fbx')
    log_path = os.path.abspath('scripts/logs/discovery.json')

    # Clear existing scene
    bpy.ops.wm.read_factory_settings(use_empty=True)

    if not os.path.exists(fbx_path):
        print(f"Error: FBX not found at {fbx_path}")
        sys.exit(1)

    print(f"Importing {fbx_path}...")
    bpy.ops.import_scene.fbx(filepath=fbx_path)

    # Extract info
    info = {
        "meshes": [],
        "armatures": [],
        "potential_mapping": {}
    }

    for obj in bpy.context.scene.objects:
        if obj.type == 'MESH':
            info["meshes"].append(obj.name)
            # Basic mapping logic based on name heuristics
            name_lower = obj.name.lower()
            if 'skin' in name_lower or 'body' in name_lower or 'daphne' in name_lower:
                if 'skin' not in info["potential_mapping"]:
                    info["potential_mapping"]["skin"] = obj.name
            elif 'skeleton' in name_lower or 'bone' in name_lower or 'skull' in name_lower:
                if 'skeleton' not in info["potential_mapping"]:
                    info["potential_mapping"]["skeleton"] = obj.name
            elif 'muscle' in name_lower:
                if 'muscles' not in info["potential_mapping"]:
                    info["potential_mapping"]["muscles"] = obj.name
        elif obj.type == 'ARMATURE':
            info["armatures"].append(obj.name)

    os.makedirs(os.path.dirname(log_path), exist_ok=True)
    with open(log_path, 'w') as f:
        json.dump(info, f, indent=4)
        
    print(f"Discovery complete. Output saved to {log_path}")

if __name__ == "__main__":
    main()
