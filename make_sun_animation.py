"""
Glowing sun with geometry light rays — orbiting inside the skybox.
Light rays = thin emissive cones radiating outward (GLB-compatible).
Run in Blender Scripting tab.
"""

import bpy
import math
import os

# ── CONFIG ───────────────────────────────────────────────────────────────────
FRAME_START     = 1
FRAME_END       = 600          # 600 frames = 1 full slow orbit
ORBIT_RADIUS    = 350
ORBIT_HEIGHT    = 80
SUN_RADIUS      = 18
SUN_COLOR       = (1.0, 0.90, 0.5, 1.0)
SUN_STRENGTH    = 40.0

CORONA_RADIUS   = 28
CORONA_COLOR    = (1.0, 0.55, 0.1, 1.0)
CORONA_STRENGTH = 10.0

# Light rays
NUM_RAYS        = 16           # number of spike rays around the sun
RAY_LENGTH      = 120          # how long each ray extends
RAY_BASE_RADIUS = 3.5          # thickness at sun surface
RAY_COLOR       = (1.0, 0.95, 0.6, 1.0)
RAY_STRENGTH    = 12.0
RAY_ALPHA       = 0.45         # transparency (0=invisible, 1=solid)

# Slow spin of rays around sun axis (makes rays shimmer)
RAY_SELF_SPIN_FRAMES = 200     # rays complete 1 spin every 200 frames

EXPORT_DIR  = "/Users/deepakkumarrai/Documents/VisualiseDataMR/VisualiseMyData/output"
OUTPUT_NAME = "sun_orbit.glb"
# ─────────────────────────────────────────────────────────────────────────────


def purge(names):
    for n in names:
        o = bpy.data.objects.get(n)
        if o:
            bpy.data.objects.remove(o, do_unlink=True)


# ── materials ────────────────────────────────────────────────────────────────

def solid_emission_mat(name, color, strength):
    m = bpy.data.materials.get(name)
    if m: bpy.data.materials.remove(m)
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    nt = m.node_tree; nt.nodes.clear()
    em  = nt.nodes.new("ShaderNodeEmission")
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    em.inputs["Color"].default_value    = color
    em.inputs["Strength"].default_value = strength
    nt.links.new(em.outputs["Emission"], out.inputs["Surface"])
    m.blend_method = 'OPAQUE'
    return m


def transparent_emission_mat(name, color, strength, alpha):
    """Emissive + transparent mix — used for corona and rays."""
    m = bpy.data.materials.get(name)
    if m: bpy.data.materials.remove(m)
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    nt = m.node_tree; nt.nodes.clear()

    em  = nt.nodes.new("ShaderNodeEmission");       em.location  = (-300, 100)
    tr  = nt.nodes.new("ShaderNodeBsdfTransparent");tr.location  = (-300,-100)
    mix = nt.nodes.new("ShaderNodeMixShader");      mix.location = (-80,   0)
    out = nt.nodes.new("ShaderNodeOutputMaterial"); out.location = ( 150,  0)

    em.inputs["Color"].default_value    = color
    em.inputs["Strength"].default_value = strength
    mix.inputs["Fac"].default_value     = alpha

    nt.links.new(tr.outputs["BSDF"],      mix.inputs[1])
    nt.links.new(em.outputs["Emission"],  mix.inputs[2])
    nt.links.new(mix.outputs["Shader"],   out.inputs["Surface"])

    m.blend_method        = 'BLEND'
    m.use_backface_culling = False
    m.show_transparent_back = False
    return m


# ── geometry ─────────────────────────────────────────────────────────────────

def create_sun_core():
    bpy.ops.mesh.primitive_uv_sphere_add(
        radius=SUN_RADIUS, segments=32, ring_count=16,
        location=(ORBIT_RADIUS, 0, ORBIT_HEIGHT)
    )
    obj = bpy.context.active_object
    obj.name = "SunCore"
    obj.data.materials.clear()
    obj.data.materials.append(solid_emission_mat("SunCoreMat", SUN_COLOR, SUN_STRENGTH))
    return obj


def create_corona():
    bpy.ops.mesh.primitive_uv_sphere_add(
        radius=CORONA_RADIUS, segments=32, ring_count=16,
        location=(ORBIT_RADIUS, 0, ORBIT_HEIGHT)
    )
    obj = bpy.context.active_object
    obj.name = "SunCorona"
    obj.data.materials.clear()
    obj.data.materials.append(
        transparent_emission_mat("SunCoronaMat", CORONA_COLOR, CORONA_STRENGTH, 0.55)
    )
    return obj


def create_ray_spike(index, angle_deg, tilt_deg=0):
    """
    Single elongated cone ray pointing outward from sun centre.
    angle_deg = rotation around the radial (sun-facing) axis.
    tilt_deg  = slight vertical tilt variation for depth.
    """
    import bmesh

    # Build a thin cone in edit mode
    mesh = bpy.data.meshes.new(f"RayMesh_{index}")
    bm   = bmesh.new()

    # Cone: tip at +Z (outward), base at origin (sun surface)
    bmesh.ops.create_cone(
        bm,
        cap_ends=True,
        cap_tris=False,
        segments=8,
        radius1=RAY_BASE_RADIUS,   # base (at sun)
        radius2=0.0,               # tip (pointed end)
        depth=RAY_LENGTH,
    )
    bm.to_mesh(mesh)
    bm.free()

    obj = bpy.data.objects.new(f"SunRay_{index:02d}", mesh)
    bpy.context.scene.collection.objects.link(obj)

    # Position: start at sun centre, point outward
    # Default cone axis is Z; rotate so it points radially outward
    angle_rad = math.radians(angle_deg)
    tilt_rad  = math.radians(tilt_deg)

    # Place at sun position
    obj.location = (ORBIT_RADIUS, 0, ORBIT_HEIGHT)

    # Rotate: tilt up/down then spin around Z of the sun-local space
    # We want the cone to point away from sun centre in all directions
    # → rotate around Y by 90° (point along +X), then spin around X
    obj.rotation_euler = (
        math.radians(90) + tilt_rad,   # tip points outward
        0,
        angle_rad                       # spread around the sun
    )

    # Material
    obj.data.materials.clear()
    obj.data.materials.append(
        transparent_emission_mat(
            f"RayMat_{index}",
            RAY_COLOR,
            RAY_STRENGTH * (0.7 + 0.3 * math.cos(angle_rad)),  # vary brightness
            RAY_ALPHA
        )
    )
    return obj


def create_all_rays():
    rays = []
    tilts = [0, 15, -15, 25, -25, 10, -10, 20, -20, 5, -5, 30, -30, 18, -18, 8]
    for i in range(NUM_RAYS):
        angle = (360 / NUM_RAYS) * i
        tilt  = tilts[i % len(tilts)]
        rays.append(create_ray_spike(i, angle, tilt))
    print(f"[INFO] Created {len(rays)} light ray spikes.")
    return rays


# ── pivot & animation ─────────────────────────────────────────────────────────

def make_pivot(name, location=(0, 0, 0)):
    bpy.ops.object.empty_add(type='PLAIN_AXES', location=location)
    p = bpy.context.active_object
    p.name = name
    return p


def parent_objects(children, pivot):
    bpy.ops.object.select_all(action='DESELECT')
    for c in children:
        c.select_set(True)
    pivot.select_set(True)
    bpy.context.view_layer.objects.active = pivot
    bpy.ops.object.parent_set(type='OBJECT', keep_transform=True)


def keyframe_linear(obj, data_path, frame, value):
    setattr(obj, data_path, value)
    obj.keyframe_insert(data_path, frame=frame)


def animate_orbit(pivot):
    """Slow 360° orbit of the whole sun + rays system."""
    scene = bpy.context.scene
    scene.frame_start = FRAME_START
    scene.frame_end   = FRAME_END
    pivot.rotation_mode = 'XYZ'

    scene.frame_set(FRAME_START)
    pivot.rotation_euler = (0, 0, 0)
    pivot.keyframe_insert("rotation_euler", frame=FRAME_START)

    scene.frame_set(FRAME_END)
    pivot.rotation_euler = (0, 0, math.radians(360))
    pivot.keyframe_insert("rotation_euler", frame=FRAME_END)

    if pivot.animation_data and pivot.animation_data.action:
        for fc in pivot.animation_data.action.fcurves:
            for kp in fc.keyframe_points:
                kp.interpolation = 'LINEAR'
            fc.extrapolation = 'LINEAR'

    print(f"[INFO] Orbit: {FRAME_END} frames, 360°")


def animate_ray_spin(ray_pivot):
    """Rays slowly spin around the sun's own axis — creates shimmer."""
    scene = bpy.context.scene
    ray_pivot.rotation_mode = 'XYZ'

    spins = FRAME_END / RAY_SELF_SPIN_FRAMES  # how many full spins

    scene.frame_set(FRAME_START)
    ray_pivot.rotation_euler = (0, 0, 0)
    ray_pivot.keyframe_insert("rotation_euler", frame=FRAME_START)

    scene.frame_set(FRAME_END)
    ray_pivot.rotation_euler = (0, 0, math.radians(360 * spins))
    ray_pivot.keyframe_insert("rotation_euler", frame=FRAME_END)

    if ray_pivot.animation_data and ray_pivot.animation_data.action:
        for fc in ray_pivot.animation_data.action.fcurves:
            for kp in fc.keyframe_points:
                kp.interpolation = 'LINEAR'
            fc.extrapolation = 'LINEAR'

    print(f"[INFO] Ray self-spin: {spins:.1f} rotations over {FRAME_END} frames")


def bake_objects(objects):
    scene = bpy.context.scene
    bpy.ops.object.select_all(action='DESELECT')
    for o in objects:
        o.select_set(True)
        bpy.context.view_layer.objects.active = o

    bpy.ops.nla.bake(
        frame_start=FRAME_START,
        frame_end=FRAME_END,
        step=1,
        only_selected=True,
        visual_keying=True,
        clear_constraints=True,
        clear_parents=False,
        use_current_action=True,
        bake_types={'OBJECT'},
    )
    print(f"[INFO] Baked {len(objects)} objects ({FRAME_START}–{FRAME_END} frames).")


def export_glb(objects):
    out_path = os.path.join(EXPORT_DIR, OUTPUT_NAME)
    os.makedirs(EXPORT_DIR, exist_ok=True)

    bpy.ops.object.select_all(action='DESELECT')
    for o in objects:
        o.select_set(True)
    bpy.context.view_layer.objects.active = objects[0]

    bpy.ops.export_scene.gltf(
        filepath=out_path,
        export_format='GLB',
        use_selection=True,
        export_apply=True,
        export_yup=True,
        export_animations=True,
        export_frame_range=True,
        export_frame_step=1,
        export_nla_strips=True,
        export_bake_animation=True,
        export_anim_single_armature=False,
        export_materials='EXPORT',
        export_image_format='AUTO',
        export_cameras=False,
        export_lights=False,
    )
    size_mb = os.path.getsize(out_path) / 1024 / 1024
    print(f"[INFO] Exported → {out_path}  ({size_mb:.2f} MB)")


# ── MAIN ─────────────────────────────────────────────────────────────────────

def main():
    # Clean old objects
    purge(["SunCore", "SunCorona", "SunPivot", "RayPivot"] +
          [f"SunRay_{i:02d}" for i in range(32)])

    bpy.ops.object.select_all(action='DESELECT')

    # 1. Sun core + corona
    sun    = create_sun_core()
    corona = create_corona()

    # 2. Light rays
    rays = create_all_rays()

    # 3. Ray self-spin pivot (at sun position) — rays spin around sun axis
    ray_pivot = make_pivot("RayPivot", location=(ORBIT_RADIUS, 0, ORBIT_HEIGHT))
    parent_objects(rays, ray_pivot)
    animate_ray_spin(ray_pivot)

    # 4. Main orbit pivot (at origin) — everything orbits together
    orbit_pivot = make_pivot("SunPivot", location=(0, 0, 0))
    parent_objects([sun, corona, ray_pivot], orbit_pivot)
    animate_orbit(orbit_pivot)

    # 5. Bake all real objects (removes pivot dependency for GLB)
    all_objects = [sun, corona] + rays
    print(f"\n[INFO] Baking {len(all_objects)} objects × {FRAME_END} frames ...")
    print("[INFO] This may take 1–3 minutes, please wait ...\n")
    bake_objects(all_objects)

    # 6. Export
    export_glb(all_objects)

    print(f"\n✅ Sun + {NUM_RAYS} light rays exported!")
    print(f"   File: {EXPORT_DIR}/{OUTPUT_NAME}")
    print(f"   {FRAME_END} frames | {NUM_RAYS} rays | orbit r={ORBIT_RADIUS}")


main()
