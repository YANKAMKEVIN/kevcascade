package dev.kevin.kit.physics

import kotlin.math.max
import kotlin.math.min

/** Masse, centre de masse local et inertie autour de l'origine du corps. */
class MassData {
    var mass = 0.0
    val center = Vec2.zero()
    var inertia = 0.0
}

/** Forme de collision (cercle ou polygone convexe), comme `Shape` de planck.js. */
sealed class Shape {
    abstract val radius: Double

    abstract fun computeAABB(
        aabb: AABB,
        xf: Transform,
    )

    abstract fun computeMass(
        massData: MassData,
        density: Double,
    )

    abstract fun testPoint(
        xf: Transform,
        p: Vec2,
    ): Boolean

    internal abstract fun computeDistanceProxy(proxy: DistanceProxy)
}

/** Disque de rayon `radius` centré en `center` (repère du corps). */
class CircleShape(
    override val radius: Double,
    val center: Vec2 = Vec2.zero(),
) : Shape() {
    override fun computeAABB(
        aabb: AABB,
        xf: Transform,
    ) {
        val p = Transform.transformInto(Vec2(), xf, center)
        aabb.lowerBound.set(p.x - radius, p.y - radius)
        aabb.upperBound.set(p.x + radius, p.y + radius)
    }

    override fun computeMass(
        massData: MassData,
        density: Double,
    ) {
        massData.mass = density * kotlin.math.PI * radius * radius
        massData.center.set(center)
        massData.inertia = massData.mass * (0.5 * radius * radius + (center.x * center.x + center.y * center.y))
    }

    override fun testPoint(
        xf: Transform,
        p: Vec2,
    ): Boolean {
        val c = Transform.transformInto(Vec2(), xf, center)
        return Vec2.distanceSquared(p, c) <= radius * radius
    }

    override fun computeDistanceProxy(proxy: DistanceProxy) {
        proxy.vertices = arrayOf(center)
        proxy.count = 1
        proxy.radius = radius
    }
}

/**
 * Rectangle (polygone convexe à 4 sommets) de demi-côtés hx × hy, éventuellement décalé et tourné,
 * construit comme `Box` de planck.js.
 */
class PolygonShape private constructor(
    val vertices: Array<Vec2>,
    val normals: Array<Vec2>,
    val centroid: Vec2,
) : Shape() {
    override val radius: Double = Settings.POLYGON_RADIUS
    val count: Int get() = vertices.size

    override fun computeAABB(
        aabb: AABB,
        xf: Transform,
    ) {
        var minX = Double.POSITIVE_INFINITY
        var minY = Double.POSITIVE_INFINITY
        var maxX = Double.NEGATIVE_INFINITY
        var maxY = Double.NEGATIVE_INFINITY
        val v = Vec2()
        for (i in 0 until count) {
            Transform.transformInto(v, xf, vertices[i])
            minX = min(minX, v.x)
            maxX = max(maxX, v.x)
            minY = min(minY, v.y)
            maxY = max(maxY, v.y)
        }
        aabb.lowerBound.set(minX - radius, minY - radius)
        aabb.upperBound.set(maxX + radius, maxY + radius)
    }

    override fun computeMass(
        massData: MassData,
        density: Double,
    ) {
        val c = Vec2.zero()
        var area = 0.0
        var inertia = 0.0
        val s = Vec2.zero()
        for (i in 0 until count) s.add(vertices[i])
        s.setMul(1.0 / count, s)
        val kInv3 = 1.0 / 3.0
        val e1 = Vec2()
        val e2 = Vec2()
        val temp = Vec2()
        for (i in 0 until count) {
            e1.set(vertices[i].x - s.x, vertices[i].y - s.y)
            val next = if (i + 1 < count) vertices[i + 1] else vertices[0]
            e2.set(next.x - s.x, next.y - s.y)
            val d = Vec2.cross(e1, e2)
            val triangleArea = 0.5 * d
            area += triangleArea
            temp.setCombine(triangleArea * kInv3, e1, triangleArea * kInv3, e2)
            c.add(temp)
            val ex1 = e1.x
            val ey1 = e1.y
            val ex2 = e2.x
            val ey2 = e2.y
            val intx2 = ex1 * ex1 + ex2 * ex1 + ex2 * ex2
            val inty2 = ey1 * ey1 + ey2 * ey1 + ey2 * ey2
            inertia += 0.25 * kInv3 * d * (intx2 + inty2)
        }
        massData.mass = density * area
        c.setMul(1.0 / area, c)
        massData.center.set(c.x + s.x, c.y + s.y)
        massData.inertia = density * inertia
        massData.inertia += massData.mass * (Vec2.dot(massData.center, massData.center) - Vec2.dot(c, c))
    }

    override fun testPoint(
        xf: Transform,
        p: Vec2,
    ): Boolean {
        val local = Transform.detransformInto(Vec2(), xf, p)
        for (i in 0 until count) {
            val dot = Vec2.dot(normals[i], local) - Vec2.dot(normals[i], vertices[i])
            if (dot > 0.0) return false
        }
        return true
    }

    override fun computeDistanceProxy(proxy: DistanceProxy) {
        proxy.vertices = vertices
        proxy.count = count
        proxy.radius = radius
    }

    companion object {
        /** `new Box(hx, hy, center?, angle?)` de planck.js. */
        fun box(
            hx: Double,
            hy: Double,
            center: Vec2? = null,
            angle: Double = 0.0,
        ): PolygonShape {
            val vs = arrayOf(Vec2(hx, -hy), Vec2(hx, hy), Vec2(-hx, hy), Vec2(-hx, -hy))
            val ns = arrayOf(Vec2(1.0, 0.0), Vec2(0.0, 1.0), Vec2(-1.0, 0.0), Vec2(0.0, -1.0))
            val centroid = Vec2.zero()
            if (center != null) {
                centroid.set(center)
                val xf = Transform()
                xf.p.set(center)
                xf.q.setAngle(angle)
                for (i in 0 until 4) {
                    vs[i] = Transform.mulVec2(xf, vs[i])
                    ns[i] = Rot.mulVec2(xf.q, ns[i])
                }
            }
            return PolygonShape(vs, ns, centroid)
        }
    }
}
