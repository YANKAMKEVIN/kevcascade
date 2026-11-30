# Koin résout les ViewModels par leur classe : on garde leurs noms.
-keep class * extends androidx.lifecycle.ViewModel { <init>(...); }
# Ressources Compose Multiplatform (lues par chemin).
-keep class dev.kevin.kevcascade.resources.** { *; }
-dontwarn org.slf4j.**
