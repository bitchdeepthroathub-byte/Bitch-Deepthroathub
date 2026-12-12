plugins {
    id("com.android.library") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
}

version = 1

tasks.register("assembleDebug") {
    group = "build"
    description = "Verify project configuration"
}

tasks.register("make") {
    group = "build"
    description = "Prepare build output placeholder"
    doLast {
        val outDir = layout.buildDirectory.dir("outputs/cs3").get().asFile
        outDir.mkdirs()
        outDir.resolve("Bitch-Deepthroathub.cs3").writeText("placeholder")
    }
}
