#!/bin/bash

echo "=========================================="
echo "    Meta Spatial App Build Helper"
echo "=========================================="

# 1. Setup JAVA_HOME
if [ -z "$JAVA_HOME" ]; then
    echo "Checking for Java..."
    
    # Try classic locations
    POTENTIAL_JDKS=(
        "/Applications/Android Studio.app/Contents/jbr/Contents/Home"
        "/Applications/Android Studio.app/Contents/jre/Contents/Home"
        "/Library/Java/JavaVirtualMachines/jdk-17.jdk/Contents/Home"
        "/usr/libexec/java_home"
    )

    for path in "${POTENTIAL_JDKS[@]}"; do
        if [ "$path" == "/usr/libexec/java_home" ]; then
             JH=$(/usr/libexec/java_home 2>/dev/null)
             if [ ! -z "$JH" ]; then
                export JAVA_HOME="$JH"
                break
             fi
        elif [ -d "$path" ]; then
            export JAVA_HOME="$path"
            break
        fi
    done
fi

if [ -z "$JAVA_HOME" ]; then
    echo ""
    echo "❌ ERROR: JAVA_HOME is not set and could not be auto-detected."
    echo ""
    echo "Please find your Java installation (running 'java -version' might help)"
    echo "and run this script again like this:"
    echo ""
    echo "  export JAVA_HOME=\"/path/to/your/jdk\""
    echo "  ./build_app.sh"
    echo ""
    exit 1
fi

echo "✅ Using JAVA_HOME: $JAVA_HOME"

# 2. Check SDK
if [ ! -f "local.properties" ]; then
   echo "⚠️  local.properties not found. Creating default..."
   echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties
fi

# 3. Build using Gradle Wrapper
echo "🚀 Starting Build: ./gradlew assembleDebug"
chmod +x ./gradlew
./gradlew assembleDebug

if [ $? -eq 0 ]; then
    echo ""
    echo "✅ BUILD SUCCESSFUL!"
    echo "APK located at: app/build/outputs/apk/debug/app-debug.apk"
    echo "To install, connect headset and run: adb install -r app/build/outputs/apk/debug/app-debug.apk"
else
    echo ""
    echo "❌ BUILD FAILED."
    echo "Check the logs above."
fi
