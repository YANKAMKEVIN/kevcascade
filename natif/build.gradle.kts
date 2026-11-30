buildscript {
    repositories {
        if (System.getenv("ANDROID_HOME") != null || System.getenv("ANDROID_SDK_ROOT") != null) google()
        mavenCentral()
    }
    dependencies {
        // AGP sur le chargeur de classes racine (exigé par la cible Android de Kotlin Multiplatform),
        // seulement là où le SDK Android existe.
        val hasSdk = System.getenv("ANDROID_HOME") != null || System.getenv("ANDROID_SDK_ROOT") != null || file("local.properties").exists()
        if (hasSdk) classpath(libs.android.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.kover) apply false
}

/** Qualité commune à tous les modules : style (ktlint) et analyse statique (detekt). */
subprojects {
    if (buildFile.exists().not()) return@subprojects
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    apply(plugin = "io.gitlab.arturbosch.detekt")

    extensions.configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
        version.set("1.7.1")
        filter {
            exclude { it.file.path.contains("/build/") }
        }
    }
    extensions.configure<io.gitlab.arturbosch.detekt.extensions.DetektExtension> {
        buildUponDefaultConfig = true
        config.setFrom(rootProject.file("config/detekt.yml"))
        source.setFrom(
            fileTree("src") {
                include("**/*.kt")
                exclude("**/build/**")
            },
        )
    }
    // Échecs de tests lisibles dans les journaux de la CI (pile complète).
    tasks.withType<Test>().configureEach {
        testLogging {
            events("failed")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            showStandardStreams = true
        }
    }
    // detekt 1.23 embarque Kotlin 2.0 : sa propre configuration garde cette version.
    configurations.matching { it.name == "detekt" }.configureEach {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jetbrains.kotlin") useVersion("2.0.21")
        }
    }
}
