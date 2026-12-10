package app.simple.launcher.config

import kotlin.math.pow

/**
 * WCAG 2.x contrast ratio between two opaque colors (ARGB ints, alpha ignored), also as seen with a colour vision deficiency:
 * a colour-blind senior must be able to tell the main button from the screen just as well.
 */
object Contrast {
    /**
     * Dichromacies simulated with the matrices of Machado, Oliveira & Fernandes (2009), severity 1.0, applied in linear RGB.
     * [ACHROMATOPSIA] keeps only the luminance.
     */
    enum class Deficiency(internal val matrix: DoubleArray) {
        PROTANOPIA(doubleArrayOf(0.152286, 1.052583, -0.204868, 0.114503, 0.786281, 0.099216, -0.003882, -0.048116, 1.051998)),
        DEUTERANOPIA(doubleArrayOf(0.367322, 0.860646, -0.227968, 0.280085, 0.672501, 0.047413, -0.011820, 0.042940, 0.968881)),
        TRITANOPIA(doubleArrayOf(1.255528, -0.076749, -0.178779, -0.078411, 0.930809, 0.147602, 0.004733, 0.691367, 0.303900)),
        ACHROMATOPSIA(doubleArrayOf(0.2126, 0.7152, 0.0722, 0.2126, 0.7152, 0.0722, 0.2126, 0.7152, 0.0722)),
    }

    private fun channel(v: Int): Double {
        val s = v / 255.0
        return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
    }

    private fun linear(color: Int) = doubleArrayOf(channel((color shr 16) and 0xFF), channel((color shr 8) and 0xFF), channel(color and 0xFF))

    private fun luminanceOf(lin: DoubleArray) = 0.2126 * lin[0] + 0.7152 * lin[1] + 0.0722 * lin[2]

    private fun ratioOf(la: Double, lb: Double) = (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)

    private fun simulate(lin: DoubleArray, d: Deficiency): DoubleArray {
        val m = d.matrix
        return DoubleArray(3) { row -> (m[row * 3] * lin[0] + m[row * 3 + 1] * lin[1] + m[row * 3 + 2] * lin[2]).coerceIn(0.0, 1.0) }
    }

    fun luminance(color: Int): Double = luminanceOf(linear(color))

    fun ratio(a: Int, b: Int): Double = ratioOf(luminance(a), luminance(b))

    /** Contrast between [a] and [b] as seen with deficiency [d]. */
    fun ratio(a: Int, b: Int, d: Deficiency): Double = ratioOf(luminanceOf(simulate(linear(a), d)), luminanceOf(simulate(linear(b), d)))

    /** The lowest contrast between [a] and [b], with normal vision or any simulated [Deficiency]. */
    fun worstRatio(a: Int, b: Int): Double = Deficiency.entries.minOf { ratio(a, b, it) }.coerceAtMost(ratio(a, b))
}
