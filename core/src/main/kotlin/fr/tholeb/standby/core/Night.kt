package fr.tholeb.standby.core

enum class NightMode { Auto, Always, Never }

private const val ENTER_NIGHT_LUX = 3f
private const val LEAVE_NIGHT_LUX = 10f
private const val ENTER_LIT_LUX = 50f
private const val LEAVE_LIT_LUX = 25f

/** Two thresholds, so that light hovering around one of them does not make the screen flicker. */
fun isNight(mode: NightMode, lux: Float, previous: Boolean): Boolean = when (mode) {
    NightMode.Always -> true
    NightMode.Never -> false
    NightMode.Auto -> lux < if (previous) LEAVE_NIGHT_LUX else ENTER_NIGHT_LUX
}

/** In a lit room the lowest brightness looks like a screen that is off. */
fun isLit(lux: Float, previous: Boolean): Boolean = lux >= if (previous) LEAVE_LIT_LUX else ENTER_LIT_LUX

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
