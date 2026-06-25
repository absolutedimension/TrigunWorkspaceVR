package com.example.spatial

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ── Color tokens ─────────────────────────────────────────────────────────────
private val BG_DEEP    = Color(0xFF080916)
private val BG_SURFACE = Color(0xFF101328)
private val CYAN       = Color(0xFF00D4FF)
private val CYAN_DIM   = Color(0xFF004D66)
private val CYAN_GLOW  = Color(0x4400D4FF)
private val LIME       = Color(0xFF00FF88)
private val GOLD       = Color(0xFFFFCC00)
private val WHITE80    = Color(0xCCFFFFFF)
private val WHITE40    = Color(0x66FFFFFF)
private val WHITE20    = Color(0x33FFFFFF)
private val RED        = Color(0xFFFF4455)

@Composable
fun VisualiseMyDataPanel(
    panelPosition:    String,
    engineState:      EngineState,
    engineProgress:   Float,
    nodeCount:        Int,
    edgeCount:        Int,
    openClawUrl:      String,
    isConnected:      Boolean,
    onUrlChange:      (String) -> Unit,
    onSpawnSample:    () -> Unit,
    onSpawnQuery:     (String, VisMode) -> Unit,
    onPause:          () -> Unit,
    onResume:         () -> Unit,
    onReLayout:       () -> Unit,
    onClear:          () -> Unit,
    onPingOpenClaw:   () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf(VisMode.FORCE_DIRECTED) }
    var sourceTab by remember { mutableStateOf(0) }  // 0=Sample, 1=Query
    var urlInput  by remember { mutableStateOf(openClawUrl) }

    val pulseAlpha by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.5f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "pulseAlpha"
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(BG_DEEP)
            .border(1.dp, CYAN_DIM, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {

            // ── Header ──────────────────────────────────────────────────────
            Box(
                Modifier.fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(CYAN_DIM, BG_SURFACE)), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🌐", fontSize = 20.sp)
                        Spacer(Modifier.width(8.dp))
                        Text("VISUALISE MY DATA",
                            color = CYAN, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace, letterSpacing = 1.5.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                    // Position readout
                    Text("📍 $panelPosition",
                        color = WHITE40, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
            }

            // ── Source Tabs ──────────────────────────────────────────────────
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("📦 Sample Data", "🔍 Query AI").forEachIndexed { i, label ->
                    Button(
                        onClick = { sourceTab = i },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (sourceTab == i) CYAN_DIM else BG_SURFACE
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).height(36.dp),
                        contentPadding = PaddingValues(4.dp)
                    ) {
                        Text(label, color = if (sourceTab == i) CYAN else WHITE40, fontSize = 11.sp)
                    }
                }
            }

            // ── Source panel ─────────────────────────────────────────────────
            Box(
                Modifier.fillMaxWidth()
                    .background(BG_SURFACE, RoundedCornerShape(10.dp))
                    .border(1.dp, WHITE20, RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                if (sourceTab == 0) {
                    Column {
                        Text("AI & Spatial Computing", color = LIME, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("22 nodes · 28 edges · 5 concept clusters", color = WHITE40, fontSize = 10.sp)
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = onSpawnSample,
                            colors = ButtonDefaults.buttonColors(containerColor = LIME.copy(alpha = 0.2f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().height(36.dp),
                            border = BorderStroke(1.dp, LIME)
                        ) { Text("▶  SPAWN SAMPLE GRAPH", color = LIME, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = query, onValueChange = { query = it },
                            placeholder = { Text("e.g. quantum computing", color = WHITE40, fontSize = 11.sp) },
                            label = { Text("Knowledge Graph Query", color = WHITE40, fontSize = 10.sp) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CYAN, unfocusedBorderColor = WHITE20,
                                focusedTextColor = WHITE80, unfocusedTextColor = WHITE80,
                                cursorColor = CYAN
                            ),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { if (query.isNotBlank()) onSpawnQuery(query, selectedMode) })
                        )
                        Button(
                            onClick = { if (query.isNotBlank()) onSpawnQuery(query, selectedMode) },
                            colors = ButtonDefaults.buttonColors(containerColor = CYAN_DIM),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().height(36.dp),
                            border = BorderStroke(1.dp, CYAN)
                        ) { Text("🤖 GENERATE WITH OPENCLAW", color = CYAN, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }

            // ── Layout Mode ───────────────────────────────────────────────────
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Layout Mode", color = WHITE40, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VisMode.entries.forEach { mode ->
                        val mLabel = when (mode) {
                            VisMode.FORCE_DIRECTED -> "Force Dir"
                            VisMode.HIERARCHICAL   -> "Hierarchical"
                            VisMode.ORBITAL        -> "Orbital"
                            VisMode.LEGO_TREE      -> "Lego Tree"
                            VisMode.LEGO_CITY      -> "Lego City"
                            VisMode.PROCEDURAL_CITY -> "Proc City"
                        }
                        Button(
                            onClick = { selectedMode = mode },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedMode == mode) CYAN.copy(0.25f) else BG_SURFACE
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).height(32.dp),
                            contentPadding = PaddingValues(2.dp),
                            border = if (selectedMode == mode) BorderStroke(1.dp, CYAN) else null
                        ) { Text(mLabel, color = if (selectedMode == mode) CYAN else WHITE40, fontSize = 9.sp) }
                    }
                }
            }

            // ── Stats ─────────────────────────────────────────────────────────
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                StatChip("Nodes", "$nodeCount", CYAN)
                StatChip("Edges", "$edgeCount", LIME)
                StatChip("State", engineState.name, when (engineState) {
                    EngineState.STABLE   -> LIME
                    EngineState.SETTLING -> GOLD
                    EngineState.PAUSED   -> GOLD
                    else                 -> WHITE40
                })
            }

            // ── Progress bar ──────────────────────────────────────────────────
            if (engineState == EngineState.SETTLING) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Settling layout…  ${(engineProgress * 100).toInt()}%",
                        color = GOLD, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    LinearProgressIndicator(
                        progress = { engineProgress },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = GOLD, trackColor = BG_SURFACE
                    )
                }
            }

            // ── Controls ──────────────────────────────────────────────────────
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CtrlButton("⏸ Pause",    GOLD,  Modifier.weight(1f)) { onPause() }
                CtrlButton("▶ Resume",   LIME,  Modifier.weight(1f)) { onResume() }
                CtrlButton("🔄 Re-Layout", CYAN, Modifier.weight(1f)) { onReLayout() }
                CtrlButton("🗑 Clear",    RED,   Modifier.weight(1f)) { onClear() }
            }

            // ── OpenClaw Connection ───────────────────────────────────────────
            HorizontalDivider(color = WHITE20)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).background(
                    if (isConnected) LIME.copy(alpha = pulseAlpha) else RED,
                    RoundedCornerShape(4.dp)))
                Text(if (isConnected) "OpenClaw Connected" else "OpenClaw Offline",
                    color = if (isConnected) LIME else RED, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.weight(1f))
                SmallButton("Ping", CYAN) { onPingOpenClaw() }
            }
            OutlinedTextField(
                value = urlInput, onValueChange = { urlInput = it; onUrlChange(it) },
                label = { Text("Gateway URL", color = WHITE40, fontSize = 9.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CYAN, unfocusedBorderColor = WHITE20,
                    focusedTextColor = WHITE80, unfocusedTextColor = WHITE80, cursorColor = CYAN
                ),
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                textStyle = LocalTextStyle.current.copy(fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            )
        }
    }
}

// ── Shared tiny components ────────────────────────────────────────────────────

@Composable
private fun StatChip(label: String, value: String, color: Color) {
    Column(
        Modifier.background(BG_SURFACE, RoundedCornerShape(8.dp))
            .border(1.dp, color.copy(0.3f), RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = color, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Text(label, color = WHITE40, fontSize = 9.sp)
    }
}

@Composable
private fun CtrlButton(label: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = color.copy(alpha = 0.15f)),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, color.copy(0.5f)),
        modifier = modifier.height(34.dp),
        contentPadding = PaddingValues(4.dp)
    ) { Text(label, color = color, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
}

@Composable
private fun SmallButton(label: String, color: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = color.copy(alpha = 0.15f)),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, color.copy(0.5f)),
        modifier = Modifier.height(28.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
    ) { Text(label, color = color, fontSize = 9.sp) }
}
