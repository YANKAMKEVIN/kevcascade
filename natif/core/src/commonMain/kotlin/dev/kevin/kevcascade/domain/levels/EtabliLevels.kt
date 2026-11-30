// Fichier généré par natif/outils/niveaux-kotlin.ts depuis le jeu web : ne pas modifier à la main.
package dev.kevin.kevcascade.domain.levels

import dev.kevin.kevcascade.domain.model.EntityDef.Ball
import dev.kevin.kevcascade.domain.model.EntityDef.Button
import dev.kevin.kevcascade.domain.model.EntityDef.Crate
import dev.kevin.kevcascade.domain.model.EntityDef.Domino
import dev.kevin.kevcascade.domain.model.EntityDef.Gate
import dev.kevin.kevcascade.domain.model.EntityDef.Goal
import dev.kevin.kevcascade.domain.model.EntityDef.Seesaw
import dev.kevin.kevcascade.domain.model.EntityDef.Spark
import dev.kevin.kevcascade.domain.model.EntityDef.Wall
import dev.kevin.kevcascade.domain.model.EntityDef.Weight
import dev.kevin.kevcascade.domain.model.LevelDef
import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.WorldId
import dev.kevin.kevcascade.domain.model.Zone

/** L'Établi : Planches, dominos et trappes. */
@Suppress("LargeClass", "LongMethod", "MagicNumber")
internal object EtabliLevels {
    val levels: List<LevelDef> =
        listOf(
            LevelDef(
                id = "1-1",
                world = WorldId.ETABLI,
                name = "Premier élan",
                hint = "Glisse la planche dans la zone lumineuse, tourne-la, puis appuie sur Lancer.",
                entities =
                    listOf(
                        Ball(x = 1.0, y = 2.4),
                        Wall(x = 2.1, y = 3.1, w = 3.847, h = 0.3, angle = 8.973),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Wall(x = 3.6, y = 13.0, w = 0.3, h = 3.2),
                        Goal(x = 1.8, y = 13.9),
                        Spark(x = 4.5, y = 6.75),
                        Spark(x = 3.0, y = 9.0),
                    ),
                zones = listOf(Zone(3.0, 5.0, 6.0, 5.0)),
                inventory = mapOf(PieceKind.PLANK to 1),
                solution = listOf(Placement(PieceKind.PLANK, 5.5, 7.0, 345.0)),
            ),
            LevelDef(
                id = "1-2",
                world = WorldId.ETABLI,
                name = "Zigzag",
                hint = "Deux planches : la première envoie Lumi à droite, la seconde la renvoie sous l’abri.",
                entities =
                    listOf(
                        Ball(x = 1.5, y = 1.2),
                        Wall(x = 1.8, y = 11.15, w = 3.6, h = 0.3),
                        Wall(x = 3.45, y = 10.7, w = 0.3, h = 0.6),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Wall(x = 4.6, y = 14.1, w = 0.3, h = 1.0),
                        Goal(x = 1.6, y = 13.9),
                        Spark(x = 3.75, y = 6.0),
                        Spark(x = 4.25, y = 10.75),
                    ),
                zones = listOf(Zone(0.5, 3.5, 4.0, 3.0), Zone(5.5, 8.5, 4.0, 3.0)),
                inventory = mapOf(PieceKind.PLANK to 2),
                solution = listOf(Placement(PieceKind.PLANK, 1.5, 4.5, 210.0), Placement(PieceKind.PLANK, 6.25, 10.25, 330.0)),
            ),
            LevelDef(
                id = "1-3",
                world = WorldId.ETABLI,
                name = "La vague",
                hint = "Fais tomber le premier domino : le dernier appuiera sur le bouton.",
                entities =
                    listOf(
                        Ball(x = 1.2, y = 1.2),
                        Wall(x = 6.25, y = 7.15, w = 7.5, h = 0.3),
                        Domino(x = 3.3, y = 7.0),
                        Domino(x = 3.92, y = 7.0),
                        Domino(x = 4.54, y = 7.0),
                        Domino(x = 5.16, y = 7.0),
                        Domino(x = 5.78, y = 7.0),
                        Domino(x = 6.4, y = 7.0),
                        Domino(x = 7.02, y = 7.0),
                        Button(id = "b1", x = 7.9, y = 6.87),
                        Ball(x = 9.0, y = 8.4, heldBy = "b1"),
                        Wall(x = 8.3, y = 10.7, w = 4.05, h = 0.3, angle = 147.095),
                        Goal(x = 5.6, y = 12.4),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Spark(x = 3.75, y = 5.25),
                        Spark(x = 9.0, y = 9.25),
                    ),
                zones = listOf(Zone(0.3, 2.8, 3.7, 3.4)),
                inventory = mapOf(PieceKind.PLANK to 1),
                solution = listOf(Placement(PieceKind.PLANK, 1.25, 3.25, 30.0)),
            ),
            LevelDef(
                id = "1-4",
                world = WorldId.ETABLI,
                name = "La trappe",
                hint = "La trappe s’ouvre quand on appuie sur le bouton rouge.",
                entities =
                    listOf(
                        Ball(x = 8.8, y = 1.2),
                        Wall(x = 4.25, y = 7.9, w = 5.533, h = 0.3, angle = 173.774),
                        Button(id = "b1", x = 3.2, y = 7.78, angle = -6.2),
                        Gate(x = 1.2, y = 12.1, w = 2.4, h = 0.25, heldBy = "b1"),
                        Wall(x = 2.55, y = 13.25, w = 0.3, h = 2.7),
                        Goal(x = 1.3, y = 13.9),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Spark(x = 5.75, y = 6.25),
                        Spark(x = 0.75, y = 8.75),
                    ),
                zones = listOf(Zone(5.8, 3.0, 4.0, 3.6)),
                inventory = mapOf(PieceKind.PLANK to 1),
                solution = listOf(Placement(PieceKind.PLANK, 8.25, 3.75, 315.0)),
            ),
            LevelDef(
                id = "1-5",
                world = WorldId.ETABLI,
                name = "Coup de caisse",
                hint = "Une caisse aussi peut appuyer sur un bouton.",
                entities =
                    listOf(
                        Ball(x = 1.0, y = 1.2),
                        Wall(x = 1.8, y = 2.0, w = 3.256, h = 0.3, angle = 10.62),
                        Wall(x = 6.7, y = 6.55, w = 3.0, h = 0.3),
                        Crate(x = 7.7, y = 5.95),
                        Wall(x = 8.6, y = 13.75, w = 2.8, h = 0.3),
                        Button(id = "b1", x = 8.8, y = 13.47),
                        Wall(x = 3.6, y = 14.0, w = 7.244, h = 0.3, angle = 173.66),
                        Gate(x = 4.4, y = 13.25, w = 0.25, h = 1.9, heldBy = "b1"),
                        Ball(x = 4.85, y = 13.4),
                        Wall(x = 2.275, y = 12.15, w = 4.55, h = 0.3),
                        Goal(x = 1.6, y = 13.6),
                        Spark(x = 6.75, y = 5.0),
                        Spark(x = 9.5, y = 11.0),
                    ),
                zones = listOf(Zone(3.2, 3.0, 4.0, 2.8)),
                inventory = mapOf(PieceKind.PLANK to 1),
                solution = listOf(Placement(PieceKind.PLANK, 5.5, 4.75, 30.0)),
            ),
            LevelDef(
                id = "1-6",
                world = WorldId.ETABLI,
                name = "Bascule",
                hint = "Le bouton lâche le poids… et la bascule fait le reste.",
                entities =
                    listOf(
                        Ball(x = 1.2, y = 1.2),
                        Wall(x = 5.475, y = 5.55, w = 3.45, h = 0.3),
                        Button(id = "b1", x = 5.4, y = 5.27),
                        Weight(x = 3.1, y = 6.2, heldBy = "b1"),
                        Seesaw(x = 5.0, y = 11.3, length = 4.4),
                        Wall(x = 7.05, y = 13.01, w = 0.3, h = 3.18),
                        Ball(x = 6.9, y = 10.89),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Goal(x = 6.1, y = 7.4),
                        Spark(x = 3.5, y = 3.25),
                        Spark(x = 3.5, y = 5.25),
                    ),
                zones = listOf(Zone(0.3, 2.6, 4.0, 3.0)),
                inventory = mapOf(PieceKind.PLANK to 1),
                solution = listOf(Placement(PieceKind.PLANK, 2.25, 3.5, 15.0)),
            ),
            LevelDef(
                id = "1-7",
                world = WorldId.ETABLI,
                name = "Trappe à lanterne",
                hint = null,
                entities =
                    listOf(
                        Ball(x = 8.8, y = 1.2),
                        Wall(x = 5.0, y = 9.75, w = 4.8, h = 0.3),
                        Domino(x = 3.1, y = 9.6),
                        Domino(x = 3.76, y = 9.6),
                        Domino(x = 4.42, y = 9.6),
                        Domino(x = 5.08, y = 9.6),
                        Domino(x = 5.74, y = 9.6),
                        Domino(x = 6.4, y = 9.6),
                        Button(id = "b1", x = 7.0, y = 9.47),
                        Wall(x = 7.45, y = 10.1, w = 0.3, h = 1.0),
                        Wall(x = 6.85, y = 8.25, w = 1.5, h = 0.3),
                        Gate(x = 8.6, y = 12.55, w = 2.2, h = 0.25, heldBy = "b1"),
                        Ball(x = 8.6, y = 12.1),
                        Wall(x = 7.35, y = 13.5, w = 0.3, h = 2.2),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Goal(x = 8.6, y = 13.9),
                        Spark(x = 7.0, y = 4.5),
                        Spark(x = 5.0, y = 8.0),
                    ),
                zones = listOf(Zone(5.5, 2.6, 4.2, 3.0)),
                inventory = mapOf(PieceKind.PLANK to 1),
                solution = listOf(Placement(PieceKind.PLANK, 8.75, 4.0, 165.0)),
            ),
            LevelDef(
                id = "1-8",
                world = WorldId.ETABLI,
                name = "Le grand mécanisme",
                hint = null,
                entities =
                    listOf(
                        Ball(x = 0.8, y = 1.2),
                        Wall(x = 1.3, y = 1.9, w = 2.236, h = 0.3, angle = 10.305),
                        Wall(x = 6.7, y = 4.75, w = 6.2, h = 0.3),
                        Domino(x = 4.3, y = 4.6),
                        Domino(x = 4.94, y = 4.6),
                        Domino(x = 5.58, y = 4.6),
                        Domino(x = 6.22, y = 4.6),
                        Domino(x = 6.86, y = 4.6),
                        Domino(x = 7.5, y = 4.6),
                        Domino(x = 8.14, y = 4.6),
                        Wall(x = 9.15, y = 3.2, w = 1.3, h = 0.3),
                        Button(id = "b1", x = 9.2, y = 4.47),
                        Weight(x = 3.1, y = 8.2, heldBy = "b1"),
                        Seesaw(x = 5.0, y = 12.3, length = 4.4),
                        Wall(x = 7.05, y = 13.51, w = 0.3, h = 2.18),
                        Ball(x = 6.9, y = 11.89),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Goal(x = 8.9, y = 10.6),
                        Spark(x = 7.75, y = 9.25),
                    ),
                zones = listOf(Zone(1.8, 2.6, 2.6, 1.6), Zone(3.8, 8.8, 3.0, 2.0)),
                inventory = mapOf(PieceKind.PLANK to 2),
                solution = listOf(Placement(PieceKind.PLANK, 2.25, 3.75, 15.0), Placement(PieceKind.PLANK, 6.75, 10.5, 285.0)),
            ),
        )
}
