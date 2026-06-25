import trimesh
import numpy as np
from PIL import Image

# Create an icosphere with high subdivision
sphere = trimesh.creation.icosphere(subdivisions=4, radius=100.0)

# Flip faces so normals point inwards
sphere.faces = np.fliplr(sphere.faces)

# Compute UV coordinates using spherical mapping
vertices = sphere.vertices
x, y, z = vertices[:, 0], vertices[:, 1], vertices[:, 2]

# Standard Equirectangular mapping:
# u = atan2(z, x) / (2 * pi) + 0.5
# v = asin(y / radius) / pi + 0.5
u = 0.5 + (np.arctan2(z, x) / (2 * np.pi))
v = 0.5 + (np.arcsin(y / 100.0) / np.pi) # Fixed V mapping (no minus sign)

uv = np.column_stack((u, v))

# Create material with the texture
image = Image.open('/Users/deepakkumarrai/Documents/VisualiseDataMR/VisualiseMyData/app/src/main/assets/lab_skybox.jpg')

material = trimesh.visual.material.PBRMaterial(baseColorTexture=image, metallicFactor=0.0, roughnessFactor=1.0)
visual = trimesh.visual.TextureVisuals(uv=uv, image=image, material=material)
sphere.visual = visual

scene = trimesh.Scene(sphere)
scene.export('/Users/deepakkumarrai/Documents/VisualiseDataMR/VisualiseMyData/app/src/main/assets/skybox.glb')
print("Successfully recreated skybox.glb with fixed orientation")
