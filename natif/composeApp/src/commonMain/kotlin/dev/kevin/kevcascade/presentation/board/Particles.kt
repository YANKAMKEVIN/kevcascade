package dev.kevin.kevcascade.presentation.board

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class ParticleKind { DOT, SPARK, RING, SMOKE }

/** Une particule du réservoir (réutilisée : aucune allocation en régime établi). */
class Particle {
    var alive = false
    var x = 0.0
    var y = 0.0
    var vx = 0.0
    var vy = 0.0
    var life = 0.0
    var max = 1.0
    var size = 1.0

    /** Couleur ARGB. */
    var color = 0xFFFFFFFF.toInt()
    var gravity = 0.0
    var kind = ParticleKind.DOT
}

/** Réservoir fixe de particules, comme `Particles` du web (pensé pour le mobile). */
class Particles(
    capacity: Int = 520,
    private val rnd: Random = Random.Default,
) {
    val pool: Array<Particle> = Array(capacity) { Particle() }
    private var cursor = 0

    val count: Int get() = pool.count { it.alive }

    @Suppress("LongParameterList")
    fun emit(
        x: Double,
        y: Double,
        n: Int,
        speed: Double,
        life: Double,
        size: Double,
        color: Int,
        gravity: Double = 0.0,
        kind: ParticleKind = ParticleKind.DOT,
        spread: Double = PI * 2,
        dir: Double = 0.0,
    ) {
        repeat(n) {
            val p = pool[cursor]
            cursor = (cursor + 1) % pool.size
            val a = dir + (rnd.nextDouble() - 0.5) * spread
            val s = speed * (0.35 + rnd.nextDouble() * 0.65)
            p.alive = true
            p.x = x
            p.y = y
            p.vx = cos(a) * s
            p.vy = sin(a) * s
            p.max = life * (0.6 + rnd.nextDouble() * 0.4)
            p.life = p.max
            p.size = size * (0.6 + rnd.nextDouble() * 0.6)
            p.color = color
            p.gravity = gravity
            p.kind = kind
        }
    }

    fun update(dt: Double) {
        for (p in pool) {
            if (!p.alive) continue
            p.life -= dt
            if (p.life <= 0) {
                p.alive = false
                continue
            }
            p.vy += p.gravity * dt
            val drag = if (p.kind == ParticleKind.SMOKE) SMOKE_DRAG else DRAG
            p.vx *= drag
            p.vy *= drag
            p.x += p.vx * dt
            p.y += p.vy * dt
        }
    }

    fun clear() {
        for (p in pool) p.alive = false
    }

    private companion object {
        const val DRAG = 0.98
        const val SMOKE_DRAG = 0.9
    }
}
