import java.util.Properties

plugins {
    alias(libs.plugins.agp.app)
    alias(libs.plugins.compose.compiler)
}

val versionPropsFile = rootProject.file("version.properties")
val versionProps = Properties().apply {
    if (versionPropsFile.exists()) versionPropsFile.inputStream().use { load(it) }
}

android {
    namespace = "com.ashvalkan.rootmysam"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.ashvalkan.rootmysam"
        minSdk = 33
        targetSdk = 36
        versionCode = versionProps.getProperty("versionCode")?.toIntOrNull() ?: 1
        versionName = versionProps.getProperty("versionName") ?: "0.1.0"
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("keystore/debug.keystore")
            storePassword = "rootmysam"
            keyAlias = "rootmysam"
            keyPassword = "rootmysam"
        }
        create("release") {
            // Same project keystore as debug so release builds can upgrade debug installs in place.
            storeFile = rootProject.file("keystore/debug.keystore")
            storePassword = "rootmysam"
            keyAlias = "rootmysam"
            keyPassword = "rootmysam"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = false
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            // keep native libs uncompressed & page aligned; 16 KB zip alignment is
            // enforced post-build via `zipalign -P 16` (see tools/build-apk.sh)
            useLegacyPackaging = false
            pickFirsts += "lib/arm64-v8a/libandroidx.graphics.path.so"
        }
        resources.excludes += setOf("META-INF/*.kotlin_module", "**/kotlin/**", "DebugProbesKt.bin")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        // lintVitalRelease crashes in PrivateApiDetector on the bundled JDK 26 parser;
        // release packaging does not depend on lint results here.
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
