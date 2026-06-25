import json
import struct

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
        
        # Look for scenes/nodes to find translation, and meshes/accessors to find min/max
        try:
            nodes = gltf.get('nodes', [])
            print(f"Total Nodes: {len(nodes)}")
            for i, n in enumerate(nodes):
                scale = n.get('scale', [1, 1, 1])
                translation = n.get('translation', [0, 0, 0])
                # Print all nodes that aren't identity
                if translation != [0,0,0] or scale != [1,1,1]:
                    print(f"Node {i} Name: {n.get('name', 'unnamed')} | Pos: {translation} | Scale: {scale}")

            # Mesh bounds
            accessors = gltf.get('accessors', [])
            for i, acc in enumerate(accessors):
                if 'min' in acc and 'max' in acc:
                    print(f"Accessor {i} min: {acc['min']} max: {acc['max']}")
        except Exception as e:
            print("Error parsing", e)

print("=== infinit_prospective.glb ===")
parse_glb('/Users/deepakkumarrai/Documents/VisualiseDataMR/VisualiseMyData/app/src/main/assets/infinit_prospective.glb')
