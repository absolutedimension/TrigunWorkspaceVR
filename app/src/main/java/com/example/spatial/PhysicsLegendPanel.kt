package com.example.spatial

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PhysicsLegendPanel() {
    Box(
        modifier = Modifier
            .width(220.dp)
            .background(Color(0xBB0A0A1A), RoundedCornerShape(12.dp))
            .border(1.dp, Color(0xFF5B8CFF).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(16.dp)
    ) {
        Column {
            Text("Simulation Legend", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))
            
            LegendRow(color = Color(0xFF00FF88), label = "Velocity (v)")
            Spacer(modifier = Modifier.height(8.dp))
            
            LegendRow(color = Color(0xFF5B8CFF), label = "Magnetic Field (B)")
            Spacer(modifier = Modifier.height(8.dp))
            
            LegendRow(color = Color(0xFFFF4D4D), label = "Force (F)")
            Spacer(modifier = Modifier.height(8.dp))
            
            LegendRow(color = Color(0xFFFFD700), label = "Charged Particle")
        }
    }
}

@Composable
fun LegendRow(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(text = label, color = Color(0xFFDDDDDD), fontSize = 13.sp)
    }
}
