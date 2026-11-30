# KevAwalé natif

KevAwalé en **Kotlin Multiplatform + Compose Multiplatform** : une seule base de code Kotlin pour Android et iOS,
rendue nativement (Skia, 120 Hz), avec les vibrations, les sons et les gestes du système. C'est le **jeu pilote**
qui fixe le modèle pour porter les autres jeux web.

L'appli Capacitor (`android/`, `ios/`) reste en place tant que la version native n'a pas fait ses preuves ;
les deux s'installent côte à côte (`dev.kevin.kevawale` et `dev.kevin.kevawale.natif`).

## Essayer

- **Android** : à chaque fusion dans `main`, la CI publie
  [kevawale-natif.apk](https://github.com/yankamkevin/kevawale/releases/download/natif-v1.2.0/kevawale-natif.apk)
  (signé avec la clé de Kevin, R8, release).
- **iOS** : sans compte Apple Developer, l'appli est compilée et lancée sur simulateur en CI uniquement.
- **Bureau** (développement) : `./gradlew :composeApp:run` ouvre le jeu dans une fenêtre.

## Modules

| Module | Rôle | Plateformes |
|---|---|---|
| `kit:core` | Socle réutilisable, Kotlin pur : hasard reproductible (Mulberry32 identique au JS), sauvegarde versionnée (somme FNV-1a, copie de secours, migrations), pile d'écrans | JVM, iOS |
| `kit:ui` | Socle réutilisable, Compose : vibrations (composition haptique Android, Taptic Engine), sons (SoundPool, AVAudioPlayer), stockage, retour Android, glisser du bord iOS, écran allumé, plein écran | Android, iOS, bureau |
| `core` | Le jeu : domaine (règles, IA, campagne, cas d'usage) et données (sauvegarde) | JVM, iOS |
| `composeApp` | Présentation (ViewModels, état d'écran) et interface Compose partagée | Android, iOS, bureau |
| `androidApp` | Coquille Android : écran de démarrage, bord à bord, signature | Android |
| `iosApp` | Coquille SwiftUI générée par XcodeGen (`project.yml`) | iOS |

Architecture propre (domain / data / presentation / ui / di), MVVM, Koin, un composable par fichier,
écrans en trio `Screen` / `Content` / `Preview`, textes dans `composeResources/values/strings.xml`,
espacements en jetons (`ui/theme/Spacing.kt`).

## Le jeu web comme spécification

Le jeu web reste la référence. `npm run natif:fixtures` écrit dans `spec/` ce que fait le code TypeScript
(plus de 1 500 coups avec leurs captures, les choix de l'IA avec le nombre de nœuds visités, l'enveloppe de
sauvegarde octet pour octet, la campagne). Les tests de conformité Kotlin (`core/src/jvmTest`) exigent le
même résultat. La CI web vérifie que `spec/` est à jour.

`npm run natif:sons` rend le synthé WebAudio du jeu en fichiers WAV (mêmes sons, même musique).

## Qualité

- `./gradlew ktlintCheck detekt` : style et analyse statique.
- `./gradlew :core:jvmTest :kit:core:jvmTest koverVerify` : domaine, conformité, couverture ≥ 90 %.
- `./gradlew :composeApp:desktopTest` : ViewModels et parcours d'interface complet (bureau).
- CI (`.github/workflows/natif.yml`) : tout ce qui précède, APK release lancé sur émulateur, parcours
  instrumenté (Route des Maîtres jouée au doigt, pause par le retour système, captures), tests Kotlin/Native
  et lancement sur simulateur iPhone.

## Écarts assumés au modèle KMP habituel

- **Navigation en Kotlin pur** (`AppNavigator` sur `kit:core` `BackStack`) plutôt qu'androidx.navigation :
  pile testable sans interface, transitions maîtrisées, un magasin de ViewModels par écran.
- **Accents en `Long` ARGB** dans le domaine : le domaine ne dépend pas de Compose.
- **États d'écran avec quelques types du domaine** (`GameState`, `MoveResult`, `StarGoal`) : le plateau
  anime exactement le résultat calculé par les règles ; recopier ces structures n'apporterait rien.

## Porter un autre jeu avec ce modèle

1. Copier `kit/` tel quel (il sera extrait en bibliothèque quand le deuxième jeu l'utilisera).
2. Écrire `outils/fixtures.ts` pour le jeu web, puis le domaine Kotlin jusqu'à ce que la conformité passe.
3. Rendre les sons (`outils/sons.ts`), reprendre le thème (`ui/theme`) et les composants (`ui/components`).
4. Écrire présentation, écrans, parcours d'interface ; reprendre `androidApp`, `iosApp`, `ci/` et le workflow.
