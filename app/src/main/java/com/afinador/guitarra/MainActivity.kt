package com.afinador.guitarra

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.afinador.guitarra.audio.AudioTunerEngine
import com.afinador.guitarra.audio.MetronomeEngine
import com.afinador.guitarra.ui.AppMode
import com.afinador.guitarra.ui.MainAppScreen
import com.afinador.guitarra.ui.theme.AfinadorTheme

class MainActivity : ComponentActivity() {

    private val tunerEngine by lazy { AudioTunerEngine(lifecycleScope) }
    private val metronomeEngine by lazy { MetronomeEngine(lifecycleScope) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            AfinadorTheme {
                var activeMode by remember { mutableStateOf(AppMode.TUNER) }
                var hasPermission by remember {
                    mutableStateOf(
                        ContextCompat.checkSelfPermission(
                            this,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                    )
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    hasPermission = granted
                    if (granted && activeMode == AppMode.TUNER) {
                        tunerEngine.start()
                    }
                }

                LaunchedEffect(Unit) {
                    if (!hasPermission) {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }

                LaunchedEffect(activeMode, hasPermission) {
                    if (activeMode == AppMode.TUNER) {
                        metronomeEngine.stop()
                        if (hasPermission) tunerEngine.start()
                    } else {
                        tunerEngine.stop()
                    }
                }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner, hasPermission, activeMode) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> {
                                if (hasPermission && activeMode == AppMode.TUNER) {
                                    tunerEngine.start()
                                }
                            }
                            Lifecycle.Event.ON_PAUSE -> {
                                tunerEngine.stop()
                                metronomeEngine.stop()
                            }
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        tunerEngine.stop()
                        metronomeEngine.stop()
                    }
                }

                val tunerState by tunerEngine.uiState.collectAsStateWithLifecycle()
                val metronomeState by metronomeEngine.uiState.collectAsStateWithLifecycle()

                MainAppScreen(
                    activeMode = activeMode,
                    onModeChange = { activeMode = it },
                    tunerState = tunerState,
                    metronomeState = metronomeState,
                    hasPermission = hasPermission,
                    onRequestPermission = {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onSelectInstrument = { instrument ->
                        tunerEngine.selectInstrument(instrument)
                    },
                    onBpmChange = { metronomeEngine.setBpm(it) },
                    onTimeSignatureChange = { metronomeEngine.setTimeSignature(it) },
                    onTapTempo = { metronomeEngine.tapTempo() },
                    onToggleMetronome = { metronomeEngine.toggle() }
                )
            }
        }
    }
}
