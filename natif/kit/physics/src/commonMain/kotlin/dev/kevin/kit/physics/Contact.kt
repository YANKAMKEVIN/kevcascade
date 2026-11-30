package dev.kevin.kit.physics

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

internal class ContactEdge(
    val contact: Contact,
) {
    var prev: ContactEdge? = null
    var next: ContactEdge? = null
    var other: Body? = null
}

internal class VelocityConstraintPoint {
    val rA = Vec2()
    val rB = Vec2()
    var normalImpulse = 0.0
    var tangentImpulse = 0.0
    var normalMass = 0.0
    var tangentMass = 0.0
    var velocityBias = 0.0

    fun recycle() {
        rA.setZero()
        rB.setZero()
        normalImpulse = 0.0
        tangentImpulse = 0.0
        normalMass = 0.0
        tangentMass = 0.0
        velocityBias = 0.0
    }
}

private fun clamp(
    v: Double,
    lo: Double,
    hi: Double,
): Double =
    if (v < lo) {
        lo
    } else if (v > hi) {
        hi
    } else {
        v
    }

/** Contact entre deux fixtures et son solveur (vitesses et positions), comme `Contact` de planck.js. */
@Suppress("TooManyFunctions", "LargeClass")
class Contact internal constructor(
    fA: Fixture,
    fB: Fixture,
    private val evaluateFcn: (Manifold, Transform, Fixture, Transform, Fixture) -> Unit,
) {
    internal val nodeA = ContactEdge(this)
    internal val nodeB = ContactEdge(this)
    val fixtureA: Fixture = fA
    val fixtureB: Fixture = fB
    internal val manifold = Manifold()
    internal var prev: Contact? = null
    internal var next: Contact? = null
    internal var toi = 1.0
    internal var toiCount = 0
    internal var toiFlag = false
    internal var friction = sqrt(fA.friction * fB.friction)
    internal var restitution = if (fA.restitution > fB.restitution) fA.restitution else fB.restitution
    internal var tangentSpeed = 0.0
    internal var enabledFlag = true
    internal var islandFlag = false
    internal var touchingFlag = false
    internal var filterFlag = false

    private val vPoints = arrayOf(VelocityConstraintPoint(), VelocityConstraintPoint())
    private val vNormal = Vec2()
    private val vNormalMass = Mat22()
    private val vK = Mat22()
    private var vPointCount = 0
    private var vTangentSpeed = 0.0
    private var vFriction = 0.0
    private var vRestitution = 0.0
    private var vInvMassA = 0.0
    private var vInvMassB = 0.0
    private var vInvIA = 0.0
    private var vInvIB = 0.0
    private val pLocalPoints = arrayOf(Vec2(), Vec2())
    private val pLocalNormal = Vec2()
    private val pLocalPoint = Vec2()
    private val pLocalCenterA = Vec2()
    private val pLocalCenterB = Vec2()
    private var pType = ManifoldType.UNSET
    private var pRadiusA = 0.0
    private var pRadiusB = 0.0
    private var pPointCount = 0
    private var pInvMassA = 0.0
    private var pInvMassB = 0.0
    private var pInvIA = 0.0
    private var pInvIB = 0.0

    fun isTouching(): Boolean = touchingFlag

    fun isEnabled(): Boolean = enabledFlag

    internal fun setEnabled(flag: Boolean) {
        enabledFlag = flag
    }

    fun getNext(): Contact? = next

    /** Points de contact dans le monde (null si aucun). */
    fun getWorldManifold(wm: WorldManifold? = null): WorldManifold? {
        val bodyA = fixtureA.body ?: return null
        val bodyB = fixtureB.body ?: return null
        return manifold.getWorldManifold(wm, bodyA.getTransform(), fixtureA.shape.radius, bodyB.getTransform(), fixtureB.shape.radius)
    }

    internal fun initConstraint(step: TimeStep) {
        val bodyA = fixtureA.body ?: return
        val bodyB = fixtureB.body ?: return
        val pointCount = manifold.pointCount
        vInvMassA = bodyA.invMass
        vInvMassB = bodyB.invMass
        vInvIA = bodyA.invI
        vInvIB = bodyB.invI
        vFriction = friction
        vRestitution = restitution
        vTangentSpeed = tangentSpeed
        vPointCount = pointCount
        vK.setZero()
        vNormalMass.setZero()
        pInvMassA = bodyA.invMass
        pInvMassB = bodyB.invMass
        pInvIA = bodyA.invI
        pInvIB = bodyB.invI
        pLocalCenterA.set(bodyA.sweep.localCenter)
        pLocalCenterB.set(bodyB.sweep.localCenter)
        pRadiusA = fixtureA.shape.radius
        pRadiusB = fixtureB.shape.radius
        pType = manifold.type
        pLocalNormal.set(manifold.localNormal)
        pLocalPoint.set(manifold.localPoint)
        pPointCount = pointCount
        for (j in 0 until Settings.MAX_MANIFOLD_POINTS) {
            vPoints[j].recycle()
            pLocalPoints[j].setZero()
        }
        for (j in 0 until pointCount) {
            val cp = manifold.points[j]
            val vcp = vPoints[j]
            if (step.warmStarting) {
                vcp.normalImpulse = step.dtRatio * cp.normalImpulse
                vcp.tangentImpulse = step.dtRatio * cp.tangentImpulse
            }
            pLocalPoints[j].set(cp.localPoint)
        }
    }

    internal fun update(listener: World) {
        val bodyA = fixtureA.body ?: return
        val bodyB = fixtureB.body ?: return
        enabledFlag = true
        val touching: Boolean
        val wasTouching = touchingFlag
        val sensor = fixtureA.isSensor || fixtureB.isSensor
        val xfA = bodyA.xf
        val xfB = bodyB.xf
        if (sensor) {
            touching = Distance.testOverlap(fixtureA.shape, fixtureB.shape, xfA, xfB)
            manifold.pointCount = 0
        } else {
            val oldManifold = Manifold()
            oldManifold.set(manifold)
            manifold.type = ManifoldType.UNSET
            manifold.localNormal.setZero()
            manifold.localPoint.setZero()
            manifold.pointCount = 0
            for (p in manifold.points) {
                p.localPoint.setZero()
                p.normalImpulse = 0.0
                p.tangentImpulse = 0.0
                p.id.recycle()
            }
            evaluateFcn(manifold, xfA, fixtureA, xfB, fixtureB)
            touching = manifold.pointCount > 0
            for (i in 0 until manifold.pointCount) {
                val nmp = manifold.points[i]
                nmp.normalImpulse = 0.0
                nmp.tangentImpulse = 0.0
                for (j in 0 until oldManifold.pointCount) {
                    val omp = oldManifold.points[j]
                    if (omp.id.key == nmp.id.key) {
                        nmp.normalImpulse = omp.normalImpulse
                        nmp.tangentImpulse = omp.tangentImpulse
                        break
                    }
                }
            }
            if (touching != wasTouching) {
                bodyA.setAwake(true)
                bodyB.setAwake(true)
            }
        }
        touchingFlag = touching
        if (!wasTouching && touching) listener.beginContact(this)
        if (wasTouching && !touching) listener.endContact(this)
    }

    internal fun solvePositionConstraint(): Double = solvePositionConstraint(null, null)

    @Suppress("LongMethod", "CyclomaticComplexMethod", "ReturnCount")
    internal fun solvePositionConstraint(
        toiA: Body?,
        toiB: Body?,
    ): Double {
        val toi = toiA != null && toiB != null
        var minSeparation = 0.0
        val bodyA = fixtureA.body ?: return minSeparation
        val bodyB = fixtureB.body ?: return minSeparation
        val positionA = bodyA.cPosition
        val positionB = bodyB.cPosition
        var mA = 0.0
        var iA = 0.0
        if (!toi || bodyA === toiA || bodyA === toiB) {
            mA = pInvMassA
            iA = pInvIA
        }
        var mB = 0.0
        var iB = 0.0
        if (!toi || bodyB === toiA || bodyB === toiB) {
            mB = pInvMassB
            iB = pInvIB
        }
        val cA = positionA.c.copy()
        var aA = positionA.a
        val cB = positionB.c.copy()
        var aB = positionB.a
        val xfA = Transform()
        val xfB = Transform()
        val pointA = Vec2()
        val pointB = Vec2()
        val normal = Vec2()
        val point = Vec2()
        val planePoint = Vec2()
        val clipPoint = Vec2()
        val rA = Vec2()
        val rB = Vec2()
        val pp = Vec2()
        for (j in 0 until pPointCount) {
            Transform.fromCenter(xfA, pLocalCenterA, cA, aA)
            Transform.fromCenter(xfB, pLocalCenterB, cB, aB)
            val separation: Double
            when (pType) {
                ManifoldType.CIRCLES -> {
                    Transform.transformInto(pointA, xfA, pLocalPoint)
                    Transform.transformInto(pointB, xfB, pLocalPoints[0])
                    normal.set(pointB.x - pointA.x, pointB.y - pointA.y)
                    val length = sqrt(normal.x * normal.x + normal.y * normal.y)
                    if (length > 0) {
                        val inv = 1 / length
                        normal.x *= inv
                        normal.y *= inv
                    }
                    point.setCombine(0.5, pointA, 0.5, pointB)
                    separation = Vec2.dot(pointB, normal) - Vec2.dot(pointA, normal) - pRadiusA - pRadiusB
                }
                ManifoldType.FACE_A -> {
                    Transform.rotInto(normal, xfA.q, pLocalNormal)
                    Transform.transformInto(planePoint, xfA, pLocalPoint)
                    Transform.transformInto(clipPoint, xfB, pLocalPoints[j])
                    separation = Vec2.dot(clipPoint, normal) - Vec2.dot(planePoint, normal) - pRadiusA - pRadiusB
                    point.set(clipPoint)
                }
                ManifoldType.FACE_B -> {
                    Transform.rotInto(normal, xfB.q, pLocalNormal)
                    Transform.transformInto(planePoint, xfB, pLocalPoint)
                    Transform.transformInto(clipPoint, xfA, pLocalPoints[j])
                    separation = Vec2.dot(clipPoint, normal) - Vec2.dot(planePoint, normal) - pRadiusA - pRadiusB
                    point.set(clipPoint)
                    normal.neg()
                }
                ManifoldType.UNSET -> return minSeparation
            }
            rA.set(point.x - cA.x, point.y - cA.y)
            rB.set(point.x - cB.x, point.y - cB.y)
            minSeparation = min(minSeparation, separation)
            val baumgarte = if (toi) Settings.TOI_BAUMGARTE else Settings.BAUMGARTE
            val c = clamp(baumgarte * (separation + Settings.LINEAR_SLOP), -Settings.MAX_LINEAR_CORRECTION, 0.0)
            val rnA = Vec2.cross(rA, normal)
            val rnB = Vec2.cross(rB, normal)
            val k = mA + mB + iA * rnA * rnA + iB * rnB * rnB
            val impulse = if (k > 0.0) -c / k else 0.0
            pp.setMul(impulse, normal)
            cA.x -= mA * pp.x
            cA.y -= mA * pp.y
            aA -= iA * Vec2.cross(rA, pp)
            cB.x += mB * pp.x
            cB.y += mB * pp.y
            aB += iB * Vec2.cross(rB, pp)
        }
        positionA.c.set(cA)
        positionA.a = aA
        positionB.c.set(cB)
        positionB.a = aB
        return minSeparation
    }

    @Suppress("LongMethod")
    internal fun initVelocityConstraint(step: TimeStep) {
        val bodyA = fixtureA.body ?: return
        val bodyB = fixtureB.body ?: return
        val velocityA = bodyA.cVelocity
        val velocityB = bodyB.cVelocity
        val positionA = bodyA.cPosition
        val positionB = bodyB.cPosition
        val mA = vInvMassA
        val mB = vInvMassB
        val iA = vInvIA
        val iB = vInvIB
        val cA = positionA.c.copy()
        val aA = positionA.a
        val vA = velocityA.v.copy()
        val wA = velocityA.w
        val cB = positionB.c.copy()
        val aB = positionB.a
        val vB = velocityB.v.copy()
        val wB = velocityB.w
        val xfA = Transform.fromCenter(Transform(), pLocalCenterA, cA, aA)
        val xfB = Transform.fromCenter(Transform(), pLocalCenterB, cB, aB)
        val worldManifold = WorldManifold()
        manifold.getWorldManifold(worldManifold, xfA, pRadiusA, xfB, pRadiusB)
        vNormal.set(worldManifold.normal)
        val tangent = Vec2()
        val temp = Vec2()
        for (j in 0 until vPointCount) {
            val vcp = vPoints[j]
            val wmp = worldManifold.points[j]
            vcp.rA.set(wmp.x - cA.x, wmp.y - cA.y)
            vcp.rB.set(wmp.x - cB.x, wmp.y - cB.y)
            val rnA = Vec2.cross(vcp.rA, vNormal)
            val rnB = Vec2.cross(vcp.rB, vNormal)
            val kNormal = mA + mB + iA * rnA * rnA + iB * rnB * rnB
            vcp.normalMass = if (kNormal > 0.0) 1.0 / kNormal else 0.0
            tangent.set(1.0 * vNormal.y, -1.0 * vNormal.x)
            val rtA = Vec2.cross(vcp.rA, tangent)
            val rtB = Vec2.cross(vcp.rB, tangent)
            val kTangent = mA + mB + iA * rtA * rtA + iB * rtB * rtB
            vcp.tangentMass = if (kTangent > 0.0) 1.0 / kTangent else 0.0
            vcp.velocityBias = 0.0
            var vRel = 0.0
            vRel += Vec2.dot(vNormal, vB)
            vRel += Vec2.dot(vNormal, crossNum(temp, wB, vcp.rB))
            vRel -= Vec2.dot(vNormal, vA)
            vRel -= Vec2.dot(vNormal, crossNum(temp, wA, vcp.rA))
            if (vRel < -Settings.VELOCITY_THRESHOLD) vcp.velocityBias = -vRestitution * vRel
        }
        if (vPointCount == 2 && step.blockSolve) {
            val vcp1 = vPoints[0]
            val vcp2 = vPoints[1]
            val rn1A = Vec2.cross(vcp1.rA, vNormal)
            val rn1B = Vec2.cross(vcp1.rB, vNormal)
            val rn2A = Vec2.cross(vcp2.rA, vNormal)
            val rn2B = Vec2.cross(vcp2.rB, vNormal)
            val k11 = mA + mB + iA * rn1A * rn1A + iB * rn1B * rn1B
            val k22 = mA + mB + iA * rn2A * rn2A + iB * rn2B * rn2B
            val k12 = mA + mB + iA * rn1A * rn2A + iB * rn1B * rn2B
            val kMaxConditionNumber = 1000.0
            if (k11 * k11 < kMaxConditionNumber * (k11 * k22 - k12 * k12)) {
                vK.ex.set(k11, k12)
                vK.ey.set(k12, k22)
                val a = vK.ex.x
                val b = vK.ey.x
                val c = vK.ex.y
                val d = vK.ey.y
                var det = a * d - b * c
                if (det != 0.0) det = 1.0 / det
                vNormalMass.ex.x = det * d
                vNormalMass.ey.x = -det * b
                vNormalMass.ex.y = -det * c
                vNormalMass.ey.y = det * a
            } else {
                vPointCount = 1
            }
        }
        positionA.c.set(cA)
        positionA.a = aA
        velocityA.v.set(vA)
        velocityA.w = wA
        positionB.c.set(cB)
        positionB.a = aB
        velocityB.v.set(vB)
        velocityB.w = wB
    }

    internal fun warmStartConstraint() {
        val bodyA = fixtureA.body ?: return
        val bodyB = fixtureB.body ?: return
        val velocityA = bodyA.cVelocity
        val velocityB = bodyB.cVelocity
        val mA = vInvMassA
        val iA = vInvIA
        val mB = vInvMassB
        val iB = vInvIB
        val vA = velocityA.v.copy()
        var wA = velocityA.w
        val vB = velocityB.v.copy()
        var wB = velocityB.w
        val normal = vNormal.copy()
        val tangent = Vec2(1.0 * normal.y, -1.0 * normal.x)
        val p = Vec2()
        for (j in 0 until vPointCount) {
            val vcp = vPoints[j]
            p.setCombine(vcp.normalImpulse, normal, vcp.tangentImpulse, tangent)
            wA -= iA * Vec2.cross(vcp.rA, p)
            vA.x -= mA * p.x
            vA.y -= mA * p.y
            wB += iB * Vec2.cross(vcp.rB, p)
            vB.x += mB * p.x
            vB.y += mB * p.y
        }
        velocityA.v.set(vA)
        velocityA.w = wA
        velocityB.v.set(vB)
        velocityB.w = wB
    }

    internal fun storeConstraintImpulses() {
        for (j in 0 until vPointCount) {
            manifold.points[j].normalImpulse = vPoints[j].normalImpulse
            manifold.points[j].tangentImpulse = vPoints[j].tangentImpulse
        }
    }

    /** dv = vB + wB × rB − vA − wA × rA, dans l'ordre exact de planck.js. */
    private fun relativeVelocity(
        out: Vec2,
        vA: Vec2,
        wA: Double,
        rA: Vec2,
        vB: Vec2,
        wB: Double,
        rB: Vec2,
    ): Vec2 {
        out.setZero()
        out.x += vB.x
        out.y += vB.y
        out.x += -wB * rB.y
        out.y += wB * rB.x
        out.x -= vA.x
        out.y -= vA.y
        out.x -= -wA * rA.y
        out.y -= wA * rA.x
        return out
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod", "NestedBlockDepth")
    internal fun solveVelocityConstraint(step: TimeStep) {
        val bodyA = fixtureA.body ?: return
        val bodyB = fixtureB.body ?: return
        val velocityA = bodyA.cVelocity
        val velocityB = bodyB.cVelocity
        val mA = vInvMassA
        val iA = vInvIA
        val mB = vInvMassB
        val iB = vInvIB
        val vA = velocityA.v.copy()
        var wA = velocityA.w
        val vB = velocityB.v.copy()
        var wB = velocityB.w
        val normal = vNormal.copy()
        val tangent = Vec2(1.0 * normal.y, -1.0 * normal.x)
        val friction = vFriction
        val dv = Vec2()
        val p = Vec2()
        for (j in 0 until vPointCount) {
            val vcp = vPoints[j]
            relativeVelocity(dv, vA, wA, vcp.rA, vB, wB, vcp.rB)
            val vt = Vec2.dot(dv, tangent) - vTangentSpeed
            var lambda = vcp.tangentMass * -vt
            val maxFriction = friction * vcp.normalImpulse
            val newImpulse = clamp(vcp.tangentImpulse + lambda, -maxFriction, maxFriction)
            lambda = newImpulse - vcp.tangentImpulse
            vcp.tangentImpulse = newImpulse
            p.setMul(lambda, tangent)
            vA.x -= mA * p.x
            vA.y -= mA * p.y
            wA -= iA * Vec2.cross(vcp.rA, p)
            vB.x += mB * p.x
            vB.y += mB * p.y
            wB += iB * Vec2.cross(vcp.rB, p)
        }
        if (vPointCount == 1 || !step.blockSolve) {
            for (i in 0 until vPointCount) {
                val vcp = vPoints[i]
                relativeVelocity(dv, vA, wA, vcp.rA, vB, wB, vcp.rB)
                val vn = Vec2.dot(dv, normal)
                var lambda = -vcp.normalMass * (vn - vcp.velocityBias)
                val newImpulse = max(vcp.normalImpulse + lambda, 0.0)
                lambda = newImpulse - vcp.normalImpulse
                vcp.normalImpulse = newImpulse
                p.setMul(lambda, normal)
                vA.x -= mA * p.x
                vA.y -= mA * p.y
                wA -= iA * Vec2.cross(vcp.rA, p)
                vB.x += mB * p.x
                vB.y += mB * p.y
                wB += iB * Vec2.cross(vcp.rB, p)
            }
        } else {
            val vcp1 = vPoints[0]
            val vcp2 = vPoints[1]
            val a = Vec2(vcp1.normalImpulse, vcp2.normalImpulse)
            val dv1 = relativeVelocity(Vec2(), vA, wA, vcp1.rA, vB, wB, vcp1.rB)
            val dv2 = relativeVelocity(Vec2(), vA, wA, vcp2.rA, vB, wB, vcp2.rB)
            val vn1 = Vec2.dot(dv1, normal)
            val vn2 = Vec2.dot(dv2, normal)
            val b = Vec2(vn1 - vcp1.velocityBias, vn2 - vcp2.velocityBias)
            b.x -= vK.ex.x * a.x + vK.ey.x * a.y
            b.y -= vK.ex.y * a.x + vK.ey.y * a.y
            val x = Vec2()
            var solved = false
            // Cas 1 : les deux points actifs.
            x.x = -(vNormalMass.ex.x * b.x + vNormalMass.ey.x * b.y)
            x.y = -(vNormalMass.ex.y * b.x + vNormalMass.ey.y * b.y)
            if (x.x >= 0.0 && x.y >= 0.0) {
                solved = true
            } else {
                // Cas 2 : seul le premier point.
                x.x = -vcp1.normalMass * b.x
                x.y = 0.0
                val vn2b = vK.ex.y * x.x + b.y
                if (x.x >= 0.0 && vn2b >= 0.0) {
                    solved = true
                } else {
                    // Cas 3 : seul le second point.
                    x.x = 0.0
                    x.y = -vcp2.normalMass * b.y
                    val vn1b = vK.ey.x * x.y + b.x
                    if (x.y >= 0.0 && vn1b >= 0.0) {
                        solved = true
                    } else {
                        // Cas 4 : aucun point.
                        x.x = 0.0
                        x.y = 0.0
                        if (b.x >= 0.0 && b.y >= 0.0) solved = true
                    }
                }
            }
            if (solved) {
                val dx = x.x - a.x
                val dy = x.y - a.y
                val p1 = Vec2(dx * normal.x, dx * normal.y)
                val p2 = Vec2(dy * normal.x, dy * normal.y)
                val nvAx = -mA * p1.x + -mA * p2.x + 1 * vA.x
                val nvAy = -mA * p1.y + -mA * p2.y + 1 * vA.y
                vA.set(nvAx, nvAy)
                wA -= iA * (Vec2.cross(vcp1.rA, p1) + Vec2.cross(vcp2.rA, p2))
                val nvBx = mB * p1.x + mB * p2.x + 1 * vB.x
                val nvBy = mB * p1.y + mB * p2.y + 1 * vB.y
                vB.set(nvBx, nvBy)
                wB += iB * (Vec2.cross(vcp1.rB, p1) + Vec2.cross(vcp2.rB, p2))
                vcp1.normalImpulse = x.x
                vcp2.normalImpulse = x.y
            }
        }
        velocityA.v.set(vA)
        velocityA.w = wA
        velocityB.v.set(vB)
        velocityB.w = wB
    }

    private fun crossNum(
        out: Vec2,
        w: Double,
        v: Vec2,
    ): Vec2 {
        val x = -w * v.y
        val y = w * v.x
        out.x = x
        out.y = y
        return out
    }

    internal companion object {
        /** `Contact.create` : choisit la fonction de collision (et l'ordre A/B) selon les formes. */
        fun create(
            fixtureA: Fixture,
            fixtureB: Fixture,
        ): Contact? {
            val sa = fixtureA.shape
            val sb = fixtureB.shape
            val contact =
                when {
                    sa is CircleShape && sb is CircleShape ->
                        Contact(fixtureA, fixtureB) { m, xa, fa, xb, fb ->
                            Collide.circles(m, fa.shape as CircleShape, xa, fb.shape as CircleShape, xb)
                        }
                    sa is PolygonShape && sb is CircleShape ->
                        Contact(fixtureA, fixtureB, ::polygonCircle)
                    sa is CircleShape && sb is PolygonShape ->
                        Contact(fixtureB, fixtureA, ::polygonCircle)
                    sa is PolygonShape && sb is PolygonShape ->
                        Contact(fixtureA, fixtureB) { m, xa, fa, xb, fb ->
                            Collide.polygons(m, fa.shape as PolygonShape, xa, fb.shape as PolygonShape, xb)
                        }
                    else -> return null
                }
            val bodyA = contact.fixtureA.body!!
            val bodyB = contact.fixtureB.body!!
            contact.nodeA.other = bodyB
            contact.nodeA.prev = null
            contact.nodeA.next = bodyA.contactList
            bodyA.contactList?.prev = contact.nodeA
            bodyA.contactList = contact.nodeA
            contact.nodeB.other = bodyA
            contact.nodeB.prev = null
            contact.nodeB.next = bodyB.contactList
            bodyB.contactList?.prev = contact.nodeB
            bodyB.contactList = contact.nodeB
            if (!contact.fixtureA.isSensor && !contact.fixtureB.isSensor) {
                bodyA.setAwake(true)
                bodyB.setAwake(true)
            }
            return contact
        }

        private fun polygonCircle(
            m: Manifold,
            xa: Transform,
            fa: Fixture,
            xb: Transform,
            fb: Fixture,
        ) = Collide.polygonCircle(m, fa.shape as PolygonShape, xa, fb.shape as CircleShape, xb)

        fun destroy(
            contact: Contact,
            listener: World,
        ) {
            val bodyA = contact.fixtureA.body ?: return
            val bodyB = contact.fixtureB.body ?: return
            if (contact.isTouching()) listener.endContact(contact)
            val nA = contact.nodeA
            nA.prev?.next = nA.next
            nA.next?.prev = nA.prev
            if (nA === bodyA.contactList) bodyA.contactList = nA.next
            val nB = contact.nodeB
            nB.prev?.next = nB.next
            nB.next?.prev = nB.prev
            if (nB === bodyB.contactList) bodyB.contactList = nB.next
            if (contact.manifold.pointCount > 0 && !contact.fixtureA.isSensor && !contact.fixtureB.isSensor) {
                bodyA.setAwake(true)
                bodyB.setAwake(true)
            }
        }
    }
}
