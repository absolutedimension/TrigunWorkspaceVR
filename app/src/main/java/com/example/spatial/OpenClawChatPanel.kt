package com.example.spatial

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ChatMessage(val role: String, val content: String)

// ── Color tokens ─────────────────────────────────────────────────────────────
private val BG_DEEP    = Color(0xFF160A0A)
private val BG_SURFACE = Color(0xFF281313)
private val AMBER      = Color(0xFFFF9900)
private val AMBER_DIM  = Color(0xFF663300)
private val WHITE80    = Color(0xCCFFFFFF)
private val WHITE40    = Color(0x66FFFFFF)
private val WHITE20    = Color(0x33FFFFFF)
private val RED        = Color(0xFFFF4455)
private val LIME       = Color(0xFF00FF88)

@Composable
fun OpenClawChatPanel(
    panelPosition: String,
    openClawUrl: String,
    isConnected: Boolean,
    visClient: VisualisationClient,
    onUrlChange: (String) -> Unit,
    onPingOpenClaw: () -> Unit
) {
    var inputMessage by remember { mutableStateOf("") }
    var messages by remember { mutableStateOf(listOf(ChatMessage("ai", "Hello. I am OpenClaw. How may I assist you today?"))) }
    var isLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val sessionKey = remember { "user_${System.currentTimeMillis()}" }

    val pulseAlpha by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.5f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "pulseAlpha"
    )

    fun sendMessage() {
        if (inputMessage.isBlank() || isLoading) return
        val text = inputMessage
        messages = messages + ChatMessage("user", text)
        inputMessage = ""
        isLoading = true

        scope.launch {
            val response = visClient.chat(text, sessionKey)
            messages = messages + ChatMessage("ai", response ?: "Error: Connection timed out or OpenClaw is offline.")
            isLoading = false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(BG_DEEP)
            .border(1.dp, AMBER_DIM, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {

            // ── Header ──────────────────────────────────────────────────────
            Box(
                Modifier.fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(AMBER_DIM, BG_SURFACE)), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🤖", fontSize = 20.sp)
                        Spacer(Modifier.width(8.dp))
                        Text("OPENCLAW TERMINAL",
                            color = AMBER, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace, letterSpacing = 1.5.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("📍 $panelPosition", color = WHITE40, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
            }

            // ── Message History ──────────────────────────────────────────────
            Box(
                Modifier.weight(1f)
                    .fillMaxWidth()
                    .background(BG_SURFACE, RoundedCornerShape(10.dp))
                    .border(1.dp, WHITE20, RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                LazyColumn(Modifier.fillMaxSize(), reverseLayout = false) {
                    items(messages) { msg ->
                        val isUser = msg.role == "user"
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                        ) {
                            Box(
                                Modifier.fillMaxWidth(0.85f)
                                    .background(if (isUser) AMBER_DIM else Color.DarkGray.copy(0.4f), RoundedCornerShape(8.dp))
                                    .border(1.dp, if (isUser) AMBER.copy(0.3f) else WHITE20.copy(0.5f), RoundedCornerShape(8.dp))
                                    .padding(8.dp)
                            ) {
                                Text(msg.content, color = WHITE80, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                    if (isLoading) {
                        item {
                            Text("OpenClaw is typing...", color = AMBER, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }

            // ── Input Field ──────────────────────────────────────────────────
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = inputMessage, onValueChange = { inputMessage = it },
                    placeholder = { Text("Ask something...", color = WHITE40, fontSize = 11.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AMBER, unfocusedBorderColor = WHITE20,
                        focusedTextColor = WHITE80, unfocusedTextColor = WHITE80,
                        cursorColor = AMBER
                    ),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { sendMessage() })
                )
                
                Button(
                    onClick = { sendMessage() },
                    colors = ButtonDefaults.buttonColors(containerColor = AMBER_DIM),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(48.dp),
                    border = BorderStroke(1.dp, AMBER),
                    enabled = !isLoading
                ) { Text("SEND", color = AMBER, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                
                Button(
                    onClick = { messages = emptyList(); isLoading = false },
                    colors = ButtonDefaults.buttonColors(containerColor = RED.copy(0.2f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(48.dp),
                    border = BorderStroke(1.dp, RED.copy(0.5f))
                ) { Text("CLR", color = RED, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }

            // ── OpenClaw Connection ───────────────────────────────────────────
            HorizontalDivider(color = WHITE20)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).background(
                    if (isConnected) LIME.copy(alpha = pulseAlpha) else RED,
                    RoundedCornerShape(4.dp)))
                Text(if (isConnected) "Gateway Linked" else "Gateway Offline",
                    color = if (isConnected) LIME else RED, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.weight(1f))
                
                Button(
                    onClick = onPingOpenClaw,
                    colors = ButtonDefaults.buttonColors(containerColor = AMBER.copy(alpha = 0.15f)),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, AMBER.copy(0.5f)),
                    modifier = Modifier.height(28.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) { Text("Ping", color = AMBER, fontSize = 9.sp) }
            }
        }
    }
}
