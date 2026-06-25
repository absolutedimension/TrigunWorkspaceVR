package com.example.spatial

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState

@Composable
fun PhysicsCoursePanel(
    module: PhysicsModule,
    currentStep: Int,
    onStepChange: (Int) -> Unit,
    onBack: () -> Unit,
    onPhysicsParamChange: (v: Float, b: Float, q: Int) -> Unit = {_,_,_->}
) {
    val step = module.steps[currentStep]
    val totalSteps = module.steps.size

    Box(
        modifier = Modifier
            .width(320.dp)
            .background(Color(0xCC0A0A1A), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFF7C6CFC), RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Column {
            // Header with back button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Back arrow
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF2A2A3A))
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("←", color = Color.White, fontSize = 14.sp)
                }
                Spacer(modifier = Modifier.width(8.dp))
                // Module name
                Text(
                    text = "⚡ ${module.name}",
                    color = Color(0xFF7C6CFC),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                // Step counter
                Text(
                    text = "${currentStep + 1}/$totalSteps",
                    color = Color(0xFF888888),
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Formula block
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1A1A2E))
                    .border(1.dp, Color(0xFF7C6CFC).copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = step.formula,
                    color = Color(0xFF00D4AA),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Step title
            Text(
                text = step.title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Caption
            Text(
                text = step.caption,
                color = Color(0xFF9999AA),
                fontSize = 12.sp,
                lineHeight = 18.sp
            )

            if (currentStep == totalSteps - 1 && module.id == "phy_1") {
                Spacer(modifier = Modifier.height(16.dp))
                InteractiveLabControls(onParamChange = onPhysicsParamChange)
                Spacer(modifier = Modifier.height(12.dp))
                RealWorldContextTab()
                Spacer(modifier = Modifier.height(12.dp))
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Step progress dots
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                for (i in 0 until totalSteps) {
                    Box(
                        modifier = Modifier
                            .size(if (i == currentStep) 10.dp else 7.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (i == currentStep) Color(0xFF7C6CFC)
                                else if (i < currentStep) Color(0xFF00D4AA)
                                else Color(0xFF333344)
                            )
                    )
                    if (i < totalSteps - 1) Spacer(modifier = Modifier.width(6.dp))
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Navigation buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Previous
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (currentStep > 0) Color(0xFF2A2A3A) else Color(0xFF1A1A22))
                        .clickable(enabled = currentStep > 0) { onStepChange(currentStep - 1) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "◀ Previous",
                        color = if (currentStep > 0) Color.White else Color(0xFF444444),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Next
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (currentStep < totalSteps - 1) Color(0xFF7C6CFC)
                            else Color(0xFF1A1A22)
                        )
                        .clickable(enabled = currentStep < totalSteps - 1) { onStepChange(currentStep + 1) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Next ▶",
                        color = if (currentStep < totalSteps - 1) Color.White else Color(0xFF444444),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun InteractiveLabControls(onParamChange: (Float, Float, Int) -> Unit) {
    var velocity by remember { mutableStateOf(1.0f) }
    var bField by remember { mutableStateOf(1.0f) }
    var isPositive by remember { mutableStateOf(true) }

    // Notify activity whenever these change
    LaunchedEffect(velocity, bField, isPositive) {
        onParamChange(velocity, bField, if (isPositive) 1 else -1)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF2A2A3A))
            .padding(12.dp)
    ) {
        // Velocity Slider
        Text("Velocity (v): ${String.format("%.1f", velocity)}", color = Color(0xFF00FF88), fontSize = 12.sp)
        androidx.compose.material3.Slider(
            value = velocity,
            onValueChange = { velocity = it },
            valueRange = 0.5f..2.5f
        )

        // B-Field Slider
        Text("Magnetic Field (B): ${String.format("%.1f", bField)}", color = Color(0xFF5B8CFF), fontSize = 12.sp)
        androidx.compose.material3.Slider(
            value = bField,
            onValueChange = { bField = it },
            valueRange = 0.5f..2.5f
        )

        // Charge Toggle
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Charge (q): ", color = Color.White, fontSize = 12.sp)
            Text(
                if (isPositive) "Proton (+)" else "Electron (-)",
                color = if (isPositive) Color(0xFFFFD700) else Color(0xFFFF4D4D),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.weight(1f))
            androidx.compose.material3.Switch(
                checked = isPositive,
                onCheckedChange = { isPositive = it }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Live Force Output
        val force = velocity * bField * (if (isPositive) 1 else -1)
        Text(
            "Force (F) = ${String.format("%.2f", kotlin.math.abs(force))} N",
            color = Color(0xFFFF4D4D),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
         Spacer(modifier = Modifier.height(12.dp))

        // Dynamic Telemetry Text
        val telemetryText = when {
            !isPositive -> "Electron (-): The negative charge flips the force vector exactly 180° opposite to the Right Hand Rule!"
            bField > 2.0f -> "Strong B-Field: The immense magnetic field traps the particle into a tight, rapid microscopic spiral."
            velocity > 2.0f -> "High Velocity: The massive speed forces the particle into a wide, sweeping orbit before the field can bend it."
            else -> "Proton (+): The Lorentz force pushes perpendicular to both Velocity and Magnetic Field."
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF1A1A22))
                .padding(10.dp)
        ) {
            Text(
                text = "💡 $telemetryText",
                color = Color(0xFFDDDDDD),
                fontSize = 11.sp,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
fun RealWorldContextTab() {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF1A1A22))
            .border(1.dp, Color(0xFF333344), RoundedCornerShape(8.dp))
            .clickable { expanded = !expanded }
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🌍 Real-World Applications", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.weight(1f))
            Text(if (expanded) "▲" else "▼", color = Color(0xFF888888), fontSize = 12.sp)
        }

        if (expanded) {
            Spacer(modifier = Modifier.height(12.dp))
            Text("🌌 Auroras (Northern Lights)", color = Color(0xFF7C6CFC), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("Earth's magnetic field catches charged solar wind particles, forcing them to spiral down into the atmosphere.", color = Color(0xFFAAAAAA), fontSize = 11.sp, lineHeight = 14.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text("⚛️ Particle Accelerators", color = Color(0xFF00FF88), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("CERN uses giant superconducting magnets to bend the path of protons moving near the speed of light.", color = Color(0xFFAAAAAA), fontSize = 11.sp, lineHeight = 14.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text("📺 Old CRT Televisions", color = Color(0xFF5B8CFF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("Used magnetic coils to steer a beam of electrons perfectly onto specific pixels on a glass screen.", color = Color(0xFFAAAAAA), fontSize = 11.sp, lineHeight = 14.sp)
        }
    }
}

@Composable
fun VoiceChatTab(voiceClient: VoiceAgentClient?) {
    var agentStatus by remember { mutableStateOf("initializing...") }
    val transcripts = remember { mutableStateListOf<Pair<String, String>>() }
    val listState = rememberLazyListState()

    LaunchedEffect(voiceClient) {
        if (voiceClient == null) return@LaunchedEffect
        // The hands-free VAD loop starts the moment we connect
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
        onDispose {
            voiceClient?.onEvent = null
        }
    }

    val statusColor = when (agentStatus) {
        "listening quietly..." -> Color(0xFF00FF88)
        "recording..."         -> Color(0xFFFF4040)
        "thinking..."          -> Color(0xFFFFD700)
        "speaking..."          -> Color(0xFF7C6CFC)
        else                   -> Color(0xFF555555)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0D1B2A))
            .border(1.dp, Color(0xFF1E90FF), RoundedCornerShape(8.dp))
            .padding(12.dp)
    ) {
        // Header + Status
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🤖 AI Professor Nova", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(statusColor))
            Spacer(Modifier.width(4.dp))
            Text(agentStatus, color = statusColor, fontSize = 10.sp)
        }

        Spacer(Modifier.height(8.dp))

        // Transcript
        if (transcripts.isNotEmpty()) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().heightIn(max = 120.dp)) {
                items(transcripts.takeLast(7)) { (role, text) ->
                    val isUser = role == "user"
                    Text(
                        text = "${if (isUser) "You" else "Prof. Nova"}: $text",
                        color = if (isUser) Color(0xFFADD8E6) else Color(0xFFFFFFCC),
                        fontSize = 10.sp, lineHeight = 13.sp,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        // Ambient Listener Note
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF1E3A5F))
                .padding(12.dp)
        ) {
            Text(
                "🎙 Hands-Free Mode Active. Just speak!",
                color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold
            )
        }

        if (voiceClient == null) {
            Spacer(Modifier.height(4.dp))
            Text("⚠ Voice agent not connected", color = Color(0xFFFF8C00), fontSize = 10.sp)
        }
    }
}
