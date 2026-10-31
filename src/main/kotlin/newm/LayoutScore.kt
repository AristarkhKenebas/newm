package newm

// How far one box lies from another in a direction: what moving the focus by keys goes by.

import kotlin.math.max

// newm's _score: how far the box (i2, j2, w2, h2) lies in the direction (im, jm) from the first one.
internal fun score(
    i1In: Double, j1In: Double, w1In: Double, h1In: Double, imIn: Int, jmIn: Int,
    i2In: Double, j2In: Double, w2In: Double, h2In: Double,
): Double {
    var i1 = i1In; var j1 = j1In; var w1 = w1In; var h1 = h1In
    var i2 = i2In; var j2 = j2In; var w2 = w2In; var h2 = h2In
    var im = imIn; var jm = jmIn
    if (i1 == i2 && j1 == j2 && w1 == w2 && h1 == h2) return 1000.0
    if (im < 0) {
        im *= -1; i1 *= -1; i2 *= -1; i1 -= w1; i2 -= w2
    }
    if (jm < 0) {
        jm *= -1; j1 *= -1; j2 *= -1; j1 -= h1; j2 -= h2
    }
    if (jm == 1 && im == 0) {
        im = 1; jm = 0
        run { val t = i1; i1 = j1; j1 = t }
        run { val t = w1; w1 = h1; h1 = t }
        run { val t = i2; i2 = j2; j2 = t }
        run { val t = w2; w2 = h2; h2 = t }
    }
    // Now either im == 1, jm == 0 or im == jm == 1.
    // (A hair's breadth counts as touching: windows on screens lie at thirds, fifths, ...)
    val eps = 1e-6
    val di = max(0.0, i2 - (i1 + w1)).takeIf { i2 - (i1 + w1) > -eps } ?: return 1000.0
    if (jm == 1) {
        val dj = max(0.0, j2 - (j1 + h1)).takeIf { j2 - (j1 + h1) > -eps } ?: return 1000.0
        return di + dj
    }
    val dj = when {
        j2 >= j1 + h1 - eps -> max(0.0, j2 - (j1 + h1))
        j1 >= j2 + h2 - eps -> max(0.0, j1 - (j2 + h2))
        else -> -1.0
    }
    return di + dj
}
