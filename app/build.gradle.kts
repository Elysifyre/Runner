import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.compose.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.paparazzi)
}

ktlint {
    android.set(true)
    // Compose rules from io.nlopez.compose.rules, same rule set COUI itself uses.
    dependencies {
        // ktlint-gradle 15.x: `ktlintRuleset` is the ruleset configuration.
        add("ktlintRuleset", "io.nlopez.compose.rules:ktlint:0.7.0")
    }
}

android {
    namespace = "com.elysifyre.runner"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.elysifyre.runner"
        // 33 is the minimum for coui-blur (ColorOS 17 material blur needs runtime shaders).
        // The app still ships a correct opaque fallback for devices without the shader.
        minSdk = 33
        targetSdk = 37
        versionCode = 7
        versionName = "0.7.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Release signing: put a keystore.properties next to the root build.gradle.kts
    // (see docs/RELEASE.md). Without it the release APK stays unsigned.
    val keystoreProperties = Properties()
    val keystoreFile = rootProject.file("keystore.properties")
    if (keystoreFile.exists()) {
        keystoreProperties.load(FileInputStream(keystoreFile))
    }
    signingConfigs {
        if (keystoreFile.exists()) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            if (keystoreFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    packaging {
        jniLibs {
            // aria2c is shipped as libaria2c.so in jniLibs so Android extracts it
            // into nativeLibraryDir, where it can be executed (API 29+ W^X rule).
            useLegacyPackaging = true
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.jsoup)

    // COUI — ColorOS 17 component kit (Compose Multiplatform 1.11.1)
    implementation(libs.coui.ui.android)
    implementation(libs.coui.preference.android)
    implementation(libs.coui.icons.android)
    implementation(libs.coui.blur.android)
    implementation(libs.coui.squircle.android)
    implementation(libs.coui.nav.android)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
