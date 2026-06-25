import sys, struct, json

path = "app/src/main/assets/sciencelab.glb"
out_path = path

with open(path, "rb") as f:
    magic, version, length = struct.unpack('<III', f.read(12))
    
    # Read JSON chunk
    json_chunk_len, json_chunk_type = struct.unpack('<II', f.read(8))
    json_data = f.read(json_chunk_len)
    
    # Read remaining binary chunks
    bin_data = f.read()

# Parse JSON, even with our previous spacing hack
json_str = json_data.decode('utf-8')
data = json.loads(json_str)

# Clean up extensionsRequired
if "extensionsRequired" in data:
    data["extensionsRequired"] = [e for e in data["extensionsRequired"] if str(e).strip() not in ["", "KHR_texture_transform"]]
    if not data["extensionsRequired"]:
        del data["extensionsRequired"]

# Clean up extensionsUsed
if "extensionsUsed" in data:
    data["extensionsUsed"] = [e for e in data["extensionsUsed"] if str(e).strip() not in ["", "KHR_texture_transform"]]
    if not data["extensionsUsed"]:
        del data["extensionsUsed"]

# Clean up materials that use KHR_texture_transform
if "materials" in data:
    for mat in data["materials"]:
        if "pbrMetallicRoughness" in mat:
            pbr = mat["pbrMetallicRoughness"]
            for tex_key in ["baseColorTexture", "metallicRoughnessTexture"]:
                if tex_key in pbr and "extensions" in pbr[tex_key]:
                    if "KHR_texture_transform" in pbr[tex_key]["extensions"]:
                        del pbr[tex_key]["extensions"]["KHR_texture_transform"]
                    if not pbr[tex_key]["extensions"]:
                        del pbr[tex_key]["extensions"]
        if "normalTexture" in mat:
            if "extensions" in mat["normalTexture"]:
                if "KHR_texture_transform" in mat["normalTexture"]["extensions"]:
                    del mat["normalTexture"]["extensions"]["KHR_texture_transform"]
                if not mat["normalTexture"]["extensions"]:
                    del mat["normalTexture"]["extensions"]

# Convert back to JSON
new_json_str = json.dumps(data, separators=(',', ':'))
new_json_data = new_json_str.encode('utf-8')

# Pad JSON data to 4-byte boundary
padding_length = (4 - (len(new_json_data) % 4)) % 4
new_json_data += b' ' * padding_length

# Compute new totally length
new_length = 12 + 8 + len(new_json_data) + len(bin_data)

# Pack everything
with open(out_path, "wb") as f:
    f.write(struct.pack('<III', magic, version, new_length))
    f.write(struct.pack('<II', len(new_json_data), json_chunk_type))
    f.write(new_json_data)
    f.write(bin_data)

print("GLB perfectly cleaned and repacked!")
