package dev.kevin.kevcascade.domain.play

/** Chemin de Lumi : une suite de points (m), lue sans allocation par le dessin du plateau. */
class BallPath internal constructor(
    private val xy: DoubleArray,
    val size: Int,
) {
    val isEmpty: Boolean get() = size == 0

    fun x(i: Int): Double = xy[i * 2]

    fun y(i: Int): Double = xy[i * 2 + 1]

    companion object {
        val EMPTY = BallPath(DoubleArray(0), 0)
    }
}

/** Enregistre un chemin point par point, jusqu'à [capacity] points (les suivants sont ignorés). */
class PathRecorder(
    private val capacity: Int,
) {
    private val xy = DoubleArray(capacity * 2)
    var size = 0
        private set

    fun add(
        x: Double,
        y: Double,
    ) {
        if (size >= capacity) return
        xy[size * 2] = x
        xy[size * 2 + 1] = y
        size++
    }

    fun clear() {
        size = 0
    }

    fun build(): BallPath = if (size == 0) BallPath.EMPTY else BallPath(xy.copyOf(size * 2), size)
}
