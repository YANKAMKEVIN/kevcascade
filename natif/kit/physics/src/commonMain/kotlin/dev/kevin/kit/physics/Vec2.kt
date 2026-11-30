package dev.kevin.kit.physics

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Vecteur 2D mutable (mêmes opérations, dans le même ordre, que `Vec2` de planck.js). */
@Suppress("TooManyFunctions")
class Vec2(
    var x: Double = 0.0,
    var y: Double = 0.0,
) {
    fun copy(): Vec2 = Vec2(x, y)

    fun setZero(): Vec2 {
        x = 0.0
        y = 0.0
        return this
    }

    fun set(
        x: Double,
        y: Double,
    ): Vec2 {
        this.x = x
        this.y = y
        return this
    }

    fun set(v: Vec2): Vec2 {
        x = v.x
        y = v.y
        return this
    }

    fun setCombine(
        a: Double,
        v: Vec2,
        b: Double,
        w: Vec2,
    ): Vec2 {
        val nx = a * v.x + b * w.x
        val ny = a * v.y + b * w.y
        x = nx
        y = ny
        return this
    }

    fun setMul(
        a: Double,
        v: Vec2,
    ): Vec2 {
        val nx = a * v.x
        val ny = a * v.y
        x = nx
        y = ny
        return this
    }

    fun add(w: Vec2): Vec2 {
        x += w.x
        y += w.y
        return this
    }

    fun addCombine(
        a: Double,
        v: Vec2,
        b: Double,
        w: Vec2,
    ): Vec2 {
        val nx = a * v.x + b * w.x
        val ny = a * v.y + b * w.y
        x += nx
        y += ny
        return this
    }

    fun addMul(
        a: Double,
        v: Vec2,
    ): Vec2 {
        val nx = a * v.x
        val ny = a * v.y
        x += nx
        y += ny
        return this
    }

    fun subCombine(
        a: Double,
        v: Vec2,
        b: Double,
        w: Vec2,
    ): Vec2 {
        val nx = a * v.x + b * w.x
        val ny = a * v.y + b * w.y
        x -= nx
        y -= ny
        return this
    }

    fun subMul(
        a: Double,
        v: Vec2,
    ): Vec2 {
        val nx = a * v.x
        val ny = a * v.y
        x -= nx
        y -= ny
        return this
    }

    fun sub(w: Vec2): Vec2 {
        x -= w.x
        y -= w.y
        return this
    }

    fun mul(m: Double): Vec2 {
        x *= m
        y *= m
        return this
    }

    fun length(): Double = sqrt(x * x + y * y)

    fun lengthSquared(): Double = x * x + y * y

    fun normalize(): Double {
        val length = length()
        if (length < Settings.EPSILON) return 0.0
        val invLength = 1.0 / length
        x *= invLength
        y *= invLength
        return length
    }

    fun neg(): Vec2 {
        x = -x
        y = -y
        return this
    }

    override fun toString(): String = "($x, $y)"

    companion object {
        fun zero(): Vec2 = Vec2(0.0, 0.0)

        fun normalize(v: Vec2): Vec2 {
            val length = lengthOf(v)
            if (length < Settings.EPSILON) return zero()
            val invLength = 1.0 / length
            return Vec2(v.x * invLength, v.y * invLength)
        }

        fun lengthOf(v: Vec2): Double = sqrt(v.x * v.x + v.y * v.y)

        fun lengthSquared(v: Vec2): Double = v.x * v.x + v.y * v.y

        fun distance(
            v: Vec2,
            w: Vec2,
        ): Double {
            val dx = v.x - w.x
            val dy = v.y - w.y
            return sqrt(dx * dx + dy * dy)
        }

        fun distanceSquared(
            v: Vec2,
            w: Vec2,
        ): Double {
            val dx = v.x - w.x
            val dy = v.y - w.y
            return dx * dx + dy * dy
        }

        fun skew(v: Vec2): Vec2 = Vec2(-v.y, v.x)

        fun dot(
            v: Vec2,
            w: Vec2,
        ): Double = v.x * w.x + v.y * w.y

        fun cross(
            v: Vec2,
            w: Vec2,
        ): Double = v.x * w.y - v.y * w.x

        /** cross(v, w) avec w scalaire. */
        fun crossVec2Num(
            v: Vec2,
            w: Double,
        ): Vec2 = Vec2(w * v.y, -w * v.x)

        /** cross(v, w) avec v scalaire. */
        fun crossNumVec2(
            v: Double,
            w: Vec2,
        ): Vec2 = Vec2(-v * w.y, v * w.x)

        fun addCrossVec2Num(
            a: Vec2,
            v: Vec2,
            w: Double,
        ): Vec2 = Vec2(w * v.y + a.x, -w * v.x + a.y)

        fun addCrossNumVec2(
            a: Vec2,
            v: Double,
            w: Vec2,
        ): Vec2 = Vec2(-v * w.y + a.x, v * w.x + a.y)

        fun add(
            v: Vec2,
            w: Vec2,
        ): Vec2 = Vec2(v.x + w.x, v.y + w.y)

        fun combine(
            a: Double,
            v: Vec2,
            b: Double,
            w: Vec2,
        ): Vec2 = zero().setCombine(a, v, b, w)

        fun sub(
            v: Vec2,
            w: Vec2,
        ): Vec2 = Vec2(v.x - w.x, v.y - w.y)

        fun mulVec2Num(
            a: Vec2,
            b: Double,
        ): Vec2 = Vec2(a.x * b, a.y * b)

        fun mulNumVec2(
            a: Double,
            b: Vec2,
        ): Vec2 = Vec2(a * b.x, a * b.y)

        fun neg(v: Vec2): Vec2 = Vec2(-v.x, -v.y)

        fun abs(v: Vec2): Vec2 = Vec2(kotlin.math.abs(v.x), kotlin.math.abs(v.y))

        fun mid(
            v: Vec2,
            w: Vec2,
        ): Vec2 = Vec2((v.x + w.x) * 0.5, (v.y + w.y) * 0.5)

        fun upper(
            v: Vec2,
            w: Vec2,
        ): Vec2 = Vec2(max(v.x, w.x), max(v.y, w.y))

        fun lower(
            v: Vec2,
            w: Vec2,
        ): Vec2 = Vec2(min(v.x, w.x), min(v.y, w.y))
    }
}
