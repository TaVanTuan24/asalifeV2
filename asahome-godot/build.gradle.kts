// AsaHome Godot engine host (Wave 0 proof of concept).
// Included only when -Pasahome.godot=true, so default builds, tests and APKs are unchanged.
plugins {
    alias(libs.plugins.androidLibrary)
}

android {
    namespace = "io.github.tavantuan24.asalife.asahome.engine"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = false
        unitTests.isIncludeAndroidResources = true   // review r3: Robolectric activity lifecycle test
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    // Official Godot Engine Android library (MIT), template_release build, from Maven Central.
    api(libs.godot.android)
    api(libs.godot.fragment)
    implementation(libs.serialization.json)
    implementation(libs.coroutines.android)
    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
