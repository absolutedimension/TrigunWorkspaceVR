import json
import struct

def inspect_materials(filepath):
    with open(filepath, 'rb') as f:
        magic = f.read(4)
        if magic != b'glTF': return
        f.read(4) # version
        length, = struct.unpack('<I', f.read(4))
        chunk0_len, chunk0_type = struct.unpack('<II', f.read(8))
        json_data = f.read(chunk0_len).decode('utf-8')
        gltf = json.loads(json_data)
        
        materials = gltf.get('materials', [])
        for i, m in enumerate(materials):
            unlit = False
            extensions = m.get('extensions', {})
            if 'KHR_materials_unlit' in extensions:
                unlit = True
            
            pbr = m.get('pbrMetallicRoughness', {})
            baseColorFactor = pbr.get('baseColorFactor', [1,1,1,1])
            print(f"Material {i}: name='{m.get('name', 'N/A')}', unlit={unlit}, baseColor={baseColorFactor}")

inspect_materials('app/src/main/assets/skybox.glb')
