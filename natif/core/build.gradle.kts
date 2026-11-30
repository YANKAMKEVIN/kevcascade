plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kover)
}

kotlin {
    jvm {
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    }
    iosX64()
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            api(project(":kit:core"))
            api(project(":kit:physics"))
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
        jvmTest.dependencies {
            implementation(libs.kotlinx.serialization.json)
        }
    }
}

tasks.withType<JavaCompile>().configureEach { options.release.set(17) }

// Les fixtures de conformité (tirées du jeu web) sont lues depuis natif/spec.
tasks.withType<Test>().configureEach {
    systemProperty("kev.spec", rootProject.file("spec").absolutePath)
    maxHeapSize = "2g"
}

kover {
    reports {
        filters { excludes { packages("dev.kevin.kevcascade.domain.levels") } }
        verify {
            rule { minBound(90) }
        }
    }
}
