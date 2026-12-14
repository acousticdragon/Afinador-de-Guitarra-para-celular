package com.afinador.guitarra.audio

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

enum class TuningDirection {
    IDLE,
    TIGHTEN,   // Grave -> Ajustar cuerda
    IN_TUNE,   // Afinada (±3 cents)
    LOOSEN     // Aguda -> Desajustar cuerda
}

data class MappedNote(
    val spanishName: String,
    val octave: Int,
    val targetFrequencyHz: Float,
    val detectedFrequencyHz: Float,
    val cents: Float,
    val direction: TuningDirection,
    val matchedString: InstrumentString?
)

object NoteMapper {
    private val SPANISH_NOTES = arrayOf(
        "Do", "Do#", "Re", "Re#", "Mi", "Fa",
        "Fa#", "Sol", "Sol#", "La", "La#", "Si"
    )

    fun mapFrequency(
        frequencyHz: Float,
        instrument: Instrument,
        referenceA4: Float = 440f,
        inTuneToleranceCents: Float = 3.0f
    ): MappedNote {
        val midiFloat = 69.0 + 12.0 * log2(frequencyHz.toDouble() / referenceA4.toDouble())
        val nearestMidi = midiFloat.roundToInt()

        val noteIndex = ((nearestMidi % 12) + 12) % 12
        val octave = (nearestMidi / 12) - 1
        val targetFreq = (referenceA4.toDouble() * 2.0.pow((nearestMidi - 69) / 12.0)).toFloat()

        val cents = (1200.0 * log2(frequencyHz.toDouble() / targetFreq.toDouble())).toFloat()
            .coerceIn(-50f, 50f)

        val direction = when {
            abs(cents) <= inTuneToleranceCents -> TuningDirection.IN_TUNE
            cents < 0f -> TuningDirection.TIGHTEN
            else -> TuningDirection.LOOSEN
        }

        val matchedString = instrument.strings.minByOrNull {
            abs(1200.0 * log2(frequencyHz.toDouble() / it.frequencyHz.toDouble()))
        }?.takeIf {
            abs(1200.0 * log2(frequencyHz.toDouble() / it.frequencyHz.toDouble())) <= 150.0
        }

        return MappedNote(
            spanishName = SPANISH_NOTES[noteIndex],
            octave = octave,
            targetFrequencyHz = targetFreq,
            detectedFrequencyHz = frequencyHz,
            cents = cents,
            direction = direction,
            matchedString = matchedString
        )
    }
}
