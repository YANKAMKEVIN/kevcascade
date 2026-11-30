package dev.kevin.kit.physics

import kotlin.math.sqrt

/** Détection fine des contacts (cercle-cercle, polygone-cercle, polygone-polygone), comme planck.js. */
@Suppress("TooManyFunctions")
internal object Collide {
    fun circles(
        manifold: Manifold,
        circleA: CircleShape,
        xfA: Transform,
        circleB: CircleShape,
        xfB: Transform,
    ) {
        manifold.pointCount = 0
        val pA = Transform.transformInto(Vec2(), xfA, circleA.center)
        val pB = Transform.transformInto(Vec2(), xfB, circleB.center)
        val distSqr = Vec2.distanceSquared(pB, pA)
        val radius = circleA.radius + circleB.radius
        if (distSqr > radius * radius) return
        manifold.type = ManifoldType.CIRCLES
        manifold.localPoint.set(circleA.center)
        manifold.localNormal.setZero()
        manifold.pointCount = 1
        manifold.points[0].localPoint.set(circleB.center)
        manifold.points[0].id.setFeatures(0, FeatureType.VERTEX, 0, FeatureType.VERTEX)
    }

    private fun normalizeInPlace(v: Vec2) {
        val length = sqrt(v.x * v.x + v.y * v.y)
        if (length > 0) {
            val inv = 1 / length
            v.x *= inv
            v.y *= inv
        }
    }

    @Suppress("ReturnCount", "LongMethod")
    fun polygonCircle(
        manifold: Manifold,
        polygonA: PolygonShape,
        xfA: Transform,
        circleB: CircleShape,
        xfB: Transform,
    ) {
        manifold.pointCount = 0
        val cLocal = Transform.retransformInto(Vec2(), xfB, xfA, circleB.center)
        var normalIndex = 0
        var separation = Double.NEGATIVE_INFINITY
        val radius = polygonA.radius + circleB.radius
        val vertexCount = polygonA.count
        val vertices = polygonA.vertices
        val normals = polygonA.normals
        for (i in 0 until vertexCount) {
            val s = Vec2.dot(normals[i], cLocal) - Vec2.dot(normals[i], vertices[i])
            if (s > radius) return
            if (s > separation) {
                separation = s
                normalIndex = i
            }
        }
        val vertIndex1 = normalIndex
        val vertIndex2 = if (vertIndex1 + 1 < vertexCount) vertIndex1 + 1 else 0
        val v1 = vertices[vertIndex1]
        val v2 = vertices[vertIndex2]
        if (separation < Settings.EPSILON) {
            manifold.pointCount = 1
            manifold.type = ManifoldType.FACE_A
            manifold.localNormal.set(normals[normalIndex])
            manifold.localPoint.setCombine(0.5, v1, 0.5, v2)
            manifold.points[0].localPoint.set(circleB.center)
            manifold.points[0].id.setFeatures(0, FeatureType.VERTEX, 0, FeatureType.VERTEX)
            return
        }
        val u1 = Vec2.dot(cLocal, v2) - Vec2.dot(cLocal, v1) - Vec2.dot(v1, v2) + Vec2.dot(v1, v1)
        val u2 = Vec2.dot(cLocal, v1) - Vec2.dot(cLocal, v2) - Vec2.dot(v2, v1) + Vec2.dot(v2, v2)
        if (u1 <= 0.0) {
            if (Vec2.distanceSquared(cLocal, v1) > radius * radius) return
            manifold.pointCount = 1
            manifold.type = ManifoldType.FACE_A
            manifold.localNormal.set(cLocal.x - v1.x, cLocal.y - v1.y)
            normalizeInPlace(manifold.localNormal)
            manifold.localPoint.set(v1)
        } else if (u2 <= 0.0) {
            if (Vec2.distanceSquared(cLocal, v2) > radius * radius) return
            manifold.pointCount = 1
            manifold.type = ManifoldType.FACE_A
            manifold.localNormal.set(cLocal.x - v2.x, cLocal.y - v2.y)
            normalizeInPlace(manifold.localNormal)
            manifold.localPoint.set(v2)
        } else {
            val faceCenter = Vec2().setCombine(0.5, v1, 0.5, v2)
            val sep = Vec2.dot(cLocal, normals[vertIndex1]) - Vec2.dot(faceCenter, normals[vertIndex1])
            if (sep > radius) return
            manifold.pointCount = 1
            manifold.type = ManifoldType.FACE_A
            manifold.localNormal.set(normals[vertIndex1])
            manifold.localPoint.set(faceCenter)
        }
        manifold.points[0].localPoint.set(circleB.center)
        manifold.points[0].id.setFeatures(0, FeatureType.VERTEX, 0, FeatureType.VERTEX)
    }

    private class SeparationResult {
        var maxSeparation = 0.0
        var bestIndex = 0
    }

    private fun findMaxSeparation(
        poly1: PolygonShape,
        xf1: Transform,
        poly2: PolygonShape,
        xf2: Transform,
        output: SeparationResult,
    ) {
        val xf = Transform.detransformTransform(Transform(), xf2, xf1)
        val n = Vec2()
        val v1 = Vec2()
        var bestIndex = 0
        var maxSeparation = Double.NEGATIVE_INFINITY
        for (i in 0 until poly1.count) {
            Transform.rotInto(n, xf.q, poly1.normals[i])
            Transform.transformInto(v1, xf, poly1.vertices[i])
            var si = Double.POSITIVE_INFINITY
            for (j in 0 until poly2.count) {
                val sij = Vec2.dot(n, poly2.vertices[j]) - Vec2.dot(n, v1)
                if (sij < si) si = sij
            }
            if (si > maxSeparation) {
                maxSeparation = si
                bestIndex = i
            }
        }
        output.maxSeparation = maxSeparation
        output.bestIndex = bestIndex
    }

    private fun findIncidentEdge(
        clipVertex: Array<ClipVertex>,
        poly1: PolygonShape,
        xf1: Transform,
        edge1: Int,
        poly2: PolygonShape,
        xf2: Transform,
    ) {
        val normal1 = Transform.rerotInto(Vec2(), xf2.q, xf1.q, poly1.normals[edge1])
        var index = 0
        var minDot = Double.POSITIVE_INFINITY
        for (i in 0 until poly2.count) {
            val dot = Vec2.dot(normal1, poly2.normals[i])
            if (dot < minDot) {
                minDot = dot
                index = i
            }
        }
        val i1 = index
        val i2 = if (i1 + 1 < poly2.count) i1 + 1 else 0
        Transform.transformInto(clipVertex[0].v, xf2, poly2.vertices[i1])
        clipVertex[0].id.setFeatures(edge1, FeatureType.FACE, i1, FeatureType.VERTEX)
        Transform.transformInto(clipVertex[1].v, xf2, poly2.vertices[i2])
        clipVertex[1].id.setFeatures(edge1, FeatureType.FACE, i2, FeatureType.VERTEX)
    }

    private fun clipSegmentToLine(
        vOut: Array<ClipVertex>,
        vIn: Array<ClipVertex>,
        normal: Vec2,
        offset: Double,
        vertexIndexA: Int,
    ): Int {
        var numOut = 0
        val distance0 = Vec2.dot(normal, vIn[0].v) - offset
        val distance1 = Vec2.dot(normal, vIn[1].v) - offset
        if (distance0 <= 0.0) vOut[numOut++].set(vIn[0])
        if (distance1 <= 0.0) vOut[numOut++].set(vIn[1])
        if (distance0 * distance1 < 0.0) {
            val interp = distance0 / (distance0 - distance1)
            vOut[numOut].v.setCombine(1 - interp, vIn[0].v, interp, vIn[1].v)
            vOut[numOut].id.setFeatures(vertexIndexA, FeatureType.VERTEX, vIn[0].id.indexB, FeatureType.FACE)
            ++numOut
        }
        return numOut
    }

    @Suppress("LongMethod", "ReturnCount")
    fun polygons(
        manifold: Manifold,
        polyA: PolygonShape,
        xfA: Transform,
        polyB: PolygonShape,
        xfB: Transform,
    ) {
        manifold.pointCount = 0
        val totalRadius = polyA.radius + polyB.radius
        val ms = SeparationResult()
        findMaxSeparation(polyA, xfA, polyB, xfB, ms)
        val edgeA = ms.bestIndex
        val separationA = ms.maxSeparation
        if (separationA > totalRadius) return
        findMaxSeparation(polyB, xfB, polyA, xfA, ms)
        val edgeB = ms.bestIndex
        val separationB = ms.maxSeparation
        if (separationB > totalRadius) return
        val poly1: PolygonShape
        val poly2: PolygonShape
        val xf1: Transform
        val xf2: Transform
        val edge1: Int
        val flip: Boolean
        val kTol = 0.1 * Settings.LINEAR_SLOP
        if (separationB > separationA + kTol) {
            poly1 = polyB
            poly2 = polyA
            xf1 = xfB
            xf2 = xfA
            edge1 = edgeB
            manifold.type = ManifoldType.FACE_B
            flip = true
        } else {
            poly1 = polyA
            poly2 = polyB
            xf1 = xfA
            xf2 = xfB
            edge1 = edgeA
            manifold.type = ManifoldType.FACE_A
            flip = false
        }
        val incidentEdge = arrayOf(ClipVertex(), ClipVertex())
        incidentEdge[0].recycle()
        incidentEdge[1].recycle()
        findIncidentEdge(incidentEdge, poly1, xf1, edge1, poly2, xf2)
        val count1 = poly1.count
        val vertices1 = poly1.vertices
        val iv1 = edge1
        val iv2 = if (edge1 + 1 < count1) edge1 + 1 else 0
        val v11 = vertices1[iv1].copy()
        val v12 = vertices1[iv2].copy()
        val localTangent = Vec2(v12.x - v11.x, v12.y - v11.y)
        normalizeInPlace(localTangent)
        val localNormal = Vec2(1.0 * localTangent.y, -1.0 * localTangent.x)
        val planePoint = Vec2().setCombine(0.5, v11, 0.5, v12)
        val tangent = Transform.rotInto(Vec2(), xf1.q, localTangent)
        val normal = Vec2(1.0 * tangent.y, -1.0 * tangent.x)
        Transform.transformInto(v11, xf1, v11)
        Transform.transformInto(v12, xf1, v12)
        val frontOffset = Vec2.dot(normal, v11)
        val sideOffset1 = -Vec2.dot(tangent, v11) + totalRadius
        val sideOffset2 = Vec2.dot(tangent, v12) + totalRadius
        val clipPoints1 = arrayOf(ClipVertex(), ClipVertex())
        val clipPoints2 = arrayOf(ClipVertex(), ClipVertex())
        for (c in clipPoints1) c.recycle()
        for (c in clipPoints2) c.recycle()
        val clipNormal = Vec2(-tangent.x, -tangent.y)
        val np1 = clipSegmentToLine(clipPoints1, incidentEdge, clipNormal, sideOffset1, iv1)
        if (np1 < 2) return
        clipNormal.set(tangent.x, tangent.y)
        val np2 = clipSegmentToLine(clipPoints2, clipPoints1, clipNormal, sideOffset2, iv2)
        if (np2 < 2) return
        manifold.localNormal.set(localNormal)
        manifold.localPoint.set(planePoint)
        var pointCount = 0
        for (i in clipPoints2.indices) {
            val separation = Vec2.dot(normal, clipPoints2[i].v) - frontOffset
            if (separation <= totalRadius) {
                val cp = manifold.points[pointCount]
                Transform.detransformInto(cp.localPoint, xf2, clipPoints2[i].v)
                cp.id.set(clipPoints2[i].id)
                if (flip) cp.id.swapFeatures()
                ++pointCount
            }
        }
        manifold.pointCount = pointCount
    }
}
