import json
import struct
import sys

def parse_glb(filepath):
    with open(filepath, 'rb') as f:
        magic = f.read(4)
        if magic != b'glTF':
            print("Not a valid GLB")
            return
        version, length = struct.unpack('<II', f.read(8))
        chunk0_len, chunk0_type = struct.unpack('<II', f.read(8))
        if chunk0_type != 0x4E4F534A: # 'JSON'
            return
        json_data = f.read(chunk0_len).decode('utf-8')
        gltf = json.loads(json_data)
        
        print(f"=== GLB Info: {filepath} ===")
        
        # Materials
        materials = gltf.get('materials', [])
        print(f"\nMaterials ({len(materials)}):")
        for i, m in enumerate(materials):
            name = m.get('name', 'unnamed')
            pbr = m.get('pbrMetallicRoughness', {})
            base_color = pbr.get('baseColorFactor', [1,1,1,1])
            print(f"  Material {i}: {name} | Color: {base_color}")

        # Meshes
        meshes = gltf.get('meshes', [])
        print(f"\nMeshes ({len(meshes)}):")
        for i, mesh in enumerate(meshes):
            name = mesh.get('name', 'unnamed')
            primitives = mesh.get('primitives', [])
            mat_indices = [p.get('material') for p in primitives]
            print(f"  Mesh {i}: {name} | Materials: {mat_indices}")

        # Nodes
        nodes = gltf.get('nodes', [])
        print(f"\nNodes ({len(nodes)}):")
        for i, node in enumerate(nodes):
            name = node.get('name', 'unnamed')
            mesh_idx = node.get('mesh')
            if mesh_idx is not None:
                print(f"  Node {i}: {name} | Meshes: {mesh_idx}")

if __name__ == "__main__":
    if len(sys.argv) > 1:
        parse_glb(sys.argv[1])
    else:
        parse_glb('/Users/deepakkumarrai/Documents/VisualiseDataMR/VisualiseMyData/app/src/main/assets/infinit_prospective.glb')
