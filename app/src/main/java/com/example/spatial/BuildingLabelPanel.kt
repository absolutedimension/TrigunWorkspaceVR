package com.example.spatial

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Floating name-tag panel that hovers above each miniature building block.
// Rendered at 250×80 dp — kept compact and readable at arm's length in VR.

@Composable
fun BuildingLabelPanel(node: CityNode?) {
    if (node == null || node.id == -1) {
        Box(Modifier.fillMaxSize().background(Color.Transparent))
        return
    }

    val districtColor = when (node.district) {
        DistrictZone.FOUNDATION -> Color(0xFF33B2FF)  // Blue
        DistrictZone.OPERATIONS -> Color(0xFF00FF88)  // Green
        DistrictZone.EXPERIENCE -> Color(0xFFFFCC00)  // Yellow
        DistrictZone.GROWTH     -> Color(0xFFFF4455)  // Red
    }

    val monthLabel = when (node.district) {
        DistrictZone.FOUNDATION -> "SETUP"
        DistrictZone.OPERATIONS -> "M1 · ID"
        DistrictZone.EXPERIENCE -> "M2 · RE"
        DistrictZone.GROWTH     -> "M3 · EDU"
    }

    val statusColor = when (node.status) {
        GoalStatus.COMPLETED   -> Color(0xFF00FF88)
        GoalStatus.IN_PROGRESS -> Color(0xFFFFCC00)
        GoalStatus.BLOCKED     -> Color(0xFFFF4455)
        GoalStatus.PLANNED     -> Color(0x66FFFFFF)
    }

    val statusDot = when (node.status) {
        GoalStatus.COMPLETED   -> "✓"
        GoalStatus.IN_PROGRESS -> "◉"
        GoalStatus.BLOCKED     -> "✕"
        GoalStatus.PLANNED     -> "○"
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xF0050A14), RoundedCornerShape(8.dp))  // near-black, 94% opacity
            .border(1.dp, districtColor.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center
        ) {
            // ── Top row: district badge + status dot ──────────────────────────
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // District / month badge
                Box(
                    Modifier
                        .background(districtColor.copy(alpha = 0.18f), RoundedCornerShape(4.dp))
                        .border(1.dp, districtColor.copy(0.5f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        monthLabel,
                        color = districtColor,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(Modifier.weight(1f))

                // Status indicator
                Text(
                    "$statusDot ${node.status.name}",
                    color = statusColor,
                    fontSize = 7.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(4.dp))

            // ── Building name ─────────────────────────────────────────────────
            Text(
                text = node.label,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
