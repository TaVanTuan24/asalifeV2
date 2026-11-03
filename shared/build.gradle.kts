import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import org.jetbrains.kotlin.gradle.tasks.CInteropProcess
import org.jetbrains.kotlin.gradle.tasks.KotlinNativeCompile
import org.jetbrains.kotlin.gradle.tasks.KotlinNativeLink
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.kotlinCompose)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

val linuxHost = System.getProperty("os.name").lowercase().contains("linux")

fun isAppleBuildAction(taskName: String): Boolean {
    val lower = taskName.lowercase()
    val apple = lower.contains("iosarm64") || lower.contains("iossimulatorarm64") || lower.contains("iosx64")
    if (!apple) return false
    return lower.contains("compile") ||
        lower.contains("link") ||
        lower.contains("ksp") ||
        lower.contains("cinterop") ||
        lower.contains("test") ||
        lower.contains("commonize")
}

kotlin {
    jvmToolchain(21)
    android {
        namespace = "io.github.tavantuan24.asalife.shared"
        compileSdk = libs.versions.compileSdk.get().toInt()
        minSdk = libs.versions.minSdk.get().toInt()
        androidResources {
            enable = true
        }
        withHostTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            isIncludeAndroidResources = true
        }
    }

    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.runtime.saveable)
            implementation(libs.compose.foundation)
            implementation(libs.compose.foundation.layout)
            implementation(libs.compose.ui)
            implementation(libs.compose.ui.tooling.preview)
            implementation(libs.compose.components.resources)
            implementation(libs.material3)
            implementation(libs.navigation.compose)
            implementation(libs.lifecycle.viewmodel)
            implementation(libs.lifecycle.viewmodel.compose)
            implementation(libs.lifecycle.runtime.compose)
            implementation(libs.room.runtime)
            implementation(libs.sqlite.bundled)
            implementation(libs.coroutines.core)
            implementation(libs.serialization.json)
            implementation(libs.datetime)
        }
        androidMain.dependencies {
            implementation(libs.coroutines.android)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.coroutines.test)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.kotlin.test.junit)
            implementation(libs.junit)
            implementation(libs.robolectric)
            implementation(libs.androidx.test.core)
        }
    }

    if (linuxHost) {
        targets.withType<KotlinNativeTarget>().configureEach {
            compilations.configureEach {
                compileTaskProvider.configure { enabled = false }
            }
            binaries.configureEach {
                linkTaskProvider.configure { enabled = false }
            }
        }
    }
}

dependencies {
    add("kspAndroid", libs.room.compiler)
    add("kspIosArm64", libs.room.compiler)
    add("kspIosSimulatorArm64", libs.room.compiler)
}

room {
    schemaDirectory("$projectDir/schemas")
}

compose.resources {
    publicResClass = true
    packageOfResClass = "io.github.tavantuan24.asalife.resources"
    generateResClass = always
}

tasks.withType<KotlinJvmCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

if (linuxHost) {
    tasks.withType<KotlinNativeCompile>().configureEach { enabled = false }
    tasks.withType<KotlinNativeLink>().configureEach { enabled = false }
    tasks.withType<CInteropProcess>().configureEach { enabled = false }
    tasks.configureEach {
        if (isAppleBuildAction(name)) {
            enabled = false
        }
    }
}

val hostSqlite: Configuration = configurations.create("hostSqlite") {
    isCanBeResolved = true
    isCanBeConsumed = false
    isTransitive = false
}

dependencies {
    add("hostSqlite", "androidx.sqlite:sqlite-bundled-jvm:" + libs.versions.sqlite.get() + "@jar")
}

val extractHostSqlite = tasks.register("extractHostSqlite") {
    inputs.files(hostSqlite)
    val outputDir = layout.buildDirectory.dir("host-sqlite")
    outputs.dir(outputDir)
    doLast {
        val os = System.getProperty("os.name").lowercase()
        val arch = System.getProperty("os.arch").lowercase()
        val entry = when {
            os.contains("linux") && (arch == "amd64" || arch == "x86_64") -> "natives/linux_x64/libsqliteJni.so"
            os.contains("linux") && (arch.contains("aarch64") || arch.contains("arm64")) -> "natives/linux_arm64/libsqliteJni.so"
            else -> error("Unsupported host for bundled SQLite extraction: $os $arch")
        }
        val jarFile = hostSqlite.singleFile
        val destDir = outputDir.get().asFile
        destDir.mkdirs()
        ZipFile(jarFile).use { zip ->
            val zipEntry = zip.getEntry(entry)
                ?: error("Missing $entry in " + jarFile.name)
            zip.getInputStream(zipEntry).use { input ->
                destDir.resolve("libsqliteJni.so").outputStream().use { output -> input.copyTo(output) }
            }
        }
    }
}

tasks.withType<Test>().configureEach {
    dependsOn(extractHostSqlite)
    val sqliteDir = layout.buildDirectory.dir("host-sqlite").get().asFile.absolutePath
    systemProperty("androidx.sqlite.driver.bundled.path", sqliteDir)
    systemProperty("androidx.sqlite.driver.bundled.name", "libsqliteJni.so")
}

tasks.register("verifySprint0Structure") {
    group = "verification"
    description = "Checks Sprint 0 targets, source sets, schema, and that Linux does not run Apple builds."
    doLast {
        val kotlinExtension = project.extensions.getByName("kotlin") as org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
        val targetNames = kotlinExtension.targets.map { it.name }.toSet()
        val expectedTargets = setOf("metadata", "android", "iosArm64", "iosSimulatorArm64")
        check(targetNames == expectedTargets) {
            "Expected targets $expectedTargets but found $targetNames"
        }
        val sourceSetNames = kotlinExtension.sourceSets.map { it.name }.toSet()
        listOf("commonMain", "androidMain", "iosMain", "commonTest", "androidHostTest").forEach { required ->
            check(required in sourceSetNames) { "Missing source set $required in $sourceSetNames" }
        }
        val androidTarget = kotlinExtension.targets.getByName("android")
        val namespace = androidTarget.javaClass.methods
            .firstOrNull { it.name == "getNamespace" && it.parameterCount == 0 }
            ?.invoke(androidTarget) as? String
        check(namespace == "io.github.tavantuan24.asalife.shared") {
            "Shared Android namespace was $namespace"
        }
        val appExtension = rootProject.project(":androidApp").extensions.getByName("android")
        val appNamespace = appExtension.javaClass.methods
            .firstOrNull { it.name == "getNamespace" && it.parameterCount == 0 }
            ?.invoke(appExtension) as? String
        check(appNamespace == "io.github.tavantuan24.asalife") { "App namespace was $appNamespace" }
        check(appNamespace != namespace) { "App and shared namespaces must differ" }

        val commonDir = project.file("src/commonMain/kotlin")
        val androidImport = Regex("(?m)^\\s*import\\s+android\\.")
        commonDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { source ->
            val text = source.readText()
            check(!androidImport.containsMatchIn(text)) { "Android framework import in " + source.path }
            check(!text.contains("android.content.Context")) { "Android Context reference in " + source.path }
        }

        val iosAdapters = project.file("src/iosMain/kotlin/io/github/tavantuan24/asalife/platform/IosPlatformAdapters.kt")
        val iosDb = project.file("src/iosMain/kotlin/io/github/tavantuan24/asalife/data/local/IosDatabaseFactory.kt")
        check(iosAdapters.isFile && iosAdapters.readText().contains("PLATFORM_UNSUPPORTED"))
        check(iosDb.isFile)
        val iosDbText = iosDb.readText()
        check(iosDbText.contains("Unsupported"))
        check(!iosDbText.contains("TODO("))

        val schema = project.file("schemas/io.github.tavantuan24.asalife.data.local.AsaLifeDatabase/1.json")
        check(schema.isFile) { "Room schema v1 was not exported to " + schema.path }
        val parsed = groovy.json.JsonSlurper().parse(schema) as Map<*, *>
        val database = parsed["database"] as Map<*, *>
        val entities = database["entities"] as List<*>
        val tableNames = entities.map { (it as Map<*, *>)["tableName"] as String }.toSet()
        check(tableNames == setOf("user_profiles", "wallet_transactions")) {
            "Schema v1 tables were $tableNames"
        }
        entities.forEach { entity ->
            val fields = ((entity as Map<*, *>)["fields"] as List<*>).map { (it as Map<*, *>)["fieldPath"] as String }
            check("balance" !in fields) { "Schema must not store a balance column" }
        }

        if (linuxHost) {
            val enabledApple = tasks.filter { it.enabled && isAppleBuildAction(it.name) }.map { it.name }
            check(enabledApple.isEmpty()) { "Apple build tasks must be disabled on Linux: $enabledApple" }
        }
    }
}

tasks.named("check").configure {
    dependsOn("verifySprint0Structure")
}

afterEvaluate {
    val androidKsp = tasks.matching { task ->
        val name = task.name.lowercase()
        name.contains("ksp") &&
            name.contains("android") &&
            !name.contains("ios") &&
            !name.contains("host") &&
            !name.contains("test")
    }
    tasks.named("verifySprint0Structure").configure {
        dependsOn(androidKsp)
    }
}
