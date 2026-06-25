package com.example.spatial

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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

@Composable
fun WristMenuPanel(
    activeCourse: Subject?,
    selectedLayer: String?,
    onSelectPart: (BodyPart) -> Unit,
    rotationY: Float,
    onRotate: (Float) -> Unit,
    // Physics-specific callbacks
    physicsModule: PhysicsModule? = null,
    currentPhysicsStep: Int = 0,
    onPhysicsStepChange: (Int) -> Unit = {},
    onBackToMenu: () -> Unit = {},
    onPhysicsParamChange: (v: Float, b: Float, q: Int) -> Unit = {_,_,_->}
) {
    if (activeCourse == null) {
        return
    }

    // Route to PhysicsCoursePanel for Physics subjects
    if (activeCourse.category == "Physics" && physicsModule != null) {
        PhysicsCoursePanel(
            module = physicsModule,
            currentStep = currentPhysicsStep,
            onStepChange = onPhysicsStepChange,
            onBack = onBackToMenu,
            onPhysicsParamChange = onPhysicsParamChange
        )
        return
    }

    // Biology / default: Show anatomy body part selector
    var selectedCategory by remember { mutableStateOf(BODY_CATEGORIES[0]) }
    val filteredParts = ALL_BODY_PARTS.filter { it.category == selectedCategory }

    Box(
        modifier = Modifier
            .width(320.dp)
            .background(Color(0xCC0A0A1A), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFF3A7BD5), RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        Column {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "🧬 ${activeCourse.title.split("—").first().trim()}",
                    color = Color(0xFF3A7BD5),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Rotation Slider
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Rotate:", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(45.dp))
                androidx.compose.material3.Slider(
                    value = rotationY,
                    onValueChange = onRotate,
                    valueRange = 0f..360f,
                    modifier = Modifier.weight(1f)
                )
                Text("${rotationY.toInt()}°", color = Color(0xFF3A7BD5), fontSize = 11.sp, modifier = Modifier.width(35.dp))
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Category tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BODY_CATEGORIES.forEach { cat ->
                    val isSelected = cat == selectedCategory
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) Color(0xFF3A7BD5) else Color(0xFF1A1A2E))
                            .clickable { selectedCategory = cat }
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cat.take(4),
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // Body parts list
            LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                items(filteredParts) { part ->
                    val isAvailable = part.glbLayer != null
                    val isSelected = selectedLayer != null && selectedLayer == part.glbLayer

                    val bgColor by animateColorAsState(
                        targetValue = when {
                            isSelected -> Color(0xFF1B5E20)
                            isAvailable -> Color(0xFF1A1A2E)
                            else -> Color(0xFF0D0D1A)
                        },
                        animationSpec = tween(300), label = "bg"
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(bgColor)
                            .border(
                                width = if (isSelected) 1.dp else 0.dp,
                                color = if (isSelected) Color(0xFF4CAF50) else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable(enabled = isAvailable) { onSelectPart(part) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = part.emoji, fontSize = 16.sp, modifier = Modifier.width(24.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = part.label,
                            color = if (isAvailable) Color.White else Color(0xFF555577),
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isAvailable) {
                            Text(text = "Soon", color = Color(0xFF444466), fontSize = 9.sp)
                        } else if (isSelected) {
                            Text(text = "●", color = Color(0xFF4CAF50), fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

