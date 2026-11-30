package dev.kevin.kit.random

/**
 * Générateur pseudo-aléatoire mulberry32, identique bit à bit à celui des jeux web
 * (mêmes graines, mêmes tirages) : une partie se rejoue à l'identique d'une plateforme à l'autre.
 */
class Mulberry32(seed: Long) {
    private var state: Int = seed.toInt()

    /** Prochain tirage dans [0, 1). */
    fun next(): Double {
        state += 0x6d2b79f5
        var t = state
        t = (t xor (t ushr 15)) * (t or 1)
        t = t xor (t + (t xor (t ushr 7)) * (t or 61))
        val u = (t xor (t ushr 14)).toUInt()
        return u.toDouble() / 4_294_967_296.0
    }

    /** Entier dans [0, bound). */
    fun nextInt(bound: Int): Int = (next() * bound).toInt()
}
