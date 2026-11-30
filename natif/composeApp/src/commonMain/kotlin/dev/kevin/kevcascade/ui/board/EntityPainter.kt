package dev.kevin.kevcascade.ui.board

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import dev.kevin.kevcascade.domain.model.Dim
import dev.kevin.kevcascade.domain.sim.ActorKind
import dev.kevin.kevcascade.ui.theme.Pal
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Ce qu'il faut savoir d'un objet pour le dessiner (un acteur de la simulation ou le fantôme d'une pièce). */
class Look {
    var uid = -1
    var kind = ActorKind.WALL
    var w = 0f
    var h = 0f
    var r = 0f
    var x = 0f
    var y = 0f

    /** Angle en degrés, sens horaire. */
    var angle = 0f
    var on = false
    var main = false
    var held = false
}

private val ORIGIN = Offset.Zero
private const val DEG = (PI / 180).toFloat()

/**
 * Dessin des objets du niveau en coordonnées du monde (1 unité = 1 m), repris de `draw-entities.ts` :
 * mêmes proportions d'illustrations, mêmes dessins de repli tant qu'une illustration n'est pas chargée.
 */
@Suppress("MagicNumber", "TooManyFunctions")
class EntityPainter(
    private val sprites: Sprites,
) {
    /** Pixels de l'écran par mètre (choix de la réduction d'illustration). */
    var pxPerUnit = 1f

    private val path = Path()

    private fun DrawScope.sprite(
        s: Sprite,
        w: Float,
        h: Float,
        dy: Float = 0f,
    ): Boolean {
        if (s.width <= 1) return false
        drawSprite(s, w, h, pxPerUnit, dy)
        return true
    }

    private fun DrawScope.roundRect(
        brush: Brush,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        r: Float,
    ) {
        val k = min(r, min(w / 2, h / 2))
        drawRoundRect(brush, Offset(x, y), Size(w, h), CornerRadius(k))
    }

    private fun DrawScope.roundRect(
        color: Color,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        r: Float,
    ) {
        val k = min(r, min(w / 2, h / 2))
        drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(k))
    }

    private fun DrawScope.woodBox(
        w: Float,
        h: Float,
        top: Color,
        bottom: Color,
    ) {
        roundRect(Brush.verticalGradient(listOf(top, bottom), -h / 2, h / 2), -w / 2, -h / 2, w, h, min(0.08f, h / 3))
        drawLine(
            Color(255, 230, 190).copy(alpha = 0.25f),
            Offset(-w / 2 + 0.06f, -h / 2 + 0.03f),
            Offset(w / 2 - 0.06f, -h / 2 + 0.03f),
            0.025f,
        )
    }

    private fun DrawScope.circle(
        color: Color,
        cx: Float,
        cy: Float,
        r: Float,
    ) = drawCircle(color, r, Offset(cx, cy))

    fun DrawScope.drawWall(a: Look) {
        woodBox(a.w, a.h, Pal.WallTop, Pal.WallBottom)
        val vein = Color.Black.copy(alpha = 0.18f)
        val long = a.w >= a.h
        val len = if (long) a.w else a.h
        for (i in 1 until 3) {
            val o = (i / 3f - 0.5f) * (if (long) a.h else a.w) * 0.8f
            if (long) {
                drawLine(vein, Offset(-len / 2 + 0.1f, o), Offset(len / 2 - 0.1f, o), 0.015f)
            } else {
                drawLine(vein, Offset(o, -len / 2 + 0.1f), Offset(o, len / 2 - 0.1f), 0.015f)
            }
        }
        val r = min(0.05f, min(a.w, a.h) * 0.2f)
        for (s in intArrayOf(-1, 1)) {
            if (long) circle(Pal.Brass, s * a.w / 2 - s * 0.14f, 0f, r) else circle(Pal.Brass, 0f, s * a.h / 2 - s * 0.14f, r)
        }
    }

    fun DrawScope.drawPlank(a: Look) {
        if (!sprite(sprites.planche, a.w * 1.04f, a.h * 1.9f)) woodBox(a.w, a.h, Pal.HoneyLight, Pal.Honey)
    }

    fun DrawScope.drawDomino(a: Look) {
        if (sprite(sprites.domino, a.w * 1.35f, a.h * 1.04f)) return
        woodBox(a.w, a.h, Pal.HoneyLight, Pal.Honey)
        for (y in floatArrayOf(-0.25f, 0f, 0.25f)) circle(Pal.Brass, 0f, y, 0.035f)
    }

    fun DrawScope.drawCrate(a: Look) {
        if (sprite(sprites.caisse, a.w * 1.06f, a.h * 1.06f)) return
        woodBox(a.w, a.h, Color(0xFFB98A58), Color(0xFF8A5F3A))
        drawRect(Pal.Brass, Offset(-a.w / 2 + 0.05f, -a.h / 2 + 0.05f), Size(a.w - 0.1f, a.h - 0.1f), style = Stroke(0.04f))
    }

    fun DrawScope.drawWeight(a: Look) {
        if (sprite(sprites.poids, a.w * 1.1f, a.h * 1.5f, -a.h * 0.2f)) return
        path.reset()
        path.moveTo(-a.w * 0.35f, -a.h / 2)
        path.lineTo(a.w * 0.35f, -a.h / 2)
        path.lineTo(a.w / 2, a.h / 2)
        path.lineTo(-a.w / 2, a.h / 2)
        path.close()
        drawPath(path, Color(0xFF2C3348))
    }

    /** Pied de la bascule et engrenage du pivot (dessinés avant la rotation de la planche). */
    fun DrawScope.drawSeesawStand(
        a: Look,
        time: Float,
    ) {
        path.reset()
        path.moveTo(0f, 0f)
        path.lineTo(0.45f, 0.9f)
        path.lineTo(-0.45f, 0.9f)
        path.close()
        drawPath(path, Pal.Ink)
        drawPath(path, Pal.Brass, style = Stroke(0.04f))
        withTransform({ rotate((time * 0.3f + a.angle * 0.02f) / DEG, ORIGIN) }) {
            if (!sprite(sprites.engrenage, 0.5f, 0.5f)) circle(Pal.Brass, 0f, 0f, 0.16f)
        }
    }

    fun DrawScope.drawSpring(
        a: Look,
        squash: Float,
    ) {
        withTransform({ scale(1f, 1f - squash * 0.3f, ORIGIN) }) {
            if (!sprite(sprites.ressort, a.w * 1.2f, a.w * 1.2f, a.w * 0.32f)) {
                roundRect(Pal.Coral, -a.w / 2, -a.h / 2, a.w, a.h * 0.45f, 0.06f)
                path.reset()
                for (i in 0..6) {
                    val px = (if (i % 2 == 1) 1 else -1) * a.w * 0.3f
                    val py = -a.h * 0.05f + (i / 6f) * a.h * 0.55f
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(path, Pal.Brass, style = Stroke(0.05f))
            }
        }
    }

    fun DrawScope.drawFan(
        a: Look,
        time: Float,
    ) {
        if (a.on) {
            // Courants d'air animés le long de la direction.
            val reach = Dim.FAN_REACH.toFloat()
            val width = Dim.FAN_WIDTH.toFloat()
            for (i in 0 until 7) {
                val t = (time * 1.4f + i / 7f) % 1f
                val x = a.w / 2 + t * reach
                val y = sin(i * 2.3f + time * 3f) * width * 0.35f
                drawLine(
                    Color(120, 240, 225).copy(alpha = 0.35f * (1 - t)),
                    Offset(x, y),
                    Offset(x + 0.5f, y + sin(time * 4f + i) * 0.05f),
                    0.04f,
                    blendMode = BlendMode.Plus,
                )
            }
        }
        val s = sprites.ventilateur
        if (s.width > 1) {
            drawSprite(s, a.w * 1.35f, a.w * 1.35f, pxPerUnit, alpha = if (a.on) 1f else 0.6f)
        } else {
            val alpha = if (a.on) 1f else 0.6f
            drawCircle(Pal.Brass.copy(alpha = alpha), a.w / 2, ORIGIN)
            drawRect(Pal.Teal.copy(alpha = alpha), Offset(a.w * 0.2f, -0.05f), Size(a.w * 0.4f, 0.1f))
        }
    }

    fun DrawScope.drawButton(a: Look) {
        val dy = if (a.on) 0.08f else 0f
        if (!sprite(sprites.bouton, a.w * 1.1f, a.w * 1.1f, dy - a.w * 0.2f)) {
            roundRect(Pal.Brass, -a.w / 2, -a.h / 2 + 0.06f, a.w, a.h - 0.06f, 0.05f)
            roundRect(Pal.Coral, -a.w * 0.3f, -a.h / 2 - 0.06f + dy, a.w * 0.6f, 0.16f, 0.06f)
        }
    }

    fun DrawScope.drawGate(
        a: Look,
        openT: Float,
    ) {
        if (openT >= 1) return
        val vertical = a.h >= a.w
        val len = max(a.w, a.h)
        val thick = min(a.w, a.h)
        withTransform({
            if (!vertical) rotate(90f, ORIGIN)
            translate(0f, -openT * len * 0.5f)
        }) {
            val s = sprites.porte
            if (s.width > 1) {
                drawSprite(s, thick * 2.6f, len * 1.04f, pxPerUnit, alpha = 1 - openT)
            } else {
                val fade = 1 - openT
                roundRect(
                    Brush.verticalGradient(
                        listOf(Color(0xFF5A3A2A).copy(alpha = fade), Color(0xFF3A2418).copy(alpha = fade)),
                        -len / 2,
                        len / 2,
                    ),
                    -thick / 2,
                    -len / 2,
                    thick,
                    len,
                    min(0.08f, len / 3),
                )
            }
        }
    }

    fun DrawScope.drawFirecracker(
        a: Look,
        time: Float,
    ) {
        if (!sprite(sprites.petard, a.w * 2.2f, a.h * 1.25f, -0.05f)) {
            roundRect(Color(0xFFD8423A), -a.w / 2, -a.h / 2, a.w, a.h, 0.06f)
            drawRect(Pal.Paper, Offset(-a.w / 2, -a.h * 0.1f), Size(a.w, a.h * 0.15f))
        }
        if (a.on) {
            val r = 0.08f + abs(sin(time * 40f)) * 0.08f
            circle(Color(0xFFFFF3B0), 0f, -a.h / 2 - 0.12f, r)
        }
    }

    fun DrawScope.drawGoal(
        a: Look,
        time: Float,
        litT: Float,
    ) {
        // Fil de suspension jusqu'au haut du plateau.
        drawLine(Color(244, 230, 200).copy(alpha = 0.35f), Offset(0f, -a.r * 0.9f), Offset(0f, -a.y), 0.025f)
        val sway = sin(time * 1.3f) * 0.03f
        withTransform({ rotate(sway / DEG, ORIGIN) }) {
            val glow = 0.25f + litT * 0.9f
            val gr = a.r * (2.2f + litT * 1.5f)
            drawCircle(
                Brush.radialGradient(listOf(Pal.Lumi.copy(alpha = min(1f, 0.55f * glow)), Pal.Lumi.copy(alpha = 0f)), ORIGIN, gr),
                gr,
                ORIGIN,
            )
            val s = if (litT > 0.5f) sprites.lanterneOn else sprites.lanterneOff
            if (!sprite(s, a.r * 2.4f, a.r * 2.4f)) {
                val size = Size(a.r * 1.8f, a.r * 2f)
                val tl = Offset(-a.r * 0.9f, -a.r)
                drawOval(if (litT > 0.5f) Pal.Lumi else Pal.Paper, tl, size)
                drawOval(Pal.Brass, tl, size, style = Stroke(0.05f))
            }
        }
    }

    fun DrawScope.drawSpark(
        a: Look,
        time: Float,
    ) {
        val pulse = 1 + sin(time * 4f + a.x) * 0.08f
        withTransform({
            scale(pulse, pulse, ORIGIN)
            rotate(time * 0.8f / DEG, ORIGIN)
        }) {
            val gr = a.r * 1.6f
            drawCircle(
                Brush.radialGradient(listOf(Color(255, 230, 140).copy(alpha = 0.6f), Color(255, 230, 140).copy(alpha = 0f)), ORIGIN, gr),
                gr,
                ORIGIN,
            )
            if (!sprite(sprites.etincelle, a.r * 2.2f, a.r * 2.2f)) {
                path.reset()
                for (i in 0 until 8) {
                    val rad = if (i % 2 == 1) a.r * 0.3f else a.r
                    val px = cos(i * PI.toFloat() / 4) * rad
                    val py = sin(i * PI.toFloat() / 4) * rad
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(path, Pal.Lumi)
            }
        }
    }

    fun DrawScope.drawBall(
        a: Look,
        time: Float,
    ) {
        val r = a.r
        val gr = r * (if (a.main) 3.2f else 2.2f)
        val inner = (r * 0.2f) / gr
        val c = Color(255, 214, 110)
        drawCircle(
            Brush.radialGradient(
                0f to c.copy(alpha = if (a.main) 0.55f else 0.3f),
                inner to c.copy(alpha = if (a.main) 0.55f else 0.3f),
                1f to c.copy(alpha = 0f),
                center = ORIGIN,
                radius = gr,
            ),
            gr,
            ORIGIN,
        )
        // Le web tourne la bille une seconde fois de son angle : même rendu ici.
        withTransform({ rotate(a.angle, ORIGIN) }) {
            if (!sprite(sprites.bille, r * 2.25f, r * 2.25f)) {
                drawCircle(
                    Brush.radialGradient(listOf(Pal.LumiCore, if (a.main) Pal.Lumi else Pal.Teal), Offset(-r * 0.3f, -r * 0.3f), r),
                    r,
                    ORIGIN,
                )
            }
        }
        if (!a.main) {
            // Les billes « amies » portent un anneau turquoise pour se distinguer de Lumi.
            drawCircle(Color(79, 209, 197).copy(alpha = 0.9f), r * 1.08f, ORIGIN, style = Stroke(0.05f))
        }
        if (a.held) {
            // Bille suspendue : petit crochet de laiton qui scintille.
            val start = 0.1f * 180f
            val end = (0.9f * PI.toFloat() + sin(time * 3f) * 0.05f) / DEG
            drawArc(
                Pal.Brass,
                start,
                end - start,
                false,
                Offset(-0.1f, -r - 0.12f - 0.1f),
                Size(0.2f, 0.2f),
                style = Stroke(0.035f, cap = StrokeCap.Butt),
            )
        }
    }

    /** Dessine l'objet dans son repère (origine au centre, déjà tourné de son angle). */
    fun DrawScope.drawOne(
        a: Look,
        time: Float,
        squash: Float,
        gateOpen: Float,
        goalLit: Float,
    ) {
        when (a.kind) {
            ActorKind.WALL -> drawWall(a)
            ActorKind.PLANK, ActorKind.SEESAW -> drawPlank(a)
            ActorKind.DOMINO -> drawDomino(a)
            ActorKind.CRATE -> drawCrate(a)
            ActorKind.WEIGHT -> drawWeight(a)
            ActorKind.SPRING -> drawSpring(a, squash)
            ActorKind.FAN -> drawFan(a, time)
            ActorKind.BUTTON -> drawButton(a)
            ActorKind.GATE -> drawGate(a, gateOpen)
            ActorKind.FIRECRACKER -> drawFirecracker(a, time)
            ActorKind.GOAL -> drawGoal(a, time, goalLit)
            ActorKind.SPARK -> drawSpark(a, time)
            ActorKind.BALL -> drawBall(a, time)
        }
    }
}
