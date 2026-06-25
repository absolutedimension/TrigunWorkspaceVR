package com.example.spatial

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Dedicated full-screen spatial panel for Professor Nova voice agent.
 * Lives as its own entity to the right of the student, always visible.
 */
@Composable
fun VoiceAgentPanel(
    voiceClient: VoiceAgentClient?,
    currentSubjectLabel: String
) {
    var agentStatus by remember { mutableStateOf("initializing...") }
    val transcripts = remember { mutableStateListOf<Pair<String, String>>() }
    val listState = rememberLazyListState()

    // Auto-scroll to newest message
    LaunchedEffect(transcripts.size) {
        if (transcripts.isNotEmpty()) {
            listState.animateScrollToItem(transcripts.lastIndex)
        }
    }

    LaunchedEffect(voiceClient) {
        if (voiceClient == null) return@LaunchedEffect
        voiceClient.connect()
    }

    DisposableEffect(voiceClient) {
        voiceClient?.onEvent = { event ->
            when (event) {
                is VoiceAgentClient.VoiceEvent.StatusChanged -> {
                    agentStatus = event.status
                }
                is VoiceAgentClient.VoiceEvent.Transcript -> {
                    transcripts.add(event.role to event.text)
                }
                else -> {}
            }
        }
        onDispose { voiceClient?.onEvent = null }
    }

    val statusColor = when (agentStatus) {
        "listening quietly..." -> Color(0xFF00FF88)
        "recording..."         -> Color(0xFFFF4040)
        "thinking..."          -> Color(0xFFFFD700)
        "speaking..."          -> Color(0xFF7C6CFC)
        else                   -> Color(0xFF555555)
    }

    Box(
        modifier = Modifier
            .width(340.dp)
            .heightIn(min = 300.dp, max = 500.dp)
            .background(Color(0xFF0A0F1E), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFF7C6CFC), RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {

            // ── Header ──
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("🤖", fontSize = 20.sp)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Professor Nova",
                        color = Color.White, fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        currentSubjectLabel.ifBlank { "Welcome Lobby" },
                        color = Color(0xFF888888), fontSize = 11.sp
                    )
                }

                // Pulsing status dot
                Box(
                    Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(Modifier.width(6.dp))
                Text(agentStatus, color = statusColor, fontSize = 10.sp)
            }

            Spacer(Modifier.height(12.dp))

            // ── Transcript Chat ──
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF111827))
                    .padding(8.dp)
            ) {
                if (transcripts.isEmpty()) {
                    Text(
                        "🎙 Hands-Free Mode Active.\nJust speak to Professor Nova!",
                        color = Color(0xFF555555), fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        items(transcripts) { (role, text) ->
                            val isUser = role == "user"
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                            ) {
                                Text(
                                    text = if (isUser) "You" else "Prof. Nova",
                                    color = if (isUser) Color(0xFF5B8CFF) else Color(0xFF7C6CFC),
                                    fontSize = 9.sp, fontWeight = FontWeight.Bold
                                )
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = 260.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (isUser) Color(0xFF1E3A5F) else Color(0xFF2D1B69)
                                        )
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = text,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // ── Bottom status bar ──
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF1E3A5F))
                    .padding(10.dp)
            ) {
                Text(
                    "🎙 Hands-Free — Just speak!",
                    color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
