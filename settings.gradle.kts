pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "AsaLife"
include(":androidApp")
include(":shared")
include(":server")

val live2dCore = file("third_party/live2d/CubismSdkForJava-5-r.5/Core/android/Live2DCubismCore.aar")
if (!live2dCore.isFile) {
    throw GradleException(
        "Missing Live2D Cubism Core at ${live2dCore.path}. " +
            "Place the Live2DCubismCore.aar you downloaded after accepting the Live2D license. " +
            "This build does not download Cubism Core.",
    )
}
// AsaHome Godot engine PoC. Off by default so normal builds, tests and APKs do not change.
if (providers.gradleProperty("asahome.godot").orNull == "true") {
    include(":asahome-godot")
}
include(":live2d-framework")
project(":live2d-framework").projectDir = file("third_party/live2d/CubismJavaFramework/framework")
