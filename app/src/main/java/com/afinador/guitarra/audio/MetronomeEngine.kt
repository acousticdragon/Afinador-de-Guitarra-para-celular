package com.afinador.guitarra.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

enum class TimeSignature(val label: String, val beats: Int) {
    TWO_FOUR("2/4", 2),
    THREE_FOUR("3/4", 3),
    FOUR_FOUR("4/4", 4),
    SIX_EIGHT("6/8", 6)
}

data class MetronomeUiState(
    val isPlaying: Boolean = false,
    val bpm: Int = 100,
    val timeSignature: TimeSignature = TimeSignature.FOUR_FOUR,
    val currentBeat: Int = 0 // 0 = detenido, 1..beats cuando suena
)

/**
 * Metrónomo de precisión por muestra usando AudioTrack en modo STREAM.
 * Al contar muestras exactas de PCM a 48 kHz, elimina el jitter de los timers de UI.
 */
class MetronomeEngine(
    private val scope: CoroutineScope
) {
    companion object {
        private const val SAMPLE_RATE = 48000
        private const val MIN_BPM = 40
        private const val MAX_BPM = 240
    }

    private val _uiState = MutableStateFlow(MetronomeUiState())
    val uiState: StateFlow<MetronomeUiState> = _uiState.asStateFlow()

    @Volatile
    private var currentBpm: Int = 100

    @Volatile
    private var currentSignature: TimeSignature = TimeSignature.FOUR_FOUR

    private var playJob: Job? = null
    private val tapTimestamps = ArrayDeque<Long>(4)

    private val accentClick = generateClickSamples(freqHz = 1280.0, amplitude = 0.85)
    private val regularClick = generateClickSamples(freqHz = 860.0, amplitude = 0.55)

    fun setBpm(bpm: Int) {
        val clamped = bpm.coerceIn(MIN_BPM, MAX_BPM)
        currentBpm = clamped
        _uiState.value = _uiState.value.copy(bpm = clamped)
    }

    fun setTimeSignature(signature: TimeSignature) {
        currentSignature = signature
        _uiState.value = _uiState.value.copy(timeSignature = signature, currentBeat = 0)
    }

    fun tapTempo() {
        val now = System.currentTimeMillis()
        val last = tapTimestamps.lastOrNull()
        if (last != null && now - last > 2000L) {
            tapTimestamps.clear()
        }
        tapTimestamps.addLast(now)
        if (tapTimestamps.size > 4) tapTimestamps.removeFirst()

        if (tapTimestamps.size >= 2) {
            val intervals = tapTimestamps.zipWithNext { a, b -> b - a }
            val avgMs = intervals.average()
            if (avgMs > 0) {
                setBpm((60000.0 / avgMs).roundToInt())
            }
        }
    }

    fun toggle() {
        if (_uiState.value.isPlaying) stop() else start()
    }

    fun start() {
        if (playJob?.isActive == true) return

        playJob = scope.launch(Dispatchers.Default) {
            val minBuffer = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuffer, SAMPLE_RATE / 5))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            val silenceChunk = ShortArray(2048)
            var beatIndex = 0

            try {
                track.play()
                _uiState.value = _uiState.value.copy(isPlaying = true)

                while (isActive) {
                    val sig = currentSignature
                    val bpm = currentBpm
                    val beatNumber = (beatIndex % sig.beats) + 1
                    beatIndex++

                    _uiState.value = _uiState.value.copy(
                        isPlaying = true,
                        currentBeat = beatNumber
                    )

                    val totalBeatSamples = ((SAMPLE_RATE * 60.0) / bpm).roundToInt()
                    val click = if (beatNumber == 1) accentClick else regularClick
                    val clickLen = click.size.coerceAtMost(totalBeatSamples)

                    track.write(click, 0, clickLen)

                    var remainingSilence = totalBeatSamples - clickLen
                    while (remainingSilence > 0 && isActive) {
                        val toWrite = minOf(remainingSilence, silenceChunk.size)
                        track.write(silenceChunk, 0, toWrite)
                        remainingSilence -= toWrite
                    }
                }
            } finally {
                runCatching {
                    track.pause()
                    track.flush()
                    track.stop()
                }
                track.release()
                _uiState.value = _uiState.value.copy(isPlaying = false, currentBeat = 0)
            }
        }
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
        _uiState.value = _uiState.value.copy(isPlaying = false, currentBeat = 0)
    }

    private fun generateClickSamples(freqHz: Double, amplitude: Double): ShortArray {
        val durationMs = 24
        val count = (SAMPLE_RATE * durationMs) / 1000
        return ShortArray(count) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val envelope = exp(-t * 160.0)
            val sample = sin(2.0 * PI * freqHz * t) * envelope * amplitude
            (sample * Short.MAX_VALUE).roundToInt().toShort()
        }
    }
}
