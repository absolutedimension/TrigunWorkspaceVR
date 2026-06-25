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
    if not obj or not obj.data: return
    if getattr(obj.data, 'shape_keys', None):
        bpy.context.view_layer.objects.active = obj
        bpy.ops.object.shape_key_clear()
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

def import_glb(filepath):
    if not os.path.exists(filepath):
        return []
    
    before_objs = set(bpy.context.scene.objects)
    bpy.ops.import_scene.gltf(filepath=filepath)
    after_objs = set(bpy.context.scene.objects)
    
    return list(after_objs - before_objs)

def create_placeholder_organ(name, location, size):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=16, ring_count=8, radius=size, location=location)
    obj = bpy.context.active_object
    obj.name = name
    return obj

def main():
    assets_dir = os.path.abspath('app/src/main/assets/organ')
    output_path = os.path.abspath('output/layers/organs.glb')
    log_path = os.path.abspath('scripts/logs/process_organs.json')
    log_data = {"status": "started", "organs_processed": []}

    clear_scene()
    
    organ_requirements = {
        'heart': {'file': 'heart.glb', 'loc': (0, -0.05, 1.3), 'size': 0.1},
        'lungs': {'file': 'lungs.glb', 'loc': (0, 0, 1.3), 'size': 0.15},
        'brain': {'file': 'brain.glb', 'loc': (0, 0, 1.6), 'size': 0.1},
        'liver': {'file': 'liver.glb', 'loc': (0.05, 0, 1.1), 'size': 0.1},
        'kidneys': {'file': 'kidneys.glb', 'loc': (0, 0.05, 1.05), 'size': 0.08},
        'stomach': {'file': 'stomach.glb', 'loc': (-0.05, 0, 1.1), 'size': 0.1}
    }

    all_organ_objects = []

    for name, req in organ_requirements.items():
        filepath = os.path.join(assets_dir, req['file'])
        imported_objs = import_glb(filepath)
        
        if imported_objs:
            print(f"Imported {name} from {filepath}")
            # Identify main mesh
            main_obj = None
            for obj in imported_objs:
                if obj.type == 'MESH':
                    main_obj = obj
                    break
            if main_obj:
                main_obj.name = name
                all_organ_objects.append(main_obj)
                if name == 'heart':
                    main_obj.scale = (0.02, 0.02, 0.02)
                if main_obj.location.length < 0.01:
                    main_obj.location = req['loc']
                apply_transforms(main_obj)
                decimate_mesh(main_obj, 3000)
                log_data["organs_processed"].append(name)
        else:
            print(f"{name} not found. Creating placeholder.")
            placeholder = create_placeholder_organ(f"{name}_Placeholder", req['loc'], req['size'])
            all_organ_objects.append(placeholder)
            apply_transforms(placeholder)
            decimate_mesh(placeholder, 3000)
            log_data["organs_processed"].append(f"{name}_placeholder")

    # Export combined
    bpy.ops.object.select_all(action='DESELECT')
    for obj in all_organ_objects:
        obj.select_set(True)
    
    os.makedirs(os.path.dirname(output_path), exist_ok=True)
    bpy.ops.export_scene.gltf(
        filepath=output_path,
        export_format='GLB',
        use_selection=True,
        export_apply=True
    )
    print(f"Exported combined organs to {output_path}")

    log_data["status"] = "success"
    os.makedirs(os.path.dirname(log_path), exist_ok=True)
    with open(log_path, 'w') as f:
        json.dump(log_data, f, indent=4)

if __name__ == "__main__":
    main()
