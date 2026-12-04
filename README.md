# Mécanimo

Puzzle physique à réactions en chaîne, jouable sur ordinateur et sur mobile (tactile).

La nuit, dans le grenier d'un vieil horloger-jouetier, Lumi, une petite bille de verre lumineuse, roule de diorama en diorama pour rallumer les lanternes. Tu poses des **planches**, des **ressorts** et des **ventilateurs** dans les zones lumineuses, puis tu appuies sur **Lancer** : dominos, boutons, trappes, bascules et pétards à mèche s'enchaînent. Chaque lanterne allumée vaut une étoile, et deux étincelles cachées sur le bon chemin donnent les deux autres.

**Jouer : https://yankamkevin.github.io/kevcascade/**

(Le dépôt et l'adresse gardent le nom de travail « kevcascade » pour ne pas casser les liens.)

## Appli Android

APK installable (Capacitor), plein écran, en portrait comme en paysage, icône et écran de démarrage tirés de l’illustration du titre (Lumi, la bille de verre lumineuse, devant les engrenages de l’atelier). L’APK se télécharge depuis le téléphone : <https://github.com/yankamkevin/kevcascade/releases/latest/download/kevcascade.apk> (l’ouvrir, puis autoriser l’installation).

- Bouton retour, comme Échap : il referme les réglages, ramène d’un niveau à la carte (les pièces posées restent en brouillon), de la carte au titre ; au titre, il quitte l’appli.
- Quand l’appli passe derrière, la simulation et le son s’arrêtent ; tout repart au retour.
- Tout est embarqué, polices comprises (Rye pour les titres, Fraunces et Nunito, aussi servies par le jeu web ; licence OFL de Rye dans `src/fonts/rye/`) : l’appli marche hors ligne.

La CI (`.github/workflows/android.yml`) construit l’APK, le fait jouer au doigt sur un émulateur Android (`e2e/android.mjs` : réglages, carte, niveau 1-1 résolu au doigt jusqu’aux trois étoiles, bouton retour, arrière-plan, paysage) puis le publie dans les Releases à chaque fusion. Signature : secrets `ANDROID_KEYSTORE_BASE64` et `ANDROID_KEYSTORE_PASSWORD`, créés par `bash mobile/creer-cle.sh`.

## Appli iOS

Le même jeu existe en appli iPhone et iPad (Capacitor), construite et lancée sur un simulateur iPhone à chaque PR (`.github/workflows/ios.yml`, `e2e/ios.mjs`).

- **Usages d'iOS** : plein écran sans barre d'état, indicateur d'accueil discret (un premier glisser du bas ne quitte pas la partie par mégarde), interface hors de l'encoche et de la barre d'accueil (`env(safe-area-inset-*)`), pas de rebond de la page. Le **glisser depuis le bord gauche** fait ce que fait le bouton retour d'Android ; l'appli ne se ferme jamais d'elle-même (règle de l'App Store). En arrière-plan, la partie se met en pause.
- **Icône et démarrage** : `npm run mobile:icones-ios` (même source que l'icône Android).
- **Version** : `npm run mobile:ios` reprend la version de `package.json` (et le numéro de build, comme le versionCode d'Android).

```bash
npm run mobile:ios      # jeu construit -> ios/ (Mac avec Xcode pour la suite)
open ios/App/App.xcodeproj
```

**Ce qu'il reste à faire de ton côté (Kevin)** : sans compte Apple Developer (99 $ par an), l'appli n'est pas signée ; elle tourne sur le simulateur mais ne s'installe ni sur un vrai iPhone, ni sur TestFlight, ni sur l'App Store. Avec le compte, il faudra créer l'identifiant `dev.kevin.kevcascade` dans App Store Connect et ajouter aux secrets du dépôt le certificat de distribution et une clé d'API App Store Connect ; la CI pourra alors publier sur TestFlight.

## Contenu

- 24 niveaux faits main, en 3 mondes : *L'Établi* (planches, dominos, trappes, bascules), *Le Jardin d'horlogerie* (ressorts, ventilateurs, interrupteurs), *Les Toits de lune* (pétards, mèches, grandes cascades).
- Physique Box2D (planck.js), pas fixe de 1/60 s, entièrement déterministe.
- Retour « juteux » : traînée lumineuse, particules, secousses à l'explosion, ralenti à l'approche de la lanterne, vibrations sur mobile.
- Sons et musique 100 % synthétisés (WebAudio) : chaque domino joue la note suivante d'une gamme pentatonique, la réaction devient une mélodie.
- Sauvegarde automatique : progression, étoiles, et pièces posées sur chaque niveau (brouillon).
- Jouable à la souris, au doigt **et au clavier seul** : Tab jusqu'à une pièce du plateau d'outils, Entrée pour la poser, flèches pour la déplacer case par case, R / Q pour la tourner, N (Maj+N) pour passer à la pièce suivante, Suppr pour la retirer, Espace pour lancer, Échap pour revenir à la carte.

## Qualité

| Exigence | Ce qui est en place |
| --- | --- |
| Code typé et modulaire | TypeScript strict (`noUncheckedIndexedAccess`), cœur pur sans DOM (`src/core`), rendu, audio et interface séparés ; aucun fichier de plus de 400 lignes (ESLint + `npm run sizes` en CI). |
| Tests nombreux | 352 tests Vitest : chaque niveau est vérifié (structure, solution légale posée comme au doigt — et aussi avec les seules actions du clavier — puis rejouée en headless jusqu'aux 3 étoiles, échec sans pièce, robustesse à ±1 % de gravité, déterminisme pas à pas même entrelacé avec une autre partie), plus la physique, l'atelier, la pose, la sauvegarde (quota plein, JSON tronqué), la progression et des garde-fous de performance. |
| Parcours complet automatisé | Playwright joue **les 24 niveaux à la souris**, du titre jusqu'à 72/72 étoiles, en glissant les pièces et en les tournant avec les boutons, comme un joueur. Traversée des écrans (titre, réglages, mondes, niveau, victoire, carte) en bureau et en mobile. Niveau 1-1 joué **sans souris**, du titre au niveau suivant. Scénarios mobiles (Pixel 7) : pièce posée, déplacée, tournée **au doigt** (vrais événements tactiles), densité de pixels plafonnée, pause onglet caché, brouillon et progression conservés après rechargement, échec puis retour à l'atelier, sauvegarde corrompue, alerte quand la sauvegarde échoue. **Téléphone couché** (863 × 360 et 568 × 320) : plateau sur toute la hauteur sans rien qui le recouvre, niveau gagné au doigt, fenêtres de victoire et de réglages entières, rotation en pleine partie sans perdre les pièces. **Captures de référence** du plateau (4 niveaux, pièces posées, réaction en cours ; bureau et mobile) avec horloge figée et hasard à graine fixe : une régression visuelle fait échouer la CI. |
| CI qui bloque | `.github/workflows/ci.yml` : types, lint, taille des fichiers, tests, build, budget de poids, puis Playwright bureau + mobile. Le déploiement Pages (`pages.yml`) ne part que si la CI passe. |
| Sauvegarde robuste | Format versionné (v2) avec migrations (v1), somme de contrôle FNV-1a, copie de secours de la dernière sauvegarde saine, nettoyage défensif de toute valeur inattendue, fonctionnement sans stockage (navigation privée) ou avec un stockage plein (progression toujours lue, copie de secours sacrifiée pour écrire la principale). Si rien ne peut être écrit, un bandeau prévient le joueur que sa progression n'est gardée que tant que la page reste ouverte. |
| Performance mobile | Canvas 2D sans filtres coûteux, densité de pixels plafonnée à 2 puis abaissée automatiquement si l'appareil peine, particules en pool fixe, décor pré-rendu dans des calques, traînée en tampon circulaire, pause et son coupé quand l'onglet est caché, téléphone couché : titre à gauche, pièces et Lancer à droite, plateau sur toute la hauteur (≈ 1,7 fois plus grand qu'avec l'interface en haut et en bas), simulation à pas fixe découplée de l'affichage, aucun fichier son à charger. |
| Direction artistique | Diorama de papier et de bois sous une lumière d'atelier : illustrations peintes générées pour le jeu avec un « ADN » de style verrouillé (voir `art/`). L'interface est un **jouet mécanique en bois** : bois clair verni, laque rouge, laiton, sur bleu nuit ; titre en Rye ; chaque bouton est une planchette montée sur un levier qui s'abaisse ; le menu est un coffret où une bille dévale une rampe et fait tomber des dominos en boucle (immobile si le système demande moins d'animations). Habillage rangé par composant : `src/ui/habillage/` et `src/styles/`. |

## À décider par Kevin

- Six niveaux (1-8, 2-2, 2-7, 2-8, 3-3, 3-8) se font à trois étoiles avec une pièce de moins que le stock : réduire le stock ou garder la marge ?
- Aucune indication à l'écran du jeu au clavier (les touches ne sont expliquées que dans l'infobulle des pièces et ce README) : ajouter un texte d'aide, et lequel ?

## Commandes

```bash
npm ci
npm run dev        # serveur de développement
npm run check      # types + lint + tests + build
npm run e2e        # parcours Playwright (lance build + preview ; PW_PORT=5555 pour changer de port)
npx playwright test e2e/captures.spec.ts --update-snapshots   # après un changement VOULU du visuel (vérifier les images)
```

Outils de conception des niveaux (Node + tsx) :

```bash
npx tsx scripts/lab.ts 2-4            # simule un niveau, trace le trajet, écrit un SVG de contrôle
npx tsx scripts/search.ts 2-4 5000    # recherche aléatoire de solutions (mesure la difficulté)
npx tsx scripts/robust.ts 2-4         # robustesse de la solution aux variations de gravité
npx tsx scripts/sparks.ts             # place les étincelles sur le trajet de la solution
```

## Architecture

```
src/
  core/            logique pure, testée sans navigateur
    types.ts         schéma des niveaux
    geometry.ts      dimensions, réglages physiques, géométrie
    physics/         construction du monde planck.js
    sim/             simulation : déclencheurs, mèches, verdict, événements
    levels/          niveaux faits main (+ kit d'écriture)
    placement.ts     règles de pose (zones, grille, stock, chevauchements)
    editor.ts        poser / déplacer / tourner / retirer
    progress.ts      étoiles, déblocage
    save/            sauvegarde versionnée
  render/          rendu Canvas 2D, particules, caméra, illustrations
  audio/           sons et musique synthétisés
  ui/              écrans et interface de partie (DOM léger, sans framework)
  game/            boucle, navigation, partie
```

Œuvre originale : personnages, mondes et illustrations créés pour ce jeu.
