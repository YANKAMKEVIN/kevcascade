package dev.kevin.kevcascade.presentation.board

import dev.kevin.kevcascade.domain.sim.ActorKind
import dev.kevin.kevcascade.domain.sim.SimEvent
import dev.kevin.kevcascade.domain.sim.Simulation
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/** Couleurs des effets (ARGB), reprises du rendu web. */
@Suppress("MagicNumber")
object FxColors {
    const val PAPER = 0xFFF4E6C8.toInt()
    const val HONEY_LIGHT = 0xFFE6B070.toInt()
    const val CORAL = 0xFFFF6B5B.toInt()
    const val TEAL = 0xFF4FD1C5.toInt()
    const val LUMI = 0xFFFFCF5A.toInt()
    const val GATE_DUST = 0xFF8A6A50.toInt()
    const val BLAST = 0xFFFFD27A.toInt()
    const val BLAST_SMOKE = 0x805A506E.toInt()
    const val BLAST_RING = 0xFFFFE9B0.toInt()
    const val SPARK_RING = 0xFFFFF2B0.toInt()
    const val LOST_SMOKE = 0x80A0AAD2.toInt()
}

/**
 * « Jus » visuel du plateau, comme `Renderer` du web : particules, secousse, éclair, traînée de Lumi,
 * ressorts écrasés, portes qui s'ouvrent, lanterne qui s'allume. État pur, avancé une fois par image.
 */
@Suppress("MagicNumber", "TooManyFunctions")
class BoardEffects(
    private val rnd: Random = Random.Default,
    /** Taille de la réserve de particules (une carte postale figée n'en a pas besoin). */
    particleCapacity: Int = 520,
) {
    val particles = Particles(particleCapacity, rnd)

    /** Les « +1 » de la chaîne qui volent du maillon jusqu'au compteur. */
    val motes: Array<LinkMote> = Array(MOTES) { LinkMote() }

    /** Battement du compteur de chaîne : 1 quand un « +1 » arrive, puis retombe. */
    var linkPulse = 0.0
        private set

    /** Temps de l'animation (pulsations, hélices, flammes), en secondes. */
    var time = 0.0
        private set
    var shake = 0.0
        private set
    var flash = 0.0
        private set

    /** Lanterne allumée, de 0 à 1. */
    var goalLit = 0.0
        private set

    /** Décalage de la secousse de cette image (en mètres). */
    var shakeX = 0.0
        private set
    var shakeY = 0.0
        private set

    private val trailXY = DoubleArray(TRAIL * 2)
    private var trailHead = 0

    /** Nombre de points de la traînée. */
    var trailLength = 0
        private set

    private val squash = HashMap<Int, Double>()
    private val squashDrawn = HashMap<Int, Double>()
    private val gateOpen = HashMap<Int, Double>()
    private val springHits = ArrayList<Pair<Double, Double>>()

    fun reset() {
        particles.clear()
        for (m in motes) m.alive = false
        linkPulse = 0.0
        trailLength = 0
        shake = 0.0
        flash = 0.0
        squash.clear()
        squashDrawn.clear()
        gateOpen.clear()
        goalLit = 0.0
        springHits.clear()
    }

    /** Écrasement du ressort à dessiner (0 à 1). */
    fun squashOf(uid: Int): Double = squashDrawn[uid] ?: 0.0

    /** Ouverture de la porte à dessiner (0 fermée, 1 disparue). */
    fun gateOpenOf(uid: Int): Double = gateOpen[uid] ?: 0.0

    /** i-ème point de la traînée, du plus ancien (0) au plus récent. */
    fun trailX(i: Int): Double = trailXY[slot(i)]

    fun trailY(i: Int): Double = trailXY[slot(i) + 1]

    private fun slot(i: Int) = ((trailHead - trailLength + i + TRAIL) % TRAIL) * 2

    /** Un maillon de la chaîne en ([x], [y]) : un « +1 » part vers le compteur. */
    fun onLink(
        x: Double,
        y: Double,
    ) {
        val m = motes.firstOrNull { !it.alive } ?: motes.minBy { 1 - it.t }
        m.alive = true
        m.t = 0.0
        m.x0 = x
        m.y0 = y
    }

    private fun advanceMotes(dt: Double) {
        linkPulse = max(0.0, linkPulse - dt * 4)
        for (m in motes) {
            if (!m.alive) continue
            m.t += dt / MOTE_SECONDS
            if (m.t >= 1.0) {
                m.alive = false
                linkPulse = 1.0
            }
        }
    }

    /** Transforme les évènements de la simulation en particules et secousses. */
    @Suppress("CyclomaticComplexMethod", "LongMethod")
    fun onEvents(events: List<SimEvent>) {
        val p = particles
        for (e in events) {
            when (e) {
                is SimEvent.Impact ->
                    if (e.speed > 3) {
                        p.emit(e.x, e.y, min(10, jsRound(e.speed)), 1.6, 0.45, 0.05, FxColors.PAPER, gravity = 4.0)
                    }
                is SimEvent.Domino ->
                    p.emit(e.x, e.y + 0.5, 5, 1.2, 0.5, 0.06, FxColors.HONEY_LIGHT, gravity = 3.0, kind = ParticleKind.SMOKE)
                is SimEvent.Button ->
                    p.emit(e.x, e.y - 0.2, 14, 2.4, 0.6, 0.05, FxColors.CORAL, kind = ParticleKind.SPARK, spread = PI, dir = -PI / 2)
                is SimEvent.Gate ->
                    p.emit(e.x, e.y, 18, 1.8, 0.8, 0.09, FxColors.GATE_DUST, gravity = 5.0, kind = ParticleKind.SMOKE)
                is SimEvent.Release -> p.emit(e.x, e.y, 10, 1.5, 0.5, 0.05, FxColors.TEAL, kind = ParticleKind.SPARK)
                is SimEvent.Explode -> {
                    p.emit(e.x, e.y, 60, 7.0, 0.7, 0.07, FxColors.BLAST, gravity = 6.0, kind = ParticleKind.SPARK)
                    p.emit(e.x, e.y, 22, 2.2, 1.4, 0.35, FxColors.BLAST_SMOKE, kind = ParticleKind.SMOKE)
                    p.emit(e.x, e.y, 1, 0.0, 0.35, 3.2, FxColors.BLAST_RING, kind = ParticleKind.RING)
                    shake = max(shake, 0.32)
                    flash = max(flash, 0.35)
                }
                is SimEvent.Spring -> {
                    p.emit(e.x, e.y - 0.2, 10, 2.5, 0.4, 0.05, FxColors.CORAL, kind = ParticleKind.SPARK, spread = 1.4, dir = -PI / 2)
                    springHits.add(e.x to e.y)
                }
                is SimEvent.Spark -> {
                    p.emit(e.x, e.y, 30, 3.5, 0.8, 0.06, FxColors.LUMI, kind = ParticleKind.SPARK)
                    p.emit(e.x, e.y, 1, 0.0, 0.4, 1.2, FxColors.SPARK_RING, kind = ParticleKind.RING)
                }
                is SimEvent.Goal -> {
                    p.emit(e.x, e.y, 90, 6.0, 1.4, 0.07, FxColors.LUMI, gravity = 2.0, kind = ParticleKind.SPARK)
                    p.emit(e.x, e.y, 1, 0.0, 0.6, 4.0, FxColors.SPARK_RING, kind = ParticleKind.RING)
                    flash = 0.6
                    shake = max(shake, 0.12)
                }
                is SimEvent.Lost -> p.emit(e.x, e.y, 12, 1.5, 0.6, 0.12, FxColors.LOST_SMOKE, kind = ParticleKind.SMOKE)
                else -> Unit
            }
        }
    }

    /** Avance les effets d'une image (dans l'ordre du `frame` web). */
    fun advance(
        dt: Double,
        sim: Simulation,
    ) {
        time += dt
        particles.update(dt)
        advanceMotes(dt)
        shake = max(0.0, shake - dt * 1.2)
        flash = max(0.0, flash - dt * 1.6)
        shakeX = (rnd.nextDouble() - 0.5) * shake * 0.6
        shakeY = (rnd.nextDouble() - 0.5) * shake * 0.6
        for (a in sim.actors) {
            when (a.kind) {
                ActorKind.GOAL -> if (a.on) goalLit = min(1.0, goalLit + dt * 2.5)
                ActorKind.SPRING -> {
                    var sq = squash[a.uid] ?: 0.0
                    if (springHits.any { abs(it.first - a.x) < 0.01 && abs(it.second - a.y) < 0.01 }) sq = 1.0
                    squashDrawn[a.uid] = sq
                    squash[a.uid] = max(0.0, sq - dt * 4)
                }
                ActorKind.GATE -> gateOpen[a.uid] = if (a.on) min(1.0, (gateOpen[a.uid] ?: 0.0) + dt * 3) else 0.0
                else -> Unit
            }
        }
        springHits.clear()
        advanceTrail(sim)
    }

    private fun advanceTrail(sim: Simulation) {
        val m = sim.mainBall()
        if (m == null || !sim.launched) {
            trailLength = 0
            return
        }
        if (!m.gone) {
            trailXY[trailHead * 2] = m.x
            trailXY[trailHead * 2 + 1] = m.y
            trailHead = (trailHead + 1) % TRAIL
            trailLength = min(TRAIL, trailLength + 1)
        } else if (trailLength > 0) {
            trailLength--
        }
    }

    companion object {
        const val TRAIL = 26
        const val MOTES = 12

        /** Durée du vol d'un « +1 » (s) : assez court pour que le compteur suive la réaction. */
        const val MOTE_SECONDS = 0.4

        /** Où est le compteur de chaîne sur le plateau (m) : en haut, au centre. */
        const val COUNTER_X = 5.0
        const val COUNTER_Y = 0.7

        /** `Math.round` de JavaScript (arrondi vers +∞ à 0,5). */
        private fun jsRound(v: Double): Int = kotlin.math.floor(v + 0.5).roundToInt()
    }
}

/** Un « +1 » en vol : parti de ([x0], [y0]), il arrive au compteur quand [t] atteint 1. */
class LinkMote {
    var alive = false
    var t = 0.0
    var x0 = 0.0
    var y0 = 0.0

    /** Avancée adoucie : départ vif, arrivée douce. */
    private val eased: Double get() = 1 - (1 - t) * (1 - t)

    val x: Double get() = x0 + (BoardEffects.COUNTER_X - x0) * eased

    /** Le vol s'arrondit vers le haut, comme une étincelle soufflée. */
    val y: Double get() = y0 + (BoardEffects.COUNTER_Y - y0) * eased - kotlin.math.sin(t * PI) * 0.6
}
