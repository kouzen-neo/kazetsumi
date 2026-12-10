plugins {
    id("com.android.application") version "9.5.3" apply false
    id("com.android.library") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.10" apply false
}

buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        // AGP 9 ships built-in Kotlin; the plugin jar on the classpath lets the Compose
        // compiler plugin and the Kotlin stdlib resolve.
        classpath(kotlin("gradle-plugin", "2.4.10"))
    }
}
