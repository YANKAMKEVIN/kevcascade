package dev.kevin.kit.physics

import kotlin.math.sqrt

internal enum class ManifoldType { UNSET, CIRCLES, FACE_A, FACE_B }

internal object FeatureType {
    const val UNSET = -1
    const val VERTEX = 0
    const val FACE = 1
}

/** Identifiant d'un point de contact (pour réutiliser les impulsions d'un pas à l'autre). */
internal class ContactID {
    var key = -1
    var indexA = -1
    var indexB = -1
    var typeA = FeatureType.UNSET
    var typeB = FeatureType.UNSET

    private fun updateKey() {
        key = indexA + indexB * 256 + typeA * 65536 + typeB * 16777216
    }

    fun setFeatures(
        indexA: Int,
        typeA: Int,
        indexB: Int,
        typeB: Int,
    ) {
        this.indexA = indexA
        this.indexB = indexB
        this.typeA = typeA
        this.typeB = typeB
        updateKey()
    }

    fun set(that: ContactID) {
        indexA = that.indexA
        indexB = that.indexB
        typeA = that.typeA
        typeB = that.typeB
        updateKey()
    }

    fun swapFeatures() {
        val ia = indexA
        val ib = indexB
        val ta = typeA
        val tb = typeB
        indexA = ib
        indexB = ia
        typeA = tb
        typeB = ta
        updateKey()
    }

    fun recycle() {
        indexA = 0
        indexB = 0
        typeA = FeatureType.UNSET
        typeB = FeatureType.UNSET
        key = -1
    }
}

internal class ManifoldPoint {
    val localPoint = Vec2()
    var normalImpulse = 0.0
    var tangentImpulse = 0.0
    val id = ContactID()

    fun set(that: ManifoldPoint) {
        localPoint.set(that.localPoint)
        normalImpulse = that.normalImpulse
        tangentImpulse = that.tangentImpulse
        id.set(that.id)
    }
}

internal class ClipVertex {
    val v = Vec2()
    val id = ContactID()

    fun set(o: ClipVertex) {
        v.set(o.v)
        id.set(o.id)
    }

    fun recycle() {
        v.setZero()
        id.recycle()
    }
}

/** Points de contact dans le monde (normale de A vers B), comme `WorldManifold` de planck.js. */
class WorldManifold {
    val normal = Vec2()
    val points = arrayOf(Vec2(), Vec2())
    val separations = DoubleArray(2)
    var pointCount = 0
}

/** Contact local entre deux formes, comme `Manifold` de planck.js. */
internal class Manifold {
    var type = ManifoldType.UNSET
    val localNormal = Vec2()
    val localPoint = Vec2()
    val points = arrayOf(ManifoldPoint(), ManifoldPoint())
    var pointCount = 0

    fun set(that: Manifold) {
        type = that.type
        localNormal.set(that.localNormal)
        localPoint.set(that.localPoint)
        pointCount = that.pointCount
        points[0].set(that.points[0])
        points[1].set(that.points[1])
    }

    @Suppress("LongMethod")
    fun getWorldManifold(
        wm0: WorldManifold?,
        xfA: Transform,
        radiusA: Double,
        xfB: Transform,
        radiusB: Double,
    ): WorldManifold? {
        if (pointCount == 0) return wm0
        val wm = wm0 ?: WorldManifold()
        wm.pointCount = pointCount
        val normal = wm.normal
        val pointA = Vec2()
        val pointB = Vec2()
        val cA = Vec2()
        val cB = Vec2()
        val temp = Vec2()
        when (type) {
            ManifoldType.CIRCLES -> {
                normal.set(1.0, 0.0)
                Transform.transformInto(pointA, xfA, localPoint)
                Transform.transformInto(pointB, xfB, points[0].localPoint)
                val dist = Vec2(pointB.x - pointA.x, pointB.y - pointA.y)
                val lengthSqr = dist.x * dist.x + dist.y * dist.y
                if (lengthSqr > Settings.EPSILON * Settings.EPSILON) {
                    val length = sqrt(lengthSqr)
                    normal.setMul(1 / length, dist)
                }
                cA.setCombine(1.0, pointA, radiusA, normal)
                cB.setCombine(1.0, pointB, -radiusB, normal)
                wm.points[0].setCombine(0.5, cA, 0.5, cB)
                temp.set(cB.x - cA.x, cB.y - cA.y)
                wm.separations[0] = Vec2.dot(temp, normal)
            }
            ManifoldType.FACE_A -> {
                Transform.rotInto(normal, xfA.q, localNormal)
                val planePoint = Transform.transformInto(Vec2(), xfA, localPoint)
                val clipPoint = Vec2()
                for (i in 0 until pointCount) {
                    Transform.transformInto(clipPoint, xfB, points[i].localPoint)
                    temp.set(clipPoint.x - planePoint.x, clipPoint.y - planePoint.y)
                    cA.setCombine(1.0, clipPoint, radiusA - Vec2.dot(temp, normal), normal)
                    cB.setCombine(1.0, clipPoint, -radiusB, normal)
                    wm.points[i].setCombine(0.5, cA, 0.5, cB)
                    temp.set(cB.x - cA.x, cB.y - cA.y)
                    wm.separations[i] = Vec2.dot(temp, normal)
                }
            }
            ManifoldType.FACE_B -> {
                Transform.rotInto(normal, xfB.q, localNormal)
                val planePoint = Transform.transformInto(Vec2(), xfB, localPoint)
                val clipPoint = Vec2()
                for (i in 0 until pointCount) {
                    Transform.transformInto(clipPoint, xfA, points[i].localPoint)
                    temp.set(clipPoint.x - planePoint.x, clipPoint.y - planePoint.y)
                    cB.setCombine(1.0, clipPoint, radiusB - Vec2.dot(temp, normal), normal)
                    cA.setCombine(1.0, clipPoint, -radiusA, normal)
                    wm.points[i].setCombine(0.5, cA, 0.5, cB)
                    temp.set(cA.x - cB.x, cA.y - cB.y)
                    wm.separations[i] = Vec2.dot(temp, normal)
                }
                normal.neg()
            }
            ManifoldType.UNSET -> Unit
        }
        return wm
    }
}
