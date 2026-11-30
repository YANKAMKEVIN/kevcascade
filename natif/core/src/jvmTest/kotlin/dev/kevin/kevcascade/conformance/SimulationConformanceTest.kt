package dev.kevin.kevcascade.conformance

import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.sim.Actor
import dev.kevin.kevcascade.domain.sim.SimEvent
import dev.kevin.kevcascade.domain.sim.Simulation
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Rejoue les 147 tentatives de `natif/spec/simulations.json` : même verdict, mêmes événements au même pas
 * et même état des acteurs toutes les 10 images, au bit près.
 */
class SimulationConformanceTest {
    private val runs = Fixtures.load("simulations")["runs"]!!.arr

    private fun empreinte(actors: List<Actor>): String {
        var h = 0x811c9dc5.toInt()

        fun add(v: Double) {
            var b = (v + 0.0).toRawBits()
            repeat(8) {
                h = h xor (b and 0xff).toInt()
                h *= 0x01000193
                b = b ushr 8
            }
        }
        for (a in actors) {
            add(a.x)
            add(a.y)
            add(a.angle)
            add(if (a.on) 1.0 else 0.0)
            add(if (a.gone) 1.0 else 0.0)
            add(if (a.heldBy == null) 0.0 else 1.0)
        }
        return Integer.toUnsignedString(h, 16).padStart(8, '0')
    }

    private fun event(e: SimEvent): Map<String, Any> =
        when (e) {
            SimEvent.Launch -> mapOf("type" to "launch")
            is SimEvent.Impact ->
                mapOf(
                    "type" to "impact",
                    "x" to e.x,
                    "y" to e.y,
                    "speed" to e.speed,
                    "kind" to e.kind.code,
                    "other" to e.other.code,
                )
            is SimEvent.Domino -> mapOf("type" to "domino", "x" to e.x, "y" to e.y, "index" to e.index.toDouble())
            is SimEvent.Button -> mapOf("type" to "button", "x" to e.x, "y" to e.y, "id" to e.id)
            is SimEvent.Trigger -> mapOf("type" to "trigger", "id" to e.id)
            is SimEvent.Gate -> mapOf("type" to "gate", "x" to e.x, "y" to e.y)
            is SimEvent.Release -> mapOf("type" to "release", "x" to e.x, "y" to e.y)
            is SimEvent.Explode -> mapOf("type" to "explode", "x" to e.x, "y" to e.y)
            is SimEvent.Spring -> mapOf("type" to "spring", "x" to e.x, "y" to e.y)
            is SimEvent.Spark -> mapOf("type" to "spark", "x" to e.x, "y" to e.y, "count" to e.count.toDouble())
            is SimEvent.Goal -> mapOf("type" to "goal", "x" to e.x, "y" to e.y)
            is SimEvent.Lost -> mapOf("type" to "lost", "x" to e.x, "y" to e.y)
        }

    private fun expectedEvent(o: JsonObject): Map<String, Any> =
        o.mapValues { (_, v) -> (v as JsonPrimitive).let { p -> if (p.isString) p.content else p.content.toDouble() } }

    @Test
    fun `chaque tentative se deroule exactement comme sur le web`() {
        assertEquals(147, runs.size)
        var won = 0
        for ((n, run) in runs.withIndex()) {
            val r = run.obj
            val level = r["def"]?.level() ?: Levels.byId(r["level"]!!.s)!!
            val sim = Simulation(level, r["placements"]!!.placements(), r["gravityScale"].optD())
            val label = "tentative $n (${level.id})"
            assertTrue(sim.step().isEmpty(), "$label : rien avant le lancement")
            sim.launch()
            val events = ArrayList<Pair<Int, Map<String, Any>>>()
            val reperes = r["reperes"]!!.arr.map { it.s }
            var pas = 0
            val max = 1810
            while (pas < max && sim.outcome == dev.kevin.kevcascade.domain.sim.Outcome.RUNNING) {
                for (e in sim.step()) events.add(pas to event(e))
                pas++
                if (pas % 10 == 0) assertEquals(reperes[pas / 10 - 1], empreinte(sim.actors), "$label : état au pas $pas")
            }
            assertEquals(r["pas"]!!.i, pas, "$label : nombre de pas")
            assertEquals(r["resultat"]!!.s, sim.outcome.name.lowercase(), "$label : verdict")
            assertEquals(r["temps"]!!.d, sim.time, "$label : temps")
            assertEquals(r["etincelles"]!!.i, sim.sparks, "$label : étincelles")
            assertEquals(r["total"]!!.i, sim.totalSparks, "$label : total")
            val expected = r["evenements"]!!.arr.map { it.arr[0].i to expectedEvent(it.arr[1].obj) }
            assertEquals(expected, events, "$label : événements")
            r["acteurs"]!!.arr.forEachIndexed { i, el -> checkActor(label, el, sim.actors[i]) }
            if (sim.outcome == dev.kevin.kevcascade.domain.sim.Outcome.WON) won++
        }
        assertEquals(55, won)
    }

    private fun checkActor(
        label: String,
        el: JsonElement,
        a: Actor,
    ) {
        val o = el.obj
        val m = "$label acteur ${a.uid}"
        assertEquals(o["uid"]!!.i, a.uid, m)
        assertEquals(o["kind"]!!.s, a.kind.code, m)
        assertEquals(o["id"].optS(), a.id, m)
        assertEquals(o["placed"]!!.b, a.placed, m)
        assertEquals(listOf(o["w"]!!.d, o["h"]!!.d, o["r"]!!.d), listOf(a.w, a.h, a.r), m)
        assertEquals(listOf(o["x"]!!.d, o["y"]!!.d, o["angle"]!!.d), listOf(a.x, a.y, a.angle), m)
        assertEquals(o["heldBy"].optS(), a.heldBy, m)
        assertEquals(listOf(o["on"]!!.b, o["gone"]!!.b, o["main"]!!.b, o["corps"]!!.b), listOf(a.on, a.gone, a.main, a.inWorld), m)
    }
}
