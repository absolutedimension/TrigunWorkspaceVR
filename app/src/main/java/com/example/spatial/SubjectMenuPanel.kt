package com.example.spatial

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
fun SubjectMenuPanel(
    onSelectSubject: (Subject) -> Unit,
    isVRMode: Boolean,
    onToggleVR: () -> Unit,
    onUpdateSkybox: (String) -> Unit = {}
) {
    var selectedCategory by remember { mutableStateOf("Biology") }
    var selectedSkyboxId by remember { mutableStateOf("lab") }
    val filteredSubjects = ALL_SUBJECTS.filter { it.category == selectedCategory }

    Box(
        modifier = Modifier
            .width(400.dp)
            .heightIn(max = 500.dp)
            .background(Color(0xFF1E1E1E), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFF333333), RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column {
            // Top Header: Title + VR Toggle
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🔬 Science Classroom",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                
                // VR / Passthrough Toggle Button
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isVRMode) Color(0xFFC2185B) else Color(0xFF1976D2))
                        .clickable { onToggleVR() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isVRMode) "👁️ Passthrough" else "🕶️ VR Lab", 
                        color = Color.White, 
                        fontSize = 11.sp, 
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // --- Environment Switcher Section ---
            Text(
                text = "🌌 Switch Environment",
                color = Color(0xFFAAAAAA),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AVAILABLE_SKYBOXES.forEach { skybox ->
                    val isSelected = skybox.id == selectedSkyboxId
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) Color(0xFF1976D2) else Color(0xFF2A2A2A))
                            .border(1.dp, if (isSelected) Color(0xFF42A5F5) else Color.Transparent, RoundedCornerShape(8.dp))
                            .clickable { 
                                selectedSkyboxId = skybox.id
                                onUpdateSkybox(skybox.uri)
                            }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = skybox.emoji, fontSize = 14.sp)
                            Text(
                                text = skybox.name,
                                color = if (isSelected) Color.White else Color(0xFFAAAAAA),
                                fontSize = 9.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            // Subject Category Tabs
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val catColors = mapOf(
                    "Physics" to Color(0xFF0D47A1), // Blue
                    "Chemistry" to Color(0xFF1B5E20), // Green
                    "Biology" to Color(0xFF880E4F),   // Dark Pink
                    "Math" to Color(0xFF4A148C)       // Purple
                )

                SUBJECT_CATEGORIES.forEach { cat ->
                    val isSelected = cat == selectedCategory
                    val baseColor = catColors[cat] ?: Color.Gray

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSelected) baseColor else Color(0xFF2A2A2A))
                            .clickable { selectedCategory = cat }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cat,
                            color = if (isSelected) Color.White else Color(0xFFAAAAAA),
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // Subject List
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filteredSubjects.mapIndexed { index, subject -> index to subject }) { (index, subject) ->
                    val bgColor = if (subject.isActive) Color(0xFF2C2C2C) else Color(0xFF252525)
                    val borderColor = if (subject.isActive) Color(0xFF666666) else Color(0xFF333333)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(bgColor)
                            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                            .clickable(enabled = subject.isActive) { onSelectSubject(subject) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Number circle
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFEEEEEE)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${index + 1}", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        // Text Content
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = subject.title,
                                color = if (subject.isActive) Color.White else Color(0xFFAAAAAA),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = subject.subtitle,
                                color = Color(0xFF888888),
                                fontSize = 11.sp
                            )
                        }

                        // Tags & Status
                        Column(horizontalAlignment = Alignment.End) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                subject.tags.forEach { tag ->
                                    Text(
                                        text = tag,
                                        color = Color(0xFFFFB300), // Orange/Gold for tags
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            if (!subject.isActive) {
                                Box(
                                    modifier = Modifier
                                        .background(Color(0xFF421818), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("Coming soon", color = Color(0xFFFF5252), fontSize = 9.sp)
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .background(Color(0xFF1B5E20), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("Start Demo", color = Color.White, fontSize = 9.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
