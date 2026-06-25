import os
os.environ["OPENCV_IO_ENABLE_OPENEXR"] = "1"
import sys
import cv2
import numpy as np

INPUT  = "/Users/deepakkumarrai/Downloads/grasslands_sunset_4k.exr"
OUTPUT = "/Users/deepakkumarrai/Documents/VisualiseDataMR/VisualiseMyData/app/src/main/assets/sky_grasslands.jpg"
TARGET_W = 2048
TARGET_H = 1024

print(f"Loading: {INPUT}")
img = cv2.imread(INPUT, cv2.IMREAD_UNCHANGED)
if img is None:
    print("ERROR: Could not load EXR")
    sys.exit(1)

print(f"Loaded: {img.shape[1]}x{img.shape[0]}, dtype={img.dtype}")

img = img.astype(np.float32)

# Ensure exactly 3 channels (BGR) — strip alpha if present
if len(img.shape) == 2:
    img = cv2.cvtColor(img, cv2.COLOR_GRAY2BGR)
elif img.shape[2] == 4:
    img = img[:, :, :3]
elif img.shape[2] == 1:
    img = cv2.cvtColor(img, cv2.COLOR_GRAY2BGR)

print(f"Channels after fix: {img.shape[2]}")
print(f"Resizing to {TARGET_W}x{TARGET_H}...")
img = cv2.resize(img, (TARGET_W, TARGET_H), interpolation=cv2.INTER_AREA)

# Reinhard tone mapping — converts HDR float to proper LDR colours
print("Tone mapping (Reinhard)...")
tonemap = cv2.createTonemapReinhard(gamma=1.8, intensity=0.0, light_adapt=0.8, color_adapt=0.0)
ldr = tonemap.process(img)
ldr = np.clip(ldr * 1.4, 0.0, 1.0)  # slight exposure boost

out = (ldr * 255).astype(np.uint8)
cv2.imwrite(OUTPUT, out, [cv2.IMWRITE_JPEG_QUALITY, 90])

kb = os.path.getsize(OUTPUT) / 1024
print(f"Saved: {OUTPUT}  ({kb:.0f} KB)")
print("Ready for Blender step.")
