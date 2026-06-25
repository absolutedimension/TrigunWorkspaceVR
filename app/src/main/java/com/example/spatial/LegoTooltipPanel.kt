package com.example.spatial

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ── Color tokens ─────────────────────────────────────────────────────────────
private val BG_DEEP    = Color(0xFF0A1929) // Deep navy
private val BG_SURFACE = Color(0xFF132F4C)
private val CYAN       = Color(0xFF33B2FF)
private val CYAN_DIM   = Color(0xFF1E88E5)
private val MAGENTA    = Color(0xFFFF2A85)
private val WHITE80    = Color(0xCCFFFFFF)
private val WHITE40    = Color(0x66FFFFFF)
private val GOLD       = Color(0xFFFFCC00)
private val RED        = Color(0xFFFF4455)

private val C_FOUNDATION = Color(0xFF33B2FF) 
private val C_OPERATIONS = Color(0xFF00FF88) 
private val C_EXPERIENCE = Color(0xFFFFCC00) 
private val C_GROWTH     = Color(0xFFFF4455) 

@Composable
fun LegoTooltipPanel(
    node: CityNode?
) {
    if (node == null || node.id == -1) {
        // Empty state when nothing is building
        Box(Modifier.fillMaxSize().background(Color.Transparent))
        return
    }

    // Glow pulse animation for the active step
    val pulseAlpha by rememberInfiniteTransition(label = "").animateFloat(
        initialValue = 0.3f, targetValue = 0.8f,
        animationSpec = infiniteRepeatable(tween(800, easing = EaseInOutSine), RepeatMode.Reverse),
        label = ""
    )
    
    val districtColor = when(node.district) {
        DistrictZone.FOUNDATION -> C_FOUNDATION
        DistrictZone.OPERATIONS -> C_OPERATIONS
        DistrictZone.EXPERIENCE -> C_EXPERIENCE
        DistrictZone.GROWTH -> C_GROWTH
    }
    
    val bldgIcon = when(node.buildingType) {
        BuildingType.SMALL_RESIDENTIAL -> "🏠"
        BuildingType.MID_COMMERCIAL -> "🏢"
        BuildingType.TALL_TOWER -> "🏗️"
        BuildingType.CORNER_BUILDING -> "🏛️"
        BuildingType.INFRASTRUCTURE -> "🛣️"
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(BG_DEEP.copy(alpha = 0.9f), RoundedCornerShape(12.dp))
            .border(2.dp, districtColor.copy(alpha = pulseAlpha), RoundedCornerShape(12.dp))
            .padding(16.dp)
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            
            // Header: District & Type
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.background(districtColor.copy(0.2f), RoundedCornerShape(6.dp))
                        .border(1.dp, districtColor, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = node.district.name,
                        color = districtColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text("$bldgIcon ${node.buildingType.name.replace("_", " ")}", color = WHITE80, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            }

            Spacer(Modifier.height(8.dp))

            // Main Label
            Text(
                text = node.label,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(6.dp))

            // Description
            Text(
                text = node.description.ifBlank { "Establishing city architecture..." },
                color = WHITE80,
                fontSize = 12.sp
            )

            Spacer(Modifier.height(12.dp))
            
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                // Floors
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("FLOORS:", color = WHITE40, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                    Spacer(Modifier.width(4.dp))
                    Text("${node.floorCount}", color = CYAN, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                
                // Status
                val statusColor = when (node.status) {
                    GoalStatus.COMPLETED -> Color(0xFF00FF88)
                    GoalStatus.IN_PROGRESS -> GOLD
                    GoalStatus.BLOCKED -> RED
                    GoalStatus.PLANNED -> WHITE40
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("STATUS:", color = WHITE40, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                    Spacer(Modifier.width(4.dp))
                    Text(node.status.name, color = statusColor, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
