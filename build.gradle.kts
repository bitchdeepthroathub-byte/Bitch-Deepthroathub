import com.lagradost.cloudstream3.gradle.CloudstreamExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.register
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile
import java.security.MessageDigest

buildscript {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }

    configurations.all {
        resolutionStrategy.dependencySubstitution {
            substitute(module("com.github.vidstige:jadb:master-SNAPSHOT"))
                .using(module("com.github.vidstige:jadb:v1.2.1"))
        }
    }

    dependencies {
        classpath("com.android.tools.build:gradle:9.1.1")
        classpath("com.github.recloudstream:gradle:81b1d424d2")
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.3.20")
    }
}

allprojects {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}

fun Project.cloudstream(configuration: CloudstreamExtension.() -> Unit) =
    extensions.getByName<CloudstreamExtension>("cloudstream").configuration()

fun Project.android(configuration: LibraryExtension.() -> Unit) {
    extensions.getByName<LibraryExtension>("android").apply {
        project.extensions.findByType(JavaPluginExtension::class.java)?.apply {
            toolchain {
                languageVersion.set(JavaLanguageVersion.of(17))
            }
        }
        configuration()
    }
}

apply(plugin = "com.android.library")
apply(plugin = "com.lagradost.cloudstream3.gradle")

cloudstream {
    setRepo(System.getenv("GITHUB_REPOSITORY") ?: "https://github.com/bitchdeepthroathub-byte/Bitch-Deepthroathub")
    authors = listOf("bitchdeepthroathub-byte")
}

android {
    namespace = "com.bitch_deepthroathub"
    compileSdk = 36

    defaultConfig {
        minSdk = 21
    }

    lint {
        targetSdk = 36
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

tasks.withType<KotlinJvmCompile> {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
        freeCompilerArgs.addAll(
            "-Xno-call-assertions",
            "-Xno-param-assertions",
            "-Xno-receiver-assertions",
            "-Xannotation-default-target=param-property"
        )
    }
}

dependencies {
    val implementation by configurations
    val cloudstream by configurations
    cloudstream("com.lagradost:cloudstream3:pre-release")

    implementation(kotlin("stdlib"))
    implementation("com.github.Blatzar:NiceHttp:0.4.18")
    implementation("org.jsoup:jsoup:1.23.2")
    implementation("androidx.annotation:annotation:1.11.0")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.20.1")
    implementation("com.fasterxml.jackson.core:jackson-databind:2.20.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.mozilla:rhino:1.9.1")
    implementation("me.xdrop:fuzzywuzzy:1.4.0")
    implementation("com.google.code.gson:gson:2.13.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
    implementation("com.github.vidstige:jadb:v1.2.1")
    implementation("org.bouncycastle:bcpkix-jdk15on:1.70")
    implementation("org.jspecify:jspecify:1.0.0")
}

tasks.matching { it.name == "makePluginsJson" }.configureEach {
    dependsOn("make")
    doLast {
        val cs3File = layout.buildDirectory.asFile.get()
            .walkTopDown()
            .firstOrNull { it.isFile && it.extension == "cs3" }
            ?: throw GradleException("No .cs3 file found under build directory.")

        val bytes = cs3File.readBytes()
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sha256Hex = digest.joinToString("") { "%02x".format(it) }
        val fileHashValue = "sha256-$sha256Hex"
        val fileSizeValue = bytes.size

        val pluginName = cs3File.nameWithoutExtension
        val repoUrl = "https://github.com/bitchdeepthroathub-byte/Bitch-Deepthroathub"
        val cs3RawUrl = "https://raw.githubusercontent.com/bitchdeepthroathub-byte/Bitch-Deepthroathub/builds/${cs3File.name}"

        val rootPluginsFile = file("plugins.json")
        var currentVersion = 1

        if (rootPluginsFile.exists()) {
            val existingText = rootPluginsFile.readText()
            val versionMatch = Regex("\"version\"\\s*:\\s*(\\d+)").find(existingText)
            if (versionMatch != null) {
                currentVersion = versionMatch.groupValues[1].toInt() + 1
            }
        }

        val jsonContent = """
[
  {
    "url": "$cs3RawUrl",
    "status": 3,
    "version": $currentVersion,
    "name": "$pluginName",
    "internalName": "$pluginName",
    "authors": [
      "bitchdeepthroathub-byte"
    ],
    "fileSize": $fileSizeValue,
    "repositoryUrl": "$repoUrl",
    "apiVersion": 1,
    "fileHash": "$fileHashValue"
  }
]
""".trimIndent() + "\n"

        rootPluginsFile.writeText(jsonContent)
        val buildPluginsFile = layout.buildDirectory.file("plugins.json").get().asFile
        buildPluginsFile.parentFile.mkdirs()
        buildPluginsFile.writeText(jsonContent)

        println("Updated plugins.json -> version=$currentVersion, fileSize=$fileSizeValue, fileHash=$fileHashValue")
    }
}
