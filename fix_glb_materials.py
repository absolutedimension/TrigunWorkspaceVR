import json
import struct
import os

def make_glb_double_sided(filepath, outpath):
    with open(filepath, 'rb') as f:
        magic = f.read(4)
        if magic != b'glTF':
            print("Not a valid GLB")
            return
        version, length = struct.unpack('<II', f.read(8))
        
        chunk0_len, chunk0_type = struct.unpack('<II', f.read(8))
        if chunk0_type != 0x4E4F534A: # 'JSON'
            print("Chunk 0 is not JSON")
            return
        
        json_data = f.read(chunk0_len)
        
        # padding byte might exist, read until next chunk or EOF
        # To rebuild GLB, we need all chunks.
        # simpler way is to just read the JSON, modify it, and rewrite the GLB.
        
    gltf = json.loads(json_data.decode('utf-8'))
    materials = gltf.get('materials', [])
    modified = False
    for mat in materials:
        if not mat.get('doubleSided', False):
            mat['doubleSided'] = True
            modified = True
            
    if modified:
        print("Modified materials to be double sided.")
    else:
        print("Materials were already double sided.")
        
    new_json_data = json.dumps(gltf).encode('utf-8')
    # add padding to 4 byte alignment
    padding = (4 - (len(new_json_data) % 4)) % 4
    new_json_data += b' ' * padding
    
    with open(filepath, 'rb') as f:
        f.read(12) # skip header
        f.read(8) # skip chunk 0 header
        f.read(chunk0_len) # skip chunk 0 data
        binary_chunks = f.read() # read the rest of the file (chunk 1, etc)
        
    new_length = 12 + 8 + len(new_json_data) + len(binary_chunks)
    
    with open(outpath, 'wb') as f:
        f.write(b'glTF')
        f.write(struct.pack('<II', 2, new_length))
        f.write(struct.pack('<II', len(new_json_data), 0x4E4F534A))
        f.write(new_json_data)
        f.write(binary_chunks)
        
    print(f"Saved modified GLB to {outpath}")

make_glb_double_sided('app/src/main/assets/office.glb', 'app/src/main/assets/office_fixed.glb')
