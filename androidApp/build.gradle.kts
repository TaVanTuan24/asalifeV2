import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties
import java.util.zip.ZipFile

val chatBackendUrl = resolveChatBackendUrl()
val chatReleaseUrl = chatSetting("asalife.chat.releaseUrl").ifBlank { "https://13-237-70-220.sslip.io" }
// The repo is public: the key comes from local.properties or -P, never from git. Blank sends no header.
val chatAppKey = chatSetting("asalife.chat.appKey")
check(chatReleaseUrl.startsWith("https://")) { "asalife.chat.releaseUrl must be https:// (release blocks cleartext)" }

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.kotlinCompose)
    alias(libs.plugins.roborazzi)
}

// google-services.json is kept out of git; without it the build (and CI) skips Firebase instead of failing.
if (file("google-services.json").exists()) {
    pluginManager.apply(libs.plugins.googleServices.get().pluginId)
    pluginManager.apply(libs.plugins.firebaseCrashlytics.get().pluginId)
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
        versionCode = 4
        versionName = "0.1.3"
        // Cubism Core's AAR also contains 32-bit x86. Package only arm64-v8a
        // and x86_64. Do not add armeabi-v7a. A 32-bit device cannot install
        // this APK, so there is no sprite fallback on that device.
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
        val live2dEnabled = providers.gradleProperty("asalife.live2d").orNull != "false"
        manifestPlaceholders["asaLiveWallpaperEnabled"] = live2dEnabled.toString()
        val preferAsa = providers.gradleProperty("asalife.live2d.preferAsa").orNull != "false"
        buildConfigField("boolean", "LIVE2D_ENABLED", live2dEnabled.toString())
        buildConfigField("boolean", "LIVE2D_PREFER_ASA", preferAsa.toString())
        buildConfigField("String", "CHAT_APP_KEY", asJavaStringLiteral(chatAppKey))
    }

    // One APK per ABI: libonnxruntime.so alone is ~33 MiB (arm64) / ~39 MiB (x86_64).
    // The universal APK keeps both ABIs and is what checkApkContents* inspect.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "x86_64")
            isUniversalApk = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        debug {
            buildConfigField("String", "CHAT_BACKEND_URL", asJavaStringLiteral(chatBackendUrl))
        }
        release {
            buildConfigField("String", "CHAT_BACKEND_URL", asJavaStringLiteral(chatReleaseUrl))
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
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
        // Uncompressed JNI with 16 KB zip alignment (AGP 8.5+ default, kept explicit).
        jniLibs {
            useLegacyPackaging = false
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

val live2dCoreAar = rootProject.file("third_party/live2d/CubismSdkForJava-5-r.5/Core/android/Live2DCubismCore.aar")

dependencies {
    releaseImplementation(platform(libs.firebase.bom))
    releaseImplementation(libs.firebase.analytics)
    releaseImplementation(libs.firebase.crashlytics)
    // Play services requests Fragment 1.1.0, which is incompatible with the Activity Result APIs.
    releaseImplementation(libs.fragment)
    implementation(project(":shared"))
    implementation(project(":live2d-framework"))
    implementation(files(live2dCoreAar))
    implementation(libs.activity.compose)
    // Already shipped through :shared; compiled against here for the alarm morning card.
    implementation(libs.compose.foundation)
    implementation(libs.compose.foundation.layout)
    implementation(libs.compose.ui)
    implementation(libs.material3)
    implementation(libs.datetime)
    implementation(libs.compose.components.resources)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.process)
    implementation(libs.coroutines.android)
    implementation(libs.ktor.client.core)
    implementation(libs.serialization.json)
    implementation(libs.onnxruntime.android)
    implementation(libs.navigation.compose)
    implementation(libs.room.runtime)
    implementation(libs.work.runtime)
    implementation(libs.sqlite.bundled)
    testImplementation(libs.junit)
    testImplementation(libs.work.testing)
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
            os.contains("windows") && (arch == "amd64" || arch == "x86_64") -> "natives/windows_x64/sqliteJni.dll"
            else -> error("Unsupported host for bundled SQLite extraction: $os $arch")
        }
        val jarFile = hostSqlite.singleFile
        val destDir = outputDir.get().asFile
        destDir.mkdirs()
        ZipFile(jarFile).use { zip ->
            val zipEntry = zip.getEntry(entry) ?: error("Missing $entry in " + jarFile.name)
            zip.getInputStream(zipEntry).use { input ->
                destDir.resolve(entry.substringAfterLast('/')).outputStream().use { output -> input.copyTo(output) }
            }
        }
    }
}

val verifyLive2DCore = tasks.register("verifyLive2DCore") {
    group = "verification"
    description = "Fails with setup instructions when Cubism Core is not at the vendored path."
    doLast {
        if (!live2dCoreAar.isFile) {
            throw GradleException(
                "Missing Live2D Cubism Core.\n" +
                    "Place the file you downloaded from Live2D (after agreeing to the license) at:\n" +
                    "  third_party/live2d/CubismSdkForJava-5-r.5/Core/android/Live2DCubismCore.aar\n" +
                    "This build does not download Cubism Core.",
            )
        }
    }
}

tasks.named("preBuild").configure {
    dependsOn(verifyLive2DCore)
}

fun registerApkCheck(taskName: String, apkRelative: String, assembleTask: String) =
    tasks.register<Exec>(taskName) {
        group = "verification"
        description = "Fails if $apkRelative contains master art, WAV, previews, 1024px exports, or PNGs outside mipmap and assets/live2d."
        val apk = layout.buildDirectory.file(apkRelative)
        inputs.file(apk)
        dependsOn(assembleTask)
        commandLine(
            "python3",
            rootProject.file("scripts/check-apk-contents.py").absolutePath,
            apk.get().asFile.absolutePath,
            "--require-core",
        )
    }

registerApkCheck(
    "checkApkContents",
    "outputs/apk/debug/androidApp-universal-debug.apk",
    "assembleDebug",
)
registerApkCheck(
    "checkApkContentsRelease",
    "outputs/apk/release/androidApp-universal-release-unsigned.apk",
    "assembleRelease",
)

fun resolveChatBackendUrl(): String = chatSetting("asalife.chat.backendUrl").ifBlank { "http://13.237.70.220:8080" }

/** local.properties first, then a -P / gradle.properties value; blank when neither sets it. */
fun chatSetting(name: String): String {
    val local = Properties()
    val localFile = rootProject.file("local.properties")
    if (localFile.isFile) {
        localFile.inputStream().use { local.load(it) }
    }
    val fromLocal = local.getProperty(name)?.trim().orEmpty()
    val fromGradle = providers.gradleProperty(name).orNull?.trim().orEmpty()
    return fromLocal.ifBlank { fromGradle }
}

fun asJavaStringLiteral(value: String): String {
    val escaped = value.replace("\\", "\\\\").replace("\"", "\\\"")
    return "\"$escaped\""
}

androidComponents {
    // Debug-only. Release keeps its own versionCode / versionName (defaultConfig).
    // The debug keystore and application id are unchanged, so install-over keeps the pack.
    onVariants(selector().withBuildType("debug")) { variant ->
        val sha = gitShortSha()
        variant.outputs.forEach { output ->
            output.versionCode.set(11)
            output.versionName.set("0.1.0-$sha")
        }
    }
}

fun gitShortSha(): String {
    return try {
        val process = ProcessBuilder("git", "rev-parse", "--short=7", "HEAD")
            .directory(rootProject.projectDir)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText().trim()
        if (process.waitFor() == 0 && output.matches(Regex("[0-9a-fA-F]{7,40}"))) {
            output.take(7)
        } else {
            "unknown"
        }
    } catch (_: Exception) {
        "unknown"
    }
}

tasks.withType<Test>().configureEach {
    dependsOn(extractHostSqlite)
    val sqliteDir = layout.buildDirectory.dir("host-sqlite").get().asFile.absolutePath
    systemProperty("androidx.sqlite.driver.bundled.path", sqliteDir)
    systemProperty("androidx.sqlite.driver.bundled.name",
        if (System.getProperty("os.name").lowercase().contains("windows")) "sqliteJni.dll" else "libsqliteJni.so")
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
