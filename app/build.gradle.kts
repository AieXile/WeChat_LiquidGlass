plugins {
    id("com.android.application")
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
        versionCode = providers.gradleProperty("releaseCode").map { it.toInt() }.orElse(22).get()
        versionName = providers.gradleProperty("releaseVersion").orElse("0.2.7").get()
    }

    buildFeatures { buildConfig = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation("io.github.kyant0:backdrop:2.0.2")
    implementation("io.github.kyant0:shapes:1.2.1")
    implementation("androidx.compose.foundation:foundation:1.13.0")
    implementation("androidx.compose.ui:ui-graphics:1.13.0")
    constraints {
        implementation("androidx.core:core:1.19.1")
        implementation("androidx.core:core-ktx:1.19.1")
        implementation("androidx.navigationevent:navigationevent:1.1.2")
    }
    compileOnly("io.github.libxposed:api:102.0.0")
    implementation("io.github.libxposed:service:102.0.0")
}
