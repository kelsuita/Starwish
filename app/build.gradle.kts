import java.util.Properties
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val releaseSigningFile = rootProject.file("keystore.properties")
val releaseSigning = Properties().apply {
    if (releaseSigningFile.exists()) releaseSigningFile.inputStream().use { load(it) }
}

/** The branch this build was taken from, surfaced in the developer options. */
val buildChannel: String = providers.exec {
    commandLine("git", "rev-parse", "--abbrev-ref", "HEAD")
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.trim().ifEmpty { "main" } }.orElse("main").get()

/** The commit this build was taken from, surfaced in the developer options. */
val buildCommit: String = providers.exec {
    commandLine("git", "rev-parse", "--short", "HEAD")
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.trim().ifEmpty { "unknown" } }.orElse("unknown").get()

/** The moment this APK was assembled, surfaced in the developer options. */
val buildTime: String = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))

/**
 * The language packs are the single source of truth, but Android reads the app name and the
 * accessibility service label/description from resources before the app process starts. Generate
 * those small resource files from the packs so translated system strings stay in the same place.
 */
abstract class GenerateI18nSystemResources : DefaultTask() {
    @get:InputDirectory
    abstract val i18nDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val output = outputDir.get().asFile
        output.deleteRecursively()

        fun pack(code: String): Map<*, *> =
            JsonSlurper().parse(i18nDir.get().file("$code.json").asFile) as Map<*, *>

        fun androidString(value: Any?): String {
            val text = value?.toString() ?: error("Missing language-pack value")
            return buildString {
                append('"')
                for (c in text) {
                    when (c) {
                        '\\' -> append("\\\\")
                        '"' -> append("\\\"")
                        '&' -> append("&amp;")
                        '<' -> append("&lt;")
                        '>' -> append("&gt;")
                        '\n' -> append("\\n")
                        else -> append(c)
                    }
                }
                append('"')
            }
        }

        fun write(folder: String, values: Map<*, *>) {
            val dir = output.resolve(folder)
            dir.mkdirs()
            dir.resolve("strings.xml").writeText(
                buildString {
                    appendLine("<resources>")
                    appendLine("    <string name=\"app_name\">${androidString(values["app.name_full"])}</string>")
                    appendLine("    <string name=\"accessibility_service_name\">${androidString(values["system.accessibility_service_name"])}</string>")
                    appendLine("    <string name=\"accessibility_description\">${androidString(values["system.accessibility_description"])}</string>")
                    appendLine("</resources>")
                },
                Charsets.UTF_8,
            )
        }

        val packs = i18nDir.get().asFile
            .listFiles { file -> file.isFile && file.extension == "json" }
            ?.sortedBy { it.name }
            .orEmpty()
        check(packs.isNotEmpty()) { "No language packs found in ${i18nDir.get().asFile}" }

        for (file in packs) {
            val code = file.nameWithoutExtension
            val values = pack(code)
            for (folder in androidResourceFolders(code)) write(folder, values)
        }
    }

    /**
     * Derives the Android resource folder names for a language-pack code, so adding a pack only
     * means adding its JSON file: `ja` → `values-ja`, `pt-BR` → `values-pt-rBR`. English is the
     * default `values`, and the two Chinese packs also get their script/region aliases.
     */
    private fun androidResourceFolders(code: String): List<String> {
        if (code == "en") return listOf("values")
        val language = code.substringBefore('-').lowercase()
        val region = code.substringAfter('-', "").uppercase()
        val exact = if (region.isEmpty()) "values-$language" else "values-$language-r$region"
        return when (code) {
            "zh-CN" -> listOf("values-zh", exact)
            "zh-TW" -> listOf(exact, "values-zh-rHK")
            else -> listOf(exact)
        }
    }
}

val generateI18nSystemResources = tasks.register<GenerateI18nSystemResources>("generateI18nSystemResources") {
    i18nDir.set(layout.projectDirectory.dir("src/main/assets/i18n"))
    outputDir.set(layout.buildDirectory.dir("generated/i18nRes"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(generateI18nSystemResources) { it.outputDir }
    }
}

android {
    namespace = "com.kelsuita.starswish"
    compileSdk = 37
    compileSdkMinor = 2
    defaultConfig {
        applicationId = "com.kelsuita.starswish"
        minSdk = 26
        targetSdk = 37
        versionCode = 43
        versionName = "Sunday_hotfix 2.7.7.5"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "BUILD_CHANNEL", "\"$buildChannel\"")
        buildConfigField("String", "BUILD_COMMIT", "\"$buildCommit\"")
        buildConfigField("String", "BUILD_TIME", "\"$buildTime\"")
    }
    splits {
        abi {
            isEnable = true
            reset()
            include("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
            isUniversalApk = true
        }
    }
    buildFeatures {
        compose = true
        // The developer options name the branch and commit this build came from.
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    signingConfigs {
        if (releaseSigningFile.exists()) {
            create("release") {
                storeFile = rootProject.file(releaseSigning.getProperty("storeFile"))
                storePassword = releaseSigning.getProperty("storePassword")
                keyAlias = releaseSigning.getProperty("keyAlias")
                keyPassword = releaseSigning.getProperty("keyPassword")
                // APK Signature Scheme v2/v3/v4. minSdk 26 already verifies v2, so the old v1
                // scheme is not needed; existing installs keep upgrading because the key is the same.
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
                enableV4Signing = true
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (releaseSigningFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("net.lingala.zip4j:zip4j:2.12.0")
    implementation("com.squareup.okhttp3:okhttp:5.5.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    // KernelSU-style runtime switch for ApplicationInfo.enableOnBackInvokedCallback.
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:6.2")
    implementation("androidx.compose.foundation:foundation:1.13.1")
    implementation("androidx.compose.ui:ui:1.13.1")
    implementation("androidx.compose.ui:ui-tooling-preview:1.13.1")
    // Miuix 0.9.5 dropped the legacy miuix-icons module in favour of miuix-icons-symbol
    // (icons moved to MiuixIcons.Symbol.*).
    implementation("top.yukonga.miuix.kmp:miuix-ui:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-preference:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-nav:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-blur:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-icons-symbol:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-glass:0.9.5-rc06")
    implementation("io.github.kyant0:backdrop:2.0.2")
    implementation("io.github.kyant0:shapes:1.2.1")
    testImplementation("junit:junit:4.13.2")
}
