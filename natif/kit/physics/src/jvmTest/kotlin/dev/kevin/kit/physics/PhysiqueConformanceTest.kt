package dev.kevin.kit.physics

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * Rejoue les scènes aléatoires de `natif/spec/physique.json` : chaque pas doit donner exactement
 * les mêmes positions, angles, vitesses et contacts que planck.js.
 */
class PhysiqueConformanceTest {
    private val scenes = Spec.load("physique")["scenes"]!!.jsonArray

    private val JsonElement.d get() = jsonPrimitive.double
    private val JsonElement.i get() = jsonPrimitive.int

    private fun shape(o: JsonObject): Shape {
        val cx = o["cx"]
        return if (o["forme"]!!.jsonPrimitive.content == "cercle") {
            if (cx == null) CircleShape(o["r"]!!.d) else CircleShape(o["r"]!!.d, Vec2(cx.d, o["cy"]!!.d))
        } else if (cx == null) {
            PolygonShape.box(o["hx"]!!.d, o["hy"]!!.d)
        } else {
            PolygonShape.box(o["hx"]!!.d, o["hy"]!!.d, Vec2(cx.d, o["cy"]!!.d), o["angle"]?.d ?: 0.0)
        }
    }

    @Test
    fun `les scenes rejouees en Kotlin suivent planck au bit pres`() {
        assertEquals(40, scenes.size)
        scenes.forEachIndexed { n, s -> rejoue(n, s.jsonObject) }
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod")
    private fun rejoue(
        n: Int,
        scene: JsonObject,
    ) {
        val world = World(Vec2(0.0, scene["gravite"]!!.d))
        val bodies =
            scene["corps"]!!
                .jsonArray
                .mapIndexed { i, el ->
                    val c = el.jsonObject
                    val b =
                        world.createBody(
                            BodyDef(
                                type = if (c["type"]!!.jsonPrimitive.content == "dynamic") BodyType.DYNAMIC else BodyType.STATIC,
                                position = Vec2(c["x"]!!.d, c["y"]!!.d),
                                angle = c["angle"]!!.d,
                                bullet = c["bullet"]!!.jsonPrimitive.boolean,
                                linearDamping = c["linearDamping"]!!.d,
                                angularDamping = c["angularDamping"]!!.d,
                            ),
                        )
                    for (fe in c["fixtures"]!!.jsonArray) {
                        val f = fe.jsonObject
                        b.createFixture(
                            shape(f["shape"]!!.jsonObject),
                            FixtureDef(f["friction"]!!.d, f["restitution"]!!.d, f["density"]!!.d, f["sensor"]!!.jsonPrimitive.boolean),
                        )
                    }
                    b.userData = i
                    b
                }.toMutableList<Body?>()
        for (pe in scene["pivots"]!!.jsonArray) {
            val p = pe.jsonObject
            world.createJoint(RevoluteJoint(bodies[p["a"]!!.i]!!, bodies[p["b"]!!.i]!!, Vec2(p["x"]!!.d, p["y"]!!.d)))
        }
        val contacts = ArrayList<List<Int>>()
        var pasCourant = 0
        world.onBeginContact { c ->
            val wm = c.getWorldManifold(null)
            contacts.add(listOf(pasCourant, c.fixtureA.body!!.userData as Int, c.fixtureB.body!!.userData as Int, wm?.pointCount ?: 0))
        }
        val attendu = scene["attendu"]!!.jsonObject
        val reperes = attendu["reperes"]!!.jsonArray.map { it.jsonObject }
        var r = 0
        val actions = scene["actions"]!!.jsonArray.map { it.jsonObject }
        var next = 0
        for (s in 0 until scene["pas"]!!.i) {
            pasCourant = s
            while (next < actions.size && actions[next]["pas"]!!.i == s) {
                val a = actions[next++]
                val idx = a["corps"]!!.i
                val b = bodies[idx] ?: continue
                when (a["op"]!!.jsonPrimitive.content) {
                    "dynamique" -> {
                        b.setType(BodyType.DYNAMIC)
                        b.setAwake(true)
                    }
                    "force" -> b.applyForceToCenter(Vec2(a["x"]!!.d, a["y"]!!.d), true)
                    "impulsion" -> b.applyLinearImpulse(Vec2(a["x"]!!.d, a["y"]!!.d), b.getWorldCenter(), true)
                    "vitesse" -> b.setLinearVelocity(Vec2(a["x"]!!.d, a["y"]!!.d))
                    "detruit" -> {
                        world.destroyBody(b)
                        bodies[idx] = null
                    }
                }
            }
            world.step(1.0 / 60, 8, 3)
            if (r < reperes.size && reperes[r]["pas"]!!.i == s) {
                val e = Empreinte()
                for (b in bodies) {
                    if (b == null) continue
                    e.ajoute(b.getPosition().x)
                    e.ajoute(b.getPosition().y)
                    e.ajoute(b.getAngle())
                    e.ajoute(b.getLinearVelocity().x)
                    e.ajoute(b.getLinearVelocity().y)
                    e.ajoute(b.getAngularVelocity())
                    e.ajoute(if (b.isAwake()) 1.0 else 0.0)
                }
                if (e.hex != reperes[r]["empreinte"]!!.jsonPrimitive.content) {
                    fail("scène $n : divergence au pas $s (contacts Kotlin ${contacts.size})")
                }
                r++
            }
        }
        val attendus = attendu["contacts"]!!.jsonArray.map { row -> row.jsonArray.map { it.i } }
        assertEquals(attendus, contacts, "scène $n : contacts")
        attendu["final"]!!.jsonArray.forEachIndexed { i, el ->
            val b = bodies[i]
            if (b == null) return@forEachIndexed
            val f = el.jsonArray
            assertEquals(hex(f[0].bits()), hex(b.getPosition().x), "scène $n corps $i x")
            assertEquals(hex(f[1].bits()), hex(b.getPosition().y), "scène $n corps $i y")
            assertEquals(hex(f[2].bits()), hex(b.getAngle()), "scène $n corps $i angle")
        }
    }
}
