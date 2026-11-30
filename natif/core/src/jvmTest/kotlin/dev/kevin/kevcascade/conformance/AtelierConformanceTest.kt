package dev.kevin.kevcascade.conformance

import dev.kevin.kevcascade.domain.atelier.EditResult
import dev.kevin.kevcascade.domain.atelier.Editor
import dev.kevin.kevcascade.domain.atelier.KeyboardEdit
import dev.kevin.kevcascade.domain.atelier.Placements
import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.Point
import dev.kevin.kevcascade.domain.model.boxCorners
import dev.kevin.kevcascade.domain.model.boxesOverlap
import dev.kevin.kevcascade.domain.model.normAngle
import dev.kevin.kevcascade.domain.model.rotate
import dev.kevin.kevcascade.domain.model.snap
import kotlinx.serialization.json.JsonElement
import kotlin.test.Test
import kotlin.test.assertEquals

/** Pose, glisser, rotation, sélection au doigt et pose au clavier : mêmes réponses que le jeu web. */
class AtelierConformanceTest {
    private val spec = Fixtures.load("atelier")

    /** JSON ne distingue pas −0 de +0 : on compare les valeurs, pas leur signe de zéro. */
    private fun Placement?.z() = this?.copy(x = x + 0.0, y = y + 0.0, angle = angle + 0.0)

    private fun Point.z() = Point(x + 0.0, y + 0.0)

    private fun EditResult.z() = copy(placements = placements.map { it.z()!! })

    private fun result(el: JsonElement): EditResult {
        val o = el.obj
        return EditResult(
            o["placements"]!!.placements(),
            o["error"].optS()?.let { code ->
                enumValues<dev.kevin.kevcascade.domain.atelier.PlacementError>().first {
                    it.code ==
                        code
                }
            },
        )
    }

    @Test
    fun `geometrie des boites orientees`() {
        for (g in spec["geometrie"]!!.arr) {
            val o = g.obj
            val a = o["a"]!!.obb()
            val b = o["b"]!!.obb()
            assertEquals(o["overlap"]!!.b, boxesOverlap(a, b, o["margin"]!!.d), "$a / $b")
            assertEquals(o["corners"]!!.arr.map { it.point() }, boxCorners(a.x, a.y, a.w, a.h, a.angle).map { it.z() })
            assertEquals(o["rotate"]!!.point(), rotate(a.x, a.y, b.angle).z())
            assertEquals(o["snap"]!!.d, snap(b.x, 0.25) + 0.0)
            assertEquals(o["norm"]!!.d, normAngle(b.angle - 400) + 0.0)
        }
    }

    @Test
    fun `validation des poses`() {
        for (n in spec["niveaux"]!!.arr) {
            val o = n.obj
            val level = Levels.byId(o["id"]!!.s)!!
            for (s in o["spots"]!!.arr) {
                val p = s.obj["p"]!!.placement()
                assertEquals(s.obj["result"].optS(), Placements.checkSpot(level, p, s.obj["others"]!!.placements())?.code, "${level.id} $p")
            }
            for (e in o["ensembles"]!!.arr) {
                val set = e.obj["placements"]!!.placements()
                val check = Placements.validate(level, set)
                val expected = e.obj["check"]!!.obj
                assertEquals(expected["ok"]!!.b, check.ok)
                assertEquals(
                    expected["errors"]!!.arr.map { it.obj["index"]!!.i to it.obj["reason"]!!.s },
                    check.errors.map {
                        it.index to
                            it.reason.code
                    },
                )
                assertEquals(e.obj["stock"]!!.arr.map { it.i }, PieceKind.entries.map { Placements.stockLeft(level, set, it) })
            }
            assertEquals(o["boites"]!!.arr.map { if (it.isNull) null else it.obb() }, level.entities.map { Placements.entityBox(it) })
        }
    }

    @Test
    fun `gestes de l atelier`() {
        for (n in spec["niveaux"]!!.arr) {
            val o = n.obj
            val level = Levels.byId(o["id"]!!.s)!!
            val sol = level.solution
            for (g in o["gestes"]!!.arr) {
                val q = g.obj
                val x = q["x"]!!.d
                val y = q["y"]!!.d
                val kind = PieceKind.fromCode(q["kind"]!!.s)!!
                val cand = Editor.snapped(kind, x, y, q["angle"]!!.d)
                assertEquals(q["snapped"]!!.placement(), cand.z())
                assertEquals(q["clamp"]!!.point(), Editor.clampToZones(level, x, y).z())
                val inZone = Editor.snapInZones(level, x, y)
                assertEquals(q["snapIn"]!!.point(), inZone.z())
                val index = if (q["index"].isNull) null else q["index"]!!.i
                assertEquals(result(q["placeAt"]!!), Editor.placeAt(level, sol, index, cand.copy(x = inZone.x, y = inZone.y)).z())
                assertEquals(q["hit"]!!.i, Editor.hitPiece(sol, x, y))
                assertEquals(q["hitLarge"]!!.i, Editor.hitPiece(sol, x, y, 0.6))
            }
            for (r in o["rotations"]!!.arr) {
                val i = r.obj["index"]!!.i
                assertEquals(result(r.obj["plus"]!!), Editor.rotatePiece(level, sol, i, 1).z())
                assertEquals(result(r.obj["moins"]!!), Editor.rotatePiece(level, sol, i, -1).z())
            }
            o["retraits"]!!.arr.forEachIndexed { i, r -> assertEquals(r.placements(), Editor.removePiece(sol, i).map { it.z() }) }
            o["contours"]!!.arr.forEachIndexed {
                i,
                c,
                ->
                assertEquals(c.arr.map { it.point() }, Editor.pieceOutline(sol[i]).map { it.z() })
            }
        }
    }

    @Test
    fun `pose au clavier`() {
        for (n in spec["niveaux"]!!.arr) {
            val o = n.obj
            val level = Levels.byId(o["id"]!!.s)!!
            val free = o["libres"]!!.arr.map { if (it.isNull) null else it.placement() }
            assertEquals(free, PieceKind.entries.map { KeyboardEdit.freeSpot(level, emptyList(), it).z() }, level.id)
            val after = o["libresApres"]!!.arr.map { if (it.isNull) null else it.placement() }
            assertEquals(after, PieceKind.entries.map { KeyboardEdit.freeSpot(level, level.solution, it).z() }, level.id)
            for (c in o["clavier"]!!.arr) {
                val q = c.obj
                val got = KeyboardEdit.nudgePiece(level, q["placements"]!!.placements(), q["index"]!!.i, q["dx"]!!.i, q["dy"]!!.i)
                assertEquals(result(q["result"]!!), got.z(), "${level.id} $q")
            }
        }
    }
}
