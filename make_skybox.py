"""
Create a high-quality HDR skybox from an EXR file and export as GLB.
Run in Blender Scripting tab.
"""

import bpy
import os
import math

# ── CONFIG ───────────────────────────────────────────────────────────────────
HDR_PATH         = "/Users/deepakkumarrai/Downloads/rainforest_trail_4k.exr"
EXPORT_DIR       = "/Users/deepakkumarrai/Documents/VisualiseDataMR/VisualiseMyData/output"
OUTPUT_NAME      = "skybox.glb"
SKY_STRENGTH     = 1.0
ROTATION_Z_DEG   = 0.0
SKY_SPHERE_RADIUS = 500
# ─────────────────────────────────────────────────────────────────────────────


def setup_world_hdr(hdr_image):
    """Wire up World shader: TexCoord → Mapping → EnvTex → Background → Output."""
    world = bpy.context.scene.world
    if not world:
        world = bpy.data.worlds.new("World")
        bpy.context.scene.world = world
    world.use_nodes = True

    nt = world.node_tree
    nt.nodes.clear()

    # Nodes
    tc   = nt.nodes.new("ShaderNodeTexCoord");      tc.location   = (-900, 300)
    mp   = nt.nodes.new("ShaderNodeMapping");       mp.location   = (-680, 300)
    env  = nt.nodes.new("ShaderNodeTexEnvironment");env.location  = (-420, 300)
    bg   = nt.nodes.new("ShaderNodeBackground");    bg.location   = (-120, 300)
    out  = nt.nodes.new("ShaderNodeOutputWorld");   out.location  = ( 120, 300)

    env.image = hdr_image
    mp.inputs["Rotation"].default_value[2] = math.radians(ROTATION_Z_DEG)
    bg.inputs["Strength"].default_value    = SKY_STRENGTH

    # Links
    lk = nt.links
    lk.new(tc.outputs["Generated"],      mp.inputs["Vector"])
    lk.new(mp.outputs["Vector"],         env.inputs["Vector"])
    lk.new(env.outputs["Color"],         bg.inputs["Color"])
    lk.new(bg.outputs["Background"],     out.inputs["Surface"])

    print("[INFO] World HDR shader connected.")


def create_sky_sphere():
    """Large UV sphere with flipped normals — texture visible from inside."""
    # Remove old skybox if present
    for obj in list(bpy.context.scene.objects):
        if obj.name.startswith("SkyboxSphere"):
            bpy.data.objects.remove(obj, do_unlink=True)

    bpy.ops.object.select_all(action='DESELECT')
    bpy.ops.mesh.primitive_uv_sphere_add(
        radius=SKY_SPHERE_RADIUS,
        segments=64,
        ring_count=32,
        location=(0, 0, 0)
    )
    sphere = bpy.context.active_object
    sphere.name = "SkyboxSphere"

    # Flip normals inward
    bpy.ops.object.mode_set(mode='EDIT')
    bpy.ops.mesh.select_all(action='SELECT')
    bpy.ops.mesh.flip_normals()
    bpy.ops.object.mode_set(mode='OBJECT')

    print(f"[INFO] SkyboxSphere created (radius={SKY_SPHERE_RADIUS}).")
    return sphere


def convert_exr_to_jpeg(hdr_image):
    """
    Convert EXR → JPEG using Blender's save_render (handles HDR tonemapping natively).
    """
    jpg_path = HDR_PATH.replace(".exr", "_skybox.jpg")
    if os.path.exists(jpg_path):
        print(f"[INFO] JPEG already exists: {jpg_path}")
        return bpy.data.images.load(jpg_path, check_existing=True)

    scene = bpy.context.scene

    # Store original render settings
    orig_format   = scene.render.image_settings.file_format
    orig_quality  = scene.render.image_settings.quality
    orig_colormode = scene.render.image_settings.color_mode

    # Set JPEG output settings
    scene.render.image_settings.file_format  = 'JPEG'
    scene.render.image_settings.quality      = 92
    scene.render.image_settings.color_mode   = 'RGB'

    # save_render applies view transform + tonemapping automatically
    hdr_image.save_render(jpg_path, scene=scene)

    # Restore original settings
    scene.render.image_settings.file_format  = orig_format
    scene.render.image_settings.quality      = orig_quality
    scene.render.image_settings.color_mode   = orig_colormode

    size_mb = os.path.getsize(jpg_path) / 1024 / 1024
    print(f"[INFO] Saved JPEG: {jpg_path}  ({size_mb:.1f} MB)")

    return bpy.data.images.load(jpg_path, check_existing=True)


def create_skybox_material(hdr_image):
    """
    Unlit emission material using ShaderNodeTexImage + UV coordinates.
    GLB exporter supports TexImage but NOT TexEnvironment.
    """
    # Convert EXR → JPEG for GLB embedding
    jpg_img = convert_exr_to_jpeg(hdr_image)

    name = "SkyboxMat"
    mat = bpy.data.materials.get(name)
    if mat:
        bpy.data.materials.remove(mat)
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    mat.use_backface_culling = False

    nt = mat.node_tree
    nt.nodes.clear()

    # Use UV coordinates (sphere has built-in UV from UV Sphere add)
    uv   = nt.nodes.new("ShaderNodeTexCoord");  uv.location  = (-600, 0)
    tex  = nt.nodes.new("ShaderNodeTexImage");  tex.location = (-350, 0)
    em   = nt.nodes.new("ShaderNodeEmission");  em.location  = (-80,  0)
    out  = nt.nodes.new("ShaderNodeOutputMaterial"); out.location = (180, 0)

    tex.image = jpg_img
    tex.extension = 'REPEAT'
    em.inputs["Strength"].default_value = SKY_STRENGTH

    lk = nt.links
    lk.new(uv.outputs["UV"],         tex.inputs["Vector"])
    lk.new(tex.outputs["Color"],     em.inputs["Color"])
    lk.new(em.outputs["Emission"],   out.inputs["Surface"])

    print("[INFO] Skybox material created (TexImage + UV).")
    return mat


def export_glb(sphere):
    out_path = os.path.join(EXPORT_DIR, OUTPUT_NAME)
    os.makedirs(EXPORT_DIR, exist_ok=True)

    bpy.ops.object.select_all(action='DESELECT')
    sphere.select_set(True)
    bpy.context.view_layer.objects.active = sphere

    bpy.ops.export_scene.gltf(
        filepath=out_path,
        export_format='GLB',
        use_selection=True,
        export_apply=True,
        export_yup=True,
        export_materials='EXPORT',
        export_image_format='JPEG',   # compress EXR → JPEG inside GLB
        export_jpeg_quality=90,
        export_animations=False,
        export_cameras=False,
        export_lights=False,
    )

    size_mb = os.path.getsize(out_path) / 1024 / 1024
    print(f"[INFO] Exported → {out_path}  ({size_mb:.2f} MB)")


def main():
    if not os.path.isfile(HDR_PATH):
        print(f"[ERROR] EXR not found: {HDR_PATH}")
        return

    # 1. Load EXR image
    img = bpy.data.images.load(HDR_PATH, check_existing=True)
    img.colorspace_settings.name = 'Linear Rec.709'
    print(f"[INFO] Loaded: {HDR_PATH}")

    # 2. World shader (viewport preview)
    setup_world_hdr(img)

    # 3. Sphere mesh
    sphere = create_sky_sphere()

    # 4. Material
    mat = create_skybox_material(img)
    sphere.data.materials.clear()
    sphere.data.materials.append(mat)

    # 5. Export
    export_glb(sphere)

    print("\n✅ Skybox GLB ready!")
    print("Meta Spatial SDK:")
    print('  Environment(uri = Uri.parse("skybox.glb"))')


main()
