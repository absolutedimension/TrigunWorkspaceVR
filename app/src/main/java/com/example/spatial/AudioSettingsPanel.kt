package com.example.spatial

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AudioSettingsPanel(
    audioPulseGain: Float,
    baseRotationSpeed: Float,
    audioSyncEnabled: Boolean,
    isAudioPlaying: Boolean,
    currentSong: String,
    availableSongs: List<String>,
    onGainChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onSyncToggle: (Boolean) -> Unit,
    onPlayPauseToggle: (Boolean) -> Unit,
    onSongSelect: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .width(320.dp)
            .background(Color(0xCC0A0A1A), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFFE91E63), RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "🎛️ Audio & Environment",
                    color = Color(0xFFE91E63),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            var expanded by remember { mutableStateOf(false) }

            // Song Selection & Playback
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.weight(1f)) {
                    Button(
                        onClick = { expanded = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E1E2E))
                    ) {
                        Text(text = "🎵 ${currentSong.take(15)}...", color = Color.White, fontSize = 12.sp)
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.background(Color(0xFF1E1E2E))
                    ) {
                        availableSongs.forEach { song ->
                            DropdownMenuItem(
                                text = { Text(song, color = Color.White, fontSize = 12.sp) },
                                onClick = {
                                    onSongSelect(song)
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = { onPlayPauseToggle(!isAudioPlaying) },
                    colors = ButtonDefaults.buttonColors(containerColor = if (isAudioPlaying) Color(0xFFE91E63) else Color(0xFF4CAF50))
                ) {
                    Text(text = if (isAudioPlaying) "⏸ Pause" else "▶ Play", color = Color.White, fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Audio Sync Toggle
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Audio Sync (React to music)", color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Switch(
                    checked = audioSyncEnabled,
                    onCheckedChange = onSyncToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFFE91E63),
                        checkedTrackColor = Color(0x88E91E63)
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Pulse Gain Slider
            Text(text = "Pulse Intensity: ${String.format("%.1f", audioPulseGain)}x", color = Color(0xFFB0B0B0), fontSize = 12.sp)
            Slider(
                value = audioPulseGain,
                onValueChange = onGainChange,
                valueRange = 0.5f..5.0f,
                colors = SliderDefaults.colors(
                    thumbColor = Color(0xFFE91E63),
                    activeTrackColor = Color(0xFFE91E63)
                )
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Rotation Speed Slider
            Text(text = "Orbit Speed: ${String.format("%.2f", baseRotationSpeed)}", color = Color(0xFFB0B0B0), fontSize = 12.sp)
            Slider(
                value = baseRotationSpeed,
                onValueChange = onSpeedChange,
                valueRange = 0.0f..0.1f,
                colors = SliderDefaults.colors(
                    thumbColor = Color(0xFF4CAF50),
                    activeTrackColor = Color(0xFF4CAF50)
                )
            )
        }
    }
}
