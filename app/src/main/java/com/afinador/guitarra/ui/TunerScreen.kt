package com.afinador.guitarra.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.afinador.guitarra.audio.NoteMapper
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

@Composable
fun TunerScreen(
    state: TunerUiState,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    // Vibración sutil al entrar en afinación exacta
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        if (!hasPermission) {
            PermissionPrompt(
                onRequestPermission = onRequestPermission,
                modifier = Modifier.align(Alignment.Center)
            )
            return@Box
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. Cabecera minimalista
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "AFINADOR",
                    color = TextMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 3.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "La4 = 440 Hz · Estándar",
                    color = TextMuted.copy(alpha = 0.65f),
                    fontSize = 12.sp
                )
            }

            // 2. Bloque central: Nota en español + Indicador + Acción (Ajustar / Desajustar)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Nota principal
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

                // Frecuencia y cents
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

                // Barra de afinación precisa
                TuningGauge(
                    cents = animatedCents,
                    isActive = state.direction != TuningDirection.IDLE,
                    accentColor = accentColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                )

                Spacer(modifier = Modifier.height(28.dp))

                // Etiqueta clara de acción: Ajustar / Desajustar / Afinada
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

            // 3. Indicador inferior de las 6 cuerdas (6ª Mi -> 1ª Mi)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                NoteMapper.STANDARD_GUITAR_STRINGS.forEach { guitarString ->
                    val isMatched = state.matchedStringNumber == guitarString.number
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
                            text = guitarString.spanishName,
                            color = labelColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${guitarString.number}ª",
                            color = labelColor.copy(alpha = 0.75f),
                            fontSize = 10.sp
                        )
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

        // Riel horizontal de fondo
        drawRoundRect(
            color = SurfaceDark,
            topLeft = Offset(0f, centerY - 6.dp.toPx()),
            size = Size(width, 12.dp.toPx()),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )

        // Zona central objetivo (±3 cents respecto al rango ±50 cents)
        val targetHalfWidth = (3f / 50f) * (width / 2f)
        drawRoundRect(
            color = TuneGreen.copy(alpha = 0.25f),
            topLeft = Offset(centerX - targetHalfWidth, centerY - 10.dp.toPx()),
            size = Size(targetHalfWidth * 2f, 20.dp.toPx()),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )

        // Marca fija central
        drawLine(
            color = Color.White.copy(alpha = 0.45f),
            start = Offset(centerX, centerY - 18.dp.toPx()),
            end = Offset(centerX, centerY + 18.dp.toPx()),
            strokeWidth = 2.dp.toPx()
        )

        // Aguja móvil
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
            text = "El afinador analiza el sonido de tu guitarra en tiempo real sin grabar ni guardar audio.",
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
