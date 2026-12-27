plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Screenshots for the tests: not even started while the signed bundle is built (release.yml), next to the keystore.
if (gradle.startParameter.taskNames.none { it.contains("bundleRelease") }) apply(plugin = "io.github.takahirom.roborazzi")

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

android {
    namespace = "app.simple.launcher"
    // Compose 1.13 (BOM 2026.11) requires compiling against API 37.1.
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "app.simple.launcher"
        minSdk = 26
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
        versionName = (System.getenv("VERSION_NAME") ?: "0.1.0").removePrefix("v")
    }

    signingConfigs {
        create("release") {
            val ks = System.getenv("ANDROID_KEYSTORE_PATH")
            if (ks != null) {
                storeFile = file(ks)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // Direct mode (SMS permissions without the default-SMS role) is for tests and hand-installed builds only: Play allows
            // SMS permissions to the default SMS handler, so the Play build only ever uses the role (ADR 0005, ADR 0007).
            buildConfigField("boolean", "SMS_DIRECT_MODE_OFFERED", "true")
        }
        release {
            buildConfigField("boolean", "SMS_DIRECT_MODE_OFFERED", "false")
            isMinifyEnabled = true
            isShrinkResources = true
            // Play asks for native debug symbols so crash reports of the bundled native libraries are readable.
            ndk { debugSymbolLevel = "SYMBOL_TABLE" }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            if (System.getenv("ANDROID_KEYSTORE_PATH") != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint { abortOnError = true }
    testOptions { unitTests { isIncludeAndroidResources = true } }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended") // Apache-2.0; R8 strips unused icons
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("io.coil-kt:coil-compose:2.7.0") // Apache-2.0, photos de contacts
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation(platform("androidx.compose:compose-bom:2026.12.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.4.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("com.vaadin.external.google:android-json:0.0.20131108.vaadin1") // Apache-2.0 org.json for plain JVM tests
    // Test-only (Apache-2.0): runs SQLite, receivers and SMS code on the JVM, so they can be checked without an emulator.
    testImplementation("org.robolectric:robolectric:4.18.1")
    // Screenshot tests on the JVM (Roborazzi, Apache-2.0): every screen rendered without an emulator, see docs/testing.md.
    testImplementation(platform("androidx.compose:compose-bom:2026.12.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.83.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.83.0")
    testImplementation("androidx.test:core:1.7.0")
}
