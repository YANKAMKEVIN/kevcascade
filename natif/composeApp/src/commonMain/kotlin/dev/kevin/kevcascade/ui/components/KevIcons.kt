package dev.kevin.kevcascade.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import dev.kevin.kevcascade.ui.theme.Pal

/** Icônes du jeu web (`ICONS` de src/ui/dom.ts), mêmes tracés SVG, en vectoriel natif. */
object KevIcons {
    private fun stroke(
        name: String,
        width: Float,
        vararg paths: String,
    ): ImageVector =
        ImageVector
            .Builder(name, 24.dp, 24.dp, 24f, 24f)
            .apply {
                for (d in paths) {
                    addPath(
                        pathData = addPathNodes(d),
                        stroke = SolidColor(Pal.Paper),
                        strokeLineWidth = width,
                        strokeLineCap = StrokeCap.Round,
                        strokeLineJoin = StrokeJoin.Round,
                    )
                }
            }.build()

    val Back = stroke("back", 2.6f, "M15 5l-7 7 7 7")
    val RotateLeft = stroke("rotL", 2.4f, "M4 12a8 8 0 1 0 2.5-5.8", "M4 3.5v4h4")
    val RotateRight = stroke("rotR", 2.4f, "M20 12a8 8 0 1 1-2.5-5.8", "M20 3.5v4h-4")
    val Trash = stroke("trash", 2.2f, "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13")
    val Reset = stroke("reset", 2.4f, "M4 4l16 16M20 4L4 20")

    /** Grille de niveaux. */
    val Grid = stroke("grid", 2.2f, "M4 4h6v6H4z", "M14 4h6v6h-6z", "M4 14h6v6H4z", "M14 14h6v6h-6z")

    /** Carte postale : un cadre et sa ligne d'horizon. */
    val Album = stroke("album", 2.2f, "M3 5h18v14H3z", "M3 15l5-5 4 4 3-3 6 6", "M15.5 9.5h.01")

    /** Roue des réglages. */
    val Gear =
        stroke(
            "gear",
            2.2f,
            "M12 8.5a3.5 3.5 0 1 0 0 7a3.5 3.5 0 1 0 0-7",
            "M12 2.5v3M12 18.5v3M2.5 12h3M18.5 12h3M5.3 5.3l2.1 2.1M16.6 16.6l2.1 2.1M5.3 18.7l2.1-2.1M16.6 7.4l2.1-2.1",
        )

    /** Étoile dorée (`STAR_SVG`). */
    val Star: ImageVector =
        ImageVector
            .Builder("star", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = addPathNodes("M12 2.5l2.9 6 6.6.9-4.8 4.6 1.2 6.5L12 17.4l-5.9 3.1 1.2-6.5L2.5 9.4l6.6-.9z"),
                fill = SolidColor(Pal.Lumi),
                stroke = SolidColor(Color(0xFFB8822B)),
                strokeLineWidth = 1.2f,
                strokeLineJoin = StrokeJoin.Round,
            ).build()

    /** Cadenas des niveaux verrouillés. */
    val Lock: ImageVector =
        ImageVector
            .Builder("lock", 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = addPathNodes("M7.5 11V8a4.5 4.5 0 0 1 9 0v3"),
                stroke = SolidColor(Pal.Paper.copy(alpha = 0.45f)),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
            ).addPath(
                pathData =
                    addPathNodes(
                        "M6 11h12a1.5 1.5 0 0 1 1.5 1.5v7A1.5 1.5 0 0 1 18 21H6a1.5 1.5 0 0 1-1.5-1.5v-7A1.5 1.5 0 0 1 6 11z",
                    ),
                fill = SolidColor(Pal.Paper.copy(alpha = 0.35f)),
            ).build()
}
