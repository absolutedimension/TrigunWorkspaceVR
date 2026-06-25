# How to Duplicate a Meta Spatial SDK Project

This guide explains how to safely duplicate an existing Android Studio project for the Meta Quest, ensuring they don't overwrite each other on your headset.

## 1. Copy the Directory
1. Locate your existing project folder (e.g., `MetaSpatialSDKTest`).
2. Copy and paste it to a new location.
3. Rename the copied folder to represent your new feature (e.g., `VisualiseMyData`).

## 2. Update the Application ID
The Application ID is the unique identifier that Meta Quest uses to tell apps apart.
1. Open the new folder in Android Studio.
2. Open the file `app/build.gradle` (or [app/build.gradle.kts](file:///Users/deepakkumarrai/Documents/MetaSpatialSDKTest/app/build.gradle.kts)).
3. Locate the `applicationId` attribute inside the `defaultConfig` block.
4. Change it to a new, unique name (e.g., change `"com.example.spatial"` to `"com.example.spatial.newfeature"`).
5. Click **Sync Now** to apply the gradle changes.

## 3. Update the App Name
To differentiate the new app from the old one in your Quest library:
1. Open [app/src/main/res/values/strings.xml](file:///Users/deepakkumarrai/Documents/MetaSpatialSDKTest/app/src/main/res/values/strings.xml).
2. Locate the `<string name="app_name">` node.
3. Rename the copied folder to represent your new feature (e.g., `VisualiseMyData`).
3. Change the text to reflect your new feature (e.g., `VisualiseMyData`).

## 4. Clean and Rebuild
To drop any old cached files from the original project:
1. Go to `Build` > `Clean Project`.
2. Go to `Build` > `Rebuild Project`.

Your new app is now ready to build and run as a separate application!
