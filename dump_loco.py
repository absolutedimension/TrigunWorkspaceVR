import zipfile, glob, os
import subprocess
os.makedirs("/tmp/temp_aar_3", exist_ok=True)
for aar in glob.glob(os.path.expanduser("~/.gradle/caches/modules-2/files-2.1/com.meta.spatial/*/0.9.2/*/*.aar")):
    try:
        with zipfile.ZipFile(aar, "r") as z:
            if "classes.jar" in z.namelist():
                z.extract("classes.jar", "/tmp/temp_aar_3")
                with zipfile.ZipFile("/tmp/temp_aar_3/classes.jar", "r") as zc:
                    if "com/meta/spatial/vr/LocomotionSystem.class" in zc.namelist():
                        zc.extract("com/meta/spatial/vr/LocomotionSystem.class", "/tmp/temp_aar_3")
                        subprocess.call(["/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/javap", "-public", "/tmp/temp_aar_3/com/meta/spatial/vr/LocomotionSystem.class"])
    except Exception as e:
        print(e)
