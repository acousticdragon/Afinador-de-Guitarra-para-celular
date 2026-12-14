package com.afinador.guitarra.audio

data class InstrumentString(
    val number: Int,
    val spanishName: String,
    val octave: Int,
    val frequencyHz: Float
)

enum class Instrument(
    val displayName: String,
    val subtitle: String,
    val minFreqHz: Float,
    val maxFreqHz: Float,
    val windowSize: Int,
    val strings: List<InstrumentString>
) {
    GUITAR(
        displayName = "Guitarra",
        subtitle = "Mi · La · Re · Sol · Si · Mi",
        minFreqHz = 60f,
        maxFreqHz = 520f,
        windowSize = 2048,
        strings = listOf(
            InstrumentString(6, "Mi", 2, 82.41f),
            InstrumentString(5, "La", 2, 110.00f),
            InstrumentString(4, "Re", 3, 146.83f),
            InstrumentString(3, "Sol", 3, 196.00f),
            InstrumentString(2, "Si", 3, 246.94f),
            InstrumentString(1, "Mi", 4, 329.63f)
        )
    ),
    BASS_4(
        displayName = "Bajo (4 cuerdas)",
        subtitle = "Mi · La · Re · Sol",
        minFreqHz = 34f,
        maxFreqHz = 250f,
        windowSize = 4096,
        strings = listOf(
            InstrumentString(4, "Mi", 1, 41.20f),
            InstrumentString(3, "La", 1, 55.00f),
            InstrumentString(2, "Re", 2, 73.42f),
            InstrumentString(1, "Sol", 2, 98.00f)
        )
    ),
    BASS_5(
        displayName = "Bajo (5 cuerdas)",
        subtitle = "Si · Mi · La · Re · Sol",
        minFreqHz = 26f,
        maxFreqHz = 250f,
        windowSize = 4096,
        strings = listOf(
            InstrumentString(5, "Si", 0, 30.87f),
            InstrumentString(4, "Mi", 1, 41.20f),
            InstrumentString(3, "La", 1, 55.00f),
            InstrumentString(2, "Re", 2, 73.42f),
            InstrumentString(1, "Sol", 2, 98.00f)
        )
    ),
    BASS_6(
        displayName = "Bajo (6 cuerdas)",
        subtitle = "Si · Mi · La · Re · Sol · Do",
        minFreqHz = 26f,
        maxFreqHz = 300f,
        windowSize = 4096,
        strings = listOf(
            InstrumentString(6, "Si", 0, 30.87f),
            InstrumentString(5, "Mi", 1, 41.20f),
            InstrumentString(4, "La", 1, 55.00f),
            InstrumentString(3, "Re", 2, 73.42f),
            InstrumentString(2, "Sol", 2, 98.00f),
            InstrumentString(1, "Do", 3, 130.81f)
        )
    ),
    VIOLIN(
        displayName = "Violín",
        subtitle = "Sol · Re · La · Mi",
        minFreqHz = 150f,
        maxFreqHz = 1100f,
        windowSize = 2048,
        strings = listOf(
            InstrumentString(4, "Sol", 3, 196.00f),
            InstrumentString(3, "Re", 4, 293.66f),
            InstrumentString(2, "La", 4, 440.00f),
            InstrumentString(1, "Mi", 5, 659.25f)
        )
    ),
    CELLO(
        displayName = "Violonchelo",
        subtitle = "Do · Sol · Re · La",
        minFreqHz = 50f,
        maxFreqHz = 450f,
        windowSize = 2048,
        strings = listOf(
            InstrumentString(4, "Do", 2, 65.41f),
            InstrumentString(3, "Sol", 2, 98.00f),
            InstrumentString(2, "Re", 3, 146.83f),
            InstrumentString(1, "La", 3, 220.00f)
        )
    ),
    UKULELE(
        displayName = "Ukelele",
        subtitle = "Sol · Do · Mi · La",
        minFreqHz = 200f,
        maxFreqHz = 800f,
        windowSize = 2048,
        strings = listOf(
            InstrumentString(4, "Sol", 4, 392.00f),
            InstrumentString(3, "Do", 4, 261.63f),
            InstrumentString(2, "Mi", 4, 329.63f),
            InstrumentString(1, "La", 4, 440.00f)
        )
    ),
    CHROMATIC(
        displayName = "Cromático",
        subtitle = "Cualquier nota",
        minFreqHz = 28f,
        maxFreqHz = 1200f,
        windowSize = 4096,
        strings = emptyList()
    )
}
