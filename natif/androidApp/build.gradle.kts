plugins {
    id("com.android.application")
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

// Même version que le jeu web (package.json) ; versionCode : 1.2.3 -> 10203.
val webVersion: String =
    Regex("\"version\"\\s*:\\s*\"([0-9.]+)\"").find(rootDir.resolve("../package.json").readText())?.groupValues?.get(1) ?: "0.0.0"
val semver = webVersion.split('.').map { it.toInt() }

// Signature : la clé de Kevin arrive par variables d'environnement (secrets de la CI), jamais versionnée.
val keystore: String? = System.getenv("KEV_KEYSTORE")?.takeIf { file(it).exists() }

android {
    namespace = "dev.kevin.kevcascade.android"
    compileSdk =
        libs.versions.android.compileSdk
            .get()
            .toInt()

    defaultConfig {
        applicationId = "dev.kevin.kevcascade.natif"
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
        targetSdk =
            libs.versions.android.targetSdk
                .get()
                .toInt()
        versionCode = semver[0] * 10000 + semver[1] * 100 + semver[2]
        versionName = webVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystore != null) {
            create("kevin") {
                storeFile = file(keystore)
                storePassword = System.getenv("KEV_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEV_KEY_ALIAS") ?: "kevin"
                keyPassword = System.getenv("KEV_KEY_PASSWORD") ?: System.getenv("KEV_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("kevin") ?: signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":composeApp"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.koin.android)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
