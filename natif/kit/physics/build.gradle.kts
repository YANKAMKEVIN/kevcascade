plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kover)
}

/*
 * Moteur physique 2D : portage fidèle, opération pour opération, de la partie de planck.js (Box2D)
 * dont se servent les jeux (corps, polygones, cercles, contacts, pivot, collisions continues).
 * Même arithmétique IEEE 754 et mêmes fonctions trigonométriques (fdlibm) que le moteur JavaScript :
 * une simulation donne la même trajectoire, au bit près, sur le web, Android et iOS.
 */
kotlin {
    jvm {
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    }
    iosX64()
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        jvmTest.dependencies {
            implementation(libs.kotlinx.serialization.json)
        }
    }
}

tasks.withType<JavaCompile>().configureEach { options.release.set(17) }

tasks.withType<Test>().configureEach {
    systemProperty("kev.spec", rootProject.file("spec").absolutePath)
}

kover {
    reports {
        verify {
            rule { minBound(85) }
        }
    }
}
