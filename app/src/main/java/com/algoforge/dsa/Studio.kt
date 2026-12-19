package com.algoforge.dsa

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign

@Composable internal fun StudyTabs(options: List<String>, active: String, change: (String) -> Unit) {
    val wide = LocalDensity.current.fontScale>1.15f || LocalConfiguration.current.screenWidthDp<365
    Row(Modifier.padding(horizontal=14.dp,vertical=4.dp).fillMaxWidth().plate(Paper,17,3)
        .then(if (wide) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
        .padding(5.dp),verticalAlignment=Alignment.CenterVertically) {
        options.forEach { label ->
            val current = active==label
            Box((if (wide) Modifier else Modifier.weight(if (label=="Problem" || label=="Explain") 1.21f else 1f))
                .clip(RoundedCornerShape(12.dp)).then(if (current) Modifier.plate(Yellow,12) else Modifier)
                .semantics { selected=current }.clickable { change(label) }.heightIn(min=42.dp)
                .padding(horizontal=if (wide) 14.dp else 2.dp),contentAlignment=Alignment.Center) {
                Text(label,color=Ink,fontSize=12.sp,
                    lineHeight=18.sp,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center)
            }
        }
    }
}

@Composable internal fun StudyDisclosure(label: String, text: String, open: () -> Unit = {}) {
    var shown by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().plate(Paper,15,3)) {
        Row(Modifier.fillMaxWidth().clickable { shown=!shown; if (shown) open() }
            .heightIn(min=50.dp).padding(horizontal=14.dp),verticalAlignment=Alignment.CenterVertically) {
            Icon(Icons.Outlined.Lightbulb,null,Modifier.size(30.dp).plate(Yellow,10).padding(5.dp),tint=Ink)
            Text(label,Modifier.padding(horizontal=10.dp).weight(1f),fontWeight=FontWeight.Bold,color=Ink)
            Icon(if (shown) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,null,tint=Muted)
        }
        if (shown) Box(Modifier.padding(horizontal=15.dp).padding(bottom=15.dp)) { StudyBlock(Block("text",text)) }
    }
}

@Composable internal fun StudyLink(title: String, subtitle: String, icon: ImageVector, open: () -> Unit) {
    ListLink(title,subtitle,icon,Lavender,open)
}
