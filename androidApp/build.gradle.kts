import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.kotlinCompose)
    alias(libs.plugins.roborazzi)
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

android {
    namespace = "io.github.tavantuan24.asalife"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "io.github.tavantuan24.asalife"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        abortOnError = true
    }

    packaging {
        resources {
            excludes += listOf("**/*.wav", "**/master/**", "**/previews/**", "**/*_1024*")
        }
    }

    // packaging.resources.excludes applies to Java resources, not assets/.
    // Compose multiplatform ships WebP/OGG as assets. Assignment replaces AGP's
    // default list, so the defaults are kept and the extra tokens are appended.
    // Those tokens are the same list scripts/check-apk-contents.py enforces.
    androidResources {
        val agpDefault = ignoreAssetsPattern?.takeIf { it.isNotBlank() }
            ?: "!.svn:!.git:!.ds_store:!*.scc:.*:<dir>_*:!CVS:!thumbs.db:!picasa.ini:!*~"
        val tokens = agpDefault.split(':').filter { it.isNotEmpty() }.toMutableList()
        val ruleFile = rootProject.file("scripts/apk-ignore-assets.txt")
        val extra = ruleFile.readLines()
            .map { line -> line.substringBefore('#').trim() }
            .filter { it.isNotEmpty() }
        check(extra.none { it == "!*_1024*" }) {
            "!*_1024* is not a contains-match and must stay out of ${ruleFile.name}"
        }
        extra.forEach { token ->
            if (token !in tokens) tokens += token
        }
        ignoreAssetsPattern = tokens.joinToString(":")
        val pattern = ignoreAssetsPattern.orEmpty()
        val applied = pattern.split(':')
        check("!*_1024*" !in applied) {
            "ignoreAssetsPattern still contains the ineffective !*_1024* token"
        }
        check(
            pattern.contains("<dir>_*") &&
                pattern.contains("!.svn") &&
                extra.all { it in applied },
        ) { "ignoreAssetsPattern dropped AGP defaults or the shared asset rule: $pattern" }
    }

    val keyPropsFile = rootProject.file("key.properties")
    if (keyPropsFile.isFile) {
        val props = Properties()
        keyPropsFile.inputStream().use { props.load(it) }
        fun requireProp(name: String): String {
            return props.getProperty(name)?.takeIf { it.isNotBlank() }
                ?: error("Missing signing property: $name")
        }
        val resolvedStore = rootProject.file(requireProp("storeFile"))
        signingConfigs {
            create("release") {
                storeFile = resolvedStore
                storePassword = requireProp("storePassword")
                keyAlias = requireProp("keyAlias")
                keyPassword = requireProp("keyPassword")
            }
        }
        buildTypes {
            release {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.activity.compose)
    implementation(libs.datetime)
    implementation(libs.compose.components.resources)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.process)
    implementation(libs.coroutines.android)
    implementation(libs.navigation.compose)
    implementation(libs.room.runtime)
    implementation(libs.sqlite.bundled)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.compose.foundation)
    testImplementation(libs.compose.foundation.layout)
    testImplementation(libs.compose.ui)
    testImplementation(libs.material3)
    testImplementation(libs.datetime)
    testImplementation(libs.kotlin.test)
    debugImplementation(libs.ui.test.manifest)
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
            val zipEntry = zip.getEntry(entry) ?: error("Missing $entry in " + jarFile.name)
            zip.getInputStream(zipEntry).use { input ->
                destDir.resolve("libsqliteJni.so").outputStream().use { output -> input.copyTo(output) }
            }
        }
    }
}

fun registerApkCheck(taskName: String, apkRelative: String, assembleTask: String) =
    tasks.register<Exec>(taskName) {
        group = "verification"
        description = "Fails if $apkRelative contains master art, WAV, previews, 1024px exports, or PNGs outside mipmap."
        val apk = layout.buildDirectory.file(apkRelative)
        inputs.file(apk)
        dependsOn(assembleTask)
        commandLine("python3", rootProject.file("scripts/check-apk-contents.py").absolutePath, apk.get().asFile.absolutePath)
    }

registerApkCheck(
    "checkApkContents",
    "outputs/apk/debug/androidApp-debug.apk",
    "assembleDebug",
)
registerApkCheck(
    "checkApkContentsRelease",
    "outputs/apk/release/androidApp-release-unsigned.apk",
    "assembleRelease",
)

tasks.withType<Test>().configureEach {
    dependsOn(extractHostSqlite)
    val sqliteDir = layout.buildDirectory.dir("host-sqlite").get().asFile.absolutePath
    systemProperty("androidx.sqlite.driver.bundled.path", sqliteDir)
    systemProperty("androidx.sqlite.driver.bundled.name", "libsqliteJni.so")
    systemProperty("asalife.sprites.blockLoads", "true")
    doFirst {
        val recordRequested = providers.gradleProperty("roborazzi.test.record").orNull == "true"
        val pluginRecord = systemProperties["roborazzi.test.record"]?.toString() == "true"
        if (recordRequested) {
            systemProperty("roborazzi.test.record", "true")
            systemProperty("roborazzi.test.verify", "false")
            systemProperty("roborazzi.test.compare", "false")
        } else if (!pluginRecord) {
            systemProperty("roborazzi.test.record", "false")
            systemProperty("roborazzi.test.verify", "true")
            systemProperty("roborazzi.test.compare", "false")
        }
    }
}
