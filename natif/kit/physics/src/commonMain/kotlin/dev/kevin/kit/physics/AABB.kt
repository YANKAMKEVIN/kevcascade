package dev.kevin.kit.physics

import kotlin.math.max
import kotlin.math.min

/** Boîte englobante alignée sur les axes, comme `AABB` de planck.js. */
class AABB(
    val lowerBound: Vec2 = Vec2.zero(),
    val upperBound: Vec2 = Vec2.zero(),
) {
    fun getCenter(): Vec2 = Vec2((lowerBound.x + upperBound.x) * 0.5, (lowerBound.y + upperBound.y) * 0.5)

    fun getExtents(): Vec2 = Vec2((upperBound.x - lowerBound.x) * 0.5, (upperBound.y - lowerBound.y) * 0.5)

    fun getPerimeter(): Double = 2.0 * (upperBound.x - lowerBound.x + upperBound.y - lowerBound.y)

    fun combine(
        a: AABB,
        b: AABB,
    ) {
        val lowerX = min(a.lowerBound.x, b.lowerBound.x)
        val lowerY = min(a.lowerBound.y, b.lowerBound.y)
        val upperX = max(b.upperBound.x, a.upperBound.x)
        val upperY = max(b.upperBound.y, a.upperBound.y)
        lowerBound.set(lowerX, lowerY)
        upperBound.set(upperX, upperY)
    }

    fun set(aabb: AABB) {
        lowerBound.set(aabb.lowerBound.x, aabb.lowerBound.y)
        upperBound.set(aabb.upperBound.x, aabb.upperBound.y)
    }

    fun contains(aabb: AABB): Boolean =
        lowerBound.x <= aabb.lowerBound.x &&
            lowerBound.y <= aabb.lowerBound.y &&
            aabb.upperBound.x <= upperBound.x &&
            aabb.upperBound.y <= upperBound.y

    fun extend(value: Double) {
        lowerBound.x -= value
        lowerBound.y -= value
        upperBound.x += value
        upperBound.y += value
    }

    companion object {
        fun testOverlap(
            a: AABB,
            b: AABB,
        ): Boolean {
            val d1x = b.lowerBound.x - a.upperBound.x
            val d2x = a.lowerBound.x - b.upperBound.x
            val d1y = b.lowerBound.y - a.upperBound.y
            val d2y = a.lowerBound.y - b.upperBound.y
            return !(d1x > 0 || d1y > 0 || d2x > 0 || d2y > 0)
        }

        fun combinedPerimeter(
            a: AABB,
            b: AABB,
        ): Double {
            val lx = min(a.lowerBound.x, b.lowerBound.x)
            val ly = min(a.lowerBound.y, b.lowerBound.y)
            val ux = max(a.upperBound.x, b.upperBound.x)
            val uy = max(a.upperBound.y, b.upperBound.y)
            return 2.0 * (ux - lx + uy - ly)
        }
    }
}
