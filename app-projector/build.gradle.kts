plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.hy320.agent"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.hy320.agent"
        minSdk = 24
        targetSdk = 35
        versionCode = (project.findProperty("appVersionCode") as String?)?.toIntOrNull() ?: 1
        versionName = (project.findProperty("appVersionName") as String?) ?: "1.0"
    }

    signingConfigs {
        val ks = rootProject.file("hy320-release.jks")
        if (ks.exists()) {
            create("release") {
                storeFile = ks
                storePassword = System.getenv("KEYSTORE_PASSWORD") ?: "hy320pass"
                keyAlias = System.getenv("KEY_ALIAS") ?: "hy320key"
                keyPassword = System.getenv("KEY_PASSWORD") ?: "hy320pass"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            signingConfig = signingConfigs.findByName("release") ?: signingConfig
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(project(":shared"))
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
}
