package dev.kevin.kevcascade.domain.sim

import dev.kevin.kevcascade.domain.model.DEG
import dev.kevin.kevcascade.domain.model.Dim
import dev.kevin.kevcascade.domain.model.LevelDef
import dev.kevin.kevcascade.domain.model.Phys
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.WORLD_H
import dev.kevin.kevcascade.domain.model.WORLD_W
import dev.kevin.kevcascade.domain.model.rotate
import dev.kevin.kit.physics.BodyType
import dev.kevin.kit.physics.Contact
import dev.kevin.kit.physics.JsMath
import dev.kevin.kit.physics.Vec2
import dev.kevin.kit.physics.World
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min

private const val TOPPLE_ANGLE = 0.35
private const val IMPACT_MIN_SPEED = 1.2
private const val FIRECRACKER_MIN_SPEED = 1.0
private const val SPRING_TANGENT_KEEP = 0.6
private const val FAN_FALLOFF = 0.55
private const val FAN_MAX_MASS = 1.2
private const val BLAST_MAX_MASS = 2.0
private const val BLAST_MIN_DIST = 1e-6
private const val TIMER_EPS = 1e-9
private const val LOST_MARGIN = 2.0
private const val REST_SPEED_SQ = 0.0025
private const val FAN_REST_FACTOR = 1.5

/**
 * Une tentative : le monde physique, les déclencheurs et le verdict. Déterministe, pas fixe de 1/60 s,
 * même ordre d'opérations que le jeu web (la trajectoire est identique au bit près).
 */
@Suppress("TooManyFunctions")
class Simulation(
    val level: LevelDef,
    placements: List<Placement>,
    gravityScale: Double? = null,
) {
    private val world: World
    val actors: List<Actor>
    var outcome: Outcome = Outcome.RUNNING
        private set
    var launched = false
        private set
    var time = 0.0
        private set
    var sparks = 0
        private set
    val totalSparks: Int
    private var events = ArrayList<SimEvent>()
    private val pending = ArrayList<() -> Unit>()
    private var timers = ArrayList<Pair<Double, () -> Unit>>()
    private val fired = HashSet<String>()
    private var restTime = 0.0
    private var dominoHits = 0
    private val toppled = HashSet<Int>()

    init {
        val built = WorldBuilder.build(level, placements)
        world = built.world
        actors = built.actors
        totalSparks = actors.count { it.kind == ActorKind.SPARK }
        if (gravityScale != null && gravityScale != 0.0) world.setGravity(Vec2(0.0, Phys.GRAVITY * gravityScale))
        world.onBeginContact(::onContact)
    }

    /** Lâche Lumi et réveille tous les objets mobiles. */
    fun launch() {
        if (launched) return
        launched = true
        for (a in actors) if (a.body != null && a.kind in DYNAMIC_KINDS && a.heldBy == null) makeDynamic(a)
        events.add(SimEvent.Launch)
    }

    /** Avance d'un pas fixe et renvoie les événements produits. */
    fun step(): List<SimEvent> {
        if (!launched || outcome != Outcome.RUNNING) return drain()
        applyFans()
        world.step(Phys.DT, Phys.VELOCITY_ITERS, Phys.POSITION_ITERS)
        time += Phys.DT
        val todo = pending.toList()
        pending.clear()
        for (fn in todo) fn()
        runTimers()
        syncActors()
        checkLost()
        checkRest()
        if (outcome == Outcome.RUNNING && time >= Phys.TIME_LIMIT) outcome = Outcome.FAILED
        return drain()
    }

    /** Simule jusqu'au verdict (ou `maxSteps`). */
    fun run(maxSteps: Int = ceil(Phys.TIME_LIMIT / Phys.DT).toInt() + 10): Outcome {
        if (!launched) launch()
        var i = 0
        while (i < maxSteps && outcome == Outcome.RUNNING) {
            step()
            i++
        }
        return outcome
    }

    fun mainBall(): Actor? = actors.firstOrNull { it.main }

    private fun drain(): List<SimEvent> {
        if (events.isEmpty()) return emptyList()
        val out = events
        events = ArrayList()
        return out
    }

    private fun makeDynamic(a: Actor) {
        val body = a.body ?: return
        body.setType(BodyType.DYNAMIC)
        body.setAwake(true)
    }

    private fun syncActors() {
        for (a in actors) {
            val body = a.body
            if (body == null || a.gone) continue
            val p = body.getPosition()
            a.x = p.x
            a.y = p.y
            a.angle = body.getAngle() / DEG
            if (a.kind == ActorKind.DOMINO && a.uid !in toppled && abs(body.getAngle()) > TOPPLE_ANGLE) {
                toppled.add(a.uid)
                events.add(SimEvent.Domino(a.x, a.y, dominoHits++))
            }
        }
    }

    private fun applyFans() {
        for (fan in actors) {
            if (fan.kind != ActorKind.FAN || !fan.on) continue
            val dir = rotate(1.0, 0.0, fan.angle)
            var b = world.getBodyList()
            while (b != null) {
                val body = b
                b = b.getNext()
                if (!body.isDynamic()) continue
                val p = body.getPosition()
                val dx = p.x - fan.x
                val dy = p.y - fan.y
                val along = dx * dir.x + dy * dir.y
                val across = abs(-dx * dir.y + dy * dir.x)
                if (along < fan.w / 2 || along > Dim.FAN_REACH || across > Dim.FAN_WIDTH / 2) continue
                val fall = 1 - (along / Dim.FAN_REACH) * FAN_FALLOFF
                val f = Dim.FAN_FORCE * fall * min(body.getMass(), FAN_MAX_MASS)
                body.applyForceToCenter(Vec2(dir.x * f, dir.y * f), true)
            }
        }
    }

    private fun onContact(c: Contact) {
        val fa = c.fixtureA
        val fb = c.fixtureB
        val a = fa.body?.userData as? Actor ?: return
        val b = fb.body?.userData as? Actor ?: return
        val sensor = fa.isSensor || fb.isSensor
        handlePair(a, b, sensor, c)
        handlePair(b, a, sensor, c)
    }

    /** Réaction de `self` au contact de `other`. */
    @Suppress("CyclomaticComplexMethod")
    private fun handlePair(
        self: Actor,
        other: Actor,
        sensor: Boolean,
        c: Contact,
    ) {
        val otherDynamic = other.isDynamic
        when (self.kind) {
            ActorKind.GOAL ->
                if (other.kind == ActorKind.BALL && !other.gone && outcome == Outcome.RUNNING) pending.add { capture(other, self) }
            ActorKind.SPARK ->
                if (other.kind == ActorKind.BALL && !self.gone) {
                    self.gone = true
                    self.on = true
                    sparks++
                    events.add(SimEvent.Spark(self.x, self.y, sparks))
                    pending.add { removeBody(self) }
                }
            ActorKind.BUTTON -> {
                val id = self.id
                if (sensor && otherDynamic && !self.on && !id.isNullOrEmpty()) {
                    self.on = true
                    events.add(SimEvent.Button(self.x, self.y, id))
                    pending.add { fire(id) }
                }
            }
            ActorKind.FIRECRACKER ->
                if (!sensor && otherDynamic && isLoose(self) && speedOf(other) > FIRECRACKER_MIN_SPEED) {
                    pending.add { explode(self) }
                }
            ActorKind.BALL -> if (!sensor) reportImpact(self, other, c)
            ActorKind.SPRING -> if (other.kind == ActorKind.BALL && !sensor) pending.add { bounce(self, other) }
            else -> Unit
        }
    }

    /** En jeu et tenu par personne (un pétard porté par une pince n'explose pas). */
    private fun isLoose(a: Actor): Boolean = !a.gone && a.heldBy.isNullOrEmpty()

    private fun speedOf(a: Actor): Double {
        val v = a.body?.getLinearVelocity() ?: return 0.0
        return JsMath.hypot(v.x, v.y)
    }

    private fun reportImpact(
        ball: Actor,
        other: Actor,
        c: Contact,
    ) {
        val v = ball.body?.getLinearVelocity() ?: return
        val speed = JsMath.hypot(v.x, v.y)
        if (speed < IMPACT_MIN_SPEED) return
        val wm = c.getWorldManifold(null)
        val px = wm?.points?.get(0)?.x ?: ball.x
        val py = wm?.points?.get(0)?.y ?: ball.y
        events.add(SimEvent.Impact(px, py, speed, ball.kind, other.kind))
    }

    private fun bounce(
        spring: Actor,
        ball: Actor,
    ) {
        val body = ball.body
        if (body == null || ball.gone) return
        val n = rotate(0.0, -1.0, spring.angle)
        val v = body.getLinearVelocity()
        val along = v.x * n.x + v.y * n.y
        val tx = v.x - along * n.x
        val ty = v.y - along * n.y
        val s = Phys.SPRING_SPEED
        body.setLinearVelocity(Vec2(tx * SPRING_TANGENT_KEEP + n.x * s, ty * SPRING_TANGENT_KEEP + n.y * s))
        events.add(SimEvent.Spring(spring.x, spring.y))
    }

    private fun capture(
        ball: Actor,
        goal: Actor,
    ) {
        if (ball.gone || outcome != Outcome.RUNNING) return
        goal.on = true
        ball.gone = true
        ball.x = goal.x
        ball.y = goal.y
        removeBody(ball)
        outcome = Outcome.WON
        events.add(SimEvent.Goal(goal.x, goal.y))
    }

    private fun fire(id: String) {
        if (id in fired) return
        fired.add(id)
        events.add(SimEvent.Trigger(id))
        for (a in actors) {
            if (a.heldBy != id) continue
            a.heldBy = null
            when (a.kind) {
                ActorKind.GATE -> {
                    a.on = true
                    removeBody(a)
                    events.add(SimEvent.Gate(a.x, a.y))
                }
                ActorKind.FAN -> a.on = true
                ActorKind.FIRECRACKER -> {
                    a.on = true
                    timers.add(time + Phys.FUSE to { explode(a) })
                }
                else -> {
                    makeDynamic(a)
                    events.add(SimEvent.Release(a.x, a.y))
                }
            }
        }
    }

    private fun runTimers() {
        if (timers.isEmpty()) return
        val due = timers.filter { it.first <= time + TIMER_EPS }
        if (due.isEmpty()) return
        timers = ArrayList(timers.filter { it.first > time + TIMER_EPS })
        for (t in due) t.second()
    }

    private fun explode(fc: Actor) {
        if (fc.gone) return
        fc.gone = true
        fc.on = true
        removeBody(fc)
        for (a in actors) {
            val b = a.body
            if (b == null || a.gone || a === fc) continue
            if (a.heldBy == null && a.kind in DYNAMIC_KINDS && !b.isDynamic() && launched) makeDynamic(a)
            if (!b.isDynamic()) continue
            val p = b.getPosition()
            val dx = p.x - fc.x
            val dy = p.y - fc.y
            val d = JsMath.hypot(dx, dy)
            if (d > Dim.FIRECRACKER_RADIUS || d < BLAST_MIN_DIST) continue
            val k = Dim.FIRECRACKER_IMPULSE * (1 - d / Dim.FIRECRACKER_RADIUS) * min(b.getMass(), BLAST_MAX_MASS)
            b.applyLinearImpulse(Vec2((dx / d) * k, (dy / d) * k), b.getWorldCenter(), true)
        }
        events.add(SimEvent.Explode(fc.x, fc.y))
        val id = fc.id
        if (!id.isNullOrEmpty()) pending.add { fire(id) }
    }

    private fun removeBody(a: Actor) {
        val body = a.body ?: return
        world.destroyBody(body)
        a.body = null
    }

    private fun checkLost() {
        for (a in actors) {
            if (a.kind != ActorKind.BALL || a.gone || a.body == null) continue
            if (a.y > WORLD_H + LOST_MARGIN || a.x < -LOST_MARGIN || a.x > WORLD_W + LOST_MARGIN) {
                a.gone = true
                removeBody(a)
                events.add(SimEvent.Lost(a.x, min(a.y, WORLD_H)))
            }
        }
    }

    /** Échec quand plus rien ne bouge (ou plus aucune bille en jeu). */
    private fun checkRest() {
        if (outcome != Outcome.RUNNING) return
        var ballsLeft = 0
        var fanPushing = false
        for (a in actors) {
            if (a.kind == ActorKind.BALL && !a.gone) {
                ballsLeft++
            } else if (a.kind == ActorKind.FAN && a.on) {
                fanPushing = true
            }
        }
        if (ballsLeft == 0) {
            outcome = Outcome.FAILED
            return
        }
        var moving = false
        var b = world.getBodyList()
        while (b != null) {
            if (b.isDynamic() && b.isAwake() && b.getLinearVelocity().lengthSquared() > REST_SPEED_SQ) {
                moving = true
                break
            }
            b = b.getNext()
        }
        if (timers.isNotEmpty()) moving = true
        restTime = if (moving) 0.0 else restTime + Phys.DT
        if (restTime >= Phys.REST_DELAY * (if (fanPushing) FAN_REST_FACTOR else 1.0)) outcome = Outcome.FAILED
    }
}
