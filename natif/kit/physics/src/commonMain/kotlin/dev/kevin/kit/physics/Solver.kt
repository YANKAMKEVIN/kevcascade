// Portage ligne à ligne du solveur de planck.js 1.5.1 : la structure est gardée pour un résultat identique au bit près.
@file:Suppress("CyclomaticComplexMethod", "LoopWithTooManyJumpStatements", "UnusedPrivateProperty")

package dev.kevin.kit.physics

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/** Pas de temps courant, comme `TimeStep` de planck.js. */
class TimeStep {
    var dt = 0.0
    var invDt = 0.0
    var velocityIterations = 0
    var positionIterations = 0
    var warmStarting = false
    var blockSolve = true
    var invDt0 = 0.0
    var dtRatio = 1.0

    fun reset(newDt: Double) {
        if (dt > 0.0) invDt0 = invDt
        dt = newDt
        invDt = if (newDt == 0.0) 0.0 else 1 / newDt
        dtRatio = newDt * invDt0
    }
}

/** Résolution des îlots (discrète puis continue), comme `Solver` de planck.js. */
@Suppress("TooManyFunctions")
internal class Solver(
    private val world: World,
) {
    private val stack = ArrayList<Body>()
    private val bodies = ArrayList<Body>()
    private val contacts = ArrayList<Contact>()
    private val joints = ArrayList<Joint>()
    private val subStep = TimeStep()
    private val c = Vec2()
    private val v = Vec2()
    private val translation = Vec2()
    private val backup = Sweep()
    private val backup1 = Sweep()
    private val backup2 = Sweep()

    private fun clear() {
        stack.clear()
        bodies.clear()
        contacts.clear()
        joints.clear()
    }

    fun solveWorld(step: TimeStep) {
        var b = world.bodyList
        while (b != null) {
            b.islandFlag = false
            b = b.next
        }
        var ct = world.contactList
        while (ct != null) {
            ct.islandFlag = false
            ct = ct.next
        }
        var j = world.jointList
        while (j != null) {
            j.islandFlag = false
            j = j.next
        }
        var seed = world.bodyList
        while (seed != null) {
            if (!seed.islandFlag && seed.isAwake() && !seed.isStatic()) {
                buildIsland(seed)
                solveIsland(step)
                for (body in bodies) if (body.isStatic()) body.islandFlag = false
            }
            seed = seed.next
        }
    }

    private fun buildIsland(seed: Body) {
        clear()
        stack.add(seed)
        seed.islandFlag = true
        while (stack.isNotEmpty()) {
            val b = stack.removeAt(stack.size - 1)
            bodies.add(b)
            b.awakeFlag = true
            if (b.isStatic()) continue
            var ce = b.contactList
            while (ce != null) {
                val contact = ce.contact
                val other = ce.other!!
                ce = ce.next
                if (contact.islandFlag) continue
                if (!contact.isEnabled() || !contact.isTouching()) continue
                if (contact.fixtureA.isSensor || contact.fixtureB.isSensor) continue
                contacts.add(contact)
                contact.islandFlag = true
                if (other.islandFlag) continue
                stack.add(other)
                other.islandFlag = true
            }
            var je = b.jointList
            while (je != null) {
                val joint = je.joint
                val other = je.other!!
                je = je.next
                if (joint.islandFlag) continue
                joints.add(joint)
                joint.islandFlag = true
                if (other.islandFlag) continue
                stack.add(other)
                other.islandFlag = true
            }
        }
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod")
    private fun solveIsland(step: TimeStep) {
        val gravity = world.gravity
        val h = step.dt
        for (body in bodies) {
            c.set(body.sweep.c)
            val a = body.sweep.a
            v.set(body.linearVelocity)
            var w = body.angularVelocity
            body.sweep.c0.set(body.sweep.c)
            body.sweep.a0 = body.sweep.a
            if (body.isDynamic()) {
                plusScale(v, h * body.gravityScale, gravity)
                plusScale(v, h * body.invMass, body.force)
                w += h * body.invI * body.torque
                scale(v, 1.0 / (1.0 + h * body.linearDamping), v)
                w *= 1.0 / (1.0 + h * body.angularDamping)
            }
            body.cPosition.c.set(c)
            body.cPosition.a = a
            body.cVelocity.v.set(v)
            body.cVelocity.w = w
        }
        for (contact in contacts) contact.initConstraint(step)
        for (contact in contacts) contact.initVelocityConstraint(step)
        if (step.warmStarting) for (contact in contacts) contact.warmStartConstraint()
        for (joint in joints) joint.initVelocityConstraints(step)
        repeat(step.velocityIterations) {
            for (joint in joints) joint.solveVelocityConstraints(step)
            for (contact in contacts) contact.solveVelocityConstraint(step)
        }
        for (contact in contacts) contact.storeConstraintImpulses()
        integratePositions(h, syncSweep = false)
        var positionSolved = false
        for (i in 0 until step.positionIterations) {
            var minSeparation = 0.0
            for (contact in contacts) {
                val separation = contact.solvePositionConstraint()
                minSeparation = min(minSeparation, separation)
            }
            val contactsOkay = minSeparation >= -3.0 * Settings.LINEAR_SLOP
            var jointsOkay = true
            for (joint in joints) {
                val jointOkay = joint.solvePositionConstraints(step)
                jointsOkay = jointsOkay && jointOkay
            }
            if (contactsOkay && jointsOkay) {
                positionSolved = true
                break
            }
        }
        for (body in bodies) {
            body.sweep.c.set(body.cPosition.c)
            body.sweep.a = body.cPosition.a
            body.linearVelocity.set(body.cVelocity.v)
            body.angularVelocity = body.cVelocity.w
            body.synchronizeTransform()
        }
        if (world.allowSleep) sleepIsland(h, positionSolved)
    }

    private fun sleepIsland(
        h: Double,
        positionSolved: Boolean,
    ) {
        var minSleepTime = Double.POSITIVE_INFINITY
        for (body in bodies) {
            if (body.isStatic()) continue
            if (!body.autoSleepFlag ||
                body.angularVelocity * body.angularVelocity > Settings.ANGULAR_SLEEP_TOLERANCE_SQR ||
                lengthSqr(body.linearVelocity) > Settings.LINEAR_SLEEP_TOLERANCE_SQR
            ) {
                body.sleepTime = 0.0
                minSleepTime = 0.0
            } else {
                body.sleepTime += h
                minSleepTime = min(minSleepTime, body.sleepTime)
            }
        }
        if (minSleepTime >= Settings.TIME_TO_SLEEP && positionSolved) {
            for (body in bodies) body.setAwake(false)
        }
    }

    /** Intègre les positions des corps de l'îlot en bornant translation et rotation. */
    private fun integratePositions(
        h: Double,
        syncSweep: Boolean,
    ) {
        for (body in bodies) {
            c.set(body.cPosition.c)
            var a = body.cPosition.a
            v.set(body.cVelocity.v)
            var w = body.cVelocity.w
            scale(translation, h, v)
            val translationLengthSqr = lengthSqr(translation)
            if (translationLengthSqr > Settings.MAX_TRANSLATION_SQUARED) {
                val ratio = Settings.MAX_TRANSLATION / sqrt(translationLengthSqr)
                v.x *= ratio
                v.y *= ratio
            }
            val rotation = h * w
            if (rotation * rotation > Settings.MAX_ROTATION_SQUARED) {
                val ratio = Settings.MAX_ROTATION / abs(rotation)
                w *= ratio
            }
            plusScale(c, h, v)
            a += h * w
            body.cPosition.c.set(c)
            body.cPosition.a = a
            body.cVelocity.v.set(v)
            body.cVelocity.w = w
            if (syncSweep) {
                body.sweep.c.set(c)
                body.sweep.a = a
                body.linearVelocity.set(v)
                body.angularVelocity = w
                body.synchronizeTransform()
            }
        }
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod", "NestedBlockDepth", "LoopWithTooManyJumpStatements")
    fun solveWorldTOI(step: TimeStep) {
        if (world.stepComplete) {
            var b = world.bodyList
            while (b != null) {
                b.islandFlag = false
                b.sweep.alpha0 = 0.0
                b = b.next
            }
            var ct = world.contactList
            while (ct != null) {
                ct.toiFlag = false
                ct.islandFlag = false
                ct.toiCount = 0
                ct.toi = 1.0
                ct = ct.next
            }
        }
        while (true) {
            var minContact: Contact? = null
            var minAlpha = 1.0
            var ct = world.contactList
            while (ct != null) {
                val cur = ct
                ct = ct.next
                val alpha = contactAlpha(cur) ?: continue
                if (alpha < minAlpha) {
                    minContact = cur
                    minAlpha = alpha
                }
            }
            if (minContact == null || 1.0 - 10.0 * Settings.EPSILON < minAlpha) {
                world.stepComplete = true
                break
            }
            val bA = minContact.fixtureA.body!!
            val bB = minContact.fixtureB.body!!
            backup1.set(bA.sweep)
            backup2.set(bB.sweep)
            bA.advance(minAlpha)
            bB.advance(minAlpha)
            minContact.update(world)
            minContact.toiFlag = false
            ++minContact.toiCount
            if (!minContact.isEnabled() || !minContact.isTouching()) {
                minContact.setEnabled(false)
                bA.sweep.set(backup1)
                bB.sweep.set(backup2)
                bA.synchronizeTransform()
                bB.synchronizeTransform()
                continue
            }
            bA.setAwake(true)
            bB.setAwake(true)
            clear()
            bodies.add(bA)
            bodies.add(bB)
            contacts.add(minContact)
            bA.islandFlag = true
            bB.islandFlag = true
            minContact.islandFlag = true
            addToiNeighbours(bA, minAlpha)
            addToiNeighbours(bB, minAlpha)
            subStep.reset((1.0 - minAlpha) * step.dt)
            subStep.dtRatio = 1.0
            subStep.positionIterations = TOI_POSITION_ITERATIONS
            subStep.velocityIterations = step.velocityIterations
            subStep.warmStarting = false
            solveIslandTOI(subStep, bA, bB)
            for (body in bodies) {
                body.islandFlag = false
                if (!body.isDynamic()) continue
                body.synchronizeFixtures()
                var ce = body.contactList
                while (ce != null) {
                    ce.contact.toiFlag = false
                    ce.contact.islandFlag = false
                    ce = ce.next
                }
            }
            world.findNewContacts()
        }
    }

    /** Instant d'impact (alpha) d'un contact, ou `null` si le contact est ignoré pour ce passage. */
    @Suppress("ReturnCount")
    private fun contactAlpha(ct: Contact): Double? {
        if (!ct.isEnabled()) return null
        if (ct.toiCount > Settings.MAX_SUB_STEPS) return null
        if (ct.toiFlag) return ct.toi
        val fA = ct.fixtureA
        val fB = ct.fixtureB
        if (fA.isSensor || fB.isSensor) return null
        val bA = fA.body!!
        val bB = fB.body!!
        val activeA = bA.isAwake() && !bA.isStatic()
        val activeB = bB.isAwake() && !bB.isStatic()
        if (!activeA && !activeB) return null
        val collideA = bA.isBullet() || !bA.isDynamic()
        val collideB = bB.isBullet() || !bB.isDynamic()
        if (!collideA && !collideB) return null
        var alpha0 = bA.sweep.alpha0
        if (bA.sweep.alpha0 < bB.sweep.alpha0) {
            alpha0 = bB.sweep.alpha0
            bA.sweep.advance(alpha0)
        } else if (bB.sweep.alpha0 < bA.sweep.alpha0) {
            alpha0 = bA.sweep.alpha0
            bB.sweep.advance(alpha0)
        }
        val input = TOIInput()
        input.proxyA.set(fA.shape)
        input.proxyB.set(fB.shape)
        input.sweepA.set(bA.sweep)
        input.sweepB.set(bB.sweep)
        input.tMax = 1.0
        val output = TOIOutput()
        TimeOfImpact.compute(output, input)
        val beta = output.t
        val alpha =
            if (output.state == TOIState.TOUCHING) {
                min(alpha0 + (1.0 - alpha0) * beta, 1.0)
            } else {
                1.0
            }
        ct.toi = alpha
        ct.toiFlag = true
        return alpha
    }

    private fun addToiNeighbours(
        body: Body,
        minAlpha: Double,
    ) {
        if (!body.isDynamic()) return
        var ce = body.contactList
        while (ce != null) {
            val contact = ce.contact
            val other = ce.other!!
            ce = ce.next
            if (contact.islandFlag) continue
            if (other.isDynamic() && !body.isBullet() && !other.isBullet()) continue
            if (contact.fixtureA.isSensor || contact.fixtureB.isSensor) continue
            backup.set(other.sweep)
            if (!other.islandFlag) other.advance(minAlpha)
            contact.update(world)
            if (!contact.isEnabled() || !contact.isTouching()) {
                other.sweep.set(backup)
                other.synchronizeTransform()
                continue
            }
            contact.islandFlag = true
            contacts.add(contact)
            if (other.islandFlag) continue
            other.islandFlag = true
            if (!other.isStatic()) other.setAwake(true)
            bodies.add(other)
        }
    }

    private fun solveIslandTOI(
        sub: TimeStep,
        toiA: Body,
        toiB: Body,
    ) {
        for (body in bodies) {
            body.cPosition.c.set(body.sweep.c)
            body.cPosition.a = body.sweep.a
            body.cVelocity.v.set(body.linearVelocity)
            body.cVelocity.w = body.angularVelocity
        }
        for (contact in contacts) contact.initConstraint(sub)
        for (i in 0 until sub.positionIterations) {
            var minSeparation = 0.0
            for (contact in contacts) {
                val separation = contact.solvePositionConstraint(toiA, toiB)
                minSeparation = min(minSeparation, separation)
            }
            if (minSeparation >= -1.5 * Settings.LINEAR_SLOP) break
        }
        toiA.sweep.c0.set(toiA.cPosition.c)
        toiA.sweep.a0 = toiA.cPosition.a
        toiB.sweep.c0.set(toiB.cPosition.c)
        toiB.sweep.a0 = toiB.cPosition.a
        for (contact in contacts) contact.initVelocityConstraint(sub)
        repeat(sub.velocityIterations) {
            for (contact in contacts) contact.solveVelocityConstraint(sub)
        }
        integratePositions(sub.dt, syncSweep = true)
    }

    private companion object {
        const val TOI_POSITION_ITERATIONS = 20

        fun plusScale(
            out: Vec2,
            m: Double,
            w: Vec2,
        ) {
            out.x += m * w.x
            out.y += m * w.y
        }

        fun scale(
            out: Vec2,
            m: Double,
            w: Vec2,
        ) {
            out.x = m * w.x
            out.y = m * w.y
        }

        fun lengthSqr(a: Vec2): Double = a.x * a.x + a.y * a.y
    }
}
