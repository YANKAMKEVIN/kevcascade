package dev.kevin.kit.physics

/** Réglages de Box2D, mêmes valeurs que planck.js (une unité = un mètre). */
@Suppress("MagicNumber")
object Settings {
    const val MAX_MANIFOLD_POINTS = 2
    const val MAX_POLYGON_VERTICES = 12
    const val AABB_EXTENSION = 0.1
    const val AABB_MULTIPLIER = 2.0
    const val LINEAR_SLOP = 0.005
    const val ANGULAR_SLOP = (2.0 / 180.0) * kotlin.math.PI
    const val POLYGON_RADIUS = 2.0 * LINEAR_SLOP
    const val MAX_SUB_STEPS = 8
    const val MAX_TOI_CONTACTS = 32
    const val MAX_TOI_ITERATIONS = 20
    const val MAX_DISTANCE_ITERATIONS = 20
    const val VELOCITY_THRESHOLD = 1.0
    const val MAX_LINEAR_CORRECTION = 0.2
    const val MAX_ANGULAR_CORRECTION = (8.0 / 180.0) * kotlin.math.PI
    const val MAX_TRANSLATION = 2.0
    const val MAX_TRANSLATION_SQUARED = MAX_TRANSLATION * MAX_TRANSLATION
    const val MAX_ROTATION = 0.5 * kotlin.math.PI
    const val MAX_ROTATION_SQUARED = MAX_ROTATION * MAX_ROTATION
    const val BAUMGARTE = 0.2
    const val TOI_BAUMGARTE = 0.75
    const val TIME_TO_SLEEP = 0.5
    const val LINEAR_SLEEP_TOLERANCE = 0.01
    const val LINEAR_SLEEP_TOLERANCE_SQR = LINEAR_SLEEP_TOLERANCE * LINEAR_SLEEP_TOLERANCE
    const val ANGULAR_SLEEP_TOLERANCE = (2.0 / 180.0) * kotlin.math.PI
    const val ANGULAR_SLEEP_TOLERANCE_SQR = ANGULAR_SLEEP_TOLERANCE * ANGULAR_SLEEP_TOLERANCE
    const val LINEAR_SLOP_SQUARED = LINEAR_SLOP * LINEAR_SLOP
    const val EPSILON = 1e-9
}
