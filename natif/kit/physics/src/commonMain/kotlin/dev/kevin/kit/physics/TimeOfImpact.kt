package dev.kevin.kit.physics

import kotlin.math.abs
import kotlin.math.max

internal class TOIInput {
    val proxyA = DistanceProxy()
    val proxyB = DistanceProxy()
    val sweepA = Sweep()
    val sweepB = Sweep()
    var tMax = -1.0
}

internal enum class TOIState { UNKNOWN, FAILED, OVERLAPPED, TOUCHING, SEPARATED }

internal class TOIOutput {
    var state = TOIState.UNKNOWN
    var t = -1.0
}

private enum class SeparationType { UNSET, POINTS, FACE_A, FACE_B }

/** Fonction de séparation de l'avancée conservatrice, comme dans planck.js. */
private class SeparationFunction(
    private val proxyA: DistanceProxy,
    private val sweepA: Sweep,
    private val proxyB: DistanceProxy,
    private val sweepB: Sweep,
) {
    private var type = SeparationType.UNSET
    private val localPoint = Vec2()
    private val axis = Vec2()
    private var indexA = -1
    private var indexB = -1
    private val xfA = Transform()
    private val xfB = Transform()
    private val pointA = Vec2()
    private val pointB = Vec2()
    private val normal = Vec2()
    private val temp = Vec2()
    private val axisA = Vec2()
    private val axisB = Vec2()

    private fun normalizeAxis(): Double {
        val length = kotlin.math.sqrt(axis.x * axis.x + axis.y * axis.y)
        if (length != 0.0) {
            val inv = 1 / length
            axis.x *= inv
            axis.y *= inv
        }
        return length
    }

    private fun faceAxis(
        p1: Vec2,
        p2: Vec2,
    ) {
        temp.set(p2.x - p1.x, p2.y - p1.y)
        axis.set(1.0 * temp.y, -1.0 * temp.x)
        val length = kotlin.math.sqrt(axis.x * axis.x + axis.y * axis.y)
        if (length > 0) {
            val inv = 1 / length
            axis.x *= inv
            axis.y *= inv
        }
    }

    fun initialize(
        cache: SimplexCache,
        t1: Double,
    ) {
        sweepA.getTransform(xfA, t1)
        sweepB.getTransform(xfB, t1)
        if (cache.count == 1) {
            type = SeparationType.POINTS
            Transform.transformInto(pointA, xfA, proxyA.getVertex(cache.indexA[0]))
            Transform.transformInto(pointB, xfB, proxyB.getVertex(cache.indexB[0]))
            axis.set(pointB.x - pointA.x, pointB.y - pointA.y)
            normalizeAxis()
        } else if (cache.indexA[0] == cache.indexA[1]) {
            type = SeparationType.FACE_B
            val b1 = proxyB.getVertex(cache.indexB[0])
            val b2 = proxyB.getVertex(cache.indexB[1])
            faceAxis(b1, b2)
            Transform.rotInto(normal, xfB.q, axis)
            localPoint.setCombine(0.5, b1, 0.5, b2)
            Transform.transformInto(pointB, xfB, localPoint)
            val pa = Transform.mulVec2(xfA, proxyA.getVertex(cache.indexA[0]))
            val s = Vec2.dot(pa, normal) - Vec2.dot(pointB, normal)
            if (s < 0.0) axis.neg()
        } else {
            type = SeparationType.FACE_A
            val a1 = proxyA.getVertex(cache.indexA[0])
            val a2 = proxyA.getVertex(cache.indexA[1])
            faceAxis(a1, a2)
            Transform.rotInto(normal, xfA.q, axis)
            localPoint.setCombine(0.5, a1, 0.5, a2)
            Transform.transformInto(pointA, xfA, localPoint)
            Transform.transformInto(pointB, xfB, proxyB.getVertex(cache.indexB[0]))
            val s = Vec2.dot(pointB, normal) - Vec2.dot(pointA, normal)
            if (s < 0.0) axis.neg()
        }
    }

    fun compute(
        find: Boolean,
        t: Double,
    ): Double {
        sweepA.getTransform(xfA, t)
        sweepB.getTransform(xfB, t)
        return when (type) {
            SeparationType.POINTS -> {
                if (find) {
                    Transform.derotInto(axisA, xfA.q, axis)
                    temp.set(-1 * axis.x, -1 * axis.y)
                    Transform.derotInto(axisB, xfB.q, temp)
                    indexA = proxyA.getSupport(axisA)
                    indexB = proxyB.getSupport(axisB)
                }
                Transform.transformInto(pointA, xfA, proxyA.getVertex(indexA))
                Transform.transformInto(pointB, xfB, proxyB.getVertex(indexB))
                Vec2.dot(pointB, axis) - Vec2.dot(pointA, axis)
            }
            SeparationType.FACE_A -> {
                Transform.rotInto(normal, xfA.q, axis)
                Transform.transformInto(pointA, xfA, localPoint)
                if (find) {
                    temp.set(-1 * normal.x, -1 * normal.y)
                    Transform.derotInto(axisB, xfB.q, temp)
                    indexA = -1
                    indexB = proxyB.getSupport(axisB)
                }
                Transform.transformInto(pointB, xfB, proxyB.getVertex(indexB))
                Vec2.dot(pointB, normal) - Vec2.dot(pointA, normal)
            }
            SeparationType.FACE_B -> {
                Transform.rotInto(normal, xfB.q, axis)
                Transform.transformInto(pointB, xfB, localPoint)
                if (find) {
                    temp.set(-1 * normal.x, -1 * normal.y)
                    Transform.derotInto(axisA, xfA.q, temp)
                    indexB = -1
                    indexA = proxyA.getSupport(axisA)
                }
                Transform.transformInto(pointA, xfA, proxyA.getVertex(indexA))
                Vec2.dot(pointA, normal) - Vec2.dot(pointB, normal)
            }
            SeparationType.UNSET -> 0.0
        }
    }
}

/** Instant du premier contact entre deux formes en mouvement (avancée conservatrice), comme planck.js. */
internal object TimeOfImpact {
    private fun Sweep.isValid(): Boolean =
        localCenter.x.isFinite() && localCenter.y.isFinite() && c0.x.isFinite() && c0.y.isFinite() &&
            c.x.isFinite() && c.y.isFinite() && a0.isFinite() && a.isFinite() && alpha0.isFinite()

    @Suppress("CyclomaticComplexMethod", "LongMethod", "NestedBlockDepth", "LoopWithTooManyJumpStatements")
    fun compute(
        output: TOIOutput,
        input: TOIInput,
    ) {
        output.state = TOIState.UNKNOWN
        output.t = input.tMax
        val proxyA = input.proxyA
        val proxyB = input.proxyB
        val sweepA = input.sweepA
        val sweepB = input.sweepB
        sweepA.normalize()
        sweepB.normalize()
        if (!sweepA.isValid() || !sweepB.isValid()) {
            output.state = TOIState.FAILED
            return
        }
        val tMax = input.tMax
        val totalRadius = proxyA.radius + proxyB.radius
        val target = max(Settings.LINEAR_SLOP, totalRadius - 3.0 * Settings.LINEAR_SLOP)
        val tolerance = 0.25 * Settings.LINEAR_SLOP
        var t1 = 0.0
        var iter = 0
        val cache = SimplexCache()
        val distanceInput = DistanceInput()
        val distanceOutput = DistanceOutput()
        distanceInput.proxyA.vertices = proxyA.vertices
        distanceInput.proxyA.count = proxyA.count
        distanceInput.proxyA.radius = proxyA.radius
        distanceInput.proxyB.vertices = proxyB.vertices
        distanceInput.proxyB.count = proxyB.count
        distanceInput.proxyB.radius = proxyB.radius
        distanceInput.useRadii = false
        val fn = SeparationFunction(proxyA, sweepA, proxyB, sweepB)
        while (true) {
            sweepA.getTransform(distanceInput.transformA, t1)
            sweepB.getTransform(distanceInput.transformB, t1)
            Distance.compute(distanceOutput, cache, distanceInput)
            if (distanceOutput.distance <= 0.0) {
                output.state = TOIState.OVERLAPPED
                output.t = 0.0
                break
            }
            if (distanceOutput.distance < target + tolerance) {
                output.state = TOIState.TOUCHING
                output.t = t1
                break
            }
            fn.initialize(cache, t1)
            var done = false
            var t2 = tMax
            var pushBackIter = 0
            while (true) {
                var s2 = fn.compute(true, t2)
                if (s2 > target + tolerance) {
                    output.state = TOIState.SEPARATED
                    output.t = tMax
                    done = true
                    break
                }
                if (s2 > target - tolerance) {
                    t1 = t2
                    break
                }
                var s1 = fn.compute(false, t1)
                if (s1 < target - tolerance) {
                    output.state = TOIState.FAILED
                    output.t = t1
                    done = true
                    break
                }
                if (s1 <= target + tolerance) {
                    output.state = TOIState.TOUCHING
                    output.t = t1
                    done = true
                    break
                }
                var rootIterCount = 0
                var a1 = t1
                var a2 = t2
                while (true) {
                    val t =
                        if (rootIterCount and 1 != 0) {
                            a1 + ((target - s1) * (a2 - a1)) / (s2 - s1)
                        } else {
                            0.5 * (a1 + a2)
                        }
                    ++rootIterCount
                    val s = fn.compute(false, t)
                    if (abs(s - target) < tolerance) {
                        t2 = t
                        break
                    }
                    if (s > target) {
                        a1 = t
                        s1 = s
                    } else {
                        a2 = t
                        s2 = s
                    }
                    if (rootIterCount == 50) break
                }
                ++pushBackIter
                if (pushBackIter == Settings.MAX_POLYGON_VERTICES) break
            }
            ++iter
            if (done) break
            if (iter == Settings.MAX_TOI_ITERATIONS) {
                output.state = TOIState.FAILED
                output.t = t1
                break
            }
        }
    }
}
