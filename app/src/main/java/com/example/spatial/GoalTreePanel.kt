package com.example.spatial

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ── Status colours ────────────────────────────────────────────────────────────
fun goalStatusColor(status: GoalStatus): Color = when (status) {
    GoalStatus.COMPLETED   -> Color(0xFF4CAF50)   // green
    GoalStatus.IN_PROGRESS -> Color(0xFFFFB300)   // amber
    GoalStatus.BLOCKED     -> Color(0xFFE53935)   // red
    GoalStatus.PLANNED     -> Color(0xFF90A4AE)   // grey-blue
}

fun goalStatusEmoji(status: GoalStatus): String = when (status) {
    GoalStatus.COMPLETED   -> "✅"
    GoalStatus.IN_PROGRESS -> "🔄"
    GoalStatus.BLOCKED     -> "🚫"
    GoalStatus.PLANNED     -> "📋"
}

fun districtEmoji(zone: DistrictZone): String = when (zone) {
    DistrictZone.FOUNDATION -> "🌱"
    DistrictZone.OPERATIONS -> "⚙️"
    DistrictZone.EXPERIENCE -> "✨"
    DistrictZone.GROWTH     -> "🚀"
    else                    -> "🍎"
}

// ── Main Goal Tree Panel ──────────────────────────────────────────────────────
@Composable
fun GoalTreePanel(
    selectedGoal: CityNode?,
    allGoals:     List<CityNode>,
    onClose:      () -> Unit,
    onGoalSelect: (CityNode) -> Unit,
    onLoadGoal:   (String) -> Unit,
) {
    var inputText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D1B12))   // deep forest green bg
            .padding(16.dp)
    ) {

        // ── Header ──────────────────────────────────────────────────────────
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("🌳", fontSize = 28.sp)
            Spacer(Modifier.width(8.dp))
            Text(
                "Goal Tree",
                color = Color(0xFFB9F6CA),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onClose) {
                Text("✕", color = Color(0xFF80CBC4), fontSize = 18.sp)
            }
        }

        Divider(color = Color(0xFF2E4B36), thickness = 1.dp)
        Spacer(Modifier.height(12.dp))

        // ── Goal input ──────────────────────────────────────────────────────
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Enter your goal...", color = Color(0xFF4CAF50)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor   = Color(0xFF4CAF50),
                    unfocusedBorderColor = Color(0xFF2E4B36),
                    focusedTextColor     = Color.White,
                    unfocusedTextColor   = Color.White,
                ),
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { if (inputText.isNotBlank()) { onLoadGoal(inputText); inputText = "" } },
                colors  = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                shape   = RoundedCornerShape(8.dp)
            ) { Text("🌱 Grow", color = Color.White) }
        }

        Spacer(Modifier.height(16.dp))

        // ── Selected goal detail ─────────────────────────────────────────────
        if (selectedGoal != null) {
            GoalDetailCard(selectedGoal, allGoals)
            Spacer(Modifier.height(12.dp))
        }

        // ── All goals list ───────────────────────────────────────────────────
        Text(
            "All Goals  (${allGoals.size})",
            color = Color(0xFF81C784),
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(6.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(allGoals) { node ->
                GoalListItem(
                    node       = node,
                    isSelected = node.id == selectedGoal?.id,
                    onClick    = { onGoalSelect(node) }
                )
            }
        }
    }
}

// ── Detail card shown when a goal apple is clicked ────────────────────────────
@Composable
fun GoalDetailCard(node: CityNode, allGoals: List<CityNode>) {
    val statusColor = goalStatusColor(node.status)
    val children    = allGoals.filter { it.parent == node.id }

    Card(
        shape  = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2E1E)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {

            // Zone + status badge
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(districtEmoji(node.district), fontSize = 20.sp)
                Spacer(Modifier.width(6.dp))
                Text(
                    node.district.name,
                    color = Color(0xFF80CBC4),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.weight(1f))
                StatusBadge(node.status)
            }

            Spacer(Modifier.height(8.dp))

            // Goal title
            Text(
                node.label,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )

            // Description
            node.description?.let { desc ->
                Spacer(Modifier.height(4.dp))
                Text(desc, color = Color(0xFFB0BEC5), fontSize = 12.sp, lineHeight = 16.sp)
            }

            Spacer(Modifier.height(10.dp))

            // Priority bar
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Priority", color = Color(0xFF90A4AE), fontSize = 11.sp)
                Spacer(Modifier.width(8.dp))
                LinearProgressIndicator(
                    progress = { node.importance },
                    modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color    = statusColor,
                    trackColor = Color(0xFF2E4B36)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "${(node.importance * 100).toInt()}%",
                    color = statusColor,
                    fontSize = 11.sp
                )
            }

            // Sub-goals
            if (children.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("Sub-goals", color = Color(0xFF81C784), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                children.forEach { child ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(goalStatusColor(child.status), CircleShape)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(child.label, color = Color(0xFFCFD8DC), fontSize = 12.sp)
                        Spacer(Modifier.weight(1f))
                        Text(goalStatusEmoji(child.status), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

// ── Compact list row ──────────────────────────────────────────────────────────
@Composable
fun GoalListItem(node: CityNode, isSelected: Boolean, onClick: () -> Unit) {
    val bg = if (isSelected) Color(0xFF1B3A1E) else Color(0xFF111F14)
    Card(
        shape  = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = bg),
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isSelected) Modifier.border(1.dp, Color(0xFF4CAF50), RoundedCornerShape(8.dp))
                else Modifier
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(districtEmoji(node.district), fontSize = 16.sp)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(node.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(
                    node.district.name,
                    color = Color(0xFF546E7A),
                    fontSize = 10.sp
                )
            }
            StatusBadge(node.status, compact = true)
        }
    }
}

// ── Status badge ──────────────────────────────────────────────────────────────
@Composable
fun StatusBadge(status: GoalStatus, compact: Boolean = false) {
    val color = goalStatusColor(status)
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.18f), RoundedCornerShape(4.dp))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
            .padding(horizontal = if (compact) 4.dp else 8.dp, vertical = 2.dp)
    ) {
        Text(
            if (compact) goalStatusEmoji(status)
            else "${goalStatusEmoji(status)} ${status.name.replace('_', ' ')}",
            color    = color,
            fontSize = if (compact) 12.sp else 10.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
