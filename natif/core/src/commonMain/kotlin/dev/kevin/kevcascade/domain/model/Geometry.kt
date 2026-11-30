package dev.kevin.kevcascade.domain.model

import dev.kevin.kit.physics.JsMath
import kotlin.math.PI

/** Dimensions partagées par la simulation, le rendu et la validation (mêmes valeurs que le jeu web). */
object Dim {
    const val BALL_R = 0.3
    const val PLANK_W = 2.4
    const val PLANK_H = 0.24
    const val SPRING_W = 1.0
    const val SPRING_H = 0.42
    const val FAN_W = 0.8
    const val FAN_H = 0.8
    const val FAN_REACH = 4.6
    const val FAN_WIDTH = 1.5
    const val FAN_FORCE = 26.0
    const val DOMINO_W = 0.22
    const val DOMINO_H = 1.1
    const val CRATE = 0.9
    const val WEIGHT_W = 0.9
    const val WEIGHT_H = 0.7
    const val BUTTON_W = 1.0
    const val BUTTON_H = 0.26
    const val FIRECRACKER_W = 0.4
    const val FIRECRACKER_H = 0.8
    const val FIRECRACKER_RADIUS = 3.2
    const val FIRECRACKER_IMPULSE = 10.0
    const val GOAL_R = 0.6
    const val SPARK_R = 0.38
    const val SEESAW_H = 0.22
}

/** Réglages physiques de la simulation. */
object Phys {
    const val GRAVITY = 10.0
    const val DT = 1.0 / 60
    const val VELOCITY_ITERS = 8
    const val POSITION_ITERS = 3
    const val SPRING_SPEED = 12.5

    /** Durée maximale d'une tentative (s). */
    const val TIME_LIMIT = 30.0

    /** Temps d'immobilité avant d'annoncer l'échec (s). */
    const val REST_DELAY = 1.6

    /** Délai de mèche entre deux pétards reliés (s). */
    const val FUSE = 0.3
}

/** Pas de la grille de pose (m) et pas angulaire (degrés). */
object Snap {
    const val GRID = 0.25
    const val ANGLE = 15.0
}

const val DEG = PI / 180

data class Point(
    val x: Double,
    val y: Double,
)

data class Size(
    val w: Double,
    val h: Double,
)

/** Boîte orientée : centre, taille, angle en degrés. */
data class Obb(
    val x: Double,
    val y: Double,
    val w: Double,
    val h: Double,
    val angle: Double,
)

/** Rotation d'un vecteur de `deg` degrés (mêmes sinus et cosinus que JavaScript). */
fun rotate(
    x: Double,
    y: Double,
    deg: Double,
): Point {
    val a = deg * DEG
    val c = JsMath.cos(a)
    val s = JsMath.sin(a)
    return Point(x * c - y * s, x * s + y * c)
}

fun snap(
    v: Double,
    step: Double,
): Double = JsMath.round(v / step) * step

fun normAngle(deg: Double): Double {
    val r = deg % 360
    return if (r < 0) r + 360 else r
}

fun pieceSize(kind: PieceKind): Size =
    when (kind) {
        PieceKind.PLANK -> Size(Dim.PLANK_W, Dim.PLANK_H)
        PieceKind.SPRING -> Size(Dim.SPRING_W, Dim.SPRING_H)
        PieceKind.FAN -> Size(Dim.FAN_W, Dim.FAN_H)
    }

/** Les 4 coins d'une boîte orientée. */
fun boxCorners(
    cx: Double,
    cy: Double,
    w: Double,
    h: Double,
    angle: Double,
): List<Point> {
    val hw = w / 2
    val hh = h / 2
    return listOf(-hw to -hh, hw to -hh, hw to hh, -hw to hh).map { (px, py) ->
        val r = rotate(px, py, angle)
        Point(cx + r.x, cy + r.y)
    }
}

/** Recouvrement de deux boîtes orientées (théorème des axes séparateurs). */
fun boxesOverlap(
    a: Obb,
    b: Obb,
    margin: Double = 0.0,
): Boolean {
    val ca = boxCorners(a.x, a.y, a.w + margin, a.h + margin, a.angle)
    val cb = boxCorners(b.x, b.y, b.w + margin, b.h + margin, b.angle)
    val axes = listOf(a.angle, a.angle + 90, b.angle, b.angle + 90).map { d -> Point(JsMath.cos(d * DEG), JsMath.sin(d * DEG)) }
    for (ax in axes) {
        val pa = ca.map { it.x * ax.x + it.y * ax.y }
        val pb = cb.map { it.x * ax.x + it.y * ax.y }
        if (jsMax(pa) < jsMin(pb) || jsMax(pb) < jsMin(pa)) return false
    }
    return true
}

/** `Math.max(...l)` : NaN contamine, et +0 l'emporte sur −0 (sans effet sur les comparaisons ci-dessus). */
private fun jsMax(l: List<Double>): Double = l.reduce { m, v -> if (v.isNaN() || m.isNaN()) Double.NaN else maxOf(m, v) }

private fun jsMin(l: List<Double>): Double = l.reduce { m, v -> if (v.isNaN() || m.isNaN()) Double.NaN else minOf(m, v) }
