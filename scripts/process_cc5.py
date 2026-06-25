import bpy
import os
import sys
import json

def clear_scene():
    bpy.ops.wm.read_factory_settings(use_empty=True)

def apply_transforms(obj):
    bpy.context.view_layer.objects.active = obj
    obj.select_set(True)
    bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
    obj.select_set(False)

def decimate_mesh(obj, target_faces):
    if getattr(obj.data, 'shape_keys', None):
        obj.shape_key_clear()
    depsgraph = bpy.context.evaluated_depsgraph_get()
    eval_obj = obj.evaluated_get(depsgraph)
    current_faces = len(eval_obj.data.polygons)
    
    if current_faces > target_faces:
        ratio = target_faces / float(current_faces)
        mod = obj.modifiers.new(name="Decimate_Auto", type='DECIMATE')
        mod.ratio = ratio
        bpy.context.view_layer.objects.active = obj
        bpy.ops.object.modifier_apply(modifier=mod.name)
        print(f"Decimated {obj.name} from {current_faces} to roughly {target_faces} faces.")

def export_glb(obj, filepath):
    # Select only the target object
    bpy.ops.object.select_all(action='DESELECT')
    obj.select_set(True)
    
    os.makedirs(os.path.dirname(filepath), exist_ok=True)
    bpy.ops.export_scene.gltf(
        filepath=filepath,
        export_format='GLB',
        use_selection=True,
        export_apply=True
    )
    print(f"Exported {filepath}")

def create_placeholder(name, target_faces):
    # Create a simple human-sized capsule as placeholder
    bpy.ops.mesh.primitive_cylinder_add(vertices=32, radius=0.3, depth=1.7, location=(0, 0, 0.85))
    obj = bpy.context.active_object
    obj.name = name
    apply_transforms(obj)
    decimate_mesh(obj, target_faces)
    return obj

def main():
    model_path = os.path.abspath('app/src/main/assets/cc5/abusha-256.glb')
    output_dir = os.path.abspath('output/layers')
    log_path = os.path.abspath('scripts/logs/process_cc5.json')

    log_data = {"status": "started", "files": []}

    clear_scene()

    if not os.path.exists(model_path):
        print(f"Error: Model not found at {model_path}")
        sys.exit(1)

    print(f"Importing {model_path}...")
    bpy.ops.import_scene.gltf(filepath=model_path)

    skin_obj = None
    skeleton_obj = None
    muscles_obj = None

    for obj in bpy.context.scene.objects:
        if obj.type == 'MESH':
            name_lower = obj.name.lower()
            if 'skin' in name_lower or 'base_body' in name_lower:
                if not skin_obj: skin_obj = obj
            elif 'skeleton' in name_lower or 'bone' in name_lower or 'skull' in name_lower:
                if not skeleton_obj: skeleton_obj = obj
            elif 'muscle' in name_lower:
                if not muscles_obj: muscles_obj = obj

    # Process Skin
    if skin_obj:
        apply_transforms(skin_obj)
        decimate_mesh(skin_obj, 15000)
    else:
        print("Skin mesh not found. Creating placeholder.")
        skin_obj = create_placeholder("Skin_Placeholder", 15000)
    
    skin_path = os.path.join(output_dir, 'skin.glb')
    export_glb(skin_obj, skin_path)
    log_data["files"].append("skin.glb")

    # Process Skeleton
    if skeleton_obj:
        apply_transforms(skeleton_obj)
        decimate_mesh(skeleton_obj, 20000)
    else:
        print("Skeleton mesh not found. Creating placeholder.")
        skeleton_obj = create_placeholder("Skeleton_Placeholder", 20000)
    
    skeleton_path = os.path.join(output_dir, 'skeleton.glb')
    export_glb(skeleton_obj, skeleton_path)
    log_data["files"].append("skeleton.glb")

    # Process Muscles
    if muscles_obj:
        apply_transforms(muscles_obj)
        decimate_mesh(muscles_obj, 30000)
    else:
        print("Muscles mesh not found. Creating placeholder.")
        muscles_obj = create_placeholder("Muscles_Placeholder", 30000)
    
    muscles_path = os.path.join(output_dir, 'muscles.glb')
    export_glb(muscles_obj, muscles_path)
    log_data["files"].append("muscles.glb")

    log_data["status"] = "success"
    
    os.makedirs(os.path.dirname(log_path), exist_ok=True)
    with open(log_path, 'w') as f:
        json.dump(log_data, f, indent=4)

if __name__ == "__main__":
    main()
