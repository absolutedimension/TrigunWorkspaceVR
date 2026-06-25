import bpy
import os
import random

export_dir = "/Users/deepakkumarrai/Documents/VisualiseDataMR/VisualiseMyData/app/src/main/assets/city"
os.makedirs(export_dir, exist_ok=True)

# Delete existing objects
bpy.ops.object.select_all(action='SELECT')
bpy.ops.object.delete(use_global=False)

def create_mat(name, color):
    mat = bpy.data.materials.new(name=name)
    mat.use_nodes = True
    bsdf = mat.node_tree.nodes.get("Principled BSDF")
    if bsdf:
        bsdf.inputs['Base Color'].default_value = color
    return mat

mat_base = create_mat("Base", (0.8, 0.8, 0.8, 1))
mat_highlight = create_mat("Highlight", (0.1, 0.5, 0.9, 1))

def create_box(name, width, depth, height, color):
    bpy.ops.mesh.primitive_cube_add(size=1)
    obj = bpy.context.active_object
    obj.name = name
    
    # Scale to dimensions (blender cube has size 1, so scale is exact size)
    obj.scale = (width, depth, height)
    
    # Move origin to bottom center instead of true center
    obj.location.z = height / 2.0
    bpy.context.view_layer.update()
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    
    # Shift origin
    bpy.ops.object.origin_set(type='ORIGIN_CURSOR', center='MEDIAN')
    obj.location.z = 0
    
    # Assign material
    mat = create_mat(f"Mat_{name}", color)
    obj.data.materials.append(mat)
    
    return obj

configs = {
    'building_small_A': (1.8, 1.8, 2.0, (0.4, 0.7, 0.4, 1)), # Greenish
    'building_small_B': (1.6, 1.6, 2.5, (0.5, 0.8, 0.5, 1)),
    'building_mid_A': (1.8, 1.8, 4.0, (0.4, 0.5, 0.8, 1)),   # Bluish
    'building_mid_B': (2.0, 1.8, 5.0, (0.5, 0.6, 0.9, 1)),
    'building_tall_A': (2.0, 2.0, 8.0, (0.8, 0.8, 0.8, 1)),  # Greyish
    'building_tall_B': (2.2, 2.2, 10.0, (0.9, 0.9, 0.9, 1)),
    'building_corner_A': (2.0, 2.0, 4.5, (0.8, 0.6, 0.2, 1)),# Yellowish
    'building_corner_B': (2.2, 2.2, 5.5, (0.9, 0.7, 0.3, 1)),
}

for name, (w, d, h, col) in configs.items():
    obj = create_box(name, w, d, h, col)
    
    # Select only this object
    bpy.ops.object.select_all(action='DESELECT')
    obj.select_set(True)
    bpy.context.view_layer.objects.active = obj
    
    # Export
    filepath = os.path.join(export_dir, f"{name}.glb")
    bpy.ops.export_scene.gltf(
        filepath=filepath,
        use_selection=True,
        export_format='GLB',
        export_apply=True,
        export_yup=True
    )
    
    # Clean up
    bpy.ops.object.delete()

print("Basic proxy boxes generated and exported.")
