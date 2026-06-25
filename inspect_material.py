import zipfile, glob, os, subprocess

out_dir = "/tmp/sdk_inspect"
os.makedirs(out_dir, exist_ok=True)

# Find toolkit AAR
aars = glob.glob(os.path.expanduser("~/.gradle/caches/modules-2/files-2.1/com.meta.spatial/meta-spatial-sdk-toolkit/0.9.2/*/*.aar"))
if not aars:
    print("Could not find meta-spatial-sdk-toolkit AAR")
    exit(1)

aar = aars[0]

with zipfile.ZipFile(aar, "r") as z:
    z.extract("classes.jar", out_dir)
    with zipfile.ZipFile(os.path.join(out_dir, "classes.jar"), "r") as zc:
        # Extract Material class
        name = "com/meta/spatial/toolkit/Material.class"
        if name in zc.namelist():
            zc.extract(name, out_dir)
            subprocess.call(["/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/javap", "-public", os.path.join(out_dir, name)])

        # Also extract MaterialVariant if it exists
        name_mv = "com/meta/spatial/toolkit/MaterialVariant.class"
        if name_mv in zc.namelist():
            zc.extract(name_mv, out_dir)
            subprocess.call(["/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/javap", "-public", os.path.join(out_dir, name_mv)])
