plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.minor.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.minor.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 4
        versionName = "4.0.0"
        buildConfigField("String", "API_BASE_URL", "\"\"")
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    // Release signing credentials are NOT stored in source control.
    // Provide them through environment variables or (preferably, as it is git-ignored)
    // the local.properties file:
    //   MINOR_KEYSTORE_FILE   - path to the keystore (default: app/minor-release.keystore)
    //   MINOR_STORE_PASSWORD  - keystore password
    //   MINOR_KEY_ALIAS       - key alias (default: minor)
    //   MINOR_KEY_PASSWORD    - key password
    val localProps = java.util.Properties().apply {
        val f = rootProject.file("local.properties")
        if (f.exists()) f.inputStream().use { load(it) }
    }
    fun signingValue(key: String, env: String, default: String): String =
        localProps.getProperty(key) ?: System.getenv(env) ?: default

    signingConfigs {
        create("release") {
            storeFile = file(signingValue("minor.keystoreFile", "MINOR_KEYSTORE_FILE", "minor-release.keystore"))
            storePassword = signingValue("minor.storePassword", "MINOR_STORE_PASSWORD", "")
            keyAlias = signingValue("minor.keyAlias", "MINOR_KEY_ALIAS", "minor")
            keyPassword = signingValue("minor.keyPassword", "MINOR_KEY_PASSWORD", "")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    androidResources {
        noCompress += listOf("tflite", "bin")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-service:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.navigation:navigation-compose:2.8.0")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    // On-device AI engine (LiteRT / TFLite)
    implementation("org.tensorflow:tensorflow-lite:2.14.0")
    // Eye-care: camera + face distance
    implementation("androidx.camera:camera-core:1.3.4")
    implementation("androidx.camera:camera-camera2:1.3.4")
    implementation("androidx.camera:camera-lifecycle:1.3.4")
    implementation("androidx.camera:camera-view:1.3.4")
    implementation("com.google.mlkit:face-detection:16.1.0")
}
