#!/usr/bin/env python3
"""Generate physics GLB assets for the Lorentz Force module."""
import trimesh
import numpy as np
import os

ASSETS_DIR = "/Users/deepakkumarrai/Documents/MetaSpatialSDKTest/app/src/main/assets"

def make_arrow(color, length=1.0, shaft_r=0.02, head_r=0.06, head_h=0.15):
    """Create a 3D arrow mesh (cylinder shaft + cone tip) pointing along +Z."""
    shaft_len = length - head_h
    shaft = trimesh.creation.cylinder(radius=shaft_r, height=shaft_len, sections=16)
    shaft.apply_translation([0, 0, shaft_len / 2])
    
    tip = trimesh.creation.cone(radius=head_r, height=head_h, sections=16)
    tip.apply_translation([0, 0, shaft_len + head_h / 2])
    
    arrow = trimesh.util.concatenate([shaft, tip])
    r, g, b = color
    arrow.visual.face_colors = [r, g, b, 255]
    return arrow

def rotate_to_direction(mesh, direction):
    """Rotate mesh from default +Z to the target direction."""
    z_axis = np.array([0, 0, 1.0])
    d = np.array(direction, dtype=float)
    d = d / np.linalg.norm(d)
    
    v = np.cross(z_axis, d)
    c = np.dot(z_axis, d)
    if np.linalg.norm(v) > 1e-6:
        s = np.linalg.norm(v)
        vx = np.array([[0, -v[2], v[1]], [v[2], 0, -v[0]], [-v[1], v[0], 0]])
        R = np.eye(3) + vx + vx @ vx * ((1 - c) / (s * s))
        mat = np.eye(4)
        mat[:3, :3] = R
        mesh.apply_transform(mat)
    elif c < 0:
        mat = np.eye(4)
        mat[2, 2] = -1
        mat[1, 1] = -1
        mesh.apply_transform(mat)
    return mesh

def gen_particle():
    """Gold sphere with a helix trail made from small spheres."""
    parts = []
    
    # Main particle sphere
    sphere = trimesh.creation.icosphere(subdivisions=3, radius=0.12)
    sphere.visual.face_colors = [255, 215, 0, 255]  # Gold
    
    # Helix trail: chain of small spheres along a helical path
    t = np.linspace(0, 6 * np.pi, 60)
    R = 0.8
    pitch = 0.15
    
    for i, ti in enumerate(t):
        x = R * np.cos(ti)
        y = R * np.sin(ti)
        z = pitch * ti
        
        # Trail gets smaller and more transparent toward the tail
        frac = 1.0 - (i / len(t))
        r = 0.01 + 0.02 * frac
        alpha = int(100 + 155 * frac)
        
        dot = trimesh.creation.icosphere(subdivisions=1, radius=r)
        dot.apply_translation([x, y, z])
        dot.visual.face_colors = [255, 140, 0, alpha]
        parts.append(dot)
    
    # Position main sphere at start of helix
    sphere.apply_translation([R, 0, 0])
    parts.insert(0, sphere)
    
    combined = trimesh.util.concatenate(parts)
    scene = trimesh.Scene([combined])
    path = os.path.join(ASSETS_DIR, "phy01_particle.glb")
    scene.export(path, file_type="glb")
    print(f"✅ {path}")

def gen_bfield():
    """5x5 grid of small blue arrows pointing up (+Y)."""
    arrows = []
    for ix in range(-2, 3):
        for iz in range(-2, 3):
            arrow = make_arrow(color=[91, 140, 255], length=0.4, shaft_r=0.008, head_r=0.025, head_h=0.08)
            # Rotate to point along +Y (up) — default is +Z, so rotate -90 deg around X
            rot = trimesh.transformations.rotation_matrix(np.radians(-90), [1, 0, 0])
            arrow.apply_transform(rot)
            arrow.apply_translation([ix * 0.4, 0, iz * 0.4])
            arrows.append(arrow)
    
    grid = trimesh.util.concatenate(arrows)
    scene = trimesh.Scene([grid])
    path = os.path.join(ASSETS_DIR, "phy01_bfield.glb")
    scene.export(path, file_type="glb")
    print(f"✅ {path}")

def gen_arrow_v():
    """Green velocity vector arrow pointing along +X."""
    arrow = make_arrow(color=[0, 255, 136], length=1.0)
    rotate_to_direction(arrow, [1, 0, 0])
    arrow.apply_translation([0, 0.5, 0])
    
    scene = trimesh.Scene([arrow])
    path = os.path.join(ASSETS_DIR, "phy01_arrow_v.glb")
    scene.export(path, file_type="glb")
    print(f"✅ {path}")

def gen_arrow_b():
    """Blue B-field vector arrow pointing along +Y (up)."""
    arrow = make_arrow(color=[91, 140, 255], length=1.0)
    rotate_to_direction(arrow, [0, 1, 0])
    
    scene = trimesh.Scene([arrow])
    path = os.path.join(ASSETS_DIR, "phy01_arrow_b.glb")
    scene.export(path, file_type="glb")
    print(f"✅ {path}")

def gen_arrow_f():
    """Red force vector arrow pointing along +Z (F = v × B)."""
    arrow = make_arrow(color=[255, 77, 77], length=1.0)
    # Keep pointing along +Z (default)
    arrow.apply_translation([0, 0.5, 0])
    
    scene = trimesh.Scene([arrow])
    path = os.path.join(ASSETS_DIR, "phy01_arrow_f.glb")
    scene.export(path, file_type="glb")
    print(f"✅ {path}")

def gen_rhr_hand():
    """Right Hand Rule schematic: 3 perpendicular colored arrows from origin."""
    # Index finger → velocity (green, along +X)
    finger_v = make_arrow(color=[0, 255, 136], length=0.6, shaft_r=0.015, head_r=0.04, head_h=0.1)
    rotate_to_direction(finger_v, [1, 0, 0])
    
    # Middle finger → B field (blue, along +Z)
    finger_b = make_arrow(color=[91, 140, 255], length=0.6, shaft_r=0.015, head_r=0.04, head_h=0.1)
    # Already points along +Z
    
    # Thumb → Force (red, along +Y up)
    finger_f = make_arrow(color=[255, 77, 77], length=0.6, shaft_r=0.015, head_r=0.04, head_h=0.1)
    rotate_to_direction(finger_f, [0, 1, 0])
    
    # Small white origin sphere
    origin = trimesh.creation.icosphere(subdivisions=2, radius=0.04)
    origin.visual.face_colors = [255, 255, 255, 200]
    
    hand = trimesh.util.concatenate([finger_v, finger_b, finger_f, origin])
    hand.apply_translation([0.5, 0.3, 0.5])
    
    scene = trimesh.Scene([hand])
    path = os.path.join(ASSETS_DIR, "phy01_rhr_hand.glb")
    scene.export(path, file_type="glb")
    print(f"✅ {path}")

if __name__ == "__main__":
    print("Generating Lorentz Force GLB assets...")
    gen_particle()
    gen_bfield()
    gen_arrow_v()
    gen_arrow_b()
    gen_arrow_f()
    gen_rhr_hand()
    print("\n🎉 All 6 Lorentz Force assets generated!")
