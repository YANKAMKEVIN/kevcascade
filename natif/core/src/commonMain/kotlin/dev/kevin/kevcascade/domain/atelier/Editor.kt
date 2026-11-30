package dev.kevin.kevcascade.domain.atelier

import dev.kevin.kevcascade.domain.model.LevelDef
import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.Point
import dev.kevin.kevcascade.domain.model.Snap
import dev.kevin.kevcascade.domain.model.boxCorners
import dev.kevin.kevcascade.domain.model.normAngle
import dev.kevin.kevcascade.domain.model.pieceSize
import dev.kevin.kevcascade.domain.model.snap
import dev.kevin.kit.physics.JsMath
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Résultat d'une modification de l'atelier : les poses (inchangées en cas d'erreur) et l'erreur éventuelle. */
data class EditResult(
    val placements: List<Placement>,
    val error: PlacementError?,
)

private const val TOUCH_TOLERANCE = 0.25
private const val TOUCH_EXTRA_Y = 0.15
private const val EDGE = 1e-6
private const val TIE = 1e-9

/** Logique pure de l'atelier : poser, déplacer, tourner, retirer des pièces. */
object Editor {
    fun snapped(
        kind: PieceKind,
        x: Double,
        y: Double,
        angle: Double,
    ): Placement = Placement(kind, snap(x, Snap.GRID), snap(y, Snap.GRID), normAngle(snap(angle, Snap.ANGLE)))

    /** Rapproche un point de la zone la plus proche (le glisser « colle » à la zone). */
    fun clampToZones(
        level: LevelDef,
        x: Double,
        y: Double,
    ): Point {
        var best = Point(x, y)
        var bestD = Double.POSITIVE_INFINITY
        for (z in level.zones) {
            if (Placements.inZone(z, x, y)) return Point(x, y)
            val cx = min(z.x + z.w, max(z.x, x))
            val cy = min(z.y + z.h, max(z.y, y))
            val d = JsMath.hypot(cx - x, cy - y)
            if (d < bestD) {
                bestD = d
                best = Point(cx, cy)
            }
        }
        return best
    }

    /**
     * Point de grille le plus proche du doigt qui soit dans une zone de pose. Les bords des zones ne
     * tombent pas tous sur la grille : on arrondit vers l'intérieur pour pouvoir poser contre un bord.
     */
    fun snapInZones(
        level: LevelDef,
        x: Double,
        y: Double,
    ): Point {
        val g = Snap.GRID
        var best: Point? = null
        var bestD = Double.POSITIVE_INFINITY
        for (z in level.zones) {
            val x0 = ceil((z.x - EDGE) / g) * g
            val x1 = floor((z.x + z.w + EDGE) / g) * g
            val y0 = ceil((z.y - EDGE) / g) * g
            val y1 = floor((z.y + z.h + EDGE) / g) * g
            if (x0 > x1 + TIE || y0 > y1 + TIE) continue
            val cx = min(x1, max(x0, snap(x, g)))
            val cy = min(y1, max(y0, snap(y, g)))
            val d = JsMath.hypot(cx - x, cy - y)
            if (d < bestD - TIE) {
                bestD = d
                best = Point(cx, cy)
            }
        }
        return best ?: Point(snap(x, g), snap(y, g))
    }

    /** Pose (index nul) ou déplace (index) une pièce. En cas d'erreur, rien ne change. */
    fun placeAt(
        level: LevelDef,
        placements: List<Placement>,
        index: Int?,
        cand: Placement,
    ): EditResult {
        val others = placements.filterIndexed { i, _ -> i != index }
        if (index == null && Placements.stockLeft(level, placements, cand.kind) <= 0) return EditResult(placements, PlacementError.STOCK)
        val err = Placements.checkSpot(level, cand, others)
        if (err != null) return EditResult(placements, err)
        val next = placements.toMutableList()
        if (index == null) next.add(cand) else next[index] = cand
        return EditResult(next, null)
    }

    /** Tourne d'un cran ; saute les angles impossibles. */
    fun rotatePiece(
        level: LevelDef,
        placements: List<Placement>,
        index: Int,
        dir: Int,
    ): EditResult {
        val p = placements.getOrNull(index) ?: return EditResult(placements, null)
        val others = placements.filterIndexed { i, _ -> i != index }
        val steps = (360 / Snap.ANGLE).toInt()
        for (k in 1 until steps) {
            val cand = p.copy(angle = normAngle(p.angle + dir * k * Snap.ANGLE))
            if (Placements.checkSpot(level, cand, others) == null) {
                return EditResult(placements.toMutableList().also { it[index] = cand }, null)
            }
        }
        return EditResult(placements, PlacementError.OVERLAP)
    }

    fun removePiece(
        placements: List<Placement>,
        index: Int,
    ): List<Placement> = placements.filterIndexed { i, _ -> i != index }

    /** Indice de la pièce sous le point (tolérance tactile en mètres), ou -1. La plus récente l'emporte. */
    fun hitPiece(
        placements: List<Placement>,
        x: Double,
        y: Double,
        tol: Double = TOUCH_TOLERANCE,
    ): Int {
        for (i in placements.indices.reversed()) {
            val p = placements[i]
            val s = pieceSize(p.kind)
            val a = (-p.angle * PI) / 180
            val dx = x - p.x
            val dy = y - p.y
            val lx = dx * JsMath.cos(a) - dy * JsMath.sin(a)
            val ly = dx * JsMath.sin(a) + dy * JsMath.cos(a)
            if (abs(lx) <= s.w / 2 + tol && abs(ly) <= s.h / 2 + tol + TOUCH_EXTRA_Y) return i
        }
        return -1
    }

    fun pieceOutline(p: Placement): List<Point> {
        val s = pieceSize(p.kind)
        return boxCorners(p.x, p.y, s.w, s.h, p.angle)
    }
}
