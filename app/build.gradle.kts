plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.meta.spatial.plugin")
}

android {
    namespace = "com.example.spatial"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.trigunai.visualisemydata"
        minSdk = 29
        targetSdk = 34
        versionCode = 30
        versionName = "1.3.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            storeFile = file("../trigunai.jks")
            storePassword = "TrigunAI2026!"
            keyAlias = "trigunai"
            keyPassword = "TrigunAI2026!"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        viewBinding = true
        compose = true
    }

    aaptOptions {
        noCompress("glb", "glTF", "bin", "png", "jpg")
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    
    // Compose
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.0")

    // Media3 (ExoPlayer)
    implementation("androidx.media3:media3-exoplayer:1.2.1")
    implementation("androidx.media3:media3-ui:1.2.1")
    implementation("androidx.media3:media3-common:1.2.1")
    
    // Meta Spatial SDK
    implementation("com.meta.spatial:meta-spatial-sdk:0.9.2")
    implementation("com.meta.spatial:meta-spatial-sdk-toolkit:0.9.2")
    implementation("com.meta.spatial:meta-spatial-sdk-vr:0.9.2")
    implementation("com.meta.spatial:meta-spatial-sdk-hotreload:0.9.2")
    
    // OkHttp for WebSocket
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // WebKit for local asset loading
    implementation("androidx.webkit:webkit:1.9.0")
}
