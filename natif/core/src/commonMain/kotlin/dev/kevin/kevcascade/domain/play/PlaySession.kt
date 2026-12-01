package dev.kevin.kevcascade.domain.play

import dev.kevin.kevcascade.domain.atelier.Editor
import dev.kevin.kevcascade.domain.atelier.KeyboardEdit
import dev.kevin.kevcascade.domain.atelier.Placements
import dev.kevin.kevcascade.domain.model.LevelDef
import dev.kevin.kevcascade.domain.model.Phys
import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.progress.Progression
import dev.kevin.kevcascade.domain.sim.ActorKind
import dev.kevin.kevcascade.domain.sim.Outcome
import dev.kevin.kevcascade.domain.sim.SimEvent
import dev.kevin.kevcascade.domain.sim.Simulation
import kotlin.math.hypot
import kotlin.math.min

/** Atelier (pose des pièces), réaction en cours, ou réaction réussie (en attente du résultat). */
enum class PlayMode { EDIT, RUN, DONE }

/** Ce que la partie écrit dans la progression. */
interface PlayRecorder {
    fun saveDraft(placements: List<Placement>)

    fun recordLaunch()

    /** Enregistre la réussite ; renvoie le nombre d'étoiles. */
    fun recordWin(win: Win): Int
}

/** Une réussite : ce que la partie a accompli et avec quelles pièces (la « carte postale » du niveau). */
data class Win(
    val sparks: Int,
    val totalSparks: Int,
    /** Maillons de la réaction en chaîne. */
    val chain: Int,
    val placements: List<Placement>,
) {
    val pieces: Int get() = placements.size
}

/** Vibrations du jeu web (`navigator.vibrate`) : pose 10 ms, explosion 35 ms, lanterne 20-40-30 ms. */
enum class HapticCue { PLACE, EXPLODE, GOAL }

/** Sons d'interface de l'atelier (mêmes noms que le jeu web). */
enum class UiCue { TAP, PLACE, ROTATE, REMOVE, ERROR, LAUNCH }

/** Ce que la partie demande à l'interface : sons, vibrations, bulles, fenêtre de résultat. */
sealed interface PlayCue {
    data class Ui(
        val cue: UiCue,
    ) : PlayCue

    /** Évènements de la simulation (sons, particules, secousses). */
    data class Sim(
        val events: List<SimEvent>,
    ) : PlayCue

    /** Vibration (si le joueur les a gardées). */
    data class Vibrate(
        val haptic: HapticCue,
    ) : PlayCue

    /** Les effets du plateau (particules, traînée...) repartent de zéro : lancer ou arrêt. */
    data object Reset : PlayCue

    /** La pose est refusée : le plateau d'outils tremble. */
    data object Refused : PlayCue

    /** La tentative a échoué, et pourquoi. */
    data class Failed(
        val reason: FailReason,
    ) : PlayCue

    /** Un maillon de plus dans la réaction : le compteur monte, un « +1 » part de ([x], [y]). */
    data class Link(
        val count: Int,
        val x: Double,
        val y: Double,
        /** Un domino sonne déjà sa propre note : pas de note de chaîne en plus. */
        val domino: Boolean,
    ) : PlayCue

    data class Result(
        val stars: Int,
        val sparks: Int,
        val total: Int,
        val chain: Int,
        val pieces: Int,
        /** Nombre de lancers qu'il a fallu dans cette partie. */
        val attempts: Int,
    ) : PlayCue
}

/** Pièce tenue sous le doigt (glissée depuis le plateau d'outils ou déplacée sur le plateau). */
data class Drag(
    val kind: PieceKind,
    /** Indice de la pièce déplacée ; nul pour une pièce neuve. */
    val index: Int?,
    /** Décalage vers le haut au toucher, pour voir la pièce au-dessus du doigt (m). */
    val lift: Double,
    val grabX: Double,
    val grabY: Double,
    val angle: Double,
    val ghost: Placement?,
    val valid: Boolean,
    /** Le doigt a assez bougé pour que ce soit un glisser (et non un simple toucher). */
    val moved: Boolean,
)

private const val NEAR_GOAL = 1.8
private const val SLOW_NEAR_GOAL = 0.4
private const val SLOW_DONE = 0.6
private const val EASE = 8.0
private const val MAX_FRAME = 0.1

private const val DONE_DELAY = 1.3

/** Après un échec, l'atelier revient en moins d'une seconde : on relance d'un seul toucher. */
private const val FAIL_DELAY = 0.6
private const val GUIDE_MAGNET = 1.3
private const val TRACE_POINTS = 1024
private const val TRACE_SAMPLE = 2
private const val TOUCH_TOL = 0.4
private const val MOUSE_TOL = 0.2

/**
 * Une partie, comme `Play` du jeu web, sans le dessin ni les entrées : l'interface lui passe des
 * coordonnées du monde et le temps écoulé, puis relaie les [PlayCue] (sons, vibrations, résultat).
 * [speed] accélère le temps (parcours automatisés) sans changer la simulation, qui avance toujours par pas fixes.
 */
@Suppress("TooManyFunctions")
class PlaySession(
    val level: LevelDef,
    draft: List<Placement>,
    private val recorder: PlayRecorder,
    private val speed: Double = 1.0,
    private val maxSubsteps: Int = DEFAULT_SUBSTEPS,
    /** Tutoriel guidé : la silhouette de la solution est montrée et la pièce s'y aimante. */
    guided: Boolean = false,
) {
    var mode: PlayMode = PlayMode.EDIT
        private set
    var placements: List<Placement> = draft.toList()
        private set
    var sim: Simulation = Simulation(level, placements)
        private set
    var selected: Int = -1
        private set
    var drag: Drag? = null
        private set

    /** La bulle d'aide du niveau est-elle encore affichée ? */
    var hintVisible: Boolean = level.hint != null
        private set

    /** Augmente à chaque changement visible de l'atelier ou de la partie (pour rafraîchir l'interface). */
    var revision: Long = 0
        private set

    /** Trajectoire fantôme de Lumi avec les pièces posées (ou avec la pièce tenue, pendant un glisser). */
    var preview: TrajectoryPreview = Trajectory.preview(level, placements)
        private set

    /** Maillons de la réaction en cours (ou de la dernière). */
    var chain: Int = 0
        private set

    /** Pourquoi la dernière tentative a échoué ; nul dès le lancer suivant. */
    var lastFail: FailReason? = null
        private set

    /** Chemin de Lumi lors de la dernière tentative ratée, pour corriger le tir. */
    var lastTrace: BallPath = BallPath.EMPTY
        private set

    /** Nombre de lancers depuis l'ouverture du niveau. */
    var attempts: Int = 0
        private set

    /** Pose que le tutoriel guidé montre (la solution du niveau), ou nul. */
    val guideTarget: Placement? = if (guided) level.solution.singleOrNull() else null
    private var guideOver = false

    val guideStep: GuideStep
        get() =
            when {
                guideTarget == null || guideOver || mode != PlayMode.EDIT -> GuideStep.NONE
                guideTarget in placements -> GuideStep.LAUNCH
                else -> GuideStep.DRAG
            }

    private val trace = PathRecorder(TRACE_POINTS)
    private var traceTick = 0
    private var previewFor: Placement? = null
    private var acc = 0.0
    private var timeScale = 1.0
    private var doneTimer = 0.0
    private var failTimer = 0.0
    private val cues = ArrayList<PlayCue>()

    /** Récupère (et vide) ce que la partie demande à l'interface depuis le dernier appel. */
    fun drain(): List<PlayCue> {
        if (cues.isEmpty()) return emptyList()
        val out = cues.toList()
        cues.clear()
        return out
    }

    fun stockLeft(kind: PieceKind): Int = Placements.stockLeft(level, placements, kind)

    /** Indice de la pièce cachée pendant qu'on la déplace (son fantôme la remplace), ou -1. */
    val hiddenIndex: Int get() = drag?.takeIf { it.moved }?.index ?: -1

    private fun changed() {
        revision++
    }

    private fun cue(c: PlayCue) {
        cues.add(c)
    }

    private fun rebuild() {
        sim = Simulation(level, placements)
        refreshPreview()
        recorder.saveDraft(placements)
        changed()
    }

    private fun refreshPreview() {
        preview = Trajectory.preview(level, placements)
        previewFor = null
    }

    // ---------- Boucle ----------

    /** Avance la partie de [dt] secondes (temps réel de l'écran). */
    fun update(dt: Double) {
        if (mode == PlayMode.RUN || mode == PlayMode.DONE) stepSim(dt * speed)
        if (mode == PlayMode.DONE) {
            doneTimer -= dt * speed
            if (doneTimer <= 0 && doneTimer > -1) {
                doneTimer = -2.0
                val stars = Progression.starsFor(true, sim.sparks, sim.totalSparks)
                cue(PlayCue.Result(stars, sim.sparks, sim.totalSparks, chain, placements.size, attempts))
            }
        }
        if (failTimer > 0) {
            failTimer -= dt * speed
            if (failTimer <= 0) stop()
        }
    }

    private fun stepSim(dt: Double) {
        val m = sim.mainBall()
        val goal = sim.actors.firstOrNull { it.kind == ActorKind.GOAL }
        val near = m != null && goal != null && !m.gone && sim.outcome == Outcome.RUNNING && hypot(m.x - goal.x, m.y - goal.y) < NEAR_GOAL
        val target =
            when {
                near -> SLOW_NEAR_GOAL
                mode == PlayMode.DONE -> SLOW_DONE
                else -> 1.0
            }
        timeScale += (target - timeScale) * min(1.0, dt * EASE)
        acc += min(dt, MAX_FRAME * speed) * timeScale
        var n = 0
        while (acc >= Phys.DT && n < maxSubsteps) {
            acc -= Phys.DT
            n++
            val events = sim.step()
            if (events.isNotEmpty()) handleEvents(events)
            recordTrace()
        }
        if (mode == PlayMode.RUN && sim.outcome != Outcome.RUNNING && failTimer <= 0) onOutcome()
    }

    /** Note où passe Lumi, un pas sur deux, pour montrer le chemin d'une tentative ratée. */
    private fun recordTrace() {
        val m = sim.mainBall() ?: return
        if (mode == PlayMode.RUN && !m.gone && traceTick++ % TRACE_SAMPLE == 0) trace.add(m.x, m.y)
    }

    private fun handleEvents(events: List<SimEvent>) {
        cue(PlayCue.Sim(events))
        for (e in events) {
            Chain.linkAt(e)?.let { at ->
                chain++
                cue(PlayCue.Link(chain, at.x, at.y, e is SimEvent.Domino))
                changed()
            }
            when (e) {
                is SimEvent.Spark -> changed()
                is SimEvent.Explode -> cue(PlayCue.Vibrate(HapticCue.EXPLODE))
                is SimEvent.Goal -> cue(PlayCue.Vibrate(HapticCue.GOAL))
                else -> Unit
            }
        }
    }

    private fun onOutcome() {
        if (sim.outcome == Outcome.WON) {
            mode = PlayMode.DONE
            doneTimer = DONE_DELAY
            guideOver = true
            lastTrace = BallPath.EMPTY
            recorder.recordWin(Win(sim.sparks, sim.totalSparks, chain, placements))
        } else {
            val ball = sim.mainBall()
            val reason =
                when {
                    sim.time >= Phys.TIME_LIMIT -> FailReason.TIMEOUT
                    ball == null || ball.gone -> FailReason.FELL
                    else -> FailReason.STOPPED
                }
            lastFail = reason
            lastTrace = trace.build()
            cue(PlayCue.Failed(reason))
            failTimer = FAIL_DELAY
        }
        changed()
    }

    // ---------- Actions ----------

    fun toggleRun() {
        if (mode == PlayMode.EDIT) launch() else stop()
    }

    fun launch() {
        if (mode != PlayMode.EDIT) return
        // Une pièce encore tenue ne doit pas être posée pendant la réaction.
        drag = null
        selected = -1
        sim = Simulation(level, placements)
        cue(PlayCue.Reset)
        sim.launch()
        mode = PlayMode.RUN
        chain = 0
        attempts++
        lastFail = null
        lastTrace = BallPath.EMPTY
        trace.clear()
        traceTick = 0
        acc = 0.0
        timeScale = 1.0
        failTimer = 0.0
        cue(PlayCue.Ui(UiCue.LAUNCH))
        recorder.recordLaunch()
        hintVisible = false
        changed()
    }

    /** Arrête la réaction (ou ferme le résultat pour rejouer) et revient à l'atelier. */
    fun stop() {
        mode = PlayMode.EDIT
        failTimer = 0.0
        doneTimer = 0.0
        cue(PlayCue.Reset)
        sim = Simulation(level, placements)
        refreshPreview()
        changed()
    }

    fun hideHint() {
        if (!hintVisible) return
        hintVisible = false
        changed()
    }

    fun rotateSelected(dir: Int) {
        if (mode != PlayMode.EDIT || selected < 0) return
        val r = Editor.rotatePiece(level, placements, selected, dir)
        if (r.error != null) return cue(PlayCue.Ui(UiCue.ERROR))
        placements = r.placements
        cue(PlayCue.Ui(UiCue.ROTATE))
        rebuild()
    }

    fun removeSelected() {
        if (mode != PlayMode.EDIT || selected < 0) return
        placements = Editor.removePiece(placements, selected)
        selected = -1
        cue(PlayCue.Ui(UiCue.REMOVE))
        rebuild()
    }

    fun clearAll() {
        if (mode != PlayMode.EDIT) return
        placements = emptyList()
        selected = -1
        cue(PlayCue.Ui(UiCue.REMOVE))
        rebuild()
    }

    // ---------- Glisser (coordonnées du monde) ----------

    /** Le doigt prend une pièce du plateau d'outils. */
    fun beginTrayDrag(
        kind: PieceKind,
        x: Double,
        y: Double,
        touch: Boolean,
    ) {
        if (drag != null || mode != PlayMode.EDIT || stockLeft(kind) <= 0) return
        selected = -1
        val d = Drag(kind, null, if (touch) TOUCH_LIFT else 0.0, 0.0, 0.0, KeyboardEdit.defaultAngle(kind), null, false, true)
        drag = withGhost(d, x, y)
        changed()
    }

    /** Le doigt touche le plateau : prend la pièce dessous, ou désélectionne. Renvoie vrai si une pièce est prise. */
    fun pointerDown(
        x: Double,
        y: Double,
        touch: Boolean,
    ): Boolean {
        // Un second doigt ne doit pas voler la pièce déjà tenue par le premier.
        if (mode != PlayMode.EDIT || drag != null) return false
        val i = Editor.hitPiece(placements, x, y, if (touch) TOUCH_TOL else MOUSE_TOL)
        if (i < 0) {
            if (selected >= 0) {
                selected = -1
                changed()
            }
            return false
        }
        val p = placements[i]
        selected = i
        drag = Drag(p.kind, i, 0.0, p.x - x, p.y - y, p.angle, null, true, false)
        cue(PlayCue.Ui(UiCue.TAP))
        changed()
        return true
    }

    /** Le doigt bouge ; [farEnough] : il s'est assez éloigné de son point de départ (seuil en pixels de l'écran). */
    fun pointerMove(
        x: Double,
        y: Double,
        farEnough: Boolean,
    ) {
        val d = drag ?: return
        if (!d.moved && !farEnough) return
        drag = withGhost(d.copy(moved = true), x, y)
        changed()
    }

    /** Le doigt se lève : pose la pièce tenue si elle a été glissée. */
    fun pointerUp() {
        val d = drag ?: return
        drag = null
        if (previewFor != null) refreshPreview()
        changed()
        val ghost = d.ghost
        if (!d.moved || ghost == null || mode != PlayMode.EDIT) return
        val r = Editor.placeAt(level, placements, d.index, ghost)
        if (r.error != null) return refuse()
        placements = r.placements
        selected = d.index ?: (placements.size - 1)
        cue(PlayCue.Ui(UiCue.PLACE))
        cue(PlayCue.Vibrate(HapticCue.PLACE))
        rebuild()
    }

    /** Le geste est annulé par le système : la pièce tenue est lâchée sans être posée. */
    fun pointerCancel() {
        if (drag == null) return
        drag = null
        if (previewFor != null) refreshPreview()
        changed()
    }

    private fun withGhost(
        d: Drag,
        x: Double,
        y: Double,
    ): Drag {
        val c = Editor.snapInZones(level, x + d.grabX, y - d.lift + d.grabY)
        val snapped = Editor.snapped(d.kind, c.x, c.y, d.angle)
        val t = guideTarget
        // Tutoriel guidé : près de la silhouette, la pièce s'y aimante, déjà tournée comme il faut.
        val cand = if (t != null && t.kind == d.kind && hypot(snapped.x - t.x, snapped.y - t.y) <= GUIDE_MAGNET) t else snapped
        val others = placements.filterIndexed { i, _ -> i != d.index }
        val valid = Placements.checkSpot(level, cand, others) == null
        // L'aperçu suit la pièce tenue : la trajectoire se retrace à chaque case traversée.
        if (valid && cand != previewFor) {
            preview = Trajectory.preview(level, others + cand)
            previewFor = cand
        }
        return d.copy(ghost = cand, valid = valid)
    }

    // ---------- Atelier au clavier ----------

    /** Pose une pièce du plateau d'outils sur la première case libre. */
    fun placeFromTray(kind: PieceKind) {
        if (mode != PlayMode.EDIT || drag != null) return
        val spot = KeyboardEdit.freeSpot(level, placements, kind)
        val r = spot?.let { Editor.placeAt(level, placements, null, it) }
        if (r == null || r.error != null) return refuse()
        placements = r.placements
        selected = placements.size - 1
        cue(PlayCue.Ui(UiCue.PLACE))
        hintVisible = false
        rebuild()
    }

    fun nudgeSelected(
        dx: Int,
        dy: Int,
    ) {
        if (mode != PlayMode.EDIT || selected < 0 || drag != null) return
        val r = KeyboardEdit.nudgePiece(level, placements, selected, dx, dy)
        if (r.error != null) return refuse()
        placements = r.placements
        cue(PlayCue.Ui(UiCue.TAP))
        rebuild()
    }

    /** Sélectionne la pièce posée suivante (ou précédente). */
    fun cycleSelected(dir: Int) {
        val n = placements.size
        if (mode != PlayMode.EDIT || n == 0 || drag != null) return
        selected = if (selected < 0) (if (dir > 0) 0 else n - 1) else (selected + dir + n) % n
        cue(PlayCue.Ui(UiCue.TAP))
        changed()
    }

    private fun refuse() {
        cue(PlayCue.Ui(UiCue.ERROR))
        cue(PlayCue.Refused)
    }

    companion object {
        /** Pas de simulation au plus par image (le web en fait au plus 6). */
        const val DEFAULT_SUBSTEPS = 6

        /** Au doigt, la pièce tenue est soulevée de 1,1 m pour rester visible au-dessus du doigt. */
        const val TOUCH_LIFT = 1.1
    }
}
