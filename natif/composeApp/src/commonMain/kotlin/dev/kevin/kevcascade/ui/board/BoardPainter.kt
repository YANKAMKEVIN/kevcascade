package dev.kevin.kevcascade.ui.board

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import dev.kevin.kevcascade.domain.model.LevelDef
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.WORLD_H
import dev.kevin.kevcascade.domain.model.WORLD_W
import dev.kevin.kevcascade.domain.model.WorldId
import dev.kevin.kevcascade.domain.model.pieceSize
import dev.kevin.kevcascade.domain.play.BallPath
import dev.kevin.kevcascade.domain.play.Drag
import dev.kevin.kevcascade.domain.play.TrajectoryPreview
import dev.kevin.kevcascade.domain.sim.ActorKind
import dev.kevin.kevcascade.domain.sim.Simulation
import dev.kevin.kevcascade.presentation.board.BoardCamera
import dev.kevin.kevcascade.presentation.board.BoardEffects
import dev.kevin.kevcascade.presentation.board.ParticleKind
import dev.kevin.kevcascade.ui.theme.worldTint
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Ce que le plateau dessine à cette image. */
class BoardFrame(
    val level: LevelDef,
    val sim: Simulation,
    val editing: Boolean,
    val selected: Int,
    val drag: Drag?,
    val hiddenIndex: Int,
    val effects: BoardEffects,
    /** Aides de l'atelier (trajectoire fantôme, trace, tutoriel) ; nul pour une scène figée. */
    val aids: BoardAids? = null,
)

/** Ce que l'atelier montre en plus des objets pour aider le joueur. */
class BoardAids(
    val preview: TrajectoryPreview,
    /** Chemin de la dernière tentative ratée. */
    val trace: BallPath,
    /** Silhouette du tutoriel guidé où poser la pièce, ou nul. */
    val guideTarget: Placement?,
)

private val ORIGIN = Offset.Zero
private const val TRAIL_STYLES = 16
private val W = WORLD_W.toFloat()
private val H = WORLD_H.toFloat()

/**
 * Rendu du plateau, repris de `Renderer.frame` du web : décor du monde, zones de pose qui pulsent,
 * objets, sélection, traînée de Lumi, particules, fantôme de la pièce tenue. Une seule passe, sans
 * allocation par objet (les dégradés mis à part).
 */
@Suppress("MagicNumber", "TooManyFunctions")
class BoardPainter(
    private val sprites: Sprites,
) {
    private val entities = EntityPainter(sprites)
    private val guides = GuidePainter()
    private val look = Look()
    private val trailColors = Array(TRAIL_STYLES) { i -> Color(255, 200, 90).copy(alpha = (i / 15f) * 0.45f) }
    private val dash = floatArrayOf(0.18f, 0.12f)
    private val selDash = floatArrayOf(0.12f, 0.08f)

    fun DrawScope.paint(
        f: BoardFrame,
        cam: BoardCamera,
    ) {
        val fx = f.effects
        val time = fx.time.toFloat()
        val k = cam.scale
        entities.pxPerUnit = k
        withTransform({
            translate(cam.ox + (fx.shakeX * k).toFloat(), cam.oy + (fx.shakeY * k).toFloat())
            scale(k, k, ORIGIN)
        }) {
            paintBoardBackground(f.level.world)
            if (f.editing) paintZones(f.level, time)
            val aids = f.aids?.takeIf { f.editing }
            if (aids != null) with(guides) { paintTrace(aids.trace) }
            paintActors(f, time)
            paintTrail(fx)
            paintParticles(fx)
            with(guides) {
                paintMotes(fx)
                if (aids != null) {
                    paintPreview(aids.preview, time)
                    aids.guideTarget?.let { paintSilhouette(it, time) }
                }
            }
            f.drag?.let { d -> d.ghost?.let { paintGhost(d, time) } }
            // La main du tutoriel passe au-dessus de tout, et s'efface dès qu'un doigt tient une pièce.
            if (aids?.guideTarget != null && f.drag == null) with(guides) { paintDragHand(aids.guideTarget, time) }
        }
    }

    /** Fond du plateau : l'illustration du monde assombrie, la lueur du monde, le cadre doré. */
    private fun DrawScope.paintBoardBackground(world: WorldId) {
        val tint = worldTint(world)
        clipRect(0f, 0f, W, H) {
            val img = sprites.fond(world)
            if (img.width > 1) {
                val r = max(W / img.width, H / img.height)
                val iw = img.width * r
                val ih = img.height * r
                withTransform({ translate(W / 2, H / 2) }) { drawSprite(img, iw, ih, entities.pxPerUnit) }
                drawRect(Color(12, 14, 32).copy(alpha = 0.38f), ORIGIN, Size(W, H))
            } else {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF22284A), Color(0xFF1A1530)), 0f, H), ORIGIN, Size(W, H))
            }
            val glowCenter = Offset(2f, 1.5f)
            drawRect(
                Brush.radialGradient(0f to tint.glow, 0.5f / 12f to tint.glow, 1f to Color.Transparent, center = glowCenter, radius = 12f),
                ORIGIN,
                Size(W, H),
            )
        }
        drawRect(Color(217, 164, 65).copy(alpha = 0.55f), Offset(-0.03f, -0.03f), Size(W + 0.06f, H + 0.06f), style = Stroke(0.06f))
    }

    private fun DrawScope.paintZones(
        level: LevelDef,
        time: Float,
    ) {
        val pulse = 0.5f + sin(time * 2.4f) * 0.15f
        val effect = PathEffect.dashPathEffect(dash, time * 0.4f)
        for (z in level.zones) {
            val o = Offset(z.x.toFloat(), z.y.toFloat())
            val s = Size(z.w.toFloat(), z.h.toFloat())
            drawRect(Color(79, 209, 197).copy(alpha = 0.1f + pulse * 0.08f), o, s)
            drawRect(Color(120, 240, 225).copy(alpha = min(1f, 0.55f + pulse * 0.3f)), o, s, style = Stroke(0.04f, pathEffect = effect))
        }
    }

    private fun DrawScope.paintActors(
        f: BoardFrame,
        time: Float,
    ) {
        val fx = f.effects
        var placedIdx = -1
        for (a in f.sim.actors) {
            if (a.placed) placedIdx++
            if (a.placed && placedIdx == f.hiddenIndex) continue
            if (a.gone && a.kind != ActorKind.GOAL && a.kind != ActorKind.GATE) continue
            look.uid = a.uid
            look.kind = a.kind
            look.w = a.w.toFloat()
            look.h = a.h.toFloat()
            look.r = a.r.toFloat()
            look.x = a.x.toFloat()
            look.y = a.y.toFloat()
            look.angle = a.angle.toFloat()
            look.on = a.on
            look.main = a.main
            look.held = a.heldBy != null
            withTransform({ translate(look.x, look.y) }) {
                if (a.kind == ActorKind.SEESAW) with(entities) { drawSeesawStand(look, time) }
                withTransform({ rotate(look.angle, ORIGIN) }) {
                    with(entities) {
                        drawOne(look, time, fx.squashOf(a.uid).toFloat(), fx.gateOpenOf(a.uid).toFloat(), fx.goalLit.toFloat())
                    }
                }
            }
            if (a.placed && f.editing && placedIdx == f.selected) paintSelection(look, time)
        }
    }

    private fun DrawScope.paintSelection(
        a: Look,
        time: Float,
    ) {
        withTransform({
            translate(a.x, a.y)
            rotate(a.angle, ORIGIN)
        }) {
            drawRect(
                Color(255, 246, 216).copy(alpha = (0.6f + sin(time * 6f) * 0.3f).coerceIn(0f, 1f)),
                Offset(-a.w / 2 - 0.12f, -a.h / 2 - 0.12f),
                Size(a.w + 0.24f, a.h + 0.24f),
                style = Stroke(0.05f, pathEffect = PathEffect.dashPathEffect(selDash)),
            )
        }
    }

    private fun DrawScope.paintTrail(fx: BoardEffects) {
        val n = fx.trailLength
        if (n < 2) return
        for (i in 1 until n) {
            val t = i.toFloat() / n
            val color = trailColors[min(TRAIL_STYLES - 1, (t * (TRAIL_STYLES - 1)).roundToInt())]
            drawLine(
                color,
                Offset(fx.trailX(i - 1).toFloat(), fx.trailY(i - 1).toFloat()),
                Offset(fx.trailX(i).toFloat(), fx.trailY(i).toFloat()),
                strokeWidth = 0.08f + t * 0.32f,
                cap = StrokeCap.Round,
                blendMode = BlendMode.Plus,
            )
        }
    }

    private fun DrawScope.paintParticles(fx: BoardEffects) {
        for (p in fx.particles.pool) {
            if (!p.alive) continue
            val t = (p.life / p.max).toFloat()
            val c = Color(p.color)
            val center = Offset(p.x.toFloat(), p.y.toFloat())
            val size = p.size.toFloat()
            when (p.kind) {
                ParticleKind.RING ->
                    drawCircle(
                        c.copy(alpha = c.alpha * t * 0.8f),
                        size * (1 - t) + 0.1f,
                        center,
                        style = Stroke(0.08f * t + 0.01f),
                    )
                ParticleKind.SMOKE -> drawCircle(c.copy(alpha = c.alpha * t * 0.6f), size * (1.6f - t), center)
                else -> drawCircle(c.copy(alpha = c.alpha * t), size * (0.4f + t * 0.6f), center, blendMode = BlendMode.Plus)
            }
        }
    }

    private fun DrawScope.paintGhost(
        d: Drag,
        time: Float,
    ) {
        val p = d.ghost ?: return
        val s = pieceSize(p.kind)
        look.uid = -1
        look.kind = ActorKind.of(p.kind)
        look.w = s.w.toFloat()
        look.h = s.h.toFloat()
        look.r = 0f
        look.x = p.x.toFloat()
        look.y = p.y.toFloat()
        look.angle = p.angle.toFloat()
        look.on = true
        look.main = false
        look.held = false
        withTransform({
            translate(look.x, look.y)
            rotate(look.angle, ORIGIN)
        }) {
            with(entities) { drawOne(look, time, 0f, 0f, 0f) }
            drawRect(
                if (d.valid) GuideColors.Valid.copy(alpha = 0.9f) else GuideColors.Stop.copy(alpha = 0.95f),
                Offset(-look.w / 2 - 0.1f, -look.h / 2 - 0.1f),
                Size(look.w + 0.2f, look.h + 0.2f),
                style = Stroke(if (d.valid) 0.05f else 0.08f),
            )
            // Pose refusée : une croix en plus du rouge, pour qui distingue mal les couleurs.
            if (!d.valid) with(guides) { paintCross(0f, 0f, 0.22f, GuideColors.Stop, 0.09f) }
        }
    }
}

/** Fond d'écran derrière le plateau : ciel du monde, illustration voilée, vignette sombre. */
@Suppress("MagicNumber")
fun DrawScope.paintBackdrop(
    sprites: Sprites,
    world: WorldId,
) {
    val tint = worldTint(world)
    drawRect(tint.sky)
    val img = sprites.fond(world)
    if (img.width > 1) {
        val r = max(size.width / img.width, size.height / img.height)
        withTransform({ translate(size.width / 2, size.height / 2) }) {
            drawSprite(img, img.width * r, img.height * r, 1f, alpha = 0.55f)
        }
    }
    val h = size.height
    drawRect(
        Brush.radialGradient(
            0f to Color.Transparent,
            0.25f to Color.Transparent,
            1f to Color(5, 6, 18).copy(alpha = 0.7f),
            center = Offset(size.width / 2, h * 0.47f),
            radius = h * 0.8f,
        ),
    )
}

/** Éclair blanc chaud de l'explosion et de la lanterne. */
fun DrawScope.paintFlash(flash: Double) {
    if (flash > 0) drawRect(Color(255, 236, 190).copy(alpha = (flash * 0.35).toFloat().coerceIn(0f, 1f)))
}
