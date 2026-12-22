package com.algoforge.dsa

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal fun dayCount(days: Int) = if (days == 1) "1 day" else "$days days"

@Composable internal fun FlameBadge() {
    val bg = when (AppStyle) {
        ForgeStyle.CLASSIC -> SelectionFill
        ForgeStyle.STUDIO -> if (Night) Color(0xFF1F362D) else Color(0xFFDDF3E8)
        ForgeStyle.PIXEL -> Palette.surfaceHigh
    }
    val boxMod = when (AppStyle) {
        ForgeStyle.CLASSIC -> Modifier.size(45.dp).plate(bg, 14, 3).padding(4.dp)
        else -> Modifier.size(44.dp).background(bg, androidx.compose.foundation.shape.RoundedCornerShape(if (AppStyle == ForgeStyle.PIXEL) 14.dp else 11.dp)).padding(5.dp)
    }
    Canvas(boxMod) {
        scale(size.width / 40f, pivot=Offset.Zero) {
            val flame = Path().apply {
                moveTo(18f,2f)
                cubicTo(30f,8f,26f,17f,30f,18f)
                lineTo(33f,13f)
                cubicTo(44f,34f,25f,42f,13f,36f)
                cubicTo(2f,31f,3f,20f,9f,14f)
                lineTo(11f,21f)
                cubicTo(17f,18f,21f,10f,18f,2f)
                close()
            }
            drawPath(flame,Color(0xFFFF7043))
            drawPath(flame,DayColors.ink,style=Stroke(2.6f))
            val core = Path().apply {
                moveTo(22f,19f)
                cubicTo(24f,25f,31f,31f,21f,35f)
                cubicTo(11f,35f,14f,28f,22f,19f)
            }
            drawPath(core,DayColors.cream)
            drawCircle(DayColors.ink,1.9f,Offset(9f,8f))
        }
    }
}

@Composable internal fun StreakWeek(today: LocalDate, active: Set<LocalDate>) {
    val dayName = DateTimeFormatter.ofPattern("EEEEE")
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
        repeat(7) { index ->
            val day = today.minusDays(6L-index)
            val done = day in active
            val current = day == today
            Column(Modifier.weight(1f).clearAndSetSemantics {
                contentDescription = "$day, " + if (done) "active" else "no activity"
            },horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(3.dp)) {
                Text(day.format(dayName),fontSize=11.sp,fontWeight=FontWeight.Black)
                Box(Modifier.size(34.dp).plate(if (done) SelectionFill else if (current) Ink else Cream,12,if (current) 2 else 0),
                    contentAlignment=Alignment.Center) {
                    if (done) Icon(Icons.Outlined.Check,null,Modifier.size(20.dp),tint=AccentInk)
                    else Text(day.dayOfMonth.toString(),fontSize=12.sp,fontWeight=FontWeight.Bold,color=if(current) if(AppStyle==ForgeStyle.CLASSIC) Paper else Cream else Ink)
                }
            }
        }
    }
}
