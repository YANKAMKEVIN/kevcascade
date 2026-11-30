// Fichier généré par natif/outils/niveaux-kotlin.ts depuis le jeu web : ne pas modifier à la main.
package dev.kevin.kevcascade.domain.levels

import dev.kevin.kevcascade.domain.model.EntityDef.Ball
import dev.kevin.kevcascade.domain.model.EntityDef.Button
import dev.kevin.kevcascade.domain.model.EntityDef.Crate
import dev.kevin.kevcascade.domain.model.EntityDef.Domino
import dev.kevin.kevcascade.domain.model.EntityDef.Fan
import dev.kevin.kevcascade.domain.model.EntityDef.Firecracker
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

/** Les Toits de lune : Pétards et grandes cascades. */
@Suppress("LargeClass", "LongMethod", "MagicNumber")
internal object ToitsLevels {
    val levels: List<LevelDef> =
        listOf(
            LevelDef(
                id = "3-1",
                world = WorldId.TOITS,
                name = "Canon à pétard",
                hint = "Touche le pétard : son souffle propulse tout ce qui l’entoure.",
                entities =
                    listOf(
                        Ball(x = 1.0, y = 1.2),
                        Wall(x = 5.2, y = 9.55, w = 3.6, h = 0.3),
                        Firecracker(id = "f1", x = 4.6, y = 9.0),
                        Ball(x = 5.25, y = 9.1),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Wall(x = 7.15, y = 12.0, w = 0.3, h = 5.2),
                        Goal(x = 8.8, y = 13.9),
                        Spark(x = 3.75, y = 8.75),
                        Spark(x = 7.25, y = 9.0),
                    ),
                zones = listOf(Zone(0.3, 3.0, 3.8, 3.2)),
                inventory = mapOf(PieceKind.PLANK to 1),
                solution = listOf(Placement(PieceKind.PLANK, 0.75, 3.5, 45.0)),
            ),
            LevelDef(
                id = "3-2",
                world = WorldId.TOITS,
                name = "La mèche",
                hint = "Un pétard en allume un autre…",
                entities =
                    listOf(
                        Ball(x = 8.8, y = 1.2),
                        Wall(x = 8.0, y = 9.15, w = 4.0, h = 0.3),
                        Button(id = "b1", x = 6.9, y = 8.87),
                        Firecracker(id = "f1", x = 4.8, y = 12.6, heldBy = "b1"),
                        Firecracker(id = "f2", x = 3.2, y = 12.6, heldBy = "f1"),
                        Firecracker(id = "f3", x = 0.7, y = 12.6, heldBy = "f2"),
                        Wall(x = 2.8, y = 13.15, w = 5.6, h = 0.3),
                        Wall(x = 1.4, y = 11.8, w = 0.3, h = 2.4),
                        Ball(x = 0.7, y = 11.9),
                        Goal(x = 0.8, y = 9.5),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Spark(x = 7.75, y = 6.5),
                        Spark(x = 4.25, y = 10.25),
                    ),
                zones = listOf(Zone(5.6, 2.6, 4.2, 3.4)),
                inventory = mapOf(PieceKind.PLANK to 1),
                solution = listOf(Placement(PieceKind.PLANK, 9.0, 5.0, 120.0)),
            ),
            LevelDef(
                id = "3-3",
                world = WorldId.TOITS,
                name = "Feu d’artifice",
                hint = null,
                entities =
                    listOf(
                        Ball(x = 1.0, y = 1.2),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Wall(x = 5.0, y = 11.15, w = 4.0, h = 0.3),
                        Crate(x = 4.0, y = 10.55),
                        Crate(x = 4.0, y = 9.65),
                        Firecracker(id = "f1", x = 5.0, y = 10.6),
                        Ball(x = 5.7, y = 10.7),
                        Wall(x = 8.8, y = 7.15, w = 2.4, h = 0.3),
                        Goal(x = 8.8, y = 6.4),
                        Spark(x = 2.25, y = 8.25),
                        Spark(x = 3.75, y = 6.0),
                    ),
                zones = listOf(Zone(0.3, 10.6, 2.6, 3.6), Zone(5.2, 3.0, 4.4, 3.0)),
                inventory = mapOf(PieceKind.SPRING to 1, PieceKind.PLANK to 1),
                solution = listOf(Placement(PieceKind.SPRING, 0.5, 11.5, 15.0), Placement(PieceKind.PLANK, 2.5, 13.25, 150.0)),
            ),
            LevelDef(
                id = "3-4",
                world = WorldId.TOITS,
                name = "Poudre et vent",
                hint = null,
                entities =
                    listOf(
                        Ball(x = 9.0, y = 1.2),
                        Wall(x = 8.2, y = 2.0, w = 3.298, h = 0.3, angle = 165.964),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Wall(x = 2.4, y = 8.15, w = 4.0, h = 0.3),
                        Firecracker(id = "f1", x = 1.2, y = 7.6),
                        Domino(x = 2.0, y = 8.0),
                        Domino(x = 2.6, y = 8.0),
                        Domino(x = 3.2, y = 8.0),
                        Domino(x = 3.8, y = 8.0),
                        Button(id = "b1", x = 4.6, y = 13.0),
                        Wall(x = 4.6, y = 13.28, w = 2.0, h = 0.3),
                        Gate(x = 7.8, y = 13.6, w = 0.25, h = 1.8, heldBy = "b1"),
                        Goal(x = 9.0, y = 13.9),
                        Spark(x = 5.75, y = 6.0),
                        Spark(x = 7.25, y = 9.25),
                    ),
                zones = listOf(Zone(2.2, 3.2, 4.0, 3.0)),
                inventory = mapOf(PieceKind.FAN to 1),
                solution = listOf(Placement(PieceKind.FAN, 4.0, 5.5, 135.0)),
            ),
            LevelDef(
                id = "3-5",
                world = WorldId.TOITS,
                name = "Cheminée soufflante",
                hint = null,
                entities =
                    listOf(
                        Ball(x = 4.6, y = 1.2),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Wall(x = 7.6, y = 9.55, w = 4.8, h = 0.3),
                        Firecracker(id = "f1", x = 7.6, y = 9.0),
                        Fan(x = 0.6, y = 5.0, heldBy = "f1"),
                        Wall(x = 2.0, y = 5.75, w = 4.0, h = 0.3),
                        Ball(x = 1.8, y = 5.3),
                        Wall(x = 7.7, y = 5.75, w = 4.6, h = 0.3),
                        Goal(x = 8.6, y = 5.0),
                        Spark(x = 6.0, y = 6.25),
                        Spark(x = 5.75, y = 8.0),
                    ),
                zones = listOf(Zone(0.4, 10.6, 4.4, 3.6)),
                inventory = mapOf(PieceKind.SPRING to 1),
                solution = listOf(Placement(PieceKind.SPRING, 4.25, 10.75, 15.0)),
            ),
            LevelDef(
                id = "3-6",
                world = WorldId.TOITS,
                name = "Ricochets",
                hint = null,
                entities =
                    listOf(
                        Ball(x = 9.0, y = 1.2),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Wall(x = 5.0, y = 6.4, w = 3.622, h = 0.3, angle = 173.66),
                        Button(id = "b1", x = 5.0, y = 6.12, angle = -6.3),
                        Wall(x = 2.25, y = 10.6, w = 0.3, h = 1.6),
                        Gate(x = 1.2, y = 9.68, w = 2.0, h = 0.25, heldBy = "b1"),
                        Wall(x = 1.2, y = 11.55, w = 2.4, h = 0.3),
                        Goal(x = 1.1, y = 10.7),
                        Spark(x = 8.0, y = 5.0),
                        Spark(x = 5.25, y = 4.5),
                    ),
                zones = listOf(Zone(6.6, 8.6, 3.2, 2.6), Zone(0.4, 11.8, 6.0, 2.4)),
                inventory = mapOf(PieceKind.SPRING to 1, PieceKind.PLANK to 1),
                solution = listOf(Placement(PieceKind.SPRING, 9.0, 11.0, 345.0), Placement(PieceKind.PLANK, 8.5, 9.25, 75.0)),
            ),
            LevelDef(
                id = "3-7",
                world = WorldId.TOITS,
                name = "Toboggan de lune",
                hint = null,
                entities =
                    listOf(
                        Ball(x = 0.8, y = 1.2),
                        Wall(x = 1.6, y = 1.9, w = 2.864, h = 0.3, angle = 12.095),
                        Wall(x = 5.0, y = 3.0, w = 0.3, h = 6.0),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Wall(x = 7.575, y = 9.15, w = 4.85, h = 0.3),
                        Goal(x = 8.8, y = 8.4),
                        Wall(x = 6.5, y = 8.1, w = 0.3, h = 1.8),
                        Spark(x = 2.75, y = 11.25),
                        Spark(x = 6.0, y = 6.25),
                    ),
                zones = listOf(Zone(0.4, 4.0, 4.2, 3.0), Zone(0.4, 11.0, 4.2, 3.2)),
                inventory = mapOf(PieceKind.PLANK to 1, PieceKind.SPRING to 1),
                solution = listOf(Placement(PieceKind.PLANK, 4.0, 12.0, 165.0), Placement(PieceKind.SPRING, 2.0, 11.75, 30.0)),
            ),
            LevelDef(
                id = "3-8",
                world = WorldId.TOITS,
                name = "La grande cascade",
                hint = "Tout ce que tu as appris, en une seule réaction !",
                entities =
                    listOf(
                        Ball(x = 0.8, y = 1.2),
                        Wall(x = 1.4, y = 1.85, w = 2.452, h = 0.3, angle = 11.768),
                        Wall(x = 6.6, y = 4.55, w = 6.4, h = 0.3),
                        Domino(x = 4.1, y = 4.4),
                        Domino(x = 4.74, y = 4.4),
                        Domino(x = 5.38, y = 4.4),
                        Domino(x = 6.02, y = 4.4),
                        Domino(x = 6.66, y = 4.4),
                        Domino(x = 7.3, y = 4.4),
                        Domino(x = 7.94, y = 4.4),
                        Wall(x = 9.1, y = 3.0, w = 1.4, h = 0.3),
                        Button(id = "b1", x = 9.1, y = 4.27),
                        Firecracker(id = "f1", x = 9.3, y = 8.4, heldBy = "b1"),
                        Wall(x = 8.7, y = 8.95, w = 2.6, h = 0.3),
                        Weight(x = 8.3, y = 8.45),
                        Seesaw(x = 5.0, y = 12.3, length = 4.4),
                        Wall(x = 2.95, y = 13.51, w = 0.3, h = 2.18),
                        Ball(x = 3.1, y = 11.89),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Wall(x = 1.2, y = 5.95, w = 2.4, h = 0.3),
                        Goal(x = 1.0, y = 7.0),
                        Spark(x = 3.5, y = 9.5),
                        Spark(x = 2.75, y = 7.25),
                    ),
                zones = listOf(Zone(1.6, 2.6, 2.8, 1.6), Zone(2.8, 6.4, 3.6, 3.4)),
                inventory = mapOf(PieceKind.PLANK to 1, PieceKind.FAN to 1),
                solution = listOf(Placement(PieceKind.PLANK, 1.75, 3.5, 225.0), Placement(PieceKind.FAN, 4.75, 8.0, 180.0)),
            ),
        )
}
