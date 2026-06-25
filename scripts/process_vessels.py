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

def create_placeholder_vessels():
    # Simple tube mimicking central vessels
    bpy.ops.mesh.primitive_cylinder_add(vertices=16, radius=0.05, depth=1.2, location=(0, 0, 1.0))
    obj = bpy.context.active_object
    obj.name = "Vessels_Placeholder"
    return obj

def import_glb(filepath):
    if not os.path.exists(filepath):
        return []
    
    before_objs = set(bpy.context.scene.objects)
    bpy.ops.import_scene.gltf(filepath=filepath)
    after_objs = set(bpy.context.scene.objects)
    
    return list(after_objs - before_objs)

def main():
    assets_dir = os.path.abspath('app/src/main/assets/vessels')
    output_path = os.path.abspath('output/layers/vessels.glb')
    log_path = os.path.abspath('scripts/logs/process_vessels.json')
    log_data = {"status": "started"}

    clear_scene()
    
    # Check if a vessels GLB exists
    vessel_file = None
    if os.path.exists(assets_dir):
        for f in os.listdir(assets_dir):
            if f.endswith('.glb') or f.endswith('.fbx') or f.endswith('.obj'):
                vessel_file = os.path.join(assets_dir, f)
                break
    
    all_vessel_objects = []

    if vessel_file:
        print(f"Importing vessels from {vessel_file}")
        if vessel_file.endswith('.glb'):
            imported_objs = import_glb(vessel_file)
        elif vessel_file.endswith('.fbx'):
            before_objs = set(bpy.context.scene.objects)
            bpy.ops.import_scene.fbx(filepath=vessel_file)
            imported_objs = list(set(bpy.context.scene.objects) - before_objs)
        elif vessel_file.endswith('.obj'):
            before_objs = set(bpy.context.scene.objects)
            bpy.ops.import_scene.obj(filepath=vessel_file)
            imported_objs = list(set(bpy.context.scene.objects) - before_objs)
        else:
            imported_objs = []
            
        for obj in imported_objs:
            if obj.type == 'MESH':
                all_vessel_objects.append(obj)
                apply_transforms(obj)
                decimate_mesh(obj, 25000)
    else:
        print("Vessels mesh not found. Creating placeholder.")
        placeholder = create_placeholder_vessels()
        all_vessel_objects.append(placeholder)
        apply_transforms(placeholder)
        decimate_mesh(placeholder, 25000)

    # Export combined
    bpy.ops.object.select_all(action='DESELECT')
    for obj in all_vessel_objects:
        obj.select_set(True)
    
    os.makedirs(os.path.dirname(output_path), exist_ok=True)
    bpy.ops.export_scene.gltf(
        filepath=output_path,
        export_format='GLB',
        use_selection=True,
        export_apply=True
    )
    print(f"Exported combined vessels to {output_path}")

    log_data["status"] = "success"
    os.makedirs(os.path.dirname(log_path), exist_ok=True)
    with open(log_path, 'w') as f:
        json.dump(log_data, f, indent=4)

if __name__ == "__main__":
    main()
