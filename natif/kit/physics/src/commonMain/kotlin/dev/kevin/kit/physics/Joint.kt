package dev.kevin.kit.physics

/** Arête du graphe des joints d'un corps, comme `JointEdge` de planck.js. */
internal class JointEdge(
    val joint: Joint,
) {
    var other: Body? = null
    var prev: JointEdge? = null
    var next: JointEdge? = null
}

/** Joint entre deux corps. Seul le pivot libre ([RevoluteJoint]) est utilisé par le jeu. */
abstract class Joint internal constructor(
    val bodyA: Body,
    val bodyB: Body,
    val collideConnected: Boolean,
) {
    internal val edgeA = JointEdge(this)
    internal val edgeB = JointEdge(this)
    internal var islandFlag = false
    internal var prev: Joint? = null
    internal var next: Joint? = null

    fun getNext(): Joint? = next

    internal abstract fun initVelocityConstraints(step: TimeStep)

    internal abstract fun solveVelocityConstraints(step: TimeStep)

    internal abstract fun solvePositionConstraints(step: TimeStep): Boolean
}

/** Vecteur 3D minimal pour l'impulsion cumulée du pivot (`Vec3` de planck.js). */
internal class Vec3(
    var x: Double = 0.0,
    var y: Double = 0.0,
    var z: Double = 0.0,
) {
    fun setZero() {
        x = 0.0
        y = 0.0
        z = 0.0
    }

    fun mul(m: Double) {
        x *= m
        y *= m
        z *= m
    }
}

/**
 * Pivot sans limite ni moteur, comme `RevoluteJoint` de planck.js avec `enableLimit` et `enableMotor` à faux.
 * Les champs du moteur et de la limite (toujours nuls) sont gardés pour reproduire les mêmes opérations,
 * y compris sur les zéros signés.
 */
class RevoluteJoint(
    bodyA: Body,
    bodyB: Body,
    anchor: Vec2,
    collideConnected: Boolean = false,
) : Joint(bodyA, bodyB, collideConnected) {
    private val localAnchorA = bodyA.getLocalPoint(anchor)
    private val localAnchorB = bodyB.getLocalPoint(anchor)
    private val referenceAngle = bodyB.getAngle() - bodyA.getAngle()
    private val impulse = Vec3()
    private var motorImpulse = 0.0
    private var rA = Vec2()
    private var rB = Vec2()
    private var localCenterA = Vec2()
    private var localCenterB = Vec2()
    private var invMassA = 0.0
    private var invMassB = 0.0
    private var invIA = 0.0
    private var invIB = 0.0
    private val mass = Mat22()
    private var motorMass = 0.0

    fun getReferenceAngle(): Double = referenceAngle

    fun getJointAngle(): Double = bodyB.sweep.a - bodyA.sweep.a - referenceAngle

    override fun initVelocityConstraints(step: TimeStep) {
        localCenterA = bodyA.sweep.localCenter
        localCenterB = bodyB.sweep.localCenter
        invMassA = bodyA.invMass
        invMassB = bodyB.invMass
        invIA = bodyA.invI
        invIB = bodyB.invI
        val aA = bodyA.cPosition.a
        val vA = bodyA.cVelocity.v
        var wA = bodyA.cVelocity.w
        val aB = bodyB.cPosition.a
        val vB = bodyB.cVelocity.v
        var wB = bodyB.cVelocity.w
        val qA = Rot.ofAngle(aA)
        val qB = Rot.ofAngle(aB)
        rA = Rot.mulVec2(qA, Vec2.sub(localAnchorA, localCenterA))
        rB = Rot.mulVec2(qB, Vec2.sub(localAnchorB, localCenterB))
        val mA = invMassA
        val mB = invMassB
        val iA = invIA
        val iB = invIB
        mass.ex.x = mA + mB + rA.y * rA.y * iA + rB.y * rB.y * iB
        mass.ey.x = -rA.y * rA.x * iA - rB.y * rB.x * iB
        mass.ex.y = mass.ey.x
        mass.ey.y = mA + mB + rA.x * rA.x * iA + rB.x * rB.x * iB
        motorMass = iA + iB
        if (motorMass > 0.0) motorMass = 1.0 / motorMass
        motorImpulse = 0.0
        if (step.warmStarting) {
            impulse.mul(step.dtRatio)
            motorImpulse *= step.dtRatio
            val p = Vec2(impulse.x, impulse.y)
            vA.subMul(mA, p)
            wA -= iA * (Vec2.cross(rA, p) + motorImpulse + impulse.z)
            vB.addMul(mB, p)
            wB += iB * (Vec2.cross(rB, p) + motorImpulse + impulse.z)
        } else {
            impulse.setZero()
            motorImpulse = 0.0
        }
        bodyA.cVelocity.w = wA
        bodyB.cVelocity.w = wB
    }

    override fun solveVelocityConstraints(step: TimeStep) {
        val vA = bodyA.cVelocity.v
        var wA = bodyA.cVelocity.w
        val vB = bodyB.cVelocity.v
        var wB = bodyB.cVelocity.w
        val mA = invMassA
        val mB = invMassB
        val iA = invIA
        val iB = invIB
        val cdot = Vec2.zero()
        cdot.addCombine(1.0, vB, 1.0, Vec2.crossNumVec2(wB, rB))
        cdot.subCombine(1.0, vA, 1.0, Vec2.crossNumVec2(wA, rA))
        val imp = solve22(Vec2.neg(cdot))
        impulse.x += imp.x
        impulse.y += imp.y
        vA.subMul(mA, imp)
        wA -= iA * Vec2.cross(rA, imp)
        vB.addMul(mB, imp)
        wB += iB * Vec2.cross(rB, imp)
        bodyA.cVelocity.w = wA
        bodyB.cVelocity.w = wB
    }

    /** `Mat33.solve22` de planck.js sur la partie 2×2 de la matrice de masse. */
    private fun solve22(v: Vec2): Vec2 {
        val a11 = mass.ex.x
        val a12 = mass.ey.x
        val a21 = mass.ex.y
        val a22 = mass.ey.y
        var det = a11 * a22 - a12 * a21
        if (det != 0.0) det = 1.0 / det
        val r = Vec2.zero()
        r.x = det * (a22 * v.x - a12 * v.y)
        r.y = det * (a11 * v.y - a21 * v.x)
        return r
    }

    override fun solvePositionConstraints(step: TimeStep): Boolean {
        val cA = bodyA.cPosition.c
        var aA = bodyA.cPosition.a
        val cB = bodyB.cPosition.c
        var aB = bodyB.cPosition.a
        val qA = Rot.ofAngle(aA)
        val qB = Rot.ofAngle(aB)
        val angularError = 0.0
        qA.setAngle(aA)
        qB.setAngle(aB)
        val rA = Rot.mulVec2(qA, Vec2.sub(localAnchorA, localCenterA))
        val rB = Rot.mulVec2(qB, Vec2.sub(localAnchorB, localCenterB))
        val c = Vec2.zero()
        c.addCombine(1.0, cB, 1.0, rB)
        c.subCombine(1.0, cA, 1.0, rA)
        val positionError = c.length()
        val mA = invMassA
        val mB = invMassB
        val iA = invIA
        val iB = invIB
        val k = Mat22()
        k.ex.x = mA + mB + iA * rA.y * rA.y + iB * rB.y * rB.y
        k.ex.y = -iA * rA.x * rA.y - iB * rB.x * rB.y
        k.ey.x = k.ex.y
        k.ey.y = mA + mB + iA * rA.x * rA.x + iB * rB.x * rB.x
        val imp = Vec2.neg(k.solve(c))
        cA.subMul(mA, imp)
        aA -= iA * Vec2.cross(rA, imp)
        cB.addMul(mB, imp)
        aB += iB * Vec2.cross(rB, imp)
        bodyA.cPosition.a = aA
        bodyB.cPosition.a = aB
        return positionError <= Settings.LINEAR_SLOP && angularError <= Settings.ANGULAR_SLOP
    }
}
