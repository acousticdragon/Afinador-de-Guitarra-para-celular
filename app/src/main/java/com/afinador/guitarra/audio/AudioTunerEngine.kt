package com.afinador.guitarra.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TunerUiState(
    val isListening: Boolean = false,
    val noteName: String = "—",
    val octave: Int? = null,
    val cents: Float = 0f,
    val frequencyHz: Float? = null,
    val direction: TuningDirection = TuningDirection.IDLE,
    val matchedStringNumber: Int? = null,
    val confidence: Float = 0f
)

class AudioTunerEngine(
    private val scope: CoroutineScope
) {
    companion object {
        private const val SAMPLE_RATE = 48000
        private const val WINDOW_SIZE = 2048
        private const val HOP_SIZE = 512
    }

    private val _uiState = MutableStateFlow(TunerUiState())
    val uiState: StateFlow<TunerUiState> = _uiState.asStateFlow()

    private val detector = YinPitchDetector(
        sampleRate = SAMPLE_RATE,
        bufferSize = WINDOW_SIZE
    )

    private var captureJob: Job? = null
    private val recentFreqs = ArrayDeque<Float>(3)
    private var smoothedFreq: Float? = null
    private var silentFrames = 0

    @SuppressLint("MissingPermission")
    fun start() {
        if (captureJob?.isActive == true) return

        captureJob = scope.launch(Dispatchers.Default) {
            val minBufferBytes = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_FLOAT
            )
            val bufferBytes = maxOf(minBufferBytes, WINDOW_SIZE * 4 * 2)

            val recorder = AudioRecord(
                MediaRecorder.AudioSource.UNPROCESSED,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_FLOAT,
                bufferBytes
            ).let { rec ->
                if (rec.state == AudioRecord.STATE_INITIALIZED) rec
                else {
                    rec.release()
                    AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_FLOAT,
                        bufferBytes
                    )
                }
            }

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                _uiState.value = TunerUiState(isListening = false)
                return@launch
            }

            val ringWindow = FloatArray(WINDOW_SIZE)
            val hopBuffer = FloatArray(HOP_SIZE)

            try {
                recorder.startRecording()
                _uiState.value = _uiState.value.copy(isListening = true)

                while (isActive) {
                    val read = recorder.read(hopBuffer, 0, HOP_SIZE, AudioRecord.READ_BLOCKING)
                    if (read <= 0) continue

                    // Desplazar ventana deslizante para actualización fluida (~93 Hz)
                    System.arraycopy(ringWindow, read, ringWindow, 0, WINDOW_SIZE - read)
                    System.arraycopy(hopBuffer, 0, ringWindow, WINDOW_SIZE - read, read)

                    val result = detector.detect(ringWindow)
                    if (result != null && result.confidence >= 0.72f) {
                        silentFrames = 0
                        val stableFreq = stabilizeFrequency(result.frequencyHz)
                        val mapped = NoteMapper.mapFrequency(stableFreq)

                        _uiState.value = TunerUiState(
                            isListening = true,
                            noteName = mapped.spanishName,
                            octave = mapped.octave,
                            cents = mapped.cents,
                            frequencyHz = mapped.detectedFrequencyHz,
                            direction = mapped.direction,
                            matchedStringNumber = mapped.matchedString?.number,
                            confidence = result.confidence
                        )
                    } else {
                        silentFrames++
                        if (silentFrames > 28) { // ~300 ms sin señal clara
                            recentFreqs.clear()
                            smoothedFreq = null
                            _uiState.value = TunerUiState(isListening = true)
                        }
                    }
                }
            } finally {
                runCatching { recorder.stop() }
                recorder.release()
                _uiState.value = TunerUiState(isListening = false)
            }
        }
    }

    fun stop() {
        captureJob?.cancel()
        captureJob = null
    }

    private fun stabilizeFrequency(rawFreq: Float): Float {
        if (recentFreqs.size >= 3) recentFreqs.removeFirst()
        recentFreqs.addLast(rawFreq)

        // Filtro de mediana de 3 muestras para descartar saltos aislados
        val sorted = recentFreqs.sorted()
        val median = sorted[sorted.size / 2]

        // Si hubo un cambio grande de nota (> 4%), reinicia el suavizado EMA
        val prev = smoothedFreq
        val next = if (prev == null || kotlin.math.abs(median - prev) / prev > 0.04f) {
            median
        } else {
            prev * 0.72f + median * 0.28f
        }
        smoothedFreq = next
        return next
    }
}
