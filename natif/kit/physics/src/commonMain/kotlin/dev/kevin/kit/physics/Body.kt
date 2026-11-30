package dev.kevin.kit.physics

enum class BodyType { STATIC, KINEMATIC, DYNAMIC }

/** Réglages d'un corps ; mêmes valeurs par défaut que planck.js. */
data class BodyDef(
    val type: BodyType = BodyType.STATIC,
    val position: Vec2 = Vec2.zero(),
    val angle: Double = 0.0,
    val linearDamping: Double = 0.0,
    val angularDamping: Double = 0.0,
    val bullet: Boolean = false,
    val gravityScale: Double = 1.0,
    val allowSleep: Boolean = true,
)

internal class Position {
    val c = Vec2.zero()
    var a = 0.0
}

internal class Velocity {
    val v = Vec2.zero()
    var w = 0.0
}

/** Corps rigide, comme `Body` de planck.js (même ordre d'opérations). */
@Suppress("TooManyFunctions")
class Body internal constructor(
    internal val world: World,
    def: BodyDef,
) {
    internal var awakeFlag = true
    internal var autoSleepFlag = def.allowSleep
    internal var bulletFlag = def.bullet
    internal var islandFlag = false
    var type: BodyType = def.type
        private set
    internal var mass = if (def.type == BodyType.DYNAMIC) 1.0 else 0.0
    internal var invMass = if (def.type == BodyType.DYNAMIC) 1.0 else 0.0
    internal var inertia = 0.0
    internal var invI = 0.0
    internal val xf = Transform()
    internal val sweep = Sweep()
    internal val cVelocity = Velocity()
    internal val cPosition = Position()
    internal val force = Vec2.zero()
    internal var torque = 0.0
    internal val linearVelocity = Vec2.zero()
    internal var angularVelocity = 0.0
    internal val linearDamping = def.linearDamping
    internal val angularDamping = def.angularDamping
    internal val gravityScale = def.gravityScale
    internal var sleepTime = 0.0
    internal var jointList: JointEdge? = null
    internal var contactList: ContactEdge? = null
    internal var fixtureList: Fixture? = null
    internal var prev: Body? = null
    internal var next: Body? = null
    internal var destroyed = false

    /** Donnée libre du jeu (l'acteur que ce corps représente). */
    var userData: Any? = null

    init {
        xf.p.set(def.position)
        xf.q.setAngle(def.angle)
        sweep.setTransform(xf)
    }

    fun getNext(): Body? = next

    fun isStatic(): Boolean = type == BodyType.STATIC

    fun isDynamic(): Boolean = type == BodyType.DYNAMIC

    fun isKinematic(): Boolean = type == BodyType.KINEMATIC

    fun isBullet(): Boolean = bulletFlag

    fun isAwake(): Boolean = awakeFlag

    fun getTransform(): Transform = xf

    fun getPosition(): Vec2 = xf.p

    fun getAngle(): Double = sweep.a

    fun getWorldCenter(): Vec2 = sweep.c

    fun getLinearVelocity(): Vec2 = linearVelocity

    fun getAngularVelocity(): Double = angularVelocity

    fun getMass(): Double = mass

    fun getFixtureList(): Fixture? = fixtureList

    fun setType(newType: BodyType) {
        if (world.isLocked()) return
        if (type == newType) return
        type = newType
        resetMassData()
        if (type == BodyType.STATIC) {
            linearVelocity.setZero()
            angularVelocity = 0.0
            sweep.forward()
            synchronizeFixtures()
        }
        setAwake(true)
        force.setZero()
        torque = 0.0
        var ce = contactList
        while (ce != null) {
            val ce0 = ce
            ce = ce.next
            world.destroyContact(ce0.contact)
        }
        contactList = null
        var f = fixtureList
        while (f != null) {
            if (f.proxyCount > 0) world.broadPhase.touchProxy(f.proxy.proxyId)
            f = f.next
        }
    }

    fun setAwake(flag: Boolean) {
        if (flag) {
            awakeFlag = true
            sleepTime = 0.0
        } else {
            awakeFlag = false
            sleepTime = 0.0
            linearVelocity.setZero()
            angularVelocity = 0.0
            force.setZero()
            torque = 0.0
        }
    }

    internal fun synchronizeTransform() {
        sweep.getTransform(xf, 1.0)
    }

    internal fun synchronizeFixtures() {
        val xf0 = Transform()
        sweep.getTransform(xf0, 0.0)
        var f = fixtureList
        while (f != null) {
            f.synchronize(world.broadPhase, xf0, xf)
            f = f.next
        }
    }

    internal fun advance(alpha: Double) {
        sweep.advance(alpha)
        sweep.c.set(sweep.c0)
        sweep.a = sweep.a0
        sweep.getTransform(xf, 1.0)
    }

    fun setLinearVelocity(v: Vec2) {
        if (type == BodyType.STATIC) return
        if (Vec2.dot(v, v) > 0.0) setAwake(true)
        linearVelocity.set(v)
    }

    @Suppress("ReturnCount")
    internal fun resetMassData() {
        mass = 0.0
        invMass = 0.0
        inertia = 0.0
        invI = 0.0
        sweep.localCenter.setZero()
        if (isStatic() || isKinematic()) {
            sweep.c0.set(xf.p)
            sweep.c.set(xf.p)
            sweep.a0 = sweep.a
            return
        }
        val localCenter = Vec2.zero()
        var f = fixtureList
        while (f != null) {
            if (f.density != 0.0) {
                val massData = MassData()
                f.shape.computeMass(massData, f.density)
                mass += massData.mass
                localCenter.x += massData.mass * massData.center.x
                localCenter.y += massData.mass * massData.center.y
                inertia += massData.inertia
            }
            f = f.next
        }
        if (mass > 0.0) {
            invMass = 1.0 / mass
            localCenter.setMul(invMass, localCenter)
        } else {
            mass = 1.0
            invMass = 1.0
        }
        if (inertia > 0.0) {
            inertia -= mass * Vec2.dot(localCenter, localCenter)
            invI = 1.0 / inertia
        } else {
            inertia = 0.0
            invI = 0.0
        }
        val oldCenter = sweep.c.copy()
        sweep.setLocalCenter(localCenter, xf)
        val shiftX = sweep.c.x - oldCenter.x
        val shiftY = sweep.c.y - oldCenter.y
        val tx = -angularVelocity * shiftY
        val ty = angularVelocity * shiftX
        linearVelocity.x += tx
        linearVelocity.y += ty
    }

    fun applyForceToCenter(
        f: Vec2,
        wake: Boolean = true,
    ) {
        if (type != BodyType.DYNAMIC) return
        if (wake && !awakeFlag) setAwake(true)
        if (awakeFlag) force.add(f)
    }

    fun applyLinearImpulse(
        impulse: Vec2,
        point: Vec2,
        wake: Boolean = true,
    ) {
        if (type != BodyType.DYNAMIC) return
        if (wake && !awakeFlag) setAwake(true)
        if (awakeFlag) {
            linearVelocity.addMul(invMass, impulse)
            angularVelocity += invI * Vec2.cross(Vec2.sub(point, sweep.c), impulse)
        }
    }

    internal fun shouldCollide(that: Body): Boolean {
        if (type != BodyType.DYNAMIC && that.type != BodyType.DYNAMIC) return false
        var jn = jointList
        while (jn != null) {
            if (jn.other === that && !jn.joint.collideConnected) return false
            jn = jn.next
        }
        return true
    }

    fun createFixture(
        shape: Shape,
        def: FixtureDef = FixtureDef(),
    ): Fixture {
        check(!world.isLocked()) { "Monde verrouillé" }
        val fixture = Fixture(this, shape, def)
        fixture.createProxies(world.broadPhase, xf)
        fixture.next = fixtureList
        fixtureList = fixture
        if (fixture.density > 0.0) resetMassData()
        world.newFixture = true
        return fixture
    }

    fun getWorldPoint(localPoint: Vec2): Vec2 = Transform.mulVec2(xf, localPoint)

    fun getLocalPoint(worldPoint: Vec2): Vec2 = Transform.mulTVec2(xf, worldPoint)
}
