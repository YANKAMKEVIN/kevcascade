package dev.kevin.kit.physics

/** Réglages d'une fixture ; mêmes valeurs par défaut que planck.js. */
data class FixtureDef(
    val friction: Double = 0.2,
    val restitution: Double = 0.0,
    val density: Double = 0.0,
    val isSensor: Boolean = false,
)

internal class FixtureProxy(
    val fixture: Fixture,
) {
    val aabb = AABB()
    var proxyId = -1
}

/** Une forme attachée à un corps, avec ses matériaux, comme `Fixture` de planck.js. */
class Fixture internal constructor(
    body: Body,
    val shape: Shape,
    def: FixtureDef,
) {
    var body: Body? = body
        internal set
    val friction = def.friction
    val restitution = def.restitution
    val density = def.density
    val isSensor = def.isSensor
    internal var next: Fixture? = null
    internal val proxy = FixtureProxy(this)
    internal var proxyCount = 0

    internal fun createProxies(
        broadPhase: BroadPhase<FixtureProxy>,
        xf: Transform,
    ) {
        proxyCount = 1
        shape.computeAABB(proxy.aabb, xf)
        proxy.proxyId = broadPhase.createProxy(proxy.aabb, proxy)
    }

    internal fun destroyProxies(broadPhase: BroadPhase<FixtureProxy>) {
        if (proxyCount > 0) {
            broadPhase.destroyProxy(proxy.proxyId)
            proxy.proxyId = -1
        }
        proxyCount = 0
    }

    internal fun synchronize(
        broadPhase: BroadPhase<FixtureProxy>,
        xf1: Transform,
        xf2: Transform,
    ) {
        if (proxyCount == 0) return
        val aabb1 = AABB()
        val aabb2 = AABB()
        shape.computeAABB(aabb1, xf1)
        shape.computeAABB(aabb2, xf2)
        proxy.aabb.combine(aabb1, aabb2)
        val displacement = Vec2(xf2.p.x - xf1.p.x, xf2.p.y - xf1.p.y)
        broadPhase.moveProxy(proxy.proxyId, proxy.aabb, displacement)
    }

    /** Filtrage par défaut de planck.js (catégorie 1, masque 0xffff, groupe 0) : tout entre en collision. */
    @Suppress("UnusedParameter", "FunctionOnlyReturningConstant")
    internal fun shouldCollide(that: Fixture): Boolean = true
}
