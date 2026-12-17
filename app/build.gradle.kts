plugins {
    id("com.android.application")
}

android {
    namespace = "io.github.liuran001.mmliquidglass"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.liuran001.mmliquidglass"
        minSdk = 26
        targetSdk = 34
        versionCode = providers.gradleProperty("releaseCode").map { it.toInt() }.orElse(18).get()
        versionName = providers.gradleProperty("releaseVersion").orElse("0.2.4").get()
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    compileOnly("io.github.libxposed:api:102.0.0")
    implementation("io.github.libxposed:service:102.0.0")
}
