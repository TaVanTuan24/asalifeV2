# Cubism Java Framework 5-r.5 vendor diff

Upstream tag `5-r.5` (`c2d420012d004b8e61d4c589bd5c34513122f0ea`).
Java sources under `framework/src` are unchanged. The upstream Gradle wrapper,
root project, and `framework/build.gradle` are not used.

`framework/build.gradle.upstream` is the upstream module script, kept for comparison.

| Setting | Upstream | This repo |
| --- | --- | --- |
| Plugin | `com.android.library` via their root project | `:live2d-framework` using this repo's AGP 9.3.1 |
| compileSdk | 35 (`PROP_COMPILE_SDK_VERSION`) | 37 |
| minSdk | 21 | 26 |
| targetSdk | 35 | not set on the library (app targetSdk stays 36) |
| Java | 1.7 in the upstream script (sources use `@FunctionalInterface`, so they need 8+) | 17 |
| Core | `compileOnly` of `../../Core/android/Live2DCubismCore.aar` | `compileOnly` of `third_party/live2d/CubismSdkForJava-5-r.5/Core/android/Live2DCubismCore.aar` |
| Tests | JUnit and androidTest, which also depend on Core | omitted |
| Manifest | `package` attribute | empty manifest; namespace is set in Gradle |
| Native build | none | none (no CMake, JNI, or NDK) |

`androidApp` depends on this module and on the Core AAR directly (`implementation`), so `libLive2DCubismCoreJNI.so` is packaged once. The framework module does not use `implementation` for the AAR, because that would merge the same JNI library a second time.
