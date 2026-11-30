package dev.kevin.kevcascade.domain.atelier

import dev.kevin.kevcascade.domain.model.Dim
import dev.kevin.kevcascade.domain.model.EntityDef
import dev.kevin.kevcascade.domain.model.LevelDef
import dev.kevin.kevcascade.domain.model.Obb
import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.Snap
import dev.kevin.kevcascade.domain.model.WORLD_H
import dev.kevin.kevcascade.domain.model.WORLD_W
import dev.kevin.kevcascade.domain.model.Zone
import dev.kevin.kevcascade.domain.model.boxesOverlap
import dev.kevin.kevcascade.domain.model.pieceSize
import dev.kevin.kevcascade.domain.model.rotate
import dev.kevin.kit.physics.JsMath
import kotlin.math.abs

/** Pourquoi une pièce ne peut pas être posée. */
enum class PlacementError(
    val code: String,
) {
    ANGLE("angle"),
    GRID("grid"),
    STOCK("stock"),
    ZONE("zone"),
    BOUNDS("bounds"),
    OVERLAP("overlap"),
}

data class PlacementIssue(
    val index: Int,
    val reason: PlacementError,
)

data class PlacementCheck(
    val ok: Boolean,
    val errors: List<PlacementIssue>,
)

private const val EPS = 1e-6
private const val GRID_TOLERANCE = 1e-4
private const val OVERLAP_MARGIN = -0.02

/** Règles de pose de l'atelier (mêmes que le jeu web). */
object Placements {
    fun inZone(
        z: Zone,
        x: Double,
        y: Double,
    ): Boolean = x >= z.x - EPS && x <= z.x + z.w + EPS && y >= z.y - EPS && y <= z.y + z.h + EPS

    fun pieceBox(p: Placement): Obb {
        val s = pieceSize(p.kind)
        return Obb(p.x, p.y, s.w, s.h, p.angle)
    }

    /** Boîte au repos d'une entité du niveau, ou null si elle ne gêne pas la pose. */
    fun entityBox(e: EntityDef): Obb? {
        val angle = e.angleOrZero
        return when (e) {
            is EntityDef.Wall -> Obb(e.x, e.y, e.w, e.h, angle)
            is EntityDef.Gate -> Obb(e.x, e.y, e.w, e.h, angle)
            is EntityDef.Ball -> Obb(e.x, e.y, Dim.BALL_R * 2, Dim.BALL_R * 2, 0.0)
            is EntityDef.Goal -> Obb(e.x, e.y, Dim.GOAL_R * 2, Dim.GOAL_R * 2, 0.0)
            is EntityDef.Spark -> null
            is EntityDef.Domino -> {
                val off = rotate(0.0, -Dim.DOMINO_H / 2, angle)
                Obb(e.x + off.x, e.y + off.y, Dim.DOMINO_W, Dim.DOMINO_H, angle)
            }
            is EntityDef.Crate -> {
                val s = e.size ?: Dim.CRATE
                Obb(e.x, e.y, s, s, 0.0)
            }
            is EntityDef.Weight -> Obb(e.x, e.y, Dim.WEIGHT_W, Dim.WEIGHT_H, 0.0)
            is EntityDef.Seesaw -> Obb(e.x, e.y, e.length, Dim.SEESAW_H, angle)
            is EntityDef.Spring -> Obb(e.x, e.y, Dim.SPRING_W, Dim.SPRING_H, angle)
            is EntityDef.Fan -> Obb(e.x, e.y, Dim.FAN_W, Dim.FAN_H, angle)
            is EntityDef.Button -> Obb(e.x, e.y, Dim.BUTTON_W, Dim.BUTTON_H, angle)
            is EntityDef.Firecracker -> Obb(e.x, e.y, Dim.FIRECRACKER_W, Dim.FIRECRACKER_H, 0.0)
        }
    }

    private fun onGrid(v: Double): Boolean = abs(v / Snap.GRID - JsMath.round(v / Snap.GRID)) < GRID_TOLERANCE

    /** Une pièce peut-elle être posée ici (sans compter le stock) ? `others` exclut la pièce elle-même. */
    @Suppress("ReturnCount", "CyclomaticComplexMethod")
    fun checkSpot(
        level: LevelDef,
        p: Placement,
        others: List<Placement>,
    ): PlacementError? {
        if (!p.angle.isFinite() || p.angle < 0 || p.angle >= 360 || !onGrid(p.angle / Snap.ANGLE * Snap.GRID)) return PlacementError.ANGLE
        if (!onGrid(p.x) || !onGrid(p.y)) return PlacementError.GRID
        if (level.zones.none { inZone(it, p.x, p.y) }) return PlacementError.ZONE
        val box = pieceBox(p)
        val r = JsMath.hypot(box.w, box.h) / 2
        if (p.x - r < -1 || p.x + r > WORLD_W + 1 || p.y - r < -1 || p.y + r > WORLD_H + 1) return PlacementError.BOUNDS
        for (e in level.entities) {
            val eb = entityBox(e)
            if (eb != null && boxesOverlap(box, eb, OVERLAP_MARGIN)) return PlacementError.OVERLAP
        }
        for (o in others) if (o !== p && boxesOverlap(box, pieceBox(o), OVERLAP_MARGIN)) return PlacementError.OVERLAP
        return null
    }

    fun stockLeft(
        level: LevelDef,
        placements: List<Placement>,
        kind: PieceKind,
    ): Int = level.stock(kind) - placements.count { it.kind == kind }

    /** Validation complète d'un ensemble de poses (jeu, tests et sauvegarde). */
    fun validate(
        level: LevelDef,
        placements: List<Placement>,
    ): PlacementCheck {
        val errors = ArrayList<PlacementIssue>()
        val counts = HashMap<PieceKind, Int>()
        placements.forEachIndexed { index, p ->
            val n = (counts[p.kind] ?: 0) + 1
            counts[p.kind] = n
            if (n > level.stock(p.kind)) {
                errors.add(PlacementIssue(index, PlacementError.STOCK))
            } else {
                checkSpot(level, p, placements.subList(0, index))?.let { errors.add(PlacementIssue(index, it)) }
            }
        }
        return PlacementCheck(errors.isEmpty(), errors)
    }
}
