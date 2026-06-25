import zipfile, glob, os, subprocess

out_dir = "/tmp/sdk_inspect"
os.makedirs(out_dir, exist_ok=True)

# Find SDK AAR
aars = glob.glob(os.path.expanduser("~/.gradle/caches/modules-2/files-2.1/com.meta.spatial/meta-spatial-sdk/0.9.2/*/*.aar"))
if not aars:
    print("Could not find meta-spatial-sdk AAR")
    exit(1)

aar = aars[0]

with zipfile.ZipFile(aar, "r") as z:
    z.extract("classes.jar", out_dir)
    with zipfile.ZipFile(os.path.join(out_dir, "classes.jar"), "r") as zc:
        # Inspect Entity
        name = "com/meta/spatial/core/Entity.class"
        if name in zc.namelist():
            zc.extract(name, out_dir)
            print("--- Entity ---")
            subprocess.call(["/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/javap", "-public", os.path.join(out_dir, name)])

        # Inspect Query
        name_q = "com/meta/spatial/core/Query.class"
        if name_q in zc.namelist():
            zc.extract(name_q, out_dir)
            print("\n--- Query ---")
            subprocess.call(["/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/javap", "-public", os.path.join(out_dir, name_q)])
