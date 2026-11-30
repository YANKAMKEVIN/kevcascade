package dev.kevin.kevcascade.domain.atelier

import dev.kevin.kevcascade.domain.model.LevelDef
import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.Snap
import dev.kevin.kevcascade.domain.model.snap
import dev.kevin.kit.physics.JsMath
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/** Nombre maximal de cases sautées pour franchir un obstacle ou l'espace entre deux zones. */
private const val MAX_HOP = 64
private const val EDGE = 1e-6
private const val TIE = 1e-9
private const val LATERAL_WEIGHT = 2

/**
 * Atelier sans glisser (clavier, manette, accessibilité) : poser une pièce et la déplacer case par case,
 * avec les mêmes règles que la pose au doigt.
 */
object KeyboardEdit {
    /** Angle de départ d'une pièce sortie du plateau d'outils (même signature que `defaultAngle(kind)` du web). */
    @Suppress("UnusedParameter", "FunctionOnlyReturningConstant")
    fun defaultAngle(kind: PieceKind): Double = 0.0

    private fun cells(
        level: LevelDef,
        each: (Double, Double) -> Unit,
    ) {
        val g = Snap.GRID
        for (z in level.zones) {
            val x0 = ceil((z.x - EDGE) / g).toInt()
            val x1 = floor((z.x + z.w + EDGE) / g).toInt()
            val y0 = ceil((z.y - EDGE) / g).toInt()
            val y1 = floor((z.y + z.h + EDGE) / g).toInt()
            for (i in x0..x1) for (j in y0..y1) each(snap(i * g, g), snap(j * g, g))
        }
    }

    /**
     * Première case libre pour une pièce du plateau d'outils : zones dans l'ordre du niveau, et dans
     * chaque zone la case la plus proche de son centre. null si le stock est vide ou si rien ne convient.
     */
    fun freeSpot(
        level: LevelDef,
        placements: List<Placement>,
        kind: PieceKind,
    ): Placement? {
        if (Placements.stockLeft(level, placements, kind) <= 0) return null
        val g = Snap.GRID
        val angle = defaultAngle(kind)
        for (z in level.zones) {
            val x0 = ceil((z.x - EDGE) / g).toInt()
            val x1 = floor((z.x + z.w + EDGE) / g).toInt()
            val y0 = ceil((z.y - EDGE) / g).toInt()
            val y1 = floor((z.y + z.h + EDGE) / g).toInt()
            val cx = z.x + z.w / 2
            val cy = z.y + z.h / 2
            val list = ArrayList<Placement>()
            for (i in x0..x1) for (j in y0..y1) list.add(Placement(kind, snap(i * g, g), snap(j * g, g), angle))
            val sorted =
                list.sortedWith { a, b ->
                    val d = JsMath.hypot(a.x - cx, a.y - cy) - JsMath.hypot(b.x - cx, b.y - cy)
                    when {
                        d != 0.0 -> if (d < 0) -1 else 1
                        a.y != b.y -> if (a.y < b.y) -1 else 1
                        a.x != b.x -> if (a.x < b.x) -1 else 1
                        else -> 0
                    }
                }
            for (c in sorted) if (Placements.checkSpot(level, c, placements) == null) return c
        }
        return null
    }

    /**
     * Déplace la pièce `index` d'une case dans la direction (dx, dy). Une case interdite est sautée jusqu'à la
     * prochaine permise ; sinon la pièce passe à la case permise la plus proche de ce côté. Rien ne change sinon.
     */
    fun nudgePiece(
        level: LevelDef,
        placements: List<Placement>,
        index: Int,
        dx: Int,
        dy: Int,
    ): EditResult {
        val p = placements.getOrNull(index)
        if (p == null || (dx == 0 && dy == 0)) return EditResult(placements, null)
        val others = placements.filterIndexed { i, _ -> i != index }
        val g = Snap.GRID
        for (k in 1..MAX_HOP) {
            val cand = p.copy(x = snap(p.x + (dx * k) * g, g), y = snap(p.y + (dy * k) * g, g))
            if (Placements.checkSpot(level, cand, others) == null) {
                return EditResult(placements.toMutableList().also { it[index] = cand }, null)
            }
        }
        val side = nearestOnSide(level, p, others, dx, dy)
        if (side != null) return EditResult(placements.toMutableList().also { it[index] = side }, null)
        return EditResult(placements, PlacementError.ZONE)
    }

    /** Case permise la plus proche strictement du côté (dx, dy), en privilégiant l'axe demandé. */
    private fun nearestOnSide(
        level: LevelDef,
        p: Placement,
        others: List<Placement>,
        dx: Int,
        dy: Int,
    ): Placement? {
        var best: Placement? = null
        var bestScore = Double.POSITIVE_INFINITY
        cells(level) { x, y ->
            val along = (x - p.x) * dx + (y - p.y) * dy
            if (along <= TIE) return@cells
            val lateral =
                if (dx != 0 && dy != 0) {
                    abs((x - p.x) * dy - (y - p.y) * dx)
                } else {
                    abs(if (dx != 0) y - p.y else x - p.x)
                }
            val score = along + LATERAL_WEIGHT * lateral
            if (score >= bestScore - TIE) return@cells
            val cand = p.copy(x = x, y = y)
            if (Placements.checkSpot(level, cand, others) == null) {
                best = cand
                bestScore = score
            }
        }
        return best
    }
}
