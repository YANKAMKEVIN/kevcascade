# Mécanimo natif

Mécanimo en **Kotlin Multiplatform + Compose Multiplatform** : une seule base de code Kotlin pour Android et iOS,
rendue nativement (Skia, 120 Hz), avec les vibrations, les sons et les gestes du système. Même modèle que le
pilote KevAwalé.

L'appli Capacitor (`android/`, `ios/`) reste en place tant que la version native n'a pas fait ses preuves ;
les deux s'installent côte à côte (`dev.kevin.kevcascade` et `dev.kevin.kevcascade.natif`).

## Essayer

- **Android** : à chaque fusion dans `main`, la CI publie
  [kevcascade-natif.apk](https://github.com/yankamkevin/kevcascade/releases/download/natif-v1.3.0/kevcascade-natif.apk)
  (signé avec la clé de Kevin, R8, release).
- **iOS** : sans compte Apple Developer, l'appli est compilée et lancée sur simulateur en CI uniquement.
- **Bureau** (développement) : `./gradlew :composeApp:run` ouvre le jeu dans une fenêtre.

## Modules

| Module | Rôle | Plateformes |
|---|---|---|
| `kit:core` | Socle réutilisable, Kotlin pur : hasard reproductible, sauvegarde versionnée (somme FNV-1a, copie de secours, migrations), pile d'écrans | JVM, iOS |
| `kit:physics` | Portage de planck.js 1.5.1 (Box2D) avec `JsMath` : même simulation que le web, au bit près | JVM, iOS |
| `kit:ui` | Socle réutilisable, Compose : vibrations, sons (SoundPool, AVAudioPlayer), stockage, retour Android, glisser du bord iOS, écran allumé | Android, iOS, bureau |
| `core` | Le jeu : simulation des machines, 24 niveaux, atelier (pose, rotation, zones), `PlaySession` (toute la logique d'un niveau, sans interface), progression et sauvegarde | JVM, iOS |
| `composeApp` | Présentation (ViewModels, effets du plateau, sons et vibrations) et interface Compose partagée | Android, iOS, bureau |
| `androidApp` | Coquille Android : écran de démarrage, bord à bord, signature | Android |
| `iosApp` | Coquille SwiftUI générée par XcodeGen (`project.yml`) | iOS |

Architecture propre (domain / data / presentation / ui / di), MVVM, Koin, textes dans
`composeResources/values/strings.xml`. Le plateau est dessiné dans un seul `Canvas` par image, sans
allocation par objet ; les illustrations sont chargées en chaînes de mip-maps pour rester nettes à toute taille.

## Ce que le natif ajoute au jeu web

La simulation, les niveaux et la sauvegarde principale restent ceux du web, au bit près. Le natif ajoute, autour,
ce que la grille de QA des meilleurs jeux mobiles demande :

- **Trajectoire fantôme** : dans l'atelier, le chemin de Lumi jusqu'à son premier rebond, retracé à chaque pièce bougée.
- **Tutoriel guidé** au premier niveau : silhouette qui brille, main qui montre le geste, pièce qui s'aimante.
- **Chaîne** : compteur « ×N », « +1 » qui volent du maillon au compteur, note qui monte d'un cran, vibration légère.
- **Échec expliqué** (sortie, arrêt, boucle), trace de la tentative ratée, retour à l'atelier en 0,6 s et bouton « Relancer ».
- **Victoire** : huit titres, phrase qui nomme la performance, carte postale de la scène finale, album du monde qui se remplit.
- **Album** de cartes postales (une page par monde) et **série** de jours joués d'affilée.

Ces données propres au natif vivent dans une seconde sauvegarde versionnée (`kevcascade.meta`), pour que
`kevcascade.save` reste identique à celle du web. Les tests `QaGridTest` (tailles et place des boutons, un toucher
du titre au plateau, relance en un toucher) et `AccessibilityTest` (contrastes WCAG, simulation du daltonisme)
tiennent la grille dans la CI.

## Le jeu web comme spécification

Le jeu web reste la référence. `npm run natif:fixtures` écrit dans `spec/` ce que fait le code TypeScript
(physique pas à pas, simulations complètes des 24 niveaux avec leur résultat, règles de l'atelier, enveloppe de
sauvegarde octet pour octet, progression). Les tests de conformité Kotlin (`core/src/jvmTest`,
`kit/physics/src/jvmTest`) exigent le même résultat. La CI web vérifie que `spec/` est à jour.

`npm run natif:niveaux` génère les niveaux Kotlin depuis `src/game/levels`, et `npm run natif:sons` rend le
synthé WebAudio du jeu en fichiers WAV (mêmes sons, même musique, une gamme par monde).

## Qualité

- `./gradlew ktlintCheck detekt` : style et analyse statique.
- `./gradlew :kit:core:jvmTest :kit:physics:jvmTest :core:jvmTest koverVerify` : domaine, conformité, couverture.
  Les 24 niveaux y sont résolus avec 3 étoiles en jouant comme un joueur (glisser, tourner, lancer).
- `./gradlew :composeApp:desktopTest` : ViewModels, puis les 24 niveaux joués au doigt dans l'interface
  complète (bureau, format téléphone).
- CI (`.github/workflows/natif.yml`) : tout ce qui précède, APK release lancé sur émulateur, parcours
  instrumenté (l'Établi joué au doigt, retour système, captures), tests Kotlin/Native et lancement sur
  simulateur iPhone.

## Écarts assumés au modèle KMP habituel

- **Navigation en Kotlin pur** (`AppNavigator` sur `kit:core` `BackStack`) plutôt qu'androidx.navigation.
- **La partie vit dans le domaine** (`PlaySession`) : le ViewModel ne fait que la cadencer image par image et
  relayer sons, vibrations et effets ; c'est ce qui permet de tester tous les niveaux sans interface.
- **Le plateau lit l'état de la partie à chaque image** (`frameTick`) au lieu de passer par un état d'écran :
  seule la phase de dessin est rejouée, sans recomposition.
