package dev.kevin.kit.physics

/** Rotation (sinus, cosinus), comme `Rot` de planck.js. */
class Rot(
    var s: Double = 0.0,
    var c: Double = 1.0,
) {
    fun copy(): Rot = Rot(s, c)

    fun setIdentity() {
        s = 0.0
        c = 1.0
    }

    fun setAngle(angle: Double) {
        s = JsMath.sin(angle)
        c = JsMath.cos(angle)
    }

    fun set(r: Rot) {
        s = r.s
        c = r.c
    }

    fun getAngle(): Double = JsMath.atan2(s, c)

    companion object {
        fun ofAngle(angle: Double): Rot = Rot().apply { setAngle(angle) }

        fun mulRot(
            rot: Rot,
            m: Rot,
        ): Rot = Rot(rot.s * m.c + rot.c * m.s, rot.c * m.c - rot.s * m.s)

        fun mulVec2(
            rot: Rot,
            m: Vec2,
        ): Vec2 = Vec2(rot.c * m.x - rot.s * m.y, rot.s * m.x + rot.c * m.y)

        fun mulSub(
            rot: Rot,
            v: Vec2,
            w: Vec2,
        ): Vec2 {
            val x = rot.c * (v.x - w.x) - rot.s * (v.y - w.y)
            val y = rot.s * (v.x - w.x) + rot.c * (v.y - w.y)
            return Vec2(x, y)
        }

        fun mulTRot(
            rot: Rot,
            m: Rot,
        ): Rot = Rot(rot.c * m.s - rot.s * m.c, rot.c * m.c + rot.s * m.s)

        fun mulTVec2(
            rot: Rot,
            m: Vec2,
        ): Vec2 = Vec2(rot.c * m.x + rot.s * m.y, -rot.s * m.x + rot.c * m.y)
    }
}

/** Position et rotation d'un repère, comme `Transform` de planck.js. */
class Transform(
    val p: Vec2 = Vec2.zero(),
    val q: Rot = Rot(),
) {
    fun copy(): Transform = Transform(p.copy(), q.copy())

    fun setIdentity() {
        p.setZero()
        q.setIdentity()
    }

    fun set(
        position: Vec2,
        angle: Double,
    ) {
        p.set(position)
        q.setAngle(angle)
    }

    fun set(xf: Transform) {
        p.set(xf.p)
        q.set(xf.q)
    }

    companion object {
        fun mulVec2(
            a: Transform,
            b: Vec2,
        ): Vec2 {
            val x = a.q.c * b.x - a.q.s * b.y + a.p.x
            val y = a.q.s * b.x + a.q.c * b.y + a.p.y
            return Vec2(x, y)
        }

        fun mulXf(
            a: Transform,
            b: Transform,
        ): Transform {
            val q = Rot.mulRot(a.q, b.q)
            val p = Vec2.add(Rot.mulVec2(a.q, b.p), a.p)
            return Transform(p, q)
        }

        fun mulTVec2(
            a: Transform,
            b: Vec2,
        ): Vec2 {
            val px = b.x - a.p.x
            val py = b.y - a.p.y
            val x = a.q.c * px + a.q.s * py
            val y = -a.q.s * px + a.q.c * py
            return Vec2(x, y)
        }

        fun mulTXf(
            a: Transform,
            b: Transform,
        ): Transform {
            val xf = Transform()
            xf.q.set(Rot.mulTRot(a.q, b.q))
            xf.p.set(Rot.mulTVec2(a.q, Vec2.sub(b.p, a.p)))
            return xf
        }

        /** `matrix.transformVec2` : out = xf · v. */
        fun transformInto(
            out: Vec2,
            xf: Transform,
            v: Vec2,
        ): Vec2 {
            val x = xf.q.c * v.x - xf.q.s * v.y + xf.p.x
            val y = xf.q.s * v.x + xf.q.c * v.y + xf.p.y
            out.x = x
            out.y = y
            return out
        }

        /** `matrix.detransformVec2` : out = xfᵀ · (v − p). */
        fun detransformInto(
            out: Vec2,
            xf: Transform,
            v: Vec2,
        ): Vec2 {
            val px = v.x - xf.p.x
            val py = v.y - xf.p.y
            val x = xf.q.c * px + xf.q.s * py
            val y = -xf.q.s * px + xf.q.c * py
            out.x = x
            out.y = y
            return out
        }

        /** `matrix.rotVec2`. */
        fun rotInto(
            out: Vec2,
            q: Rot,
            v: Vec2,
        ): Vec2 {
            out.x = q.c * v.x - q.s * v.y
            out.y = q.s * v.x + q.c * v.y
            return out
        }

        /** `matrix.derotVec2`. */
        fun derotInto(
            out: Vec2,
            q: Rot,
            v: Vec2,
        ): Vec2 {
            val x = q.c * v.x + q.s * v.y
            val y = -q.s * v.x + q.c * v.y
            out.x = x
            out.y = y
            return out
        }

        /** `matrix.retransformVec2` : de `from` vers `to`. */
        fun retransformInto(
            out: Vec2,
            from: Transform,
            to: Transform,
            v: Vec2,
        ): Vec2 {
            val x0 = from.q.c * v.x - from.q.s * v.y + from.p.x
            val y0 = from.q.s * v.x + from.q.c * v.y + from.p.y
            val px = x0 - to.p.x
            val py = y0 - to.p.y
            val x = to.q.c * px + to.q.s * py
            val y = -to.q.s * px + to.q.c * py
            out.x = x
            out.y = y
            return out
        }

        /** `matrix.rerotVec2`. */
        fun rerotInto(
            out: Vec2,
            before: Rot,
            after: Rot,
            v: Vec2,
        ): Vec2 {
            val x0 = before.c * v.x + before.s * v.y
            val y0 = -before.s * v.x + before.c * v.y
            val x = after.c * x0 - after.s * y0
            val y = after.s * x0 + after.c * y0
            out.x = x
            out.y = y
            return out
        }

        /** `matrix.detransformTransform`. */
        fun detransformTransform(
            out: Transform,
            a: Transform,
            b: Transform,
        ): Transform {
            val c = a.q.c * b.q.c + a.q.s * b.q.s
            val s = a.q.c * b.q.s - a.q.s * b.q.c
            val x = a.q.c * (b.p.x - a.p.x) + a.q.s * (b.p.y - a.p.y)
            val y = -a.q.s * (b.p.x - a.p.x) + a.q.c * (b.p.y - a.p.y)
            out.q.c = c
            out.q.s = s
            out.p.x = x
            out.p.y = y
            return out
        }

        /** `getTransform` de Position.ts : repère d'un corps depuis son centre de masse. */
        fun fromCenter(
            xf: Transform,
            localCenter: Vec2,
            c: Vec2,
            a: Double,
        ): Transform {
            xf.q.c = JsMath.cos(a)
            xf.q.s = JsMath.sin(a)
            xf.p.x = c.x - (xf.q.c * localCenter.x - xf.q.s * localCenter.y)
            xf.p.y = c.y - (xf.q.s * localCenter.x + xf.q.c * localCenter.y)
            return xf
        }
    }
}

/** Mouvement d'un corps pendant un pas (collisions continues), comme `Sweep` de planck.js. */
class Sweep {
    val localCenter = Vec2.zero()
    val c = Vec2.zero()
    var a = 0.0
    var alpha0 = 0.0
    val c0 = Vec2.zero()
    var a0 = 0.0

    private val temp = Vec2.zero()

    fun setTransform(xf: Transform) {
        Transform.transformInto(temp, xf, localCenter)
        c.set(temp)
        c0.set(temp)
        a = JsMath.atan2(xf.q.s, xf.q.c)
        a0 = a
    }

    fun setLocalCenter(
        center: Vec2,
        xf: Transform,
    ) {
        localCenter.set(center)
        Transform.transformInto(temp, xf, localCenter)
        c.set(temp)
        c0.set(temp)
    }

    fun getTransform(
        xf: Transform,
        beta: Double = 0.0,
    ) {
        val angle = (1.0 - beta) * a0 + beta * a
        xf.q.c = JsMath.cos(angle)
        xf.q.s = JsMath.sin(angle)
        xf.p.x = (1.0 - beta) * c0.x + beta * c.x
        xf.p.y = (1.0 - beta) * c0.y + beta * c.y
        Transform.rotInto(temp, xf.q, localCenter)
        xf.p.x -= temp.x
        xf.p.y -= temp.y
    }

    fun advance(alpha: Double) {
        val beta = (alpha - alpha0) / (1.0 - alpha0)
        val x = beta * c.x + (1 - beta) * c0.x
        val y = beta * c.y + (1 - beta) * c0.y
        c0.x = x
        c0.y = y
        a0 = beta * a + (1 - beta) * a0
        alpha0 = alpha
    }

    fun forward() {
        a0 = a
        c0.set(c)
    }

    fun normalize() {
        val na0 = mod(a0, -kotlin.math.PI, kotlin.math.PI)
        a -= a0 - na0
        a0 = na0
    }

    fun set(that: Sweep) {
        localCenter.set(that.localCenter)
        c.set(that.c)
        a = that.a
        alpha0 = that.alpha0
        c0.set(that.c0)
        a0 = that.a0
    }

    private companion object {
        /** `mod(num, min, max)` de planck.js (`%` IEEE comme en JavaScript). */
        fun mod(
            num0: Double,
            min: Double,
            max: Double,
        ): Double {
            var num = num0
            return if (max > min) {
                num = (num - min) % (max - min)
                num + (if (num < 0) max else min)
            } else {
                num = (num - max) % (min - max)
                num + (if (num <= 0) min else max)
            }
        }
    }
}

/** Matrice 2×2 en colonnes, comme `Mat22` de planck.js. */
class Mat22(
    val ex: Vec2 = Vec2.zero(),
    val ey: Vec2 = Vec2.zero(),
) {
    fun setZero() {
        ex.x = 0.0
        ey.x = 0.0
        ex.y = 0.0
        ey.y = 0.0
    }

    fun getInverse(): Mat22 {
        val a = ex.x
        val b = ey.x
        val c = ex.y
        val d = ey.y
        var det = a * d - b * c
        if (det != 0.0) det = 1.0 / det
        val imx = Mat22()
        imx.ex.x = det * d
        imx.ey.x = -det * b
        imx.ex.y = -det * c
        imx.ey.y = det * a
        return imx
    }

    fun solve(v: Vec2): Vec2 {
        val a = ex.x
        val b = ey.x
        val c = ex.y
        val d = ey.y
        var det = a * d - b * c
        if (det != 0.0) det = 1.0 / det
        val w = Vec2.zero()
        w.x = det * (d * v.x - b * v.y)
        w.y = det * (a * v.y - c * v.x)
        return w
    }

    companion object {
        fun mulVec2(
            mx: Mat22,
            v: Vec2,
        ): Vec2 {
            val x = mx.ex.x * v.x + mx.ey.x * v.y
            val y = mx.ex.y * v.x + mx.ey.y * v.y
            return Vec2(x, y)
        }
    }
}
