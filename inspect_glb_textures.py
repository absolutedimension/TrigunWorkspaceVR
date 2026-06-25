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
        
        print(f"=== GLB Textures: {filepath} ===")
        
        images = gltf.get('images', [])
        textures = gltf.get('textures', [])
        materials = gltf.get('materials', [])
        
        print(f"\nImages ({len(images)}):")
        for i, img in enumerate(images):
            print(f"  Image {i}: {img.get('name', 'unnamed')} | URI: {img.get('uri', 'embedded')}")

        print(f"\nMaterials with Textures:")
        for i, m in enumerate(materials):
            name = m.get('name', 'unnamed')
            pbr = m.get('pbrMetallicRoughness', {})
            base_tex = pbr.get('baseColorTexture', {})
            if base_tex:
                tex_idx = base_tex.get('index')
                img_idx = textures[tex_idx].get('source')
                img_name = images[img_idx].get('name', 'unnamed')
                print(f"  Material {i}: {name} -> Texture {tex_idx} -> Image {img_idx} ({img_name})")

if __name__ == "__main__":
    if len(sys.argv) > 1:
        parse_glb(sys.argv[1])
    else:
        parse_glb('/Users/deepakkumarrai/Documents/VisualiseDataMR/VisualiseMyData/app/src/main/assets/infinit_prospective.glb')
