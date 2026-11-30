rootProject.name = "kevcascade-natif"

// Le dépôt Maven de Google n'est consulté que là où le SDK Android existe.
val withGoogle =
    System.getenv("ANDROID_HOME") != null || System.getenv("ANDROID_SDK_ROOT") != null || File(settingsDir, "local.properties").exists()

pluginManagement {
    val google = System.getenv("ANDROID_HOME") != null || System.getenv("ANDROID_SDK_ROOT") != null
    repositories {
        if (google) google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        if (withGoogle) google()
        mavenCentral()
    }
}

/*
 * Modules
 *  - kit:core     socle réutilisable par tous les jeux, Kotlin pur (hasard reproductible, sauvegarde versionnée, pile d'écrans)
 *  - kit:physics  moteur physique 2D, Kotlin pur (portage au bit près de planck.js)
 *  - kit:ui       socle réutilisable, Compose Multiplatform (vibrations, sons, stockage, retour, veille, composants)
 *  - core         le jeu en Kotlin pur : domaine (niveaux, atelier, simulation, progression) et données (sauvegarde)
 *  - composeApp   le jeu à l'écran : présentation (ViewModels) et interface Compose, partagée Android + iOS
 *  - androidApp   l'appli Android (coquille fine autour de composeApp)
 *  - iosApp       (hors Gradle) l'appli iOS : projet Xcode généré par XcodeGen, coquille SwiftUI fine
 *
 * Sans SDK Android (conteneur de développement sans accès au dépôt Maven de Google), seuls les modules
 * Kotlin purs sont inclus : ils se compilent et se testent partout. La CI a toujours le SDK.
 */
val hasAndroidSdk = System.getenv("ANDROID_HOME") != null || System.getenv("ANDROID_SDK_ROOT") != null || file("local.properties").exists()

include(":kit:core")
include(":kit:physics")
include(":core")
if (hasAndroidSdk) {
    include(":kit:ui")
    include(":composeApp")
    include(":androidApp")
}
