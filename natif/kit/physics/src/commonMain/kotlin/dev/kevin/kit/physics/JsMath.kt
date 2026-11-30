package dev.kevin.kit.physics

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Fonctions mathématiques identiques au bit près à celles du moteur JavaScript (V8) :
 * sinus, cosinus et arc tangente de fdlibm, `Math.hypot` de V8 (sommation de Kahan).
 * `kotlin.math.sin` dépend de la plateforme (intrinsèques du processeur) : une simulation
 * chaotique (dominos) divergerait du jeu web en quelques secondes.
 */
@Suppress("MagicNumber", "TooManyFunctions")
object JsMath {
    private fun hi(x: Double): Int = (x.toRawBits() ushr 32).toInt()

    private fun lo(x: Double): Int = x.toRawBits().toInt()

    private fun fromWords(
        hi: Int,
        lo: Int,
    ): Double = Double.fromBits((hi.toLong() shl 32) or (lo.toLong() and 0xffffffffL))

    // ---- noyaux de fdlibm (k_sin.c, k_cos.c) ----

    private const val S1 = -1.66666666666666324348e-01
    private const val S2 = 8.33333333332248946124e-03
    private const val S3 = -1.98412698298579493134e-04
    private const val S4 = 2.75573137070700676789e-06
    private const val S5 = -2.50507602534068634195e-08
    private const val S6 = 1.58969099521155010221e-10

    private fun kSin(
        x: Double,
        y: Double,
        iy: Int,
    ): Double {
        val ix = hi(x) and 0x7fffffff
        if (ix < 0x3e400000 && x.toInt() == 0) return x
        val z = x * x
        val v = z * x
        val r = S2 + z * (S3 + z * (S4 + z * (S5 + z * S6)))
        return if (iy == 0) x + v * (S1 + z * r) else x - ((z * (0.5 * y - v * r) - y) - v * S1)
    }

    private const val C1 = 4.16666666666666019037e-02
    private const val C2 = -1.38888888888741095749e-03
    private const val C3 = 2.48015872894767294178e-05
    private const val C4 = -2.75573143513906633035e-07
    private const val C5 = 2.08757232129817482790e-09
    private const val C6 = -1.13596475577881948265e-11

    private fun kCos(
        x: Double,
        y: Double,
    ): Double {
        val ix = hi(x) and 0x7fffffff
        if (ix < 0x3e400000 && x.toInt() == 0) return 1.0
        val z = x * x
        val r = z * (C1 + z * (C2 + z * (C3 + z * (C4 + z * (C5 + z * C6)))))
        if (ix < 0x3FD33333) return 1.0 - (0.5 * z - (z * r - x * y))
        val qx = if (ix > 0x3fe90000) 0.28125 else fromWords(ix - 0x00200000, 0)
        val hz = 0.5 * z - qx
        val a = 1.0 - qx
        return a - (hz - (z * r - x * y))
    }

    // ---- réduction d'argument (e_rem_pio2.c, cas |x| < 2^19·π/2) ----

    private const val INV_PIO2 = 6.36619772367581382433e-01
    private const val PIO2_1 = 1.57079632673412561417e+00
    private const val PIO2_1T = 6.07710050650619224932e-11
    private const val PIO2_2 = 6.07710050630396597660e-11
    private const val PIO2_2T = 2.02226624879595063154e-21
    private const val PIO2_3 = 2.02226624871116645580e-21
    private const val PIO2_3T = 8.47842766036889956997e-32

    private val NPIO2_HW =
        intArrayOf(
            0x3FF921FB,
            0x400921FB,
            0x4012D97C,
            0x401921FB,
            0x401F6A7A,
            0x4022D97C,
            0x4025FDBB,
            0x402921FB,
            0x402C463A,
            0x402F6A7A,
            0x4031475C,
            0x4032D97C,
            0x40346B9C,
            0x4035FDBB,
            0x40378FDB,
            0x403921FB,
            0x403AB41B,
            0x403C463A,
            0x403DD85A,
            0x403F6A7A,
            0x40407E4C,
            0x4041475C,
            0x4042106C,
            0x4042D97C,
            0x4043A28C,
            0x40446B9C,
            0x404534AC,
            0x4045FDBB,
            0x4046C6CB,
            0x40478FDB,
            0x404858EB,
            0x404921FB,
        )

    /** Réduit x modulo π/2 : renvoie n et écrit x − n·π/2 dans y[0] + y[1]. */
    @Suppress("CyclomaticComplexMethod", "NestedBlockDepth", "ReturnCount")
    private fun remPio2(
        x: Double,
        y: DoubleArray,
    ): Int {
        val hx = hi(x)
        val ix = hx and 0x7fffffff
        if (ix <= 0x3fe921fb) {
            y[0] = x
            y[1] = 0.0
            return 0
        }
        if (ix < 0x4002d97c) {
            if (hx > 0) {
                var z = x - PIO2_1
                if (ix != 0x3ff921fb) {
                    y[0] = z - PIO2_1T
                    y[1] = (z - y[0]) - PIO2_1T
                } else {
                    z -= PIO2_2
                    y[0] = z - PIO2_2T
                    y[1] = (z - y[0]) - PIO2_2T
                }
                return 1
            }
            var z = x + PIO2_1
            if (ix != 0x3ff921fb) {
                y[0] = z + PIO2_1T
                y[1] = (z - y[0]) + PIO2_1T
            } else {
                z += PIO2_2
                y[0] = z + PIO2_2T
                y[1] = (z - y[0]) + PIO2_2T
            }
            return -1
        }
        require(ix <= 0x413921fb) { "Angle hors domaine : $x" }
        val t0 = abs(x)
        val n = (t0 * INV_PIO2 + 0.5).toInt()
        val fn = n.toDouble()
        var r = t0 - fn * PIO2_1
        var w = fn * PIO2_1T
        if (n < 32 && ix != NPIO2_HW[n - 1]) {
            y[0] = r - w
        } else {
            val j = ix shr 20
            y[0] = r - w
            var i = j - ((hi(y[0]) shr 20) and 0x7ff)
            if (i > 16) {
                var t = r
                w = fn * PIO2_2
                r = t - w
                w = fn * PIO2_2T - ((t - r) - w)
                y[0] = r - w
                i = j - ((hi(y[0]) shr 20) and 0x7ff)
                if (i > 49) {
                    t = r
                    w = fn * PIO2_3
                    r = t - w
                    w = fn * PIO2_3T - ((t - r) - w)
                    y[0] = r - w
                }
            }
        }
        y[1] = (r - y[0]) - w
        if (hx < 0) {
            y[0] = -y[0]
            y[1] = -y[1]
            return -n
        }
        return n
    }

    fun sin(x: Double): Double {
        val ix = hi(x) and 0x7fffffff
        if (ix <= 0x3fe921fb) return kSin(x, 0.0, 0)
        if (ix >= 0x7ff00000) return x - x
        val y = DoubleArray(2)
        val n = remPio2(x, y)
        return when (n and 3) {
            0 -> kSin(y[0], y[1], 1)
            1 -> kCos(y[0], y[1])
            2 -> -kSin(y[0], y[1], 1)
            else -> -kCos(y[0], y[1])
        }
    }

    fun cos(x: Double): Double {
        val ix = hi(x) and 0x7fffffff
        if (ix <= 0x3fe921fb) return kCos(x, 0.0)
        if (ix >= 0x7ff00000) return x - x
        val y = DoubleArray(2)
        val n = remPio2(x, y)
        return when (n and 3) {
            0 -> kCos(y[0], y[1])
            1 -> -kSin(y[0], y[1], 1)
            2 -> -kCos(y[0], y[1])
            else -> kSin(y[0], y[1], 1)
        }
    }

    // ---- arc tangente (s_atan.c, e_atan2.c) ----

    private val ATAN_HI =
        doubleArrayOf(4.63647609000806093515e-01, 7.85398163397448278999e-01, 9.82793723247329054082e-01, 1.57079632679489655800e+00)
    private val ATAN_LO =
        doubleArrayOf(2.26987774529616870924e-17, 3.06161699786838301793e-17, 1.39033110312309984516e-17, 6.12323399573676603587e-17)
    private val AT =
        doubleArrayOf(
            3.33333333333329318027e-01,
            -1.99999999998764832476e-01,
            1.42857142725034663711e-01,
            -1.11111104054623557880e-01,
            9.09088713343650656196e-02,
            -7.69187620504482999495e-02,
            6.66107313738753120669e-02,
            -5.83357013379057348645e-02,
            4.97687799461593236017e-02,
            -3.65315727442169155270e-02,
            1.62858201153657823623e-02,
        )

    @Suppress("ReturnCount")
    fun atan(x0: Double): Double {
        var x = x0
        val hx = hi(x)
        val ix = hx and 0x7fffffff
        if (ix >= 0x44100000) {
            if (x.isNaN()) return x + x
            return if (hx > 0) ATAN_HI[3] + ATAN_LO[3] else -ATAN_HI[3] - ATAN_LO[3]
        }
        val id: Int
        if (ix < 0x3fdc0000) {
            if (ix < 0x3e200000 && 1e300 + x > 1.0) return x
            id = -1
        } else {
            x = abs(x)
            if (ix < 0x3ff30000) {
                if (ix < 0x3fe60000) {
                    id = 0
                    x = (2.0 * x - 1.0) / (2.0 + x)
                } else {
                    id = 1
                    x = (x - 1.0) / (x + 1.0)
                }
            } else if (ix < 0x40038000) {
                id = 2
                x = (x - 1.5) / (1.0 + 1.5 * x)
            } else {
                id = 3
                x = -1.0 / x
            }
        }
        val z = x * x
        val w = z * z
        val s1 = z * (AT[0] + w * (AT[2] + w * (AT[4] + w * (AT[6] + w * (AT[8] + w * AT[10])))))
        val s2 = w * (AT[1] + w * (AT[3] + w * (AT[5] + w * (AT[7] + w * AT[9]))))
        if (id < 0) return x - x * (s1 + s2)
        val r = ATAN_HI[id] - ((x * (s1 + s2) - ATAN_LO[id]) - x)
        return if (hx < 0) -r else r
    }

    private const val TINY = 1.0e-300
    private const val PI_O_4 = 7.8539816339744827900E-01
    private const val PI_O_2 = 1.5707963267948965580E+00
    private const val PI = 3.1415926535897931160E+00
    private const val PI_LO = 1.2246467991473531772E-16

    @Suppress("CyclomaticComplexMethod", "ReturnCount")
    fun atan2(
        y: Double,
        x: Double,
    ): Double {
        if (x.isNaN() || y.isNaN()) return x + y
        val hx = hi(x)
        val ix = hx and 0x7fffffff
        val lx = lo(x)
        val hy = hi(y)
        val iy = hy and 0x7fffffff
        val ly = lo(y)
        if (((hx - 0x3ff00000) or lx) == 0) return atan(y)
        val m = ((hy shr 31) and 1) or ((hx shr 30) and 2)
        if ((iy or ly) == 0) {
            return when (m) {
                0, 1 -> y
                2 -> PI + TINY
                else -> -PI - TINY
            }
        }
        if ((ix or lx) == 0) return if (hy < 0) -PI_O_2 - TINY else PI_O_2 + TINY
        if (ix == 0x7ff00000) {
            return if (iy == 0x7ff00000) {
                when (m) {
                    0 -> PI_O_4 + TINY
                    1 -> -PI_O_4 - TINY
                    2 -> 3.0 * PI_O_4 + TINY
                    else -> -3.0 * PI_O_4 - TINY
                }
            } else {
                when (m) {
                    0 -> 0.0
                    1 -> -0.0
                    2 -> PI + TINY
                    else -> -PI - TINY
                }
            }
        }
        if (iy == 0x7ff00000) return if (hy < 0) -PI_O_2 - TINY else PI_O_2 + TINY
        val k = (iy - ix) shr 20
        val z =
            when {
                k > 60 -> PI_O_2 + 0.5 * PI_LO
                hx < 0 && k < -60 -> 0.0
                else -> atan(abs(y / x))
            }
        return when (m) {
            0 -> z
            1 -> -z
            2 -> PI - (z - PI_LO)
            else -> (z - PI_LO) - PI
        }
    }

    /** `Math.hypot(a, b)` de V8 : division par le maximum puis sommation de Kahan. */
    fun hypot(
        a: Double,
        b: Double,
    ): Double {
        if (a.isInfinite() || b.isInfinite()) return Double.POSITIVE_INFINITY
        if (a.isNaN() || b.isNaN()) return Double.NaN
        val ax = abs(a)
        val bx = abs(b)
        var max = 0.0
        if (ax > max) max = ax
        if (bx > max) max = bx
        if (max == 0.0) return 0.0
        val n1 = ax / max
        val s1 = n1 * n1
        val sum1 = 0.0 + s1
        val compensation = (sum1 - 0.0) - s1
        val n2 = bx / max
        val s2 = n2 * n2 - compensation
        val sum2 = sum1 + s2
        return sqrt(sum2) * max
    }

    /** `Math.round` de JavaScript : au plus proche, les demis vers +∞. */
    fun round(x: Double): Double {
        if (x.isNaN() || x.isInfinite()) return x
        val f = kotlin.math.floor(x)
        val r = if (x - f >= 0.5) f + 1.0 else f
        return if (r == 0.0 && x < 0) -0.0 else r
    }
}
