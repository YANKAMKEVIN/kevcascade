package dev.kevin.kevcascade.presentation.level

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.Postcard
import dev.kevin.kevcascade.domain.play.FailReason
import dev.kevin.kevcascade.domain.play.PlayCue
import dev.kevin.kevcascade.domain.play.PlayMode
import dev.kevin.kevcascade.domain.play.PlayRecorder
import dev.kevin.kevcascade.domain.play.PlaySession
import dev.kevin.kevcascade.domain.play.Win
import dev.kevin.kevcascade.domain.progress.Performance
import dev.kevin.kevcascade.domain.progress.Praises
import dev.kevin.kevcascade.domain.progress.Progression
import dev.kevin.kevcascade.domain.progress.Rewards
import dev.kevin.kevcascade.domain.progress.Streaks
import dev.kevin.kevcascade.domain.usecase.ObserveMetaUseCase
import dev.kevin.kevcascade.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevcascade.domain.usecase.RecordLaunchUseCase
import dev.kevin.kevcascade.domain.usecase.RecordPostcardUseCase
import dev.kevin.kevcascade.domain.usecase.RecordWinUseCase
import dev.kevin.kevcascade.domain.usecase.SaveDraftUseCase
import dev.kevin.kevcascade.domain.usecase.TouchStreakUseCase
import dev.kevin.kevcascade.presentation.AppConfig
import dev.kevin.kevcascade.presentation.DayClock
import dev.kevin.kevcascade.presentation.board.BoardEffects
import dev.kevin.kevcascade.presentation.feedback.GameFeedback
import dev.kevin.kevcascade.presentation.navigation.AppNavigator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.min

/** Ce dont un niveau a besoin (regroupé pour l'injection). */
class LevelDeps(
    val observeProgress: ObserveProgressUseCase,
    val saveDraft: SaveDraftUseCase,
    val recordLaunch: RecordLaunchUseCase,
    val recordWin: RecordWinUseCase,
    val feedback: GameFeedback,
    val navigator: AppNavigator,
    val config: AppConfig,
    val meta: LevelMeta,
)

/** Album et série quotidienne, tenus à jour par les parties. */
class LevelMeta(
    val observe: ObserveMetaUseCase,
    val recordPostcard: RecordPostcardUseCase,
    val touchStreak: TouchStreakUseCase,
    val clock: DayClock,
)

private const val TOAST_SECONDS = 1.6
private const val MAX_FRAME = 0.05
private const val FAST_SPEED = 6.0
private const val FAST_SUBSTEPS = 48

/**
 * Un niveau à l'écran, comme `Play` du web : l'atelier, la réaction, le résultat. La logique vit dans
 * [PlaySession] (domaine) ; ce ViewModel la cadence image par image, relaie sons et vibrations, et tient
 * les effets du plateau. L'écran appelle [frame] à chaque image et lit [frameTick] pour redessiner.
 */
@Suppress("TooManyFunctions")
class LevelViewModel(
    levelId: String,
    private val deps: LevelDeps,
) : ViewModel() {
    private val level = Levels.byId(levelId) ?: Levels.all.first()
    private val fast = deps.config.fast

    val session =
        PlaySession(
            level = level,
            draft =
                deps
                    .observeProgress()
                    .value.drafts[level.id]
                    .orEmpty(),
            recorder = Recorder(),
            speed = if (fast) FAST_SPEED else 1.0,
            maxSubsteps = if (fast) FAST_SUBSTEPS else PlaySession.DEFAULT_SUBSTEPS,
            // Tutoriel guidé : seulement au premier niveau, tant qu'il n'a jamais été réussi.
            guided =
                level.id == Levels.all.first().id &&
                    deps
                        .observeProgress()
                        .value.levels[level.id]
                        ?.solved != true,
        )
    val effects = BoardEffects()

    /** Change à chaque image : l'écran le lit en dessinant le plateau. */
    var frameTick by mutableLongStateOf(0L)
        private set

    private var toastLeft = 0.0
    private var failReason: FailReason? = null
    private var refusals = 0
    private var result: LevelResult? = null
    private var lastRevision = -1L

    private val world = Levels.worlds.first { it.id == level.world }
    private val ui =
        MutableStateFlow(
            LevelUiState(
                id = level.id,
                title = "${level.id} · ${level.name}",
                world = level.world,
                worldName = world.name,
            ),
        )
    val state: StateFlow<LevelUiState> = ui.asStateFlow()

    init {
        deps.feedback.enterWorld(level.world)
        publish()
    }

    private inner class Recorder : PlayRecorder {
        override fun saveDraft(placements: List<Placement>) = deps.saveDraft(level.id, placements)

        override fun recordLaunch() {
            deps.recordLaunch()
            deps.meta.touchStreak(deps.meta.clock.today())
        }

        override fun recordWin(win: Win): Int {
            val stars = deps.recordWin(level.id, win.sparks, win.totalSparks, win.pieces)
            deps.meta.recordPostcard(level.id, Postcard(win.placements, win.chain, stars))
            return stars
        }
    }

    /** Une image : avance la partie et les effets de [dtSeconds] (borné comme sur le web). */
    fun frame(dtSeconds: Double) {
        val dt = min(MAX_FRAME, dtSeconds)
        session.update(dt)
        handleCues()
        effects.advance(dt, session.sim)
        if (toastLeft > 0) {
            toastLeft -= dt * (if (fast) FAST_SPEED else 1.0)
            if (toastLeft <= 0) lastRevision = -1
        }
        publishIfChanged()
        frameTick++
    }

    private fun handleCues() {
        for (c in session.drain()) {
            when (c) {
                is PlayCue.Ui -> deps.feedback.ui(c.cue)
                is PlayCue.Sim -> {
                    effects.onEvents(c.events)
                    deps.feedback.events(c.events)
                }
                is PlayCue.Vibrate -> deps.feedback.haptic(c.haptic)
                PlayCue.Reset -> effects.reset()
                PlayCue.Refused -> refusals++
                is PlayCue.Failed -> {
                    toastLeft = TOAST_SECONDS
                    failReason = c.reason
                }
                is PlayCue.Link -> {
                    effects.onLink(c.x, c.y)
                    deps.feedback.link(c.count, note = !c.domino)
                }
                is PlayCue.Result -> result = resultOf(c)
            }
            lastRevision = -1
        }
    }

    /** La fenêtre de victoire : félicitation, album du monde et série en cours. */
    private fun resultOf(c: PlayCue.Result): LevelResult {
        val meta = deps.meta
        return LevelResult(
            stars = c.stars,
            sparks = c.sparks,
            total = c.total,
            chain = c.chain,
            praise = Praises.of(Levels.indexOf(level.id), Performance(c.stars, c.sparks, c.total, c.chain, c.attempts)),
            reward = Rewards.after(deps.observeProgress().value, level.id),
            streak = Streaks.alive(meta.observe().value.streak, meta.clock.today()),
        )
    }

    private fun publishIfChanged() {
        if (session.revision != lastRevision) publish()
    }

    private fun publish() {
        lastRevision = session.revision
        val s = session
        ui.value =
            ui.value.copy(
                mode = s.mode,
                tray =
                    PieceKind.entries.filter { level.stock(it) > 0 }.map {
                        val left = s.stockLeft(it)
                        TrayPiece(it, left, left <= 0 || s.mode != PlayMode.EDIT)
                    },
                selection = s.selected >= 0,
                hasPieces = s.placements.isNotEmpty(),
                sparks = s.sim.sparks,
                totalSparks = s.sim.totalSparks,
                hint = level.hint?.takeIf { s.hintVisible },
                toast = toastLeft > 0,
                failReason = failReason,
                relaunch = s.lastFail != null && s.mode == PlayMode.EDIT,
                chain = s.chain,
                guide = s.guideStep,
                refusals = refusals,
                result = result,
            )
    }

    /** Applique une action de l'atelier puis relaie aussitôt ses sons et l'état. */
    private inline fun act(block: PlaySession.() -> Unit) {
        session.block()
        handleCues()
        publish()
    }

    fun toggleRun() = act { toggleRun() }

    fun rotate(dir: Int) = act { rotateSelected(dir) }

    fun remove() = act { removeSelected() }

    fun clear() = act { clearAll() }

    fun hideHint() = act { hideHint() }

    fun placeFromTray(kind: PieceKind) = act { placeFromTray(kind) }

    fun nudge(
        dx: Int,
        dy: Int,
    ) = act { nudgeSelected(dx, dy) }

    fun cycle(dir: Int) = act { cycleSelected(dir) }

    fun beginTrayDrag(
        kind: PieceKind,
        x: Double,
        y: Double,
        touch: Boolean,
    ) = act { beginTrayDrag(kind, x, y, touch) }

    /** Renvoie vrai si le doigt a pris une pièce (le geste lui appartient alors). */
    fun pointerDown(
        x: Double,
        y: Double,
        touch: Boolean,
    ): Boolean {
        val taken = session.pointerDown(x, y, touch)
        handleCues()
        publish()
        return taken
    }

    fun pointerMove(
        x: Double,
        y: Double,
        farEnough: Boolean,
    ) = act { pointerMove(x, y, farEnough) }

    fun pointerUp() = act { pointerUp() }

    fun pointerCancel() = act { pointerCancel() }

    /** « Rejouer » : ferme le résultat et revient à l'atelier avec les mêmes pièces. */
    fun retry() {
        result = null
        act { stop() }
    }

    /** « Suivant » : niveau suivant, ou la carte après le dernier. */
    fun next() {
        val n = Progression.nextLevelId(level.id)
        if (n != null) deps.navigator.openLevel(n) else deps.navigator.exitToMap()
    }

    fun exit() = deps.navigator.exitToMap()
}
