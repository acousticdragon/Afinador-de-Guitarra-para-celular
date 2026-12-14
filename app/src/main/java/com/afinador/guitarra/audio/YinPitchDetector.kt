package com.afinador.guitarra.audio

import kotlin.math.sqrt

/**
 * Detector de frecuencia fundamental basado en el algoritmo YIN
 * con ventana adaptable (hasta 4096 muestras para graves profundos como Si0 en bajos de 5/6 cuerdas)
 * e interpolación parabólica para precisión sub-cent.
 */
class YinPitchDetector(
    private val sampleRate: Int = 48000,
    private val maxBufferSize: Int = 4096,
    private val threshold: Float = 0.14f,
    private val rmsNoiseGate: Float = 0.007f
) {
    private val yinBuffer = FloatArray(maxBufferSize / 2)

    data class PitchResult(
        val frequencyHz: Float,
        val confidence: Float
    )

    fun detect(
        audioBuffer: FloatArray,
        windowSize: Int,
        minFrequencyHz: Float,
        maxFrequencyHz: Float
    ): PitchResult? {
        val effectiveWindow = windowSize.coerceAtMost(audioBuffer.size).coerceAtMost(maxBufferSize)
        val halfBuffer = effectiveWindow / 2
        val startOffset = audioBuffer.size - effectiveWindow

        // 1. Puerta de ruido RMS
        var sumSquares = 0.0
        for (i in 0 until effectiveWindow) {
            val s = audioBuffer[startOffset + i]
            sumSquares += s * s
        }
        val rms = sqrt(sumSquares / effectiveWindow).toFloat()
        if (rms < rmsNoiseGate) return null

        val minTau = (sampleRate / maxFrequencyHz).toInt().coerceAtLeast(2)
        val maxTau = (sampleRate / minFrequencyHz).toInt().coerceAtMost(halfBuffer - 2)
        if (minTau >= maxTau) return null

        // 2. Función de diferencia
        yinBuffer[0] = 1f
        for (tau in 1..maxTau) {
            var sum = 0f
            for (i in 0 until halfBuffer) {
                val delta = audioBuffer[startOffset + i] - audioBuffer[startOffset + i + tau]
                sum += delta * delta
            }
            yinBuffer[tau] = sum
        }

        // 3. Función de diferencia normalizada acumulada (CMNDF)
        var runningSum = 0f
        for (tau in 1..maxTau) {
            runningSum += yinBuffer[tau]
            yinBuffer[tau] = if (runningSum == 0f) 1f else yinBuffer[tau] * tau / runningSum
        }

        // 4. Primer mínimo local debajo del umbral
        var tauEstimate = -1
        var tau = minTau
        while (tau <= maxTau) {
            if (yinBuffer[tau] < threshold) {
                while (tau + 1 <= maxTau && yinBuffer[tau + 1] < yinBuffer[tau]) {
                    tau++
                }
                tauEstimate = tau
                break
            }
            tau++
        }

        if (tauEstimate == -1) return null

        // 5. Interpolación parabólica
        val betterTau = parabolicInterpolation(tauEstimate, maxTau)
        val frequency = sampleRate / betterTau
        val confidence = (1f - yinBuffer[tauEstimate]).coerceIn(0f, 1f)

        if (frequency < minFrequencyHz || frequency > maxFrequencyHz) return null
        return PitchResult(frequencyHz = frequency, confidence = confidence)
    }

    private fun parabolicInterpolation(tauEstimate: Int, maxTau: Int): Float {
        val x0 = if (tauEstimate < 1) tauEstimate else tauEstimate - 1
        val x2 = if (tauEstimate + 1 > maxTau) tauEstimate else tauEstimate + 1

        if (x0 == tauEstimate) {
            return if (yinBuffer[tauEstimate] <= yinBuffer[x2]) tauEstimate.toFloat() else x2.toFloat()
        }
        if (x2 == tauEstimate) {
            return if (yinBuffer[tauEstimate] <= yinBuffer[x0]) tauEstimate.toFloat() else x0.toFloat()
        }

        val s0 = yinBuffer[x0]
        val s1 = yinBuffer[tauEstimate]
        val s2 = yinBuffer[x2]
        val denominator = 2f * (2f * s1 - s2 - s0)
        if (denominator == 0f) return tauEstimate.toFloat()

        return tauEstimate + (s2 - s0) / denominator
    }
}
