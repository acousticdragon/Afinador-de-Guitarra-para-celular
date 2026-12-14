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
    val selectedInstrument: Instrument = Instrument.GUITAR,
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
        private const val MAX_WINDOW_SIZE = 4096
        private const val HOP_SIZE = 512
    }

    private val _uiState = MutableStateFlow(TunerUiState())
    val uiState: StateFlow<TunerUiState> = _uiState.asStateFlow()

    @Volatile
    private var currentInstrument: Instrument = Instrument.GUITAR

    private val detector = YinPitchDetector(
        sampleRate = SAMPLE_RATE,
        maxBufferSize = MAX_WINDOW_SIZE
    )

    private var captureJob: Job? = null
    private val recentFreqs = ArrayDeque<Float>(3)
    private var smoothedFreq: Float? = null
    private var silentFrames = 0

    fun selectInstrument(instrument: Instrument) {
        currentInstrument = instrument
        recentFreqs.clear()
        smoothedFreq = null
        _uiState.value = _uiState.value.copy(
            selectedInstrument = instrument,
            noteName = "—",
            octave = null,
            cents = 0f,
            frequencyHz = null,
            direction = TuningDirection.IDLE,
            matchedStringNumber = null
        )
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (captureJob?.isActive == true) return

        captureJob = scope.launch(Dispatchers.Default) {
            val minBufferBytes = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_FLOAT
            )
            val bufferBytes = maxOf(minBufferBytes, MAX_WINDOW_SIZE * 4 * 2)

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
                _uiState.value = _uiState.value.copy(isListening = false)
                return@launch
            }

            val ringWindow = FloatArray(MAX_WINDOW_SIZE)
            val hopBuffer = FloatArray(HOP_SIZE)

            try {
                recorder.startRecording()
                _uiState.value = _uiState.value.copy(isListening = true)

                while (isActive) {
                    val read = recorder.read(hopBuffer, 0, HOP_SIZE, AudioRecord.READ_BLOCKING)
                    if (read <= 0) continue

                    System.arraycopy(ringWindow, read, ringWindow, 0, MAX_WINDOW_SIZE - read)
                    System.arraycopy(hopBuffer, 0, ringWindow, MAX_WINDOW_SIZE - read, read)

                    val instrument = currentInstrument
                    val result = detector.detect(
                        audioBuffer = ringWindow,
                        windowSize = instrument.windowSize,
                        minFrequencyHz = instrument.minFreqHz,
                        maxFrequencyHz = instrument.maxFreqHz
                    )

                    if (result != null && result.confidence >= 0.72f) {
                        silentFrames = 0
                        val stableFreq = stabilizeFrequency(result.frequencyHz)
                        val mapped = NoteMapper.mapFrequency(stableFreq, instrument)

                        _uiState.value = TunerUiState(
                            isListening = true,
                            selectedInstrument = instrument,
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
                        if (silentFrames > 28) {
                            recentFreqs.clear()
                            smoothedFreq = null
                            _uiState.value = TunerUiState(
                                isListening = true,
                                selectedInstrument = instrument
                            )
                        }
                    }
                }
            } finally {
                runCatching { recorder.stop() }
                recorder.release()
                _uiState.value = _uiState.value.copy(isListening = false)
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

        val sorted = recentFreqs.sorted()
        val median = sorted[sorted.size / 2]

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
