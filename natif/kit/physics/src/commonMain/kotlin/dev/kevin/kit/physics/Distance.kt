package dev.kevin.kit.physics

/** Sommets d'une forme vus par GJK, comme `DistanceProxy` de planck.js. */
internal class DistanceProxy {
    var vertices: Array<Vec2> = emptyArray()
    var count = 0
    var radius = 0.0

    fun getVertex(index: Int): Vec2 = vertices[index]

    fun getSupport(d: Vec2): Int {
        var bestIndex = 0
        var bestValue = Double.NEGATIVE_INFINITY
        for (i in 0 until count) {
            val value = Vec2.dot(vertices[i], d)
            if (value > bestValue) {
                bestIndex = i
                bestValue = value
            }
        }
        return bestIndex
    }

    fun set(shape: Shape) = shape.computeDistanceProxy(this)
}

internal class DistanceInput {
    val proxyA = DistanceProxy()
    val proxyB = DistanceProxy()
    val transformA = Transform()
    val transformB = Transform()
    var useRadii = false
}

internal class DistanceOutput {
    val pointA = Vec2()
    val pointB = Vec2()
    var distance = 0.0
    var iterations = 0
}

internal class SimplexCache {
    var metric = 0.0
    val indexA = IntArray(3)
    val indexB = IntArray(3)
    var count = 0
}

internal class SimplexVertex {
    val wA = Vec2()
    var indexA = 0
    val wB = Vec2()
    var indexB = 0
    val w = Vec2()
    var a = 0.0

    fun set(v: SimplexVertex) {
        indexA = v.indexA
        indexB = v.indexB
        wA.set(v.wA)
        wB.set(v.wB)
        w.set(v.w)
        a = v.a
    }
}

/** Simplexe de GJK (algorithme de distance), même logique que planck.js. */
@Suppress("TooManyFunctions")
internal class Simplex {
    val v1 = SimplexVertex()
    val v2 = SimplexVertex()
    val v3 = SimplexVertex()
    val v = arrayOf(v1, v2, v3)
    var count = 0
    private val e12 = Vec2()
    private val e13 = Vec2()
    private val e23 = Vec2()
    private val searchDirection = Vec2()

    fun readCache(
        cache: SimplexCache,
        proxyA: DistanceProxy,
        transformA: Transform,
        proxyB: DistanceProxy,
        transformB: Transform,
    ) {
        count = cache.count
        for (i in 0 until count) {
            val sv = v[i]
            sv.indexA = cache.indexA[i]
            sv.indexB = cache.indexB[i]
            Transform.transformInto(sv.wA, transformA, proxyA.getVertex(sv.indexA))
            Transform.transformInto(sv.wB, transformB, proxyB.getVertex(sv.indexB))
            sv.w.set(sv.wB.x - sv.wA.x, sv.wB.y - sv.wA.y)
            sv.a = 0.0
        }
        if (count > 1) {
            val metric1 = cache.metric
            val metric2 = getMetric()
            if (metric2 < 0.5 * metric1 || 2.0 * metric1 < metric2 || metric2 < Settings.EPSILON) count = 0
        }
        if (count == 0) {
            val sv = v[0]
            sv.indexA = 0
            sv.indexB = 0
            Transform.transformInto(sv.wA, transformA, proxyA.getVertex(0))
            Transform.transformInto(sv.wB, transformB, proxyB.getVertex(0))
            sv.w.set(sv.wB.x - sv.wA.x, sv.wB.y - sv.wA.y)
            sv.a = 1.0
            count = 1
        }
    }

    fun writeCache(cache: SimplexCache) {
        cache.metric = getMetric()
        cache.count = count
        for (i in 0 until count) {
            cache.indexA[i] = v[i].indexA
            cache.indexB[i] = v[i].indexB
        }
    }

    fun getSearchDirection(): Vec2 =
        when (count) {
            1 -> searchDirection.set(-v1.w.x, -v1.w.y)
            2 -> {
                e12.set(v2.w.x - v1.w.x, v2.w.y - v1.w.y)
                val sgn = -Vec2.cross(e12, v1.w)
                if (sgn > 0.0) searchDirection.set(-e12.y, e12.x) else searchDirection.set(e12.y, -e12.x)
            }
            else -> searchDirection.setZero()
        }

    fun getWitnessPoints(
        pA: Vec2,
        pB: Vec2,
    ) {
        when (count) {
            1 -> {
                pA.set(v1.wA)
                pB.set(v1.wB)
            }
            2 -> {
                pA.setCombine(v1.a, v1.wA, v2.a, v2.wA)
                pB.setCombine(v1.a, v1.wB, v2.a, v2.wB)
            }
            3 -> {
                pA.x = v1.a * v1.wA.x + v2.a * v2.wA.x + v3.a * v3.wA.x
                pA.y = v1.a * v1.wA.y + v2.a * v2.wA.y + v3.a * v3.wA.y
                pB.set(pA)
            }
            else -> Unit
        }
    }

    fun getMetric(): Double =
        when (count) {
            2 -> Vec2.distance(v1.w, v2.w)
            3 -> {
                val ax = v2.w.x - v1.w.x
                val ay = v2.w.y - v1.w.y
                val bx = v3.w.x - v1.w.x
                val by = v3.w.y - v1.w.y
                ax * by - ay * bx
            }
            else -> 0.0
        }

    fun solve() {
        when (count) {
            2 -> solve2()
            3 -> solve3()
            else -> Unit
        }
    }

    fun solve2() {
        val w1 = v1.w
        val w2 = v2.w
        e12.set(w2.x - w1.x, w2.y - w1.y)
        val d122 = -Vec2.dot(w1, e12)
        if (d122 <= 0.0) {
            v1.a = 1.0
            count = 1
            return
        }
        val d121 = Vec2.dot(w2, e12)
        if (d121 <= 0.0) {
            v2.a = 1.0
            count = 1
            v1.set(v2)
            return
        }
        val inv = 1.0 / (d121 + d122)
        v1.a = d121 * inv
        v2.a = d122 * inv
        count = 2
    }

    @Suppress("CyclomaticComplexMethod", "ReturnCount")
    fun solve3() {
        val w1 = v1.w
        val w2 = v2.w
        val w3 = v3.w
        e12.set(w2.x - w1.x, w2.y - w1.y)
        val w1e12 = Vec2.dot(w1, e12)
        val w2e12 = Vec2.dot(w2, e12)
        val d121 = w2e12
        val d122 = -w1e12
        e13.set(w3.x - w1.x, w3.y - w1.y)
        val w1e13 = Vec2.dot(w1, e13)
        val w3e13 = Vec2.dot(w3, e13)
        val d131 = w3e13
        val d132 = -w1e13
        e23.set(w3.x - w2.x, w3.y - w2.y)
        val w2e23 = Vec2.dot(w2, e23)
        val w3e23 = Vec2.dot(w3, e23)
        val d231 = w3e23
        val d232 = -w2e23
        val n123 = Vec2.cross(e12, e13)
        val d1231 = n123 * Vec2.cross(w2, w3)
        val d1232 = n123 * Vec2.cross(w3, w1)
        val d1233 = n123 * Vec2.cross(w1, w2)
        if (d122 <= 0.0 && d132 <= 0.0) {
            v1.a = 1.0
            count = 1
            return
        }
        if (d121 > 0.0 && d122 > 0.0 && d1233 <= 0.0) {
            val inv = 1.0 / (d121 + d122)
            v1.a = d121 * inv
            v2.a = d122 * inv
            count = 2
            return
        }
        if (d131 > 0.0 && d132 > 0.0 && d1232 <= 0.0) {
            val inv = 1.0 / (d131 + d132)
            v1.a = d131 * inv
            v3.a = d132 * inv
            count = 2
            v2.set(v3)
            return
        }
        if (d121 <= 0.0 && d232 <= 0.0) {
            v2.a = 1.0
            count = 1
            v1.set(v2)
            return
        }
        if (d131 <= 0.0 && d231 <= 0.0) {
            v3.a = 1.0
            count = 1
            v1.set(v3)
            return
        }
        if (d231 > 0.0 && d232 > 0.0 && d1231 <= 0.0) {
            val inv = 1.0 / (d231 + d232)
            v2.a = d231 * inv
            v3.a = d232 * inv
            count = 2
            v1.set(v3)
            return
        }
        val inv = 1.0 / (d1231 + d1232 + d1233)
        v1.a = d1231 * inv
        v2.a = d1232 * inv
        v3.a = d1233 * inv
        count = 3
    }
}

/** Distance entre deux formes convexes (GJK), comme `Distance` de planck.js. */
internal object Distance {
    @Suppress("LoopWithTooManyJumpStatements")
    fun compute(
        output: DistanceOutput,
        cache: SimplexCache,
        input: DistanceInput,
    ) {
        val proxyA = input.proxyA
        val proxyB = input.proxyB
        val xfA = input.transformA
        val xfB = input.transformB
        val simplex = Simplex()
        simplex.readCache(cache, proxyA, xfA, proxyB, xfB)
        val vertices = simplex.v
        val saveA = IntArray(3)
        val saveB = IntArray(3)
        val temp = Vec2()
        var iter = 0
        while (iter < Settings.MAX_DISTANCE_ITERATIONS) {
            val saveCount = simplex.count
            for (i in 0 until saveCount) {
                saveA[i] = vertices[i].indexA
                saveB[i] = vertices[i].indexB
            }
            simplex.solve()
            if (simplex.count == 3) break
            val d = simplex.getSearchDirection()
            if (d.x * d.x + d.y * d.y < Settings.EPSILON * Settings.EPSILON) break
            val vertex = vertices[simplex.count]
            temp.set(-1 * d.x, -1 * d.y)
            vertex.indexA = proxyA.getSupport(Transform.derotInto(temp, xfA.q, temp))
            Transform.transformInto(vertex.wA, xfA, proxyA.getVertex(vertex.indexA))
            vertex.indexB = proxyB.getSupport(Transform.derotInto(temp, xfB.q, d))
            Transform.transformInto(vertex.wB, xfB, proxyB.getVertex(vertex.indexB))
            vertex.w.set(vertex.wB.x - vertex.wA.x, vertex.wB.y - vertex.wA.y)
            ++iter
            var duplicate = false
            for (i in 0 until saveCount) {
                if (vertex.indexA == saveA[i] && vertex.indexB == saveB[i]) {
                    duplicate = true
                    break
                }
            }
            if (duplicate) break
            ++simplex.count
        }
        simplex.getWitnessPoints(output.pointA, output.pointB)
        output.distance = Vec2.distance(output.pointA, output.pointB)
        output.iterations = iter
        simplex.writeCache(cache)
        if (input.useRadii) {
            val rA = proxyA.radius
            val rB = proxyB.radius
            if (output.distance > rA + rB && output.distance > Settings.EPSILON) {
                output.distance -= rA + rB
                val normal = Vec2(output.pointB.x - output.pointA.x, output.pointB.y - output.pointA.y)
                val length = kotlin.math.sqrt(normal.x * normal.x + normal.y * normal.y)
                if (length > 0) {
                    val inv = 1 / length
                    normal.x *= inv
                    normal.y *= inv
                }
                output.pointA.x += rA * normal.x
                output.pointA.y += rA * normal.y
                output.pointB.x -= rB * normal.x
                output.pointB.y -= rB * normal.y
            } else {
                val px = output.pointA.x - output.pointB.x
                val py = output.pointA.y - output.pointB.y
                output.pointA.set(px, py)
                output.pointB.set(px, py)
                output.distance = 0.0
            }
        }
    }

    /** Deux formes se recouvrent-elles ? (capteurs) */
    fun testOverlap(
        shapeA: Shape,
        shapeB: Shape,
        xfA: Transform,
        xfB: Transform,
    ): Boolean {
        val input = DistanceInput()
        input.proxyA.set(shapeA)
        input.proxyB.set(shapeB)
        input.transformA.set(xfA)
        input.transformB.set(xfB)
        input.useRadii = true
        val output = DistanceOutput()
        compute(output, SimplexCache(), input)
        return output.distance < 10.0 * Settings.EPSILON
    }
}
