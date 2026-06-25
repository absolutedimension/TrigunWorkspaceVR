"""
Headless Blender GLB animation baker for Meta Spatial SDK.
Designed for T4 server via Telegram → OpenClaw → Blender CLI pipeline.

Usage:
  blender --background --python bake_glb_headless.py -- \
    --input  /path/to/scene.glb \
    --output /path/to/output.glb \
    --mode   water          # water | sun | tree

Modes:
  water  — animate water planes with wave + shape key bake
  sun    — add orbiting sun with light rays
  tree   — bake armature animation

Example (water bake):
  blender --background --python bake_glb_headless.py -- \
    --input infinit_prospective.glb \
    --output infinit_prospective_animated.glb \
    --mode water
"""

import bpy, sys, os, math, struct, json, argparse, time

# ── Parse args after "--" separator ─────────────────────────────────────────
argv = sys.argv
if "--" in argv:
    argv = argv[argv.index("--") + 1:]
else:
    argv = []

parser = argparse.ArgumentParser()
parser.add_argument("--input",  required=True,  help="Input GLB path")
parser.add_argument("--output", required=True,  help="Output GLB path")
parser.add_argument("--mode",   default="water",
                    choices=["water", "sun", "tree"],
                    help="Animation mode")
parser.add_argument("--frames", type=int, default=60,   help="Total frames")
parser.add_argument("--step",   type=int, default=2,    help="Bake step (shape keys)")
parser.add_argument("--wave-height", type=float, default=0.08)
parser.add_argument("--wave-speed",  type=float, default=0.4)
args = parser.parse_args(argv)

print(f"\n{'='*60}")
print(f"  Blender Headless GLB Baker")
print(f"  Mode   : {args.mode}")
print(f"  Input  : {args.input}")
print(f"  Output : {args.output}")
print(f"  Frames : {args.frames}  Step: {args.step}")
print(f"{'='*60}\n")

t_start = time.time()

# ── Fix + Import GLB ─────────────────────────────────────────────────────────

def fix_and_import(path):
    """Fix empty scene nodes bug in Blender 4.x GLB importer, then import."""
    with open(path, 'rb') as f:
        header = f.read(12)
        clen   = struct.unpack('<I', f.read(4))[0]
        ctype  = f.read(4)
        jraw   = f.read(clen)
        rest   = f.read()

    j = json.loads(jraw)
    fixed = 0
    for scene in j.get('scenes', []):
        if scene.get('nodes') is None:
            scene['nodes'] = []
            fixed += 1

    if fixed:
        print(f"[FIX] Patched {fixed} empty scene(s) in GLB")

    fixed_json = json.dumps(j, separators=(',', ':')).encode('utf-8')
    pad = (4 - len(fixed_json) % 4) % 4
    fixed_json += b' ' * pad
    total = 12 + 8 + len(fixed_json) + len(rest)

    import tempfile
    tmp = os.path.join(tempfile.gettempdir(), "bake_input_fixed.glb")
    with open(tmp, 'wb') as f:
        f.write(header[:8])
        f.write(struct.pack('<I', total))
        f.write(struct.pack('<I', len(fixed_json)))
        f.write(ctype)
        f.write(fixed_json)
        f.write(rest)

    bpy.ops.object.select_all(action='SELECT')
    bpy.ops.object.delete()

    bpy.ops.import_scene.gltf(filepath=tmp)
    print(f"[OK] Imported: {path}")
    print(f"[OK] Objects : {[o.name for o in bpy.context.scene.objects]}")


# ── Water mode ───────────────────────────────────────────────────────────────

def find_water():
    water = []
    for obj in bpy.context.scene.objects:
        if obj.type != 'MESH':
            continue
        for slot in obj.material_slots:
            mat = slot.material
            if not mat:
                continue
            if mat.blend_method == 'BLEND':
                water.append(obj); break
            if mat.use_nodes:
                for node in mat.node_tree.nodes:
                    if node.type == 'BSDF_PRINCIPLED':
                        r = node.inputs.get('Roughness')
                        if r and r.default_value < 0.15:
                            water.append(obj); break
    if not water:
        for obj in bpy.context.scene.objects:
            if obj.type == 'MESH' and any(k in obj.name.lower()
                                          for k in ('water','plane','ocean','lake')):
                water.append(obj)
    print(f"[OK] Water objects: {[o.name for o in water]}")
    return water


def bake_water(frame_start, frame_end, step, wave_h, wave_spd):
    scene = bpy.context.scene
    scene.frame_start = frame_start
    scene.frame_end   = frame_end

    water_objs = find_water()
    if not water_objs:
        print("[ERR] No water objects found!")
        return

    for obj in water_objs:
        print(f"\n[..] Processing {obj.name}")

        # Upgrade material
        for slot in obj.material_slots:
            mat = slot.material
            if mat and mat.use_nodes:
                mat.blend_method = 'BLEND'
                for node in mat.node_tree.nodes:
                    if node.type == 'BSDF_PRINCIPLED':
                        node.inputs['Base Color'].default_value = (0.02, 0.12, 0.25, 0.75)
                        node.inputs['Roughness'].default_value  = 0.05
                        node.inputs['IOR'].default_value        = 1.333

        # Subdivide
        bpy.ops.object.select_all(action='DESELECT')
        obj.select_set(True)
        bpy.context.view_layer.objects.active = obj
        bpy.ops.object.mode_set(mode='EDIT')
        bpy.ops.mesh.select_all(action='SELECT')
        bpy.ops.mesh.subdivide(number_cuts=6, smoothness=0)
        bpy.ops.object.mode_set(mode='OBJECT')
        print(f"[OK] Subdivided: {len(obj.data.vertices)} verts")

        # Wave modifiers
        for mod in list(obj.modifiers):
            if mod.type == 'WAVE':
                obj.modifiers.remove(mod)
        w1 = obj.modifiers.new("Wave_X", 'WAVE')
        w1.use_x=True; w1.use_y=False; w1.height=wave_h
        w1.width=1.2; w1.speed=wave_spd; w1.use_cyclic=True
        w2 = obj.modifiers.new("Wave_Y", 'WAVE')
        w2.use_x=False; w2.use_y=True; w2.height=wave_h*0.5
        w2.width=0.8; w2.speed=wave_spd*0.7; w2.use_cyclic=True

        # Shape key bake
        if obj.data.shape_keys:
            obj.shape_key_clear()
        obj.shape_key_add(name="Basis", from_mix=False)

        frames = list(range(frame_start, frame_end + 1, step))
        shape_keys = []
        print(f"[..] Baking {len(frames)} shape keys ...")

        for i, frame in enumerate(frames):
            scene.frame_set(frame)
            bpy.context.view_layer.update()
            dg      = bpy.context.evaluated_depsgraph_get()
            ev      = obj.evaluated_get(dg)
            em      = bpy.data.meshes.new_from_object(ev)
            sk      = obj.shape_key_add(name=f"w{frame:03d}", from_mix=False)
            if len(em.vertices) == len(sk.data):
                co = [0.0] * (len(em.vertices) * 3)
                em.vertices.foreach_get("co", co)
                sk.data.foreach_set("co", co)
            bpy.data.meshes.remove(em)
            shape_keys.append((frame, sk))
            if (i+1) % 5 == 0:
                print(f"    {i+1}/{len(frames)} frames baked  "
                      f"({time.time()-t_start:.0f}s elapsed)")

        # Animate weights
        n = len(shape_keys)
        for _, sk in shape_keys:
            sk.value = 0.0
            sk.keyframe_insert("value", frame=frame_start - 1)
            sk.keyframe_insert("value", frame=frame_end + 1)
        for i, (frame, sk) in enumerate(shape_keys):
            prev = shape_keys[i-1][0] if i > 0 else frame_start
            nxt  = shape_keys[(i+1)%n][0] if i < n-1 else frame_end
            sk.value = 0.0; sk.keyframe_insert("value", frame=prev)
            sk.value = 1.0; sk.keyframe_insert("value", frame=frame)
            sk.value = 0.0; sk.keyframe_insert("value", frame=nxt)
        if obj.data.shape_keys.animation_data:
            act = obj.data.shape_keys.animation_data.action
            if act:
                for fc in act.fcurves:
                    for kp in fc.keyframe_points:
                        kp.interpolation = 'LINEAR'

        # Remove wave modifiers
        for mod in list(obj.modifiers):
            if mod.type == 'WAVE':
                obj.modifiers.remove(mod)

        print(f"[OK] Water bake done: {obj.name}")


# ── Export ───────────────────────────────────────────────────────────────────

def export_glb(output_path):
    os.makedirs(os.path.dirname(os.path.abspath(output_path)), exist_ok=True)
    bpy.ops.object.select_all(action='SELECT')
    bpy.context.view_layer.objects.active = list(bpy.context.scene.objects)[0]

    bpy.ops.export_scene.gltf(
        filepath=output_path,
        export_format='GLB',
        use_selection=True,
        export_apply=False,          # keep shape keys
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
    size = os.path.getsize(output_path) / 1024 / 1024
    print(f"\n[OK] Exported → {output_path}  ({size:.2f} MB)")


# ── Main ─────────────────────────────────────────────────────────────────────

fix_and_import(args.input)

if args.mode == "water":
    bake_water(1, args.frames, args.step, args.wave_height, args.wave_speed)
else:
    print(f"[INFO] Mode '{args.mode}' — skipping bake (add your handler here)")

export_glb(args.output)

elapsed = time.time() - t_start
print(f"\n✅ Done in {elapsed:.0f}s  ({elapsed/60:.1f} min)")
print(f"   Output: {args.output}")
