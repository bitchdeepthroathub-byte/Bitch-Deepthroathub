import org.jetbrains.kotlin.gradle.dsl.JvmTarget

version = 1

cloudstream {
    description = "Bitch-Deepthroathub multi-source provider (20m+ & 720p+)"
    language = "en"
    authors = listOf("bitchdeepthroathub-byte")
    status = 1
    tvTypes = listOf("NSFW")
    iconUrl = ""
}

android {
    compileSdk = 34
    defaultConfig {
        minSdk = 21
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}
