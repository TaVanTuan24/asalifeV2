import java.time.zone.ZoneRulesException

plugins {
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.androidKmpLibrary) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.kotlinCompose) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.googleServices) apply false
    alias(libs.plugins.firebaseCrashlytics) apply false
    base
}

val robolectricJvmArgs = listOf(
    "--add-opens=java.base/java.lang=ALL-UNNAMED",
    "--add-opens=java.base/java.lang.reflect=ALL-UNNAMED",
    "--add-opens=java.base/java.io=ALL-UNNAMED",
    "--add-opens=java.base/java.util=ALL-UNNAMED",
    "--add-opens=java.base/java.util.stream=ALL-UNNAMED",
    "--add-opens=java.base/java.nio=ALL-UNNAMED",
    "--add-opens=java.base/sun.nio.ch=ALL-UNNAMED",
    "--add-opens=java.base/java.text=ALL-UNNAMED",
    "--add-opens=java.base/jdk.internal.access=ALL-UNNAMED",
    "--add-exports=java.base/jdk.internal.access=ALL-UNNAMED",
    "--add-opens=java.desktop/java.awt.font=ALL-UNNAMED",
)

// Robolectric's android-all jars come through Gradle (cached by CI) instead of its own
// runtime download from Maven Central, which sometimes dropped and failed every test class.
// One jar per SDK used by @Config / robolectric.properties (26, 33, 36). The names are
// Robolectric 4.17's own: after a Robolectric bump, an offline run fails until they match.
// One configuration per jar: in a shared one Gradle would keep only the highest version.
val robolectricAndroidAll = listOf(
    "8.0.0_r4-robolectric-r1-i7",
    "13-robolectric-9030017-i7",
    "16-robolectric-13921718-i7",
).map { version ->
    configurations.create("robolectricAndroidAll-$version") { isTransitive = false }.also {
        dependencies.add(it.name, "org.robolectric:android-all-instrumented:$version")
    }
}
val robolectricJarsDir = layout.buildDirectory.dir("robolectric-android-all")
val syncRobolectricJars by tasks.registering(Sync::class) {
    from(robolectricAndroidAll)
    into(robolectricJarsDir)
}

subprojects {
    tasks.withType<Test>().configureEach {
        val selectedZone = providers.gradleProperty("testTz").getOrElse("UTC")
        try {
            java.time.ZoneId.of(selectedZone)
        } catch (invalid: ZoneRulesException) {
            throw GradleException("Invalid testTz timezone id: $selectedZone", invalid)
        } catch (invalid: java.time.DateTimeException) {
            throw GradleException("Invalid testTz timezone id: $selectedZone", invalid)
        }
        systemProperty("user.timezone", selectedZone)
        systemProperty("asalife.expectedTestTz", selectedZone)
        inputs.property("testTz", selectedZone)
        jvmArgs(robolectricJvmArgs)
        if (project.path in setOf(":androidApp", ":shared")) {
            dependsOn(syncRobolectricJars)
            systemProperty("robolectric.offline", "true")
            systemProperty("robolectric.dependency.dir", robolectricJarsDir.get().asFile.absolutePath)
        }
    }
}

tasks.named("build").configure {
    dependsOn(":shared:build")
    dependsOn(":androidApp:build")
    dependsOn(":androidApp:lint")
    dependsOn(":shared:testAndroidHostTest")
    dependsOn(":androidApp:testDebugUnitTest")
    dependsOn(":server:build")
}
