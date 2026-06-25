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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ── Color tokens ─────────────────────────────────────────────────────────────
private val BG_DEEP    = Color(0xFF0F0B1E)
private val BG_SURFACE = Color(0xFF1C1333)
private val MAGENTA    = Color(0xFFFF2A85)
private val MAGENTA_DIM= Color(0xFF660D32)
private val CYAN       = Color(0xFF00D4FF)
private val GOLD       = Color(0xFFFFCC00)
private val GREEN      = Color(0xFF00FF88)
private val WHITE80    = Color(0xCCFFFFFF)
private val WHITE40    = Color(0x66FFFFFF)
private val WHITE20    = Color(0x33FFFFFF)
private val RED        = Color(0xFFFF4455)

// District Colors
private val C_FOUNDATION = Color(0xFF33B2FF) // Blue
private val C_OPERATIONS = Color(0xFF00FF88) // Green
private val C_EXPERIENCE = Color(0xFFFFCC00) // Yellow
private val C_GROWTH     = Color(0xFFFF4455) // Red

@Composable
fun VisualiseMyGoalsPanel(
    panelPosition:    String,
    engineState:      EngineState,
    engineProgress:   Float,
    nodeCount:        Int,
    edgeCount:        Int,
    openClawUrl:      String,
    isConnected:      Boolean,
    
    // UI Controls for Procedural City
    cityHeightVariation: Float,
    onHeightVariationChange: (Float) -> Unit,
    citySeed: Int,
    onSeedChange: (Int) -> Unit,
    cityVariantMix: Float,
    onVariantMixChange: (Float) -> Unit,
    cityLayoutMode: CityLayoutMode,
    onLayoutModeChange: (CityLayoutMode) -> Unit,
    
    // Toggles
    showLights: Boolean,
    onShowLightsToggle: (Boolean) -> Unit,
    showExtras: Boolean,
    onShowExtrasToggle: (Boolean) -> Unit,
    showBillboards: Boolean,
    onShowBillboardsToggle: (Boolean) -> Unit,
    
    onUrlChange:      (String) -> Unit,
    onSpawnSample:    () -> Unit,
    onSpawnXRB2B:     () -> Unit,
    onSpawnGoal:      (String) -> Unit,
    onPause:          () -> Unit,
    onResume:         () -> Unit,
    onReLayout:       () -> Unit,
    onClear:          () -> Unit,
    onPingOpenClaw:   () -> Unit
) {
    var goalText by remember { mutableStateOf("") }
    var sourceTab by remember { mutableStateOf(0) }  // 0=Sample, 1=AI Plan
    var urlInput  by remember { mutableStateOf(openClawUrl) }

    val pulseAlpha by rememberInfiniteTransition(label = "").animateFloat(
        initialValue = 0.5f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = EaseInOutSine), RepeatMode.Reverse),
        label = ""
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(BG_DEEP)
            .border(1.dp, MAGENTA_DIM, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {

            // ── Header ──────────────────────────────────────────────────────
            Box(
                Modifier.fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(MAGENTA_DIM, BG_SURFACE)), RoundedCornerShape(12.dp))
                    .padding(8.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🏗️", fontSize = 18.sp)
                        Spacer(Modifier.width(8.dp))
                        Text("BRiCKiTECT CITY ARCHITECT",
                            color = MAGENTA, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
                    }
                    Spacer(Modifier.height(2.dp))
                    Text("📍 $panelPosition", color = WHITE40, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                }
            }

            // ── Source Tabs ──────────────────────────────────────────────────
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("📋 Sample City", "💬 AI Architect").forEachIndexed { i, label ->
                    Button(
                        onClick = { sourceTab = i },
                        colors = ButtonDefaults.buttonColors(containerColor = if (sourceTab == i) MAGENTA_DIM else BG_SURFACE),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).height(32.dp),
                        contentPadding = PaddingValues(4.dp)
                    ) { Text(label, color = if (sourceTab == i) MAGENTA else WHITE40, fontSize = 10.sp) }
                }
            }

            // ── Source panel ─────────────────────────────────────────────────
            Box(
                Modifier.fillMaxWidth()
                    .background(BG_SURFACE, RoundedCornerShape(8.dp))
                    .border(1.dp, WHITE20, RoundedCornerShape(8.dp))
                    .padding(8.dp)
            ) {
                if (sourceTab == 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // ── Sample 1: Scalable AI Platform ───────────────────
                        Text("\"Scalable AI Platform City\"", color = CYAN, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("14 Buildings · 4 Districts · Street / Block / Radial", color = WHITE40, fontSize = 9.sp)
                        Button(
                            onClick = onSpawnSample,
                            colors = ButtonDefaults.buttonColors(containerColor = CYAN.copy(alpha = 0.2f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().height(32.dp),
                            border = BorderStroke(1.dp, CYAN)
                        ) { Text("▶ BUILD CITY", color = CYAN, fontSize = 10.sp, fontWeight = FontWeight.Bold) }

                        // ── Sample 2: XR B2B 3-Month Plan ────────────────────
                        Box(Modifier.fillMaxWidth().height(1.dp).background(WHITE20))
                        Text("\"XR B2B 3-Month Sales Plan\"", color = GOLD, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("16 Blocks · 4 Floors · TOWER mode · ID · RE · EDU", color = WHITE40, fontSize = 9.sp)
                        Button(
                            onClick = onSpawnXRB2B,
                            colors = ButtonDefaults.buttonColors(containerColor = GOLD.copy(alpha = 0.18f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().height(32.dp),
                            border = BorderStroke(1.dp, GOLD)
                        ) { Text("🏗 BUILD XR B2B TOWER", color = GOLD, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = goalText, onValueChange = { goalText = it },
                            placeholder = { Text("e.g. Scalable AI platform for 10M users", color = WHITE40, fontSize = 9.sp) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MAGENTA, unfocusedBorderColor = WHITE20,
                                focusedTextColor = WHITE80, unfocusedTextColor = WHITE80,
                                cursorColor = MAGENTA
                            ),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            textStyle = LocalTextStyle.current.copy(fontSize = 11.sp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { if (goalText.isNotBlank()) onSpawnGoal(goalText) })
                        )
                        Button(
                            onClick = { if (goalText.isNotBlank()) onSpawnGoal(goalText) },
                            colors = ButtonDefaults.buttonColors(containerColor = MAGENTA_DIM),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().height(32.dp),
                            border = BorderStroke(1.dp, MAGENTA)
                        ) { Text("🤖 GENERATE AI BLUEPRINT", color = MAGENTA, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
            
            // ── City Controls (BRiCKiTECT style) ──────────────────────────────
            Column(Modifier.fillMaxWidth().background(BG_SURFACE, RoundedCornerShape(8.dp)).padding(8.dp)) {
                Text("🏙️ City Controls", color = WHITE80, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                
                // Height Variation
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Height Variation", color = WHITE40, fontSize = 9.sp, modifier = Modifier.weight(1f))
                    Slider(value = cityHeightVariation, onValueChange = onHeightVariationChange, modifier = Modifier.weight(2f).height(24.dp))
                    Text("${(cityHeightVariation * 100).toInt()}%", color = CYAN, fontSize = 9.sp, modifier = Modifier.width(30.dp), textAlign = TextAlign.End)
                }
                
                // Variant Mix
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Variant Mix", color = WHITE40, fontSize = 9.sp, modifier = Modifier.weight(1f))
                    Slider(value = cityVariantMix, onValueChange = onVariantMixChange, modifier = Modifier.weight(2f).height(24.dp))
                    Text("${(cityVariantMix * 100).toInt()}%", color = CYAN, fontSize = 9.sp, modifier = Modifier.width(30.dp), textAlign = TextAlign.End)
                }
                
                // Seed
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Building Seed", color = WHITE40, fontSize = 9.sp, modifier = Modifier.weight(1f))
                    Slider(value = citySeed.toFloat(), onValueChange = { onSeedChange(it.toInt()) }, valueRange = 0f..100f, modifier = Modifier.weight(2f).height(24.dp))
                    Text("$citySeed", color = MAGENTA, fontSize = 9.sp, modifier = Modifier.width(30.dp), textAlign = TextAlign.End)
                }
                
                // Toggles
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    ToggleChip("☀️ Lights", showLights, GOLD) { onShowLightsToggle(it) }
                    ToggleChip("🎒 Extras", showExtras, CYAN) { onShowExtrasToggle(it) }
                    ToggleChip("📋 Signs", showBillboards, MAGENTA) { onShowBillboardsToggle(it) }
                }
            }
            
            // ── Layout Mode & Districts ──────────────────────────────────────
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Layout
                Column(Modifier.weight(1f)) {
                    Text("Layout", color = WHITE40, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        CityLayoutMode.entries.forEach { mode ->
                            Button(
                                onClick = { onLayoutModeChange(mode) },
                                colors = ButtonDefaults.buttonColors(containerColor = if (cityLayoutMode == mode) CYAN.copy(0.3f) else BG_SURFACE),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.weight(1f).height(28.dp),
                                contentPadding = PaddingValues(0.dp),
                                border = if (cityLayoutMode == mode) BorderStroke(1.dp, CYAN) else null
                            ) { Text(mode.name.take(5), color = if (cityLayoutMode == mode) CYAN else WHITE40, fontSize = 8.sp) }
                        }
                    }
                }
                
                // District Legend
                Column(Modifier.weight(1.5f).background(BG_SURFACE, RoundedCornerShape(6.dp)).padding(4.dp)) {
                    Text("District Zones", color = WHITE40, fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DistrictBadge("FNDN", C_FOUNDATION)
                        DistrictBadge("OPS", C_OPERATIONS)
                        DistrictBadge("EXP", C_EXPERIENCE)
                        DistrictBadge("GROW", C_GROWTH)
                    }
                }
            }

            // ── Progress bar ──────────────────────────────────────────────────
            if (engineState == EngineState.SETTLING) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Constructing city… ${(engineProgress * 100).toInt()}%", color = GOLD, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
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
                CtrlButton("▶ Resume",   CYAN,  Modifier.weight(1f)) { onResume() }
                CtrlButton("🔄 Apply",   MAGENTA,Modifier.weight(1f)) { onReLayout() }
                CtrlButton("🗑 Clear",    RED,   Modifier.weight(1f)) { onClear() }
            }

            // ── Stats ─────────────────────────────────────────────────────────
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                StatChip("Buildings", "$nodeCount", MAGENTA)
                StatChip("Streets", "$edgeCount", CYAN)
                StatChip("State", engineState.name, when(engineState) { EngineState.STABLE->CYAN; EngineState.SETTLING->GOLD; else->WHITE40 })
            }
        }
    }
}

// ── Shared tiny components ────────────────────────────────────────────────────

@Composable
private fun DistrictBadge(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(2.dp)) {
        Box(Modifier.size(6.dp).background(color, RoundedCornerShape(3.dp)))
        Spacer(Modifier.width(2.dp))
        Text(label, color = WHITE80, fontSize = 8.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun ToggleChip(label: String, active: Boolean, color: Color, onToggle: (Boolean) -> Unit) {
    Box(
        Modifier
            .clickable { onToggle(!active) }
            .background(if (active) color.copy(alpha = 0.2f) else Color.Transparent, RoundedCornerShape(6.dp))
            .border(1.dp, if (active) color else WHITE20, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) { Text(label, color = if (active) color else WHITE40, fontSize = 9.sp) }
}

@Composable
private fun StatChip(label: String, value: String, color: Color) {
    Column(
        Modifier.background(BG_SURFACE, RoundedCornerShape(6.dp)).border(1.dp, color.copy(0.3f), RoundedCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Text(label, color = WHITE40, fontSize = 8.sp)
    }
}

@Composable
private fun CtrlButton(label: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = color.copy(alpha = 0.15f)),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, color.copy(0.5f)),
        modifier = modifier.height(30.dp),
        contentPadding = PaddingValues(4.dp)
    ) { Text(label, color = color, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
}
