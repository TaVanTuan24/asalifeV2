plugins {
    alias(libs.plugins.androidLibrary)
}

// Vendored Cubism Java Framework 5-r.5. See ../VENDOR_DIFF.md.
// The Core AAR is compileOnly here. androidApp packages the same file so the
// JNI library is not merged twice.
android {
    namespace = "com.live2d.sdk.cubism.framework"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = false
    }
}

dependencies {
    compileOnly(
        files(
            rootProject.file(
                "third_party/live2d/CubismSdkForJava-5-r.5/Core/android/Live2DCubismCore.aar",
            ),
        ),
    )
}
