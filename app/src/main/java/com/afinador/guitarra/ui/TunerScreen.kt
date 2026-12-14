package com.afinador.guitarra.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.afinador.guitarra.audio.Instrument
import com.afinador.guitarra.audio.MetronomeUiState
import com.afinador.guitarra.audio.TimeSignature
import com.afinador.guitarra.audio.TunerUiState
import com.afinador.guitarra.audio.TuningDirection
import com.afinador.guitarra.ui.theme.BgDark
import com.afinador.guitarra.ui.theme.LoosenCoral
import com.afinador.guitarra.ui.theme.SurfaceDark
import com.afinador.guitarra.ui.theme.TextMuted
import com.afinador.guitarra.ui.theme.TextPrimary
import com.afinador.guitarra.ui.theme.TightenAmber
import com.afinador.guitarra.ui.theme.TuneGreen
import kotlin.math.roundToInt

enum class AppMode(val label: String) {
    TUNER("Afinador"),
    METRONOME("Metrónomo")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(
    activeMode: AppMode,
    onModeChange: (AppMode) -> Unit,
    tunerState: TunerUiState,
    metronomeState: MetronomeUiState,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onSelectInstrument: (Instrument) -> Unit,
    onBpmChange: (Int) -> Unit,
    onTimeSignatureChange: (TimeSignature) -> Unit,
    onTapTempo: () -> Unit,
    onToggleMetronome: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Selector superior minimalista: Afinador | Metrónomo
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SurfaceDark)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(50))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AppMode.entries.forEach { mode ->
                    val selected = mode == activeMode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable { onModeChange(mode) }
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = mode.label,
                            color = if (selected) TextPrimary else TextMuted,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            when (activeMode) {
                AppMode.TUNER -> {
                    if (!hasPermission) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            PermissionPrompt(
                                onRequestPermission = onRequestPermission,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    } else {
                        TunerContent(
                            state = tunerState,
                            onSelectInstrument = onSelectInstrument
                        )
                    }
                }

                AppMode.METRONOME -> {
                    MetronomeContent(
                        state = metronomeState,
                        onBpmChange = onBpmChange,
                        onTimeSignatureChange = onTimeSignatureChange,
                        onTapTempo = onTapTempo,
                        onTogglePlay = onToggleMetronome
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TunerContent(
    state: TunerUiState,
    onSelectInstrument: (Instrument) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var showInstrumentSheet by remember { mutableStateOf(false) }

    LaunchedEffect(state.direction) {
        if (state.direction == TuningDirection.IN_TUNE) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val targetColor = when (state.direction) {
        TuningDirection.IN_TUNE -> TuneGreen
        TuningDirection.TIGHTEN -> TightenAmber
        TuningDirection.LOOSEN -> LoosenCoral
        TuningDirection.IDLE -> TextMuted
    }
    val accentColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 180),
        label = "accentColor"
    )

    val animatedCents by animateFloatAsState(
        targetValue = if (state.direction == TuningDirection.IDLE) 0f else state.cents,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "needleCents"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. Selector de instrumento + referencia
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SurfaceDark)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(50))
                    .clickable { showInstrumentSheet = true }
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "${state.selectedInstrument.displayName}  ▾",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "La4 = 440 Hz",
                color = TextMuted.copy(alpha = 0.7f),
                fontSize = 11.sp
            )
        }

        // 2. Bloque central: Nota en español + Aguja + Acción
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = state.noteName,
                    color = if (state.direction == TuningDirection.IDLE) TextMuted else TextPrimary,
                    fontSize = 96.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 96.sp
                )
                if (state.octave != null) {
                    Text(
                        text = state.octave.toString(),
                        color = accentColor,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 4.dp, bottom = 14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val infoText = if (state.frequencyHz != null) {
                val sign = if (state.cents > 0.5f) "+" else ""
                String.format("%.1f Hz · %s%d cents", state.frequencyHz, sign, state.cents.roundToInt())
            } else {
                "Toca una cuerda..."
            }
            Text(
                text = infoText,
                color = TextMuted,
                fontSize = 14.sp
            )

            Spacer(modifier = Modifier.height(36.dp))

            TuningGauge(
                cents = animatedCents,
                isActive = state.direction != TuningDirection.IDLE,
                accentColor = accentColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            )

            Spacer(modifier = Modifier.height(28.dp))

            val actionText = when (state.direction) {
                TuningDirection.TIGHTEN -> "AJUSTAR CUERDA  ↑"
                TuningDirection.LOOSEN -> "DESAJUSTAR CUERDA  ↓"
                TuningDirection.IN_TUNE -> "AFINADA  ✓"
                TuningDirection.IDLE -> "ESCUCHANDO"
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Text(
                    text = actionText,
                    color = accentColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
        }

        // 3. Cuerdas del instrumento seleccionado
        if (state.selectedInstrument.strings.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                state.selectedInstrument.strings.forEach { instrString ->
                    val isMatched = state.matchedStringNumber == instrString.number
                    val pillColor = if (isMatched) accentColor else SurfaceDark
                    val labelColor = if (isMatched) BgDark else TextMuted

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(pillColor)
                            .border(
                                width = 1.dp,
                                color = if (isMatched) accentColor else Color.White.copy(alpha = 0.08f),
                                shape = CircleShape
                            )
                    ) {
                        Text(
                            text = instrString.spanishName,
                            color = labelColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${instrString.number}ª",
                            color = labelColor.copy(alpha = 0.75f),
                            fontSize = 10.sp
                        )
                    }
                }
            }
        } else {
            Text(
                text = "Modo cromático · Detecta cualquier nota",
                color = TextMuted.copy(alpha = 0.7f),
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }
    }

    if (showInstrumentSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showInstrumentSheet = false },
            sheetState = sheetState,
            containerColor = SurfaceDark,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Elegir instrumento",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 14.dp)
                )

                Instrument.entries.forEach { instrument ->
                    val isSelected = instrument == state.selectedInstrument
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isSelected) TuneGreen.copy(alpha = 0.14f)
                                else Color.White.copy(alpha = 0.03f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) TuneGreen.copy(alpha = 0.5f) else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                onSelectInstrument(instrument)
                                showInstrumentSheet = false
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = instrument.displayName,
                                color = if (isSelected) TuneGreen else TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = instrument.subtitle,
                                color = TextMuted,
                                fontSize = 12.sp
                            )
                        }
                        if (isSelected) {
                            Text(
                                text = "✓",
                                color = TuneGreen,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TuningGauge(
    cents: Float,
    isActive: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val centerX = width / 2f
        val centerY = height / 2f

        drawRoundRect(
            color = SurfaceDark,
            topLeft = Offset(0f, centerY - 6.dp.toPx()),
            size = Size(width, 12.dp.toPx()),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )

        val targetHalfWidth = (3f / 50f) * (width / 2f)
        drawRoundRect(
            color = TuneGreen.copy(alpha = 0.25f),
            topLeft = Offset(centerX - targetHalfWidth, centerY - 10.dp.toPx()),
            size = Size(targetHalfWidth * 2f, 20.dp.toPx()),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )

        drawLine(
            color = Color.White.copy(alpha = 0.45f),
            start = Offset(centerX, centerY - 18.dp.toPx()),
            end = Offset(centerX, centerY + 18.dp.toPx()),
            strokeWidth = 2.dp.toPx()
        )

        val normalized = (cents / 50f).coerceIn(-1f, 1f)
        val indicatorX = centerX + normalized * (width / 2f - 12.dp.toPx())
        val radius = if (isActive) 12.dp.toPx() else 8.dp.toPx()

        drawCircle(
            color = accentColor.copy(alpha = 0.28f),
            radius = radius * 1.55f,
            center = Offset(indicatorX, centerY)
        )
        drawCircle(
            color = accentColor,
            radius = radius,
            center = Offset(indicatorX, centerY)
        )
    }
}

@Composable
private fun PermissionPrompt(
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Se necesita el micrófono",
            color = TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "El afinador analiza el sonido de tu instrumento en tiempo real sin grabar ni guardar audio.",
            color = TextMuted,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onRequestPermission,
            colors = ButtonDefaults.buttonColors(
                containerColor = TuneGreen,
                contentColor = BgDark
            ),
            shape = RoundedCornerShape(50)
        ) {
            Text(
                text = "Permitir micrófono",
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}
