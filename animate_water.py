"""
Animate water planes in an already-open Blender scene.

USAGE:
  1. In Blender: File → Import → glTF 2.0 → select infinit_prospective.glb
  2. Scripting tab → Open this file → Run Script
  3. Wait for bake to finish
  4. File → Export → glTF 2.0 → save as infinit_prospective_water.glb
     Settings: Format=GLB, Apply Modifiers=ON, Animation=ON,
               Shape Keys=ON, Sampling Rate=1, NLA Strips=ON

Water detection: alpha=BLEND material with roughness < 0.15
Water meshes: Plane.001, Plane.008
"""

import bpy
import os

# ── CONFIG ───────────────────────────────────────────────────────────────────
FRAME_START    = 1
FRAME_END      = 60
BAKE_STEP      = 2           # bake every 2nd frame → 30 shape keys

WAVE_HEIGHT    = 0.08
WAVE_WIDTH     = 1.2
WAVE_SPEED     = 0.4
WAVE_HEIGHT_2  = 0.04
WAVE_WIDTH_2   = 0.8
SUBDIV_CUTS    = 6

WATER_BASE_COLOR = (0.02, 0.12, 0.25, 0.75)
WATER_ROUGHNESS  = 0.05
WATER_METALLIC   = 0.2
# ─────────────────────────────────────────────────────────────────────────────


def find_water_objects():
    water = []
    for obj in bpy.context.scene.objects:
        if obj.type != 'MESH':
            continue
        for slot in obj.material_slots:
            mat = slot.material
            if not mat:
                continue
            # Alpha BLEND = water
            if mat.blend_method == 'BLEND':
                water.append(obj)
                break
            # Low roughness principal BSDF fallback
            if mat.use_nodes:
                for node in mat.node_tree.nodes:
                    if node.type == 'BSDF_PRINCIPLED':
                        r = node.inputs.get('Roughness')
                        if r and r.default_value < 0.15:
                            water.append(obj)
                            break

    # Name-based fallback
    if not water:
        for obj in bpy.context.scene.objects:
            if obj.type == 'MESH' and any(k in obj.name.lower() for k in ('water','plane','ocean','lake')):
                water.append(obj)

    print(f"[INFO] Water objects: {[o.name for o in water]}")
    return water


def upgrade_water_material(obj):
    for slot in obj.material_slots:
        mat = slot.material
        if not mat or not mat.use_nodes:
            continue
        mat.blend_method = 'BLEND'
        mat.use_backface_culling = False
        for node in mat.node_tree.nodes:
            if node.type == 'BSDF_PRINCIPLED':
                node.inputs['Base Color'].default_value = WATER_BASE_COLOR
                node.inputs['Roughness'].default_value  = WATER_ROUGHNESS
                node.inputs['Metallic'].default_value   = WATER_METALLIC
                if 'Alpha' in node.inputs:
                    node.inputs['Alpha'].default_value  = WATER_BASE_COLOR[3]
                if 'IOR' in node.inputs:
                    node.inputs['IOR'].default_value    = 1.333
    print(f"[INFO] Material upgraded: {obj.name}")


def subdivide_water(obj, cuts):
    bpy.ops.object.select_all(action='DESELECT')
    obj.select_set(True)
    bpy.context.view_layer.objects.active = obj
    bpy.ops.object.mode_set(mode='EDIT')
    bpy.ops.mesh.select_all(action='SELECT')
    bpy.ops.mesh.subdivide(number_cuts=cuts, smoothness=0)
    bpy.ops.object.mode_set(mode='OBJECT')
    print(f"[INFO] Subdivided {obj.name}: {len(obj.data.vertices)} verts")


def add_wave_modifiers(obj):
    for mod in list(obj.modifiers):
        if mod.type == 'WAVE':
            obj.modifiers.remove(mod)

    w1 = obj.modifiers.new("Wave_X", 'WAVE')
    w1.use_x = True;  w1.use_y = False
    w1.height = WAVE_HEIGHT;  w1.width = WAVE_WIDTH
    w1.speed  = WAVE_SPEED;   w1.use_cyclic = True

    w2 = obj.modifiers.new("Wave_Y", 'WAVE')
    w2.use_x = False; w2.use_y = True
    w2.height = WAVE_HEIGHT_2; w2.width = WAVE_WIDTH_2
    w2.speed  = WAVE_SPEED * 0.7; w2.use_cyclic = True
    w2.start_position_x = 0.5; w2.start_position_y = 0.5
    print(f"[INFO] Wave modifiers added: {obj.name}")


def bake_to_shape_keys(obj, frame_start, frame_end, step):
    scene = bpy.context.scene

    # Remove old shape keys
    if obj.data.shape_keys:
        obj.shape_key_clear()

    # Add Basis
    obj.shape_key_add(name="Basis", from_mix=False)

    frames = list(range(frame_start, frame_end + 1, step))
    shape_keys = []

    print(f"[INFO] Baking {len(frames)} frames for {obj.name} ...")
    for frame in frames:
        scene.frame_set(frame)
        bpy.context.view_layer.update()
        depsgraph = bpy.context.evaluated_depsgraph_get()

        eval_obj  = obj.evaluated_get(depsgraph)
        eval_mesh = bpy.data.meshes.new_from_object(eval_obj)

        sk = obj.shape_key_add(name=f"wave_{frame:03d}", from_mix=False)

        if len(eval_mesh.vertices) == len(sk.data):
            coords = [0.0] * (len(eval_mesh.vertices) * 3)
            eval_mesh.vertices.foreach_get("co", coords)
            sk.data.foreach_set("co", coords)
        else:
            print(f"[WARN] Vert mismatch frame {frame}")

        bpy.data.meshes.remove(eval_mesh)
        shape_keys.append((frame, sk))

        if frame % 10 == 0:
            print(f"  ... frame {frame}/{frame_end}")

    print(f"[INFO] {len(shape_keys)} shape keys baked.")
    return shape_keys


def animate_shape_key_weights(obj, shape_keys, frame_start, frame_end):
    n = len(shape_keys)
    # Zero all weights across full range
    for _, sk in shape_keys:
        sk.value = 0.0
        sk.keyframe_insert("value", frame=frame_start - 1)
        sk.keyframe_insert("value", frame=frame_end + 1)

    for i, (frame, sk) in enumerate(shape_keys):
        prev = shape_keys[i-1][0] if i > 0       else frame_start
        nxt  = shape_keys[(i+1) % n][0] if i < n-1 else frame_end

        sk.value = 0.0; sk.keyframe_insert("value", frame=prev)
        sk.value = 1.0; sk.keyframe_insert("value", frame=frame)
        sk.value = 0.0; sk.keyframe_insert("value", frame=nxt)

    if obj.data.shape_keys.animation_data:
        action = obj.data.shape_keys.animation_data.action
        if action:
            for fc in action.fcurves:
                for kp in fc.keyframe_points:
                    kp.interpolation = 'LINEAR'

    print(f"[INFO] Shape key weights animated: {obj.name}")


def remove_wave_modifiers(obj):
    for mod in list(obj.modifiers):
        if mod.type == 'WAVE':
            obj.modifiers.remove(mod)


def main():
    scene = bpy.context.scene
    scene.frame_start = FRAME_START
    scene.frame_end   = FRAME_END

    water_objects = find_water_objects()
    if not water_objects:
        print("[ERROR] No water objects found!")
        print("        Make sure infinit_prospective.glb is imported in Blender first.")
        return

    for obj in water_objects:
        print(f"\n── {obj.name} ──────────────────────────")
        upgrade_water_material(obj)
        subdivide_water(obj, SUBDIV_CUTS)
        add_wave_modifiers(obj)
        sks = bake_to_shape_keys(obj, FRAME_START, FRAME_END, BAKE_STEP)
        animate_shape_key_weights(obj, sks, FRAME_START, FRAME_END)
        remove_wave_modifiers(obj)

    # Reset to frame 1 and play back so user can see the result
    scene.frame_set(1)

    print(f"""
✅ Water animation baked!

To preview in Blender:
  • Press SPACE in the 3D viewport to play the animation
  • Press Z → Material Preview to see the blue water material

To export:
  File → Export → glTF 2.0
    Format         : GLB
    Apply Modifiers: ON
    Animation      : ON  (Sampling Rate = 1, NLA Strips = ON)
    Shape Keys     : ON   ← CRITICAL for water waves
    Skinning       : ON

Save as: infinit_prospective_water.glb
""")


main()
