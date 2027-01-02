import java.security.MessageDigest

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Stable identity of the code actually loaded by LSPosed. Do not compare framework
// APK path aliases or ask a hooked app for the currently installed module's metadata.
// Relative paths and bytes are inputs; the variant/version are added in CapabilityStore.
val capabilitySourceDigest = MessageDigest.getInstance("SHA-256").run {
    val inputs = fileTree("src/main").files + listOf(
        file("build.gradle.kts"), file("proguard-rules.pro"),
        rootProject.file("build.gradle.kts"), rootProject.file("settings.gradle.kts"),
        rootProject.file("gradle.properties"), rootProject.file("gradle/libs.versions.toml")
    ).filter { it.isFile }
    inputs.sortedBy { it.relativeTo(rootProject.projectDir).invariantSeparatorsPath }.forEach { input ->
        update(input.relativeTo(rootProject.projectDir).invariantSeparatorsPath.toByteArray(Charsets.UTF_8))
        update(0.toByte())
        update(input.readBytes())
        update(0.toByte())
    }
    digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
}

android {
    namespace = "io.github.liuran001.mmliquidglass"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.aiexile.liquidglass"
        minSdk = 26
        targetSdk = 34
        versionCode = providers.gradleProperty("releaseCode").map { it.toInt() }.orElse(29).get()
        versionName = providers.gradleProperty("releaseVersion").orElse("0.3.4").get()
        buildConfigField("String", "CAPABILITY_SOURCE_ID", "\"$capabilitySourceDigest\"")
    }

    buildFeatures { buildConfig = true; compose = true; aidl = true }

    // Production releases default to R8 optimization and resource shrinking.
    // Ordinary debug remains fast; optimizedQa exercises the identical release rules
    // with a debug signing key solely for isolated testing.
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        create("optimizedQa") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    implementation("io.github.costben.coui17:coui-ui:1.2.0-SNAPSHOT")
    implementation("io.github.costben.coui17:coui-preference:1.2.0-SNAPSHOT")
    implementation("io.github.costben.coui17:coui-icons:1.2.0-SNAPSHOT")
    implementation("top.yukonga.miuix.kmp:miuix-nav:0.9.5-rc06")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("io.github.kyant0:backdrop:2.0.2")
    implementation("io.github.kyant0:shapes:1.2.1")
    implementation("androidx.compose.foundation:foundation:1.13.0")
    implementation("androidx.compose.ui:ui-graphics:1.13.0")
    constraints {
        implementation("androidx.core:core:1.19.1")
        implementation("androidx.core:core-ktx:1.19.1")
        implementation("androidx.navigationevent:navigationevent:1.2.0")
    }
    compileOnly("io.github.libxposed:api:102.0.0")
    implementation("io.github.libxposed:service:102.0.0")
}
