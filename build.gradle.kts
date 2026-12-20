buildscript {
    dependencies {
        // Backdrop 2.0.2 uses Kotlin 2.4 metadata, newer than AGP's default compiler supports.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.3.21")
    }
}

plugins {
    id("com.android.application") version "9.5.1" apply false
}
