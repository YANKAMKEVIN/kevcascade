package dev.kevin.kevcascade.presentation.board

import dev.kevin.kevcascade.domain.model.WORLD_H
import dev.kevin.kevcascade.domain.model.WORLD_W
import kotlin.math.max
import kotlin.math.min

/** Projection monde (mètres) → écran (pixels), comme `fitCamera` du web : plateau centré, proportions gardées. */
data class BoardCamera(
    val scale: Float,
    val ox: Float,
    val oy: Float,
) {
    fun toScreenX(x: Double): Float = ox + x.toFloat() * scale

    fun toScreenY(y: Double): Float = oy + y.toFloat() * scale

    fun toWorldX(sx: Float): Double = ((sx - ox) / scale).toDouble()

    fun toWorldY(sy: Float): Double = ((sy - oy) / scale).toDouble()

    companion object {
        /** Marge autour du plateau, en pixels (10 px CSS sur le web, multipliée par la densité). */
        const val PAD_DP = 10f

        fun fit(
            viewW: Float,
            viewH: Float,
            pad: Float,
        ): BoardCamera {
            val w = WORLD_W.toFloat()
            val h = WORLD_H.toFloat()
            val scale = max(1f, min((viewW - pad * 2) / w, (viewH - pad * 2) / h))
            return BoardCamera(scale, (viewW - w * scale) / 2, (viewH - h * scale) / 2)
        }
    }
}
