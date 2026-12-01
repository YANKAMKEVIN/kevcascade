package dev.kevin.kevcascade.ui.board

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.WORLD_H
import dev.kevin.kevcascade.domain.model.WORLD_W
import dev.kevin.kevcascade.domain.model.pieceSize
import dev.kevin.kevcascade.domain.play.BallPath
import dev.kevin.kevcascade.domain.play.TrajectoryPreview
import dev.kevin.kevcascade.presentation.board.BoardEffects
import dev.kevin.kevcascade.ui.theme.Pal
import kotlin.math.min
import kotlin.math.sin

private val ORIGIN = Offset.Zero

/** Couleurs des aides de l'atelier. Chacune a aussi sa forme : rien ne repose sur la couleur seule. */
object GuideColors {
    /** Trajectoire fantôme : points dorés, anneau au rebond. */
    val Preview = Color(0xFFFFE9A8)

    /** Trace de la tentative ratée : tirets bleu pâle, croix au bout. */
    val Trace = Color(0xFFA9B6E8)

    /** Fin de la trace et pose refusée : corail, toujours avec une croix. */
    val Stop = Color(0xFFFF5A50)

    /** Pose acceptée. */
    val Valid = Color(0xFFFFF6D8)
}

/**
 * Aides dessinées sur le plateau pendant l'atelier : trajectoire fantôme de Lumi jusqu'au premier rebond,
 * trace de la dernière tentative ratée, silhouette et main du tutoriel guidé, « +1 » de la chaîne.
 * Tout est dessiné en coordonnées du monde (1 unité = 1 m), sans allocation par point.
 */
@Suppress("MagicNumber", "TooManyFunctions")
class GuidePainter {
    private val silhouetteDash = floatArrayOf(0.16f, 0.1f)

    /** Trajectoire fantôme : des points qui défilent vers l'avant, de plus en plus fins, et un anneau au rebond. */
    fun DrawScope.paintPreview(
        p: TrajectoryPreview,
        time: Float,
    ) {
        val n = p.path.size
        if (n < 2) return
        // Les points semblent avancer : un point sur trois est plus vif, et ce « tiers » glisse avec le temps.
        val phase = (time * 6f).toInt()
        for (i in 1 until n) {
            val t = i.toFloat() / n
            val lead = (i - phase).mod(3) == 0
            val alpha = (if (lead) 0.95f else 0.5f) * (1f - t * 0.45f)
            val center = Offset(p.path.x(i).toFloat(), p.path.y(i).toFloat())
            drawCircle(Color.Black.copy(alpha = alpha * 0.35f), 0.1f, center)
            drawCircle(GuideColors.Preview.copy(alpha = alpha), if (lead) 0.075f else 0.055f, center)
        }
        val b = p.bounce ?: return
        val pulse = 0.5f + sin(time * 5f) * 0.5f
        val at = Offset(b.x.toFloat(), b.y.toFloat())
        drawCircle(GuideColors.Preview.copy(alpha = 0.85f), 0.2f + pulse * 0.08f, at, style = Stroke(0.05f))
        drawCircle(GuideColors.Preview.copy(alpha = 0.3f * (1f - pulse)), 0.3f + pulse * 0.25f, at, style = Stroke(0.03f))
    }

    /** Trace de la tentative ratée : petits tirets pâles, et une croix là où Lumi s'est arrêtée ou a disparu. */
    fun DrawScope.paintTrace(path: BallPath) {
        val n = path.size
        if (n < 2) return
        var i = 2
        while (i < n) {
            // Un segment sur deux : des tirets, pour ne pas la confondre avec la trajectoire en points.
            drawLine(
                GuideColors.Trace.copy(alpha = 0.55f),
                Offset(path.x(i - 2).toFloat(), path.y(i - 2).toFloat()),
                Offset(path.x(i - 1).toFloat(), path.y(i - 1).toFloat()),
                strokeWidth = 0.05f,
                cap = StrokeCap.Round,
            )
            i += 4
        }
        val x = path.x(n - 1).toFloat().coerceIn(0.35f, WORLD_W.toFloat() - 0.35f)
        val y = path.y(n - 1).toFloat().coerceIn(0.35f, WORLD_H.toFloat() - 0.35f)
        paintCross(x, y, 0.2f, GuideColors.Stop.copy(alpha = 0.9f), 0.07f)
    }

    fun DrawScope.paintCross(
        x: Float,
        y: Float,
        r: Float,
        color: Color,
        width: Float,
    ) {
        drawLine(color, Offset(x - r, y - r), Offset(x + r, y + r), width, StrokeCap.Round)
        drawLine(color, Offset(x - r, y + r), Offset(x + r, y - r), width, StrokeCap.Round)
    }

    /** Silhouette du tutoriel : là où poser la pièce, déjà tournée, qui respire doucement. */
    fun DrawScope.paintSilhouette(
        target: Placement,
        time: Float,
    ) {
        val s = pieceSize(target.kind)
        val w = s.w.toFloat()
        val h = s.h.toFloat()
        val pulse = 0.5f + sin(time * 3.2f) * 0.5f
        withTransform({
            translate(target.x.toFloat(), target.y.toFloat())
            rotate(target.angle.toFloat(), ORIGIN)
        }) {
            val grow = 0.1f + pulse * 0.08f
            val o = Offset(-w / 2 - grow, -h / 2 - grow)
            val size = Size(w + grow * 2, h + grow * 2)
            val r = CornerRadius(0.14f)
            drawRoundRect(Pal.Lumi.copy(alpha = 0.16f + pulse * 0.14f), o, size, r, blendMode = BlendMode.Plus)
            drawRoundRect(
                Pal.LumiCore.copy(alpha = 0.75f + pulse * 0.25f),
                o,
                size,
                r,
                style = Stroke(0.06f, pathEffect = PathEffect.dashPathEffect(silhouetteDash, time * 0.5f)),
            )
        }
    }

    /**
     * Main du tutoriel : elle part du bas du plateau (le plateau d'outils), glisse jusqu'à la silhouette,
     * s'y pose, puis recommence. Une boucle de 2,4 s, sans ambiguïté sur le geste à faire.
     */
    fun DrawScope.paintDragHand(
        target: Placement,
        time: Float,
    ) {
        val t = (time % HAND_LOOP) / HAND_LOOP
        val fromX = WORLD_W.toFloat() / 2
        val fromY = WORLD_H.toFloat() - 0.3f
        val move = ((t - 0.12f) / 0.55f).coerceIn(0f, 1f)
        val eased = move * move * (3 - 2 * move)
        val x = fromX + (target.x.toFloat() - fromX) * eased
        val y = fromY + (target.y.toFloat() - fromY) * eased
        val alpha =
            when {
                t < 0.12f -> t / 0.12f
                t > 0.88f -> (1f - t) / 0.12f
                else -> 1f
            }.coerceIn(0f, 1f)
        // Le doigt « appuie » au départ et relâche à l'arrivée : un anneau marque les deux instants.
        val landed = t > 0.67f
        if (landed) {
            val k = ((t - 0.67f) / 0.2f).coerceIn(0f, 1f)
            drawCircle(Pal.LumiCore.copy(alpha = (1 - k) * 0.8f * alpha), 0.25f + k * 0.5f, Offset(x, y), style = Stroke(0.05f))
        }
        paintHand(x, y, alpha, pressed = !landed)
    }

    /** Une main qui pointe : le bout de l'index est en ([x], [y]). Crème cernée d'encre, lisible sur tous les décors. */
    private fun DrawScope.paintHand(
        x: Float,
        y: Float,
        alpha: Float,
        pressed: Boolean,
    ) {
        val k = if (pressed) 0.92f else 1f
        withTransform({
            translate(x, y)
            rotate(-18f, ORIGIN)
            scale(k, k, ORIGIN)
        }) {
            val ink = Pal.Ink.copy(alpha = alpha)
            val skin = Pal.Paper.copy(alpha = alpha)
            val e = 0.06f
            // Contour (formes agrandies), puis remplissage.
            drawRoundRect(ink, Offset(-0.15f - e, -e), Size(0.3f + e * 2, 0.8f + e * 2), CornerRadius(0.15f + e))
            drawRoundRect(ink, Offset(-0.24f - e, 0.5f - e), Size(0.74f + e * 2, 0.66f + e * 2), CornerRadius(0.22f + e))
            drawCircle(ink, 0.17f + e, Offset(-0.27f, 0.74f))
            drawRoundRect(skin, Offset(-0.15f, 0f), Size(0.3f, 0.8f), CornerRadius(0.15f))
            drawRoundRect(skin, Offset(-0.24f, 0.5f), Size(0.74f, 0.66f), CornerRadius(0.22f))
            drawCircle(skin, 0.17f, Offset(-0.27f, 0.74f))
            // Jointures des autres doigts repliés.
            for (i in 0 until 2) {
                val fx = 0.2f + i * 0.17f
                drawLine(ink.copy(alpha = alpha * 0.45f), Offset(fx, 0.56f), Offset(fx, 0.78f), 0.035f, StrokeCap.Round)
            }
        }
    }

    /** Les « +1 » de la chaîne : des étincelles qui filent du maillon jusqu'au compteur, et son battement à l'arrivée. */
    fun DrawScope.paintMotes(fx: BoardEffects) {
        for (m in fx.motes) {
            if (!m.alive) continue
            val t = m.t.toFloat()
            val at = Offset(m.x.toFloat(), m.y.toFloat())
            val a = min(1f, t * 6f)
            drawCircle(Pal.Lumi.copy(alpha = 0.35f * a), 0.3f - t * 0.1f, at, blendMode = BlendMode.Plus)
            drawCircle(Pal.LumiCore.copy(alpha = a), 0.12f, at)
        }
        val pulse = fx.linkPulse.toFloat()
        if (pulse > 0f) {
            val at = Offset(BoardEffects.COUNTER_X.toFloat(), BoardEffects.COUNTER_Y.toFloat())
            drawCircle(Pal.Lumi.copy(alpha = pulse * 0.5f), 0.5f + (1 - pulse) * 0.9f, at, style = Stroke(0.06f * pulse + 0.01f))
        }
    }

    private companion object {
        const val HAND_LOOP = 2.4f
    }
}
