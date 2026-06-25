import bpy
import random
import math

# 1. Clear scene
bpy.ops.object.select_all(action='SELECT')
bpy.ops.object.delete()

# 2. Create target export path
export_path = "/Users/deepakkumarrai/Documents/VisualiseDataMR/VisualiseMyData/app/src/main/assets/teaching_avatar.glb"

# 3. Create a simplistic Robot Head / Screen
bpy.ops.mesh.primitive_cube_add(size=0.4, location=(0, 0, 1.5))
head = bpy.context.active_object
head.name = "TeacherAvatar"

# Add materials
mat_case = bpy.data.materials.new(name="RobotCase")
mat_case.use_nodes = True
mat_case.node_tree.nodes["Principled BSDF"].inputs[0].default_value = (0.2, 0.2, 0.2, 1) # Dark grey
head.data.materials.append(mat_case)

# 4. Add a "Mouth" shape key 
# We'll just scale the object on the Z axis as a primitive jaw/mouth movement
basis_key = head.shape_key_add(name="Basis", from_mix=False)
mouth_key = head.shape_key_add(name="MouthOpen", from_mix=False)

# Deform the mesh for the mouth open state (make the cube taller / stretched)
for vert in head.data.vertices:
    if vert.co.z < 0:
        mouth_key.data[vert.index].co.z -= 0.1

# 5. Create an Animation Track (Action) called "Anim_Q1"
action_q1 = bpy.data.actions.new(name="Anim_Q1")
head.data.shape_keys.animation_data_create()
head.data.shape_keys.animation_data.action = action_q1

# Create a data path for the shape key value
data_path = f'key_blocks["MouthOpen"].value'
fcurve = action_q1.fcurves.new(data_path=data_path)

# Generate randomized "talking" keyframes for 100 frames (~3 seconds)
for frame in range(0, 100, 5): # Add a keyframe every 5 frames
    # Random viseme weight
    mouth_val = random.uniform(0.0, 1.0)
    # Ensure it closes sometimes
    if random.random() > 0.7:
        mouth_val = 0.0
    
    fcurve.keyframe_points.insert(frame, mouth_val)

# Add a firm close at the end
fcurve.keyframe_points.insert(100, 0.0)

# Set interpolation to linear for robotic snappy talking
for kp in fcurve.keyframe_points:
    kp.interpolation = 'LINEAR'

# 6. Push the action to NLA (Non-Linear Animation track) so the GLTF exporter captures it perfectly
track = head.data.shape_keys.animation_data.nla_tracks.new()
track.name = "NLA_Track"
track.strips.new("Anim_Q1_Strip", int(action_q1.frame_range[0]), action_q1)

# Ensure the active action is cleared so NLA takes over
head.data.shape_keys.animation_data.action = None

# Set scene frame range
bpy.context.scene.frame_start = 0
bpy.context.scene.frame_end = 100

# 7. Export the GLB
bpy.ops.export_scene.gltf(
    filepath=export_path,
    export_format='GLB',
    use_selection=False,
    export_apply=True,
    export_animations=True,
    export_nla_strips=True,
    export_morph=True
)

print(f"Successfully generated and exported generic teaching avatar to: {export_path}")
print("It includes a baked talking animation called 'Anim_Q1' driven by shape keys.")
