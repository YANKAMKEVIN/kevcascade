package dev.kevin.kevcascade.ui.board

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import dev.kevin.kevcascade.domain.model.WorldId
import dev.kevin.kevcascade.resources.Res
import dev.kevin.kevcascade.resources.bille
import dev.kevin.kevcascade.resources.bouton
import dev.kevin.kevcascade.resources.caisse
import dev.kevin.kevcascade.resources.domino
import dev.kevin.kevcascade.resources.engrenage
import dev.kevin.kevcascade.resources.etincelle
import dev.kevin.kevcascade.resources.fond_etabli
import dev.kevin.kevcascade.resources.fond_jardin
import dev.kevin.kevcascade.resources.fond_toits
import dev.kevin.kevcascade.resources.lanterne_off
import dev.kevin.kevcascade.resources.lanterne_on
import dev.kevin.kevcascade.resources.petard
import dev.kevin.kevcascade.resources.planche
import dev.kevin.kevcascade.resources.poids
import dev.kevin.kevcascade.resources.porte
import dev.kevin.kevcascade.resources.ressort
import dev.kevin.kevcascade.resources.ventilateur
import org.jetbrains.compose.resources.imageResource
import kotlin.math.max

/**
 * Illustration avec sa chaîne de réductions successives (÷2) : à l'écran on dessine toujours une version
 * à peine plus grande que la taille voulue, ce qui garde des contours nets sans scintillement en rotation.
 */
class Sprite(
    source: ImageBitmap,
) {
    private val levels: List<ImageBitmap> = mipChain(source)

    val width: Int = source.width
    val height: Int = source.height

    /** La plus petite réduction encore au moins aussi grande que [px] (pixels de l'écran). */
    fun levelFor(px: Float): ImageBitmap {
        var best = levels[0]
        for (l in levels) if (max(l.width, l.height) >= px) best = l else break
        return best
    }

    private companion object {
        const val MIN_SIZE = 16

        fun mipChain(src: ImageBitmap): List<ImageBitmap> {
            val out = arrayListOf(src)
            val paint = Paint().apply { filterQuality = FilterQuality.Low }
            var cur = src
            while (max(cur.width, cur.height) / 2 >= MIN_SIZE) {
                val w = max(1, cur.width / 2)
                val h = max(1, cur.height / 2)
                val next = ImageBitmap(w, h)
                Canvas(next).drawImageRect(cur, IntOffset.Zero, IntSize(cur.width, cur.height), IntOffset.Zero, IntSize(w, h), paint)
                out.add(next)
                cur = next
            }
            return out
        }
    }
}

/** Les illustrations du plateau (mêmes fichiers que `public/assets` du web), une par objet dessiné. */
@Suppress("LongParameterList")
class Sprites(
    val bille: Sprite,
    val bouton: Sprite,
    val caisse: Sprite,
    val domino: Sprite,
    val engrenage: Sprite,
    val etincelle: Sprite,
    val lanterneOff: Sprite,
    val lanterneOn: Sprite,
    val petard: Sprite,
    val planche: Sprite,
    val poids: Sprite,
    val porte: Sprite,
    val ressort: Sprite,
    val ventilateur: Sprite,
    private val fonds: Map<WorldId, Sprite>,
) {
    fun fond(world: WorldId): Sprite = fonds.getValue(world)
}

@Composable
fun rememberSprites(): Sprites {
    val raw =
        listOf(
            imageResource(Res.drawable.bille),
            imageResource(Res.drawable.bouton),
            imageResource(Res.drawable.caisse),
            imageResource(Res.drawable.domino),
            imageResource(Res.drawable.engrenage),
            imageResource(Res.drawable.etincelle),
            imageResource(Res.drawable.lanterne_off),
            imageResource(Res.drawable.lanterne_on),
            imageResource(Res.drawable.petard),
            imageResource(Res.drawable.planche),
            imageResource(Res.drawable.poids),
            imageResource(Res.drawable.porte),
            imageResource(Res.drawable.ressort),
            imageResource(Res.drawable.ventilateur),
            imageResource(Res.drawable.fond_etabli),
            imageResource(Res.drawable.fond_jardin),
            imageResource(Res.drawable.fond_toits),
        )
    return remember(raw) {
        val s = raw.map(::Sprite)
        Sprites(
            s[0],
            s[1],
            s[2],
            s[3],
            s[4],
            s[5],
            s[6],
            s[7],
            s[8],
            s[9],
            s[10],
            s[11],
            s[12],
            s[13],
            mapOf(WorldId.ETABLI to s[14], WorldId.JARDIN to s[15], WorldId.TOITS to s[16]),
        )
    }
}

/**
 * Dessine l'illustration centrée sur l'origine courante, à la taille [w]×[h] (unités du repère courant,
 * des mètres sur le plateau), décalée de [dy]. [pxPerUnit] : pixels de l'écran par unité.
 */
fun DrawScope.drawSprite(
    sprite: Sprite,
    w: Float,
    h: Float,
    pxPerUnit: Float,
    dy: Float = 0f,
    alpha: Float = 1f,
) {
    val img = sprite.levelFor(max(w, h) * pxPerUnit)
    withTransform({
        translate(-w / 2, -h / 2 + dy)
        scale(w / img.width, h / img.height, pivot = androidx.compose.ui.geometry.Offset.Zero)
    }) {
        drawImage(
            img,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(img.width, img.height),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(img.width, img.height),
            alpha = alpha,
            filterQuality = FilterQuality.Low,
        )
    }
}
