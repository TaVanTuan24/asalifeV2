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
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
        }
        androidMain.dependencies {
            implementation(libs.coroutines.android)
            implementation(libs.activity.compose)
            implementation(libs.ktor.client.okhttp)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.kotlin.test.junit)
            implementation(libs.junit)
            implementation(libs.robolectric)
            implementation(libs.androidx.test.core)
            implementation(libs.room.testing)
        }
        getByName("androidHostTest").resources.srcDir("schemas")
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
            os.contains("windows") && (arch == "amd64" || arch == "x86_64") -> "natives/windows_x64/sqliteJni.dll"
            else -> error("Unsupported host for bundled SQLite extraction: $os $arch")
        }
        val jarFile = hostSqlite.singleFile
        val destDir = outputDir.get().asFile
        destDir.mkdirs()
        ZipFile(jarFile).use { zip ->
            val zipEntry = zip.getEntry(entry)
                ?: error("Missing $entry in " + jarFile.name)
            zip.getInputStream(zipEntry).use { input ->
                destDir.resolve(entry.substringAfterLast('/')).outputStream().use { output -> input.copyTo(output) }
            }
        }
    }
}

tasks.withType<Test>().configureEach {
    dependsOn(extractHostSqlite)
    val sqliteDir = layout.buildDirectory.dir("host-sqlite").get().asFile.absolutePath
    systemProperty("androidx.sqlite.driver.bundled.path", sqliteDir)
    systemProperty("androidx.sqlite.driver.bundled.name",
        if (System.getProperty("os.name").lowercase().contains("windows")) "sqliteJni.dll" else "libsqliteJni.so")
    systemProperty("asalife.sprites.blockLoads", "true")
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

        val schema2 = project.file("schemas/io.github.tavantuan24.asalife.data.local.AsaLifeDatabase/2.json")
        check(schema2.isFile) { "Room schema v2 was not exported to " + schema2.path }
        val parsed2 = groovy.json.JsonSlurper().parse(schema2) as Map<*, *>
        val database2 = parsed2["database"] as Map<*, *>
        check(database2["version"] == 2) { "Schema v2 version was ${database2["version"]}" }
        val entities2 = database2["entities"] as List<*>
        val tableNames2 = entities2.map { (it as Map<*, *>)["tableName"] as String }.toSet()
        check(
            tableNames2 == setOf(
                "user_profiles",
                "wallet_transactions",
                "app_settings",
                "companion_states",
                "quest_definitions",
                "quest_progress",
                "shop_items",
                "inventory_entries",
            ),
        ) { "Schema v2 tables were $tableNames2" }
        entities2.forEach { entity ->
            val fields = ((entity as Map<*, *>)["fields"] as List<*>).map { (it as Map<*, *>)["fieldPath"] as String }
            check("balance" !in fields) { "Schema must not store a balance column" }
        }
        val indexNames = entities2.flatMap { entity ->
            ((entity as Map<*, *>)["indices"] as? List<*>).orEmpty().map { (it as Map<*, *>)["name"] as String }
        }.toSet()
        listOf(
            "index_wallet_transactions_idempotencyKey",
            "index_quest_progress_userId_questId_localDate_attempt",
            "index_inventory_entries_itemId",
            "index_companion_states_equippedOutfitId",
            "index_companion_states_equippedAccessoryId",
            "index_companion_states_equippedDecorationId",
        ).forEach { required ->
            check(required in indexNames) { "Missing index $required in $indexNames" }
        }

        val schema3 = project.file("schemas/io.github.tavantuan24.asalife.data.local.AsaLifeDatabase/3.json")
        check(schema3.isFile) { "Room schema v3 was not exported to " + schema3.path }
        val parsed3 = groovy.json.JsonSlurper().parse(schema3) as Map<*, *>
        val database3 = parsed3["database"] as Map<*, *>
        check(database3["version"] == 3) { "Schema v3 version was " + database3["version"] }
        val entities3 = database3["entities"] as List<*>
        val tableNames3 = entities3.map { (it as Map<*, *>)["tableName"] as String }.toSet()
        check(tableNames3.size == 9 && "item_consumptions" in tableNames3) {
            "Schema v3 tables were " + tableNames3
        }
        entities3.forEach { entity ->
            val fields = ((entity as Map<*, *>)["fields"] as List<*>).map { (it as Map<*, *>)["fieldPath"] as String }
            check("balance" !in fields) { "Schema must not store a balance column" }
        }
        val indexNames3 = entities3.flatMap { entity ->
            ((entity as Map<*, *>)["indices"] as? List<*>).orEmpty().map { (it as Map<*, *>)["name"] as String }
        }.toSet()
        check("index_item_consumptions_itemId" in indexNames3) {
            "Missing consumption index in " + indexNames3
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
