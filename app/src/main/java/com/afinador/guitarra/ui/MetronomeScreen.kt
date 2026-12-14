package com.afinador.guitarra.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.afinador.guitarra.audio.MetronomeUiState
import com.afinador.guitarra.audio.TimeSignature
import com.afinador.guitarra.ui.theme.BgDark
import com.afinador.guitarra.ui.theme.LoosenCoral
import com.afinador.guitarra.ui.theme.SurfaceDark
import com.afinador.guitarra.ui.theme.TextMuted
import com.afinador.guitarra.ui.theme.TextPrimary
import com.afinador.guitarra.ui.theme.TightenAmber
import com.afinador.guitarra.ui.theme.TuneGreen
import kotlin.math.roundToInt

@Composable
fun MetronomeContent(
    state: MetronomeUiState,
    onBpmChange: (Int) -> Unit,
    onTimeSignatureChange: (TimeSignature) -> Unit,
    onTapTempo: () -> Unit,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. Indicador visual de pulsos
        Row(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (beat in 1..state.timeSignature.beats) {
                val isActive = state.isPlaying && state.currentBeat == beat
                val targetColor = when {
                    isActive && beat == 1 -> TuneGreen
                    isActive -> TightenAmber
                    else -> SurfaceDark
                }
                val dotColor by animateColorAsState(
                    targetValue = targetColor,
                    animationSpec = tween(durationMillis = 80),
                    label = "beatDot"
                )
                val dotSize = if (beat == 1) 20.dp else 16.dp
                Box(
                    modifier = Modifier
                        .size(dotSize)
                        .clip(CircleShape)
                        .background(dotColor)
                        .border(
                            width = 1.dp,
                            color = if (isActive) dotColor else Color.White.copy(alpha = 0.12f),
                            shape = CircleShape
                        )
                )
            }
        }

        // 2. Bloque central: BPM + Controles rápidos + Slider
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = state.bpm.toString(),
                color = TextPrimary,
                fontSize = 88.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 88.sp
            )
            Text(
                text = "BPM",
                color = TextMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 3.sp
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Botones -5 / -1 / +1 / +5
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StepBpmButton(label = "-5", onClick = { onBpmChange(state.bpm - 5) })
                StepBpmButton(label = "-1", onClick = { onBpmChange(state.bpm - 1) })
                Spacer(modifier = Modifier.width(6.dp))
                StepBpmButton(label = "+1", onClick = { onBpmChange(state.bpm + 1) })
                StepBpmButton(label = "+5", onClick = { onBpmChange(state.bpm + 5) })
            }

            Spacer(modifier = Modifier.height(18.dp))

            Slider(
                value = state.bpm.toFloat(),
                onValueChange = { onBpmChange(it.roundToInt()) },
                valueRange = 40f..240f,
                colors = SliderDefaults.colors(
                    thumbColor = TuneGreen,
                    activeTrackColor = TuneGreen,
                    inactiveTrackColor = SurfaceDark
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Selector de compás (2/4, 3/4, 4/4, 6/8)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TimeSignature.entries.forEach { sig ->
                    val selected = sig == state.timeSignature
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) TuneGreen.copy(alpha = 0.16f) else SurfaceDark)
                            .border(
                                width = 1.dp,
                                color = if (selected) TuneGreen else Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(50)
                            )
                            .clickable { onTimeSignatureChange(sig) }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = sig.label,
                            color = if (selected) TuneGreen else TextMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // 3. Botones inferiores: Tap Tempo + Iniciar/Detener
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SurfaceDark)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(50))
                    .clickable { onTapTempo() }
            ) {
                Text(
                    text = "TAP TEMPO",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
            }

            Button(
                onClick = onTogglePlay,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.isPlaying) LoosenCoral else TuneGreen,
                    contentColor = BgDark
                ),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .weight(1.3f)
                    .height(54.dp)
            ) {
                Text(
                    text = if (state.isPlaying) "DETENER" else "INICIAR",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

@Composable
private fun StepBpmButton(
    label: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 56.dp, height = 40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceDark)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .clickable { onClick() }
    ) {
        Text(
            text = label,
            color = TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
