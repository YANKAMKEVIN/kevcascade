package dev.kevin.kit.physics

/**
 * Monde physique, comme `World` de planck.js 1.5 avec ses réglages par défaut
 * (sommeil, démarrage à chaud, physique continue et solveur par blocs actifs).
 * Les listes de corps, joints et contacts sont tenues dans le même ordre que planck.js
 * (insertion en tête) pour obtenir exactement les mêmes résultats.
 */
@Suppress("TooManyFunctions")
class World(
    gravity: Vec2 = Vec2.zero(),
) {
    internal val broadPhase = BroadPhase<FixtureProxy>()
    private val solver = Solver(this)
    private val step = TimeStep()
    internal var bodyList: Body? = null
    internal var jointList: Joint? = null
    internal var contactList: Contact? = null
    internal var stepComplete = true
    internal val allowSleep = true
    internal val gravity: Vec2 = gravity.copy()
    internal var newFixture = false
    private var locked = false
    private val warmStarting = true
    private val continuousPhysics = true
    private val blockSolve = true
    private val beginContactListeners = ArrayList<(Contact) -> Unit>()

    var bodyCount = 0
        private set
    var contactCount = 0
        private set

    fun getBodyList(): Body? = bodyList

    fun getContactList(): Contact? = contactList

    fun isLocked(): Boolean = locked

    fun setGravity(g: Vec2) {
        gravity.set(g)
    }

    /** Équivalent de `world.on('begin-contact', listener)`. */
    fun onBeginContact(listener: (Contact) -> Unit) {
        beginContactListeners.add(listener)
    }

    internal fun beginContact(contact: Contact) {
        for (l in beginContactListeners.toList()) l(contact)
    }

    @Suppress("UnusedParameter", "EmptyFunctionBlock")
    internal fun endContact(contact: Contact) {
        // Le jeu n'écoute pas la fin des contacts.
    }

    fun createBody(def: BodyDef = BodyDef()): Body {
        check(!locked) { "Monde verrouillé" }
        val body = Body(this, def)
        body.prev = null
        body.next = bodyList
        bodyList?.prev = body
        bodyList = body
        ++bodyCount
        return body
    }

    /** Détruit un corps, ses joints, ses contacts et ses fixtures. Sans effet pendant un pas. */
    fun destroyBody(b: Body): Boolean {
        if (locked || b.destroyed) return false
        var je = b.jointList
        while (je != null) {
            val je0 = je
            je = je.next
            destroyJoint(je0.joint)
            b.jointList = je
        }
        b.jointList = null
        var ce = b.contactList
        while (ce != null) {
            val ce0 = ce
            ce = ce.next
            destroyContact(ce0.contact)
            b.contactList = ce
        }
        b.contactList = null
        var f = b.fixtureList
        while (f != null) {
            val f0 = f
            f = f.next
            f0.destroyProxies(broadPhase)
            b.fixtureList = f
        }
        b.fixtureList = null
        b.prev?.next = b.next
        b.next?.prev = b.prev
        if (b === bodyList) bodyList = b.next
        b.destroyed = true
        --bodyCount
        return true
    }

    fun <J : Joint> createJoint(joint: J): J {
        check(!locked) { "Monde verrouillé" }
        joint.prev = null
        joint.next = jointList
        jointList?.prev = joint
        jointList = joint
        linkEdge(joint.edgeA, joint.bodyA, joint.bodyB)
        linkEdge(joint.edgeB, joint.bodyB, joint.bodyA)
        if (!joint.collideConnected) {
            var edge = joint.bodyB.contactList
            while (edge != null) {
                if (edge.other === joint.bodyA) edge.contact.filterFlag = true
                edge = edge.next
            }
        }
        return joint
    }

    private fun linkEdge(
        edge: JointEdge,
        owner: Body,
        other: Body,
    ) {
        edge.other = other
        edge.prev = null
        edge.next = owner.jointList
        owner.jointList?.prev = edge
        owner.jointList = edge
    }

    private fun destroyJoint(joint: Joint) {
        joint.prev?.next = joint.next
        joint.next?.prev = joint.prev
        if (joint === jointList) jointList = joint.next
        val bodyA = joint.bodyA
        val bodyB = joint.bodyB
        bodyA.setAwake(true)
        bodyB.setAwake(true)
        unlinkEdge(joint.edgeA, bodyA)
        unlinkEdge(joint.edgeB, bodyB)
        if (!joint.collideConnected) {
            var edge = bodyB.contactList
            while (edge != null) {
                if (edge.other === bodyA) edge.contact.filterFlag = true
                edge = edge.next
            }
        }
    }

    private fun unlinkEdge(
        edge: JointEdge,
        owner: Body,
    ) {
        edge.prev?.next = edge.next
        edge.next?.prev = edge.prev
        if (edge === owner.jointList) owner.jointList = edge.next
        edge.prev = null
        edge.next = null
    }

    /** Avance la simulation d'un pas, dans le même ordre que `World.step` de planck.js. */
    fun step(
        timeStep: Double,
        velocityIterations: Int,
        positionIterations: Int,
    ) {
        if (newFixture) {
            findNewContacts()
            newFixture = false
        }
        locked = true
        step.reset(timeStep)
        step.velocityIterations = velocityIterations
        step.positionIterations = positionIterations
        step.warmStarting = warmStarting
        step.blockSolve = blockSolve
        updateContacts()
        if (stepComplete && timeStep > 0.0) {
            solver.solveWorld(step)
            var b = bodyList
            while (b != null) {
                if (b.islandFlag && !b.isStatic()) b.synchronizeFixtures()
                b = b.next
            }
            findNewContacts()
        }
        if (continuousPhysics && timeStep > 0.0) solver.solveWorldTOI(step)
        clearForces()
        locked = false
    }

    private fun clearForces() {
        var b = bodyList
        while (b != null) {
            b.force.setZero()
            b.torque = 0.0
            b = b.next
        }
    }

    internal fun findNewContacts() {
        broadPhase.updatePairs { proxyA, proxyB -> createContact(proxyA, proxyB) }
    }

    @Suppress("ReturnCount")
    private fun createContact(
        proxyA: FixtureProxy,
        proxyB: FixtureProxy,
    ) {
        val fixtureA = proxyA.fixture
        val fixtureB = proxyB.fixture
        val bodyA = fixtureA.body ?: return
        val bodyB = fixtureB.body ?: return
        if (bodyA === bodyB) return
        var edge = bodyB.contactList
        while (edge != null) {
            if (edge.other === bodyA) {
                val fA = edge.contact.fixtureA
                val fB = edge.contact.fixtureB
                if (fA === fixtureA && fB === fixtureB) return
                if (fA === fixtureB && fB === fixtureA) return
            }
            edge = edge.next
        }
        if (!bodyB.shouldCollide(bodyA)) return
        if (!fixtureB.shouldCollide(fixtureA)) return
        val contact = Contact.create(fixtureA, fixtureB) ?: return
        contact.prev = null
        val head = contactList
        if (head != null) {
            contact.next = head
            head.prev = contact
        }
        contactList = contact
        ++contactCount
    }

    private fun updateContacts() {
        var nextC = contactList
        while (nextC != null) {
            val c = nextC
            nextC = c.next
            val fixtureA = c.fixtureA
            val fixtureB = c.fixtureB
            val bodyA = fixtureA.body!!
            val bodyB = fixtureB.body!!
            if (c.filterFlag) {
                if (!bodyB.shouldCollide(bodyA) || !fixtureB.shouldCollide(fixtureA)) {
                    destroyContact(c)
                    continue
                }
                c.filterFlag = false
            }
            val activeA = bodyA.isAwake() && !bodyA.isStatic()
            val activeB = bodyB.isAwake() && !bodyB.isStatic()
            if (!activeA && !activeB) continue
            val overlap = broadPhase.testOverlap(fixtureA.proxy.proxyId, fixtureB.proxy.proxyId)
            if (!overlap) {
                destroyContact(c)
                continue
            }
            c.update(this)
        }
    }

    internal fun destroyContact(contact: Contact) {
        contact.prev?.next = contact.next
        contact.next?.prev = contact.prev
        if (contact === contactList) contactList = contact.next
        Contact.destroy(contact, this)
        --contactCount
    }
}
