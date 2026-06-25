import bpy
import math
import os

# --- Configuration ---
# Set this to the exact path of your Android project assets folder
EXPORT_DIR = "/Users/deepakkumarrai/Documents/MetaSpatialSDKTest/app/src/main/assets"

# Ensure directory exists
if not os.path.exists(EXPORT_DIR):
    os.makedirs(EXPORT_DIR)

def clear_scene():
    """Delete all existing objects in the scene."""
    bpy.ops.object.select_all(action='SELECT')
    bpy.ops.object.delete()

def create_emission_material(name, hex_color):
    """Create a simple glowing emission material compatible with GLTF export."""
    mat = bpy.data.materials.new(name=name)
    mat.use_nodes = True
    nodes = mat.node_tree.nodes
    links = mat.node_tree.links
    
    # Clear default nodes
    nodes.clear()
    
    # Create Emission and Output nodes
    node_emission = nodes.new(type='ShaderNodeBsdfPrincipled')
    node_out = nodes.new(type='ShaderNodeOutputMaterial')
    
    # Convert Hex to RGB (Blender uses linear color space, so we approximate or use raw RGB)
    h = hex_color.lstrip('#')
    rgb = tuple(int(h[i:i+2], 16)/255.0 for i in (0, 2, 4))
    rgba = (rgb[0], rgb[1], rgb[2], 1.0)
    
    node_emission.inputs['Base Color'].default_value = rgba
    node_emission.inputs['Emission Color'].default_value = rgba
    node_emission.inputs['Emission Strength'].default_value = 2.0
    
    # Link nodes
    links.new(node_emission.outputs['BSDF'], node_out.inputs['Surface'])
    return mat

def create_arrow(name, color_hex, length=1.0, direction="Z"):
    """Create a 3D arrow facing a specific direction."""
    shaft_rad = 0.02
    head_rad = 0.06
    head_len = 0.15
    shaft_len = length - head_len
    
    # Create shaft
    bpy.ops.mesh.primitive_cylinder_add(radius=shaft_rad, depth=shaft_len, location=(0, 0, shaft_len/2))
    shaft = bpy.context.active_object
    shaft.name = f"{name}_shaft"
    
    # Create head
    bpy.ops.mesh.primitive_cone_add(radius1=head_rad, depth=head_len, location=(0, 0, shaft_len + head_len/2))
    head = bpy.context.active_object
    head.name = f"{name}_head"
    
    # Join them
    bpy.ops.object.select_all(action='DESELECT')
    shaft.select_set(True)
    head.select_set(True)
    bpy.context.view_layer.objects.active = shaft
    bpy.ops.object.join()
    
    arrow = bpy.context.active_object
    arrow.name = name
    
    # Apply material
    mat = create_emission_material(f"Mat_{name}", color_hex)
    arrow.data.materials.append(mat)
    
    # Rotate based on direction
    if direction == "X":
        arrow.rotation_euler = (0, math.radians(90), 0)
    elif direction == "Y":
        arrow.rotation_euler = (math.radians(-90), 0, 0)
    
    bpy.ops.object.transform_apply(location=False, rotation=True, scale=False)
    return arrow

def export_glb(filename):
    """Export the currently selected objects to a GLB file."""
    filepath = os.path.join(EXPORT_DIR, filename)
    bpy.ops.export_scene.gltf(
        filepath=filepath,
        export_format='GLB',
        use_selection=True,
        export_apply=True, # Apply modifiers
        export_materials='EXPORT'
    )
    print(f"Exported: {filepath}")

# ==========================================
# 1. Generate Velocity Arrow (phy01_arrow_v)
# ==========================================
clear_scene()
v_arrow = create_arrow("phy01_arrow_v", "#00FF88", length=1.0, direction="X")
v_arrow.select_set(True)
export_glb("phy01_arrow_v.glb")

# ==========================================
# 2. Generate B-Field Arrow (phy01_arrow_b)
# ==========================================
clear_scene()
b_arrow = create_arrow("phy01_arrow_b", "#5B8CFF", length=1.0, direction="Y")
b_arrow.select_set(True)
export_glb("phy01_arrow_b.glb")

# ==========================================
# 3. Generate Force Arrow (phy01_arrow_f)
# ==========================================
clear_scene()
f_arrow = create_arrow("phy01_arrow_f", "#FF4D4D", length=1.0, direction="Z")
f_arrow.select_set(True)
export_glb("phy01_arrow_f.glb")

# ==========================================
# 4. Generate Particle (phy01_particle)
# ==========================================
clear_scene()
bpy.ops.mesh.primitive_uv_sphere_add(radius=0.12, location=(0, 0, 0))
particle = bpy.context.active_object
particle.name = "phy01_particle"
mat_gold = create_emission_material("Mat_Gold", "#FFD700")
particle.data.materials.append(mat_gold)
particle.select_set(True)
export_glb("phy01_particle.glb")

# ==========================================
# 5. Generate B-Field Grid (phy01_bfield)
# ==========================================
clear_scene()
b_grid_arrow = create_arrow("GridArrow", "#5B8CFF", length=0.4, direction="Y")
# Add array modifiers for grid
mod1 = b_grid_arrow.modifiers.new("ArrayX", 'ARRAY')
mod1.count = 5
mod1.use_relative_offset = False
mod1.use_constant_offset = True
mod1.constant_offset_displace = (0.4, 0, 0)

mod2 = b_grid_arrow.modifiers.new("ArrayZ", 'ARRAY')
mod2.count = 5
mod2.use_relative_offset = False
mod2.use_constant_offset = True
mod2.constant_offset_displace = (0, 0, 0.4)

# Center the grid at origin
b_grid_arrow.location = (-0.8, 0, -0.8)

b_grid_arrow.select_set(True)
export_glb("phy01_bfield.glb")

print("✅ All Lorentz Force GLB assets perfectly generated and exported!")
