package dev.kevin.kit.color

import kotlin.math.cbrt
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Couleur sRGB opaque, composantes de 0 à 255. */
data class Rgb(
    val r: Int,
    val g: Int,
    val b: Int,
) {
    companion object {
        /** Depuis `0xRRGGBB` (un éventuel octet alpha est ignoré). */
        fun of(hex: Long): Rgb = Rgb(((hex shr 16) and 0xFF).toInt(), ((hex shr 8) and 0xFF).toInt(), (hex and 0xFF).toInt())
    }
}

/** Vision des couleurs simulée : normale, ou l'une des trois dichromaties. */
enum class Vision { NORMAL, PROTAN, DEUTAN, TRITAN }

/**
 * Mesures d'accessibilité des couleurs, communes à tous les jeux : contraste WCAG d'un texte sur son fond,
 * simulation du daltonisme (Viénot, Brettel et Mollon, 1999) et écart perçu entre deux couleurs (ΔE CIE76).
 * Sert aux tests qui vérifient qu'aucune information ne repose sur une paire de couleurs confondues.
 */
@Suppress("MagicNumber")
object ColorVision {
    /** Rapport minimal recommandé pour un texte courant, et pour un grand texte gras. */
    const val TEXT_CONTRAST = 4.5
    const val LARGE_TEXT_CONTRAST = 3.0

    /** En dessous de cet écart, deux couleurs se confondent. */
    const val CONFUSION_DELTA = 10.0

    private val PROTAN = doubleArrayOf(0.11238, 0.88762, 0.0, 0.11238, 0.88762, 0.0, 0.00401, -0.00401, 1.0)
    private val DEUTAN = doubleArrayOf(0.29275, 0.70725, 0.0, 0.29275, 0.70725, 0.0, -0.02234, 0.02234, 1.0)
    private val TRITAN = doubleArrayOf(1.01277, 0.13548, -0.14826, -0.01243, 0.86812, 0.14431, 0.07589, 0.805, 0.11911)

    private fun linear(c: Int): Double {
        val v = c / 255.0
        return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }

    private fun gamma(v: Double): Int {
        val c = min(1.0, max(0.0, v))
        val s = if (c <= 0.0031308) c * 12.92 else 1.055 * c.pow(1 / 2.4) - 0.055
        return (s * 255).roundToInt()
    }

    /** Luminance relative (WCAG 2), de 0 (noir) à 1 (blanc). */
    fun luminance(c: Rgb): Double = 0.2126 * linear(c.r) + 0.7152 * linear(c.g) + 0.0722 * linear(c.b)

    /** Rapport de contraste WCAG entre deux couleurs, de 1 à 21. */
    fun contrast(
        a: Rgb,
        b: Rgb,
    ): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    /** Couleur vue quand [fg] est posée avec l'opacité [alpha] sur [bg]. */
    fun over(
        fg: Rgb,
        alpha: Double,
        bg: Rgb,
    ): Rgb {
        val a = min(1.0, max(0.0, alpha))

        fun mix(
            f: Int,
            b: Int,
        ) = (f * a + b * (1 - a)).roundToInt()
        return Rgb(mix(fg.r, bg.r), mix(fg.g, bg.g), mix(fg.b, bg.b))
    }

    /** La couleur telle que la voit une personne atteinte de la dichromatie [vision]. */
    fun simulate(
        c: Rgb,
        vision: Vision,
    ): Rgb {
        val m =
            when (vision) {
                Vision.NORMAL -> return c
                Vision.PROTAN -> PROTAN
                Vision.DEUTAN -> DEUTAN
                Vision.TRITAN -> TRITAN
            }
        val r = linear(c.r)
        val g = linear(c.g)
        val b = linear(c.b)
        return Rgb(
            gamma(m[0] * r + m[1] * g + m[2] * b),
            gamma(m[3] * r + m[4] * g + m[5] * b),
            gamma(m[6] * r + m[7] * g + m[8] * b),
        )
    }

    private fun lab(c: Rgb): DoubleArray {
        val r = linear(c.r)
        val g = linear(c.g)
        val b = linear(c.b)
        val x = (0.4124564 * r + 0.3575761 * g + 0.1804375 * b) / 0.95047
        val y = 0.2126729 * r + 0.7151522 * g + 0.072175 * b
        val z = (0.0193339 * r + 0.119192 * g + 0.9503041 * b) / 1.08883

        fun f(t: Double) = if (t > 0.008856) cbrt(t) else 7.787 * t + 16.0 / 116
        return doubleArrayOf(116 * f(y) - 16, 500 * (f(x) - f(y)), 200 * (f(y) - f(z)))
    }

    /** Écart perçu entre deux couleurs (ΔE CIE76) : 0 identiques, environ 100 entre noir et blanc. */
    fun deltaE(
        a: Rgb,
        b: Rgb,
    ): Double {
        val p = lab(a)
        val q = lab(b)
        return sqrt((p[0] - q[0]).pow(2) + (p[1] - q[1]).pow(2) + (p[2] - q[2]).pow(2))
    }

    /** Plus petit écart entre deux couleurs de la palette, vues avec [vision]. */
    fun minDeltaE(
        palette: List<Rgb>,
        vision: Vision,
    ): Double {
        var best = Double.MAX_VALUE
        val seen = palette.map { simulate(it, vision) }
        for (i in seen.indices) for (j in i + 1 until seen.size) best = min(best, deltaE(seen[i], seen[j]))
        return best
    }
}
