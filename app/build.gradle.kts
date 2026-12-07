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
        versionCode = 17
        versionName = "0.2.3-backdrop.11"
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
