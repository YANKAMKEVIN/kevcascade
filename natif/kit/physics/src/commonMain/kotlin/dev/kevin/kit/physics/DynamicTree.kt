package dev.kevin.kit.physics

import kotlin.math.max

internal class TreeNode<T>(
    val id: Int,
) {
    val aabb = AABB()
    var userData: T? = null
    var parent: TreeNode<T>? = null
    var child1: TreeNode<T>? = null
    var child2: TreeNode<T>? = null
    var height = -1

    fun isLeaf(): Boolean = child1 == null
}

/**
 * Arbre de boîtes englobantes (phase large), comme `DynamicTree` de planck.js :
 * mêmes coûts d'insertion, même rééquilibrage, mêmes identifiants (jamais réutilisés),
 * même ordre de parcours (pile) — l'ordre des contacts en dépend.
 */
@Suppress("TooManyFunctions")
internal class DynamicTree<T> {
    private var root: TreeNode<T>? = null
    private var lastProxyId = 0
    private val nodes = HashMap<Int, TreeNode<T>>()

    fun getUserData(id: Int): T = nodes.getValue(id).userData as T

    fun getFatAABB(id: Int): AABB = nodes.getValue(id).aabb

    private fun allocateNode(): TreeNode<T> {
        val node = TreeNode<T>(++lastProxyId)
        nodes[node.id] = node
        return node
    }

    private fun freeNode(node: TreeNode<T>) {
        nodes.remove(node.id)
    }

    fun createProxy(
        aabb: AABB,
        userData: T,
    ): Int {
        val node = allocateNode()
        node.aabb.set(aabb)
        node.aabb.extend(Settings.AABB_EXTENSION)
        node.userData = userData
        node.height = 0
        insertLeaf(node)
        return node.id
    }

    fun destroyProxy(id: Int) {
        val node = nodes.getValue(id)
        removeLeaf(node)
        freeNode(node)
    }

    fun moveProxy(
        id: Int,
        aabb: AABB,
        d: Vec2,
    ): Boolean {
        val node = nodes.getValue(id)
        if (node.aabb.contains(aabb)) return false
        removeLeaf(node)
        node.aabb.set(aabb)
        val fat = node.aabb
        fat.extend(Settings.AABB_EXTENSION)
        if (d.x < 0.0) fat.lowerBound.x += d.x * Settings.AABB_MULTIPLIER else fat.upperBound.x += d.x * Settings.AABB_MULTIPLIER
        if (d.y < 0.0) fat.lowerBound.y += d.y * Settings.AABB_MULTIPLIER else fat.upperBound.y += d.y * Settings.AABB_MULTIPLIER
        insertLeaf(node)
        return true
    }

    private fun insertLeaf(leaf: TreeNode<T>) {
        val r = root
        if (r == null) {
            root = leaf
            leaf.parent = null
            return
        }
        val leafAABB = leaf.aabb
        var index: TreeNode<T> = r
        while (!index.isLeaf()) {
            val child1 = index.child1!!
            val child2 = index.child2!!
            val area = index.aabb.getPerimeter()
            val combinedArea = AABB.combinedPerimeter(index.aabb, leafAABB)
            val cost = 2.0 * combinedArea
            val inheritanceCost = 2.0 * (combinedArea - area)
            var cost1 = AABB.combinedPerimeter(leafAABB, child1.aabb) + inheritanceCost
            if (!child1.isLeaf()) cost1 -= child1.aabb.getPerimeter()
            var cost2 = AABB.combinedPerimeter(leafAABB, child2.aabb) + inheritanceCost
            if (!child2.isLeaf()) cost2 -= child2.aabb.getPerimeter()
            if (cost < cost1 && cost < cost2) break
            index = if (cost1 < cost2) child1 else child2
        }
        val sibling = index
        val oldParent = sibling.parent
        val newParent = allocateNode()
        newParent.parent = oldParent
        newParent.userData = null
        newParent.aabb.combine(leafAABB, sibling.aabb)
        newParent.height = sibling.height + 1
        if (oldParent != null) {
            if (oldParent.child1 === sibling) oldParent.child1 = newParent else oldParent.child2 = newParent
        } else {
            root = newParent
        }
        newParent.child1 = sibling
        newParent.child2 = leaf
        sibling.parent = newParent
        leaf.parent = newParent
        var walk = leaf.parent
        while (walk != null) {
            walk = balance(walk)
            val c1 = walk.child1!!
            val c2 = walk.child2!!
            walk.height = 1 + max(c1.height, c2.height)
            walk.aabb.combine(c1.aabb, c2.aabb)
            walk = walk.parent
        }
    }

    private fun removeLeaf(leaf: TreeNode<T>) {
        if (leaf === root) {
            root = null
            return
        }
        val parent = leaf.parent!!
        val grandParent = parent.parent
        val sibling = if (parent.child1 === leaf) parent.child2!! else parent.child1!!
        if (grandParent != null) {
            if (grandParent.child1 === parent) grandParent.child1 = sibling else grandParent.child2 = sibling
            sibling.parent = grandParent
            freeNode(parent)
            var index: TreeNode<T>? = grandParent
            while (index != null) {
                index = balance(index)
                val c1 = index.child1!!
                val c2 = index.child2!!
                index.aabb.combine(c1.aabb, c2.aabb)
                index.height = 1 + max(c1.height, c2.height)
                index = index.parent
            }
        } else {
            root = sibling
            sibling.parent = null
            freeNode(parent)
        }
    }

    @Suppress("LongMethod", "ReturnCount")
    private fun balance(a: TreeNode<T>): TreeNode<T> {
        if (a.isLeaf() || a.height < 2) return a
        val b = a.child1!!
        val c = a.child2!!
        val balance = c.height - b.height
        if (balance > 1) {
            val f = c.child1!!
            val g = c.child2!!
            c.child1 = a
            c.parent = a.parent
            a.parent = c
            val cp = c.parent
            if (cp != null) {
                if (cp.child1 === a) cp.child1 = c else cp.child2 = c
            } else {
                root = c
            }
            if (f.height > g.height) {
                c.child2 = f
                a.child2 = g
                g.parent = a
                a.aabb.combine(b.aabb, g.aabb)
                c.aabb.combine(a.aabb, f.aabb)
                a.height = 1 + max(b.height, g.height)
                c.height = 1 + max(a.height, f.height)
            } else {
                c.child2 = g
                a.child2 = f
                f.parent = a
                a.aabb.combine(b.aabb, f.aabb)
                c.aabb.combine(a.aabb, g.aabb)
                a.height = 1 + max(b.height, f.height)
                c.height = 1 + max(a.height, g.height)
            }
            return c
        }
        if (balance < -1) {
            val d = b.child1!!
            val e = b.child2!!
            b.child1 = a
            b.parent = a.parent
            a.parent = b
            val bp = b.parent
            if (bp != null) {
                if (bp.child1 === a) bp.child1 = b else bp.child2 = b
            } else {
                root = b
            }
            if (d.height > e.height) {
                b.child2 = d
                a.child1 = e
                e.parent = a
                a.aabb.combine(c.aabb, e.aabb)
                b.aabb.combine(a.aabb, d.aabb)
                a.height = 1 + max(c.height, e.height)
                b.height = 1 + max(a.height, d.height)
            } else {
                b.child2 = e
                a.child1 = d
                d.parent = a
                a.aabb.combine(c.aabb, d.aabb)
                b.aabb.combine(a.aabb, e.aabb)
                a.height = 1 + max(c.height, d.height)
                b.height = 1 + max(a.height, e.height)
            }
            return b
        }
        return a
    }

    fun getHeight(): Int = root?.height ?: 0

    /** Parcours en pile (même ordre que planck.js) ; s'arrête si le rappel renvoie faux. */
    fun query(
        aabb: AABB,
        callback: (Int) -> Boolean,
    ) {
        val stack = ArrayList<TreeNode<T>?>()
        stack.add(root)
        while (stack.isNotEmpty()) {
            val node = stack.removeAt(stack.size - 1) ?: continue
            if (AABB.testOverlap(node.aabb, aabb)) {
                if (node.isLeaf()) {
                    if (!callback(node.id)) return
                } else {
                    stack.add(node.child1)
                    stack.add(node.child2)
                }
            }
        }
    }
}

/** Phase large : propose les paires de fixtures dont les boîtes se touchent, comme `BroadPhase` de planck.js. */
internal class BroadPhase<T> {
    private val tree = DynamicTree<T>()

    /** Proxies déplacés ; -1 = retiré (planck.js y met `null`). */
    private val moveBuffer = ArrayList<Int>()

    fun getUserData(proxyId: Int): T = tree.getUserData(proxyId)

    fun testOverlap(
        proxyIdA: Int,
        proxyIdB: Int,
    ): Boolean = AABB.testOverlap(tree.getFatAABB(proxyIdA), tree.getFatAABB(proxyIdB))

    fun getFatAABB(proxyId: Int): AABB = tree.getFatAABB(proxyId)

    fun getTreeHeight(): Int = tree.getHeight()

    fun query(
        aabb: AABB,
        callback: (Int) -> Boolean,
    ) = tree.query(aabb, callback)

    fun createProxy(
        aabb: AABB,
        userData: T,
    ): Int {
        val proxyId = tree.createProxy(aabb, userData)
        moveBuffer.add(proxyId)
        return proxyId
    }

    fun destroyProxy(proxyId: Int) {
        for (i in moveBuffer.indices) if (moveBuffer[i] == proxyId) moveBuffer[i] = NONE
        tree.destroyProxy(proxyId)
    }

    fun moveProxy(
        proxyId: Int,
        aabb: AABB,
        displacement: Vec2,
    ) {
        if (tree.moveProxy(proxyId, aabb, displacement)) moveBuffer.add(proxyId)
    }

    fun touchProxy(proxyId: Int) {
        moveBuffer.add(proxyId)
    }

    /** Dépile les proxies déplacés (du dernier au premier, comme planck.js) et signale les paires. */
    fun updatePairs(addPair: (T, T) -> Unit) {
        while (moveBuffer.isNotEmpty()) {
            val queryProxyId = moveBuffer.removeAt(moveBuffer.size - 1)
            if (queryProxyId == NONE) continue
            val fatAABB = tree.getFatAABB(queryProxyId)
            tree.query(fatAABB) { proxyId ->
                if (proxyId != queryProxyId) {
                    val a = tree.getUserData(minOf(proxyId, queryProxyId))
                    val b = tree.getUserData(maxOf(proxyId, queryProxyId))
                    addPair(a, b)
                }
                true
            }
        }
    }

    private companion object {
        const val NONE = -1
    }
}
