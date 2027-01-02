package fr.tholeb.standby.core

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

enum class NightMode { Auto, Always, Never }

private const val ENTER_NIGHT_LUX = 3f
private const val LEAVE_NIGHT_LUX = 10f

/** Two thresholds, so that light hovering around one of them does not make the screen flicker. */
fun isNight(mode: NightMode, lux: Float, previous: Boolean): Boolean = when (mode) {
    NightMode.Always -> true
    NightMode.Never -> false
    NightMode.Auto -> lux < if (previous) LEAVE_NIGHT_LUX else ENTER_NIGHT_LUX
}

/** From this brightness on, the room is in daylight or well lit. */
const val DAYLIGHT = .2f

/** Light in lux to screen brightness, from 0, the lowest, to 1. In between, it follows the logarithm of the light, as eyes do. */
private val CURVE = listOf(10f to 0f, 50f to DAYLIGHT, 200f to .45f, 1_000f to .85f, 2_000f to 1f)

/** The brightness that suits the light. Changes of less than a quarter are ignored, so that the screen does not flicker. */
fun brightness(lux: Float, previous: Float): Float {
    val exact = onCurve(lux)
    return if (abs(exact - previous) < previous / 4) previous else exact
}

/** [brightness] as the user likes it: [level] goes from -1, three times dimmer, to 1, three times brighter. */
fun adjusted(brightness: Float, level: Float): Float = (brightness * 3f.pow(level)).coerceAtMost(1f)

private fun onCurve(lux: Float): Float {
    val above = CURVE.indexOfFirst { (light, _) -> lux <= light }
    if (above <= 0) return if (above == 0) CURVE.first().second else CURVE.last().second
    val (fromLux, from) = CURVE[above - 1]
    val (toLux, to) = CURVE[above]
    return from + (to - from) * ln(lux / fromLux) / ln(toLux / fromLux)
}

/** 4x5 colour matrix: 0 leaves colours as they are, 1 turns luminance into pure red. */
fun nightMatrix(amount: Float): FloatArray {
    val day = 1f - amount
    return floatArrayOf(
        day + .2126f * amount, .7152f * amount, .0722f * amount, 0f, 0f,
        0f, day, 0f, 0f, 0f,
        0f, 0f, day, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
}
