import zipfile, glob, os
import subprocess

out_dir = "/tmp/sdk_inspect"
os.makedirs(out_dir, exist_ok=True)

# Find toolkit AAR
aars = glob.glob(os.path.expanduser("~/.gradle/caches/modules-2/files-2.1/com.meta.spatial/meta-spatial-sdk-toolkit/0.9.2/*/*.aar"))
if not aars:
    print("Could not find meta-spatial-sdk-toolkit AAR")
    exit(1)

aar = aars[0]
print(f"Inspecting: {aar}")

with zipfile.ZipFile(aar, "r") as z:
    if "classes.jar" in z.namelist():
        z.extract("classes.jar", out_dir)
        with zipfile.ZipFile(os.path.join(out_dir, "classes.jar"), "r") as zc:
            for name in zc.namelist():
                if name.startswith("com/meta/spatial/toolkit/") and name.endswith(".class"):
                    # Print class name
                    print(name.replace("/", ".").replace(".class", ""))
                    # Optional: Run javap if it looks like what we need
                    if "Text" in name:
                         zc.extract(name, out_dir)
                         print("\n--- Details for " + name + " ---")
                         subprocess.call(["/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/javap", "-public", os.path.join(out_dir, name)])
                         print("-------------------\n")
