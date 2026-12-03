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
        // Robolectric's own runtime fetch leaves android-all jars here; reuse them before going online.
        mavenLocal { content { includeModule("org.robolectric", "android-all-instrumented") } }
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
include(":live2d-framework")
project(":live2d-framework").projectDir = file("third_party/live2d/CubismJavaFramework/framework")
