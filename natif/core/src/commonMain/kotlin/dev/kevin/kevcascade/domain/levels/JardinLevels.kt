// Fichier généré par natif/outils/niveaux-kotlin.ts depuis le jeu web : ne pas modifier à la main.
package dev.kevin.kevcascade.domain.levels

import dev.kevin.kevcascade.domain.model.EntityDef.Ball
import dev.kevin.kevcascade.domain.model.EntityDef.Button
import dev.kevin.kevcascade.domain.model.EntityDef.Domino
import dev.kevin.kevcascade.domain.model.EntityDef.Fan
import dev.kevin.kevcascade.domain.model.EntityDef.Gate
import dev.kevin.kevcascade.domain.model.EntityDef.Goal
import dev.kevin.kevcascade.domain.model.EntityDef.Spark
import dev.kevin.kevcascade.domain.model.EntityDef.Wall
import dev.kevin.kevcascade.domain.model.LevelDef
import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.WorldId
import dev.kevin.kevcascade.domain.model.Zone

/** Le Jardin d'horlogerie : Ressorts et ventilateurs. */
@Suppress("LargeClass", "LongMethod", "MagicNumber")
internal object JardinLevels {
    val levels: List<LevelDef> =
        listOf(
            LevelDef(
                id = "2-1",
                world = WorldId.JARDIN,
                name = "Premier rebond",
                hint = "Le ressort renvoie Lumi dans la direction où il pointe.",
                entities =
                    listOf(
                        Ball(x = 1.5, y = 1.2),
                        Wall(x = 4.6, y = 11.1, w = 0.3, h = 7.0),
                        Wall(x = 7.8, y = 10.15, w = 4.4, h = 0.3),
                        Goal(x = 7.8, y = 9.4),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Spark(x = 3.0, y = 8.25),
                    ),
                zones = listOf(Zone(0.4, 11.0, 3.6, 3.0)),
                inventory = mapOf(PieceKind.SPRING to 1),
                solution = listOf(Placement(PieceKind.SPRING, 2.25, 13.75, 15.0)),
            ),
            LevelDef(
                id = "2-2",
                world = WorldId.JARDIN,
                name = "Ping-pong",
                hint = null,
                entities =
                    listOf(
                        Ball(x = 8.6, y = 1.2),
                        Wall(x = 2.2, y = 4.75, w = 4.4, h = 0.3),
                        Wall(x = 1.8, y = 7.75, w = 3.6, h = 0.3),
                        Goal(x = 1.6, y = 7.0),
                        Wall(x = 3.45, y = 11.1, w = 0.3, h = 7.0),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Spark(x = 7.5, y = 9.5),
                        Spark(x = 5.0, y = 6.5),
                    ),
                zones = listOf(Zone(4.0, 11.0, 5.8, 3.2), Zone(4.8, 2.2, 3.2, 3.0)),
                inventory = mapOf(PieceKind.SPRING to 2),
                solution = listOf(Placement(PieceKind.SPRING, 5.0, 3.5, 135.0), Placement(PieceKind.SPRING, 9.25, 12.0, 345.0)),
            ),
            LevelDef(
                id = "2-3",
                world = WorldId.JARDIN,
                name = "Coup de vent",
                hint = "Le ventilateur souffle dans la direction de ses rubans.",
                entities =
                    listOf(
                        Ball(x = 0.8, y = 4.2),
                        Wall(x = 1.7, y = 5.1, w = 3.162, h = 0.3, angle = 18.435),
                        Wall(x = 4.1, y = 5.75, w = 1.8, h = 0.3),
                        Wall(x = 8.7, y = 5.75, w = 2.6, h = 0.3),
                        Goal(x = 9.0, y = 5.0),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Spark(x = 6.25, y = 4.5),
                        Spark(x = 7.75, y = 3.5),
                    ),
                zones = listOf(Zone(2.6, 3.4, 4.0, 1.6), Zone(4.6, 7.0, 3.0, 3.0)),
                inventory = mapOf(PieceKind.FAN to 1),
                solution = listOf(Placement(PieceKind.FAN, 5.25, 7.25, 285.0)),
            ),
            LevelDef(
                id = "2-4",
                world = WorldId.JARDIN,
                name = "Ascenseur à vent",
                hint = null,
                entities =
                    listOf(
                        Ball(x = 1.2, y = 6.2),
                        Wall(x = 1.8, y = 7.0, w = 3.298, h = 0.3, angle = 14.036),
                        Wall(x = 5.0, y = 12.95, w = 3.2, h = 0.3),
                        Wall(x = 6.75, y = 10.9, w = 0.3, h = 3.8),
                        Wall(x = 3.25, y = 9.4, w = 0.3, h = 3.6),
                        Wall(x = 8.3, y = 9.15, w = 3.4, h = 0.3),
                        Goal(x = 8.6, y = 8.4),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Spark(x = 6.25, y = 10.25),
                        Spark(x = 7.75, y = 6.25),
                    ),
                zones = listOf(Zone(3.6, 9.8, 2.8, 2.6)),
                inventory = mapOf(PieceKind.FAN to 1),
                solution = listOf(Placement(PieceKind.FAN, 5.0, 10.75, 300.0)),
            ),
            LevelDef(
                id = "2-5",
                world = WorldId.JARDIN,
                name = "Interrupteur",
                hint = "Ce ventilateur dort : un bouton le réveille.",
                entities =
                    listOf(
                        Ball(x = 3.2, y = 1.2),
                        Wall(x = 8.4, y = 5.75, w = 3.2, h = 0.3),
                        Button(id = "b1", x = 8.6, y = 5.47),
                        Fan(x = 0.6, y = 9.1, heldBy = "b1"),
                        Wall(x = 2.6, y = 9.75, w = 5.2, h = 0.3),
                        Ball(x = 2.0, y = 9.3),
                        Goal(x = 6.6, y = 12.2),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Spark(x = 7.75, y = 5.0),
                        Spark(x = 6.25, y = 9.25),
                    ),
                zones = listOf(Zone(2.2, 3.6, 3.4, 3.2)),
                inventory = mapOf(PieceKind.SPRING to 1),
                solution = listOf(Placement(PieceKind.SPRING, 3.25, 5.0, 75.0)),
            ),
            LevelDef(
                id = "2-6",
                world = WorldId.JARDIN,
                name = "Les dominos du jardin",
                hint = null,
                entities =
                    listOf(
                        Ball(x = 8.8, y = 1.2),
                        Wall(x = 3.4, y = 6.35, w = 6.0, h = 0.3),
                        Domino(x = 1.6, y = 6.2),
                        Domino(x = 2.24, y = 6.2),
                        Domino(x = 2.88, y = 6.2),
                        Domino(x = 3.52, y = 6.2),
                        Domino(x = 4.16, y = 6.2),
                        Domino(x = 4.8, y = 6.2),
                        Domino(x = 5.44, y = 6.2),
                        Wall(x = 0.75, y = 4.65, w = 1.1, h = 0.3),
                        Button(id = "b1", x = 0.8, y = 6.07),
                        Gate(x = 1.6, y = 11.15, w = 2.6, h = 0.25, heldBy = "b1"),
                        Ball(x = 1.6, y = 10.72),
                        Wall(x = 3.05, y = 12.8, w = 0.3, h = 3.6),
                        Goal(x = 1.6, y = 13.9),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Wall(x = 7.2, y = 11.75, w = 5.6, h = 0.3),
                        Spark(x = 7.5, y = 7.25),
                        Spark(x = 4.0, y = 3.75),
                    ),
                zones = listOf(Zone(4.8, 8.8, 5.0, 2.4)),
                inventory = mapOf(PieceKind.SPRING to 1),
                solution = listOf(Placement(PieceKind.SPRING, 8.25, 11.0, 330.0)),
            ),
            LevelDef(
                id = "2-7",
                world = WorldId.JARDIN,
                name = "Tourbillon",
                hint = null,
                entities =
                    listOf(
                        Ball(x = 0.8, y = 2.2),
                        Wall(x = 1.9, y = 3.0, w = 3.493, h = 0.3, angle = 13.241),
                        Wall(x = 4.4, y = 3.55, w = 1.6, h = 0.3),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Wall(x = 6.4, y = 12.5, w = 0.3, h = 4.2),
                        Wall(x = 8.2, y = 10.55, w = 3.6, h = 0.3),
                        Wall(x = 8.8, y = 4.35, w = 2.4, h = 0.3),
                        Goal(x = 8.8, y = 3.6),
                        Spark(x = 6.0, y = 2.25),
                        Spark(x = 8.0, y = 1.25),
                    ),
                zones = listOf(Zone(4.2, 4.2, 2.4, 2.4), Zone(0.6, 11.2, 5.4, 3.0)),
                inventory = mapOf(PieceKind.FAN to 1, PieceKind.SPRING to 1),
                solution = listOf(Placement(PieceKind.FAN, 4.75, 5.25, 285.0), Placement(PieceKind.SPRING, 6.25, 4.75, 285.0)),
            ),
            LevelDef(
                id = "2-8",
                world = WorldId.JARDIN,
                name = "La serre en fête",
                hint = null,
                entities =
                    listOf(
                        Ball(x = 9.2, y = 1.2),
                        Wall(x = 8.4, y = 2.0, w = 2.912, h = 0.3, angle = 164.055),
                        Wall(x = 3.3, y = 7.55, w = 4.6, h = 0.3),
                        Domino(x = 1.4, y = 7.4),
                        Domino(x = 2.06, y = 7.4),
                        Domino(x = 2.72, y = 7.4),
                        Domino(x = 3.38, y = 7.4),
                        Domino(x = 4.04, y = 7.4),
                        Button(id = "b1", x = 5.0, y = 7.27),
                        Wall(x = 5.0, y = 6.15, w = 1.2, h = 0.3),
                        Fan(x = 9.4, y = 12.4, angle = 180.0, heldBy = "b1"),
                        Wall(x = 7.6, y = 12.95, w = 4.8, h = 0.3),
                        Ball(x = 6.0, y = 12.5),
                        Goal(x = 1.4, y = 13.9),
                        Wall(x = 5.0, y = 14.75, w = 10.0, h = 0.3),
                        Wall(x = 5.35, y = 13.7, w = 0.3, h = 1.8),
                        Spark(x = 9.25, y = 5.0),
                        Spark(x = 7.25, y = 11.75),
                    ),
                zones = listOf(Zone(3.6, 2.6, 3.2, 3.0), Zone(0.3, 8.6, 3.4, 3.0)),
                inventory = mapOf(PieceKind.PLANK to 1, PieceKind.SPRING to 1),
                solution = listOf(Placement(PieceKind.PLANK, 2.75, 8.75, 195.0), Placement(PieceKind.SPRING, 5.25, 4.5, 105.0)),
            ),
        )
}
