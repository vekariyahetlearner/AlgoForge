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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import org.json.JSONArray

@Composable internal fun ExamplePanel(p: Exercise, examples: List<StudioExample>) {
    var selected by rememberSaveable(p.id) { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth().plate(Paper,19,4).padding(15.dp), verticalArrangement=Arrangement.spacedBy(13.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Title("Examples",18,Modifier.weight(1f))
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                examples.indices.forEach { i ->
                    val active = i==selected
                    Box(Modifier.plate(if (active) Yellow else Cream,11)
                        .clickable(onClickLabel="Example ${i+1}") { selected=i }
                        .sizeIn(minWidth=38.dp,minHeight=38.dp).padding(5.dp), contentAlignment=Alignment.Center) {
                        Text("${i+1}",fontWeight=FontWeight.Black,color=Ink)
                    }
                }
            }
        }
        HorizontalDivider(color=Ink.copy(alpha=0.24f))
        key(selected) {
            val example = examples[selected]
            example.fields.forEach { field ->
                val output = field.kind=="Output"
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Chip(field.kind.uppercase(),if (output) Mint else Lavender)
                    SelectionContainer {
                        Text((if (field.key.isEmpty()) "" else field.key+" = ")+field.value,
                            fontFamily=FontFamily.Monospace,fontSize=15.sp,lineHeight=21.sp,color=Ink)
                    }
                    FieldDiagram(field,p.topic)
                }
            }
            if (example.explanation.isNotBlank()) {
                HorizontalDivider(color=Ink.copy(alpha=0.24f))
                Text(example.explanation,color=Ink,fontSize=15.sp,lineHeight=23.sp)
            }
        }
    }
}

private val linkedKey = Regex("head[0-9]*|list[0-9]+|l[12]")

@Composable private fun FieldDiagram(field: ExampleField, topic: String) {
    val raw = field.value.trim()
    val array = remember(raw) {
        if (raw.startsWith("[") && raw.endsWith("]")) runCatching {
            val tokenizer = org.json.JSONTokener(raw)
            val a = tokenizer.nextValue() as JSONArray
            a.takeIf { tokenizer.nextClean() == 0.toChar() && it.length() in 1..60 }
        }.getOrNull() else null
    }
    val accent = if (field.kind=="Output") Mint else Cream
    if (array!=null && (0 until array.length()).all { array.optJSONArray(it)!=null }) {
        val rows = List(array.length()) { array.getJSONArray(it) }
        if (rows.any { it.length()>40 } || rows.sumOf { it.length() }>180) return
        val width = rows.maxOf { row -> (0 until row.length()).maxOfOrNull { row.get(it).toString().length } ?: 0 }
        if (width>8 || width==0) return
        Column(Modifier.horizontalScroll(rememberScrollState()), verticalArrangement=Arrangement.spacedBy(4.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    repeat(row.length()) { Cell(row.get(it).toString(),accent,width) }
                }
            }
        }
        return
    }
    val values = when {
        array!=null -> List(array.length()) { array.get(it).toString() }
        raw.length in 2..24 && raw.all { it.isLetter() || it==' ' } && raw !in listOf("true","false","null") ->
            raw.map { if (it==' ') "␣" else it.toString() }
        else -> return
    }
    if (values.any { it.length>16 || it.startsWith("[") || it.startsWith("{") }) return
    if ((field.key in listOf("root","root1","root2") ||
        (topic=="Binary Tree" && field.kind=="Output" && "null" in values)) && values[0]!="null") {
        val nodes = remember(values) { treeNodes(values) }
        if (nodes.isNotEmpty() && nodes.size<=24 && nodes.all { it.value.length<=4 }) {
            TreeDiagram(nodes)
            return
        }
    }
    val linked = linkedKey.matches(field.key) || (topic=="Linked List" && field.kind=="Output")
    Row(Modifier.horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(5.dp)) {
        values.forEachIndexed { index,v ->
            if (linked && index>0) Icon(Icons.Outlined.ArrowForward,null,Modifier.size(16.dp),tint=Muted)
            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                Cell(v,accent)
                if (!linked) Text("$index",color=Muted,fontSize=11.sp,lineHeight=18.sp)
            }
        }
    }
}

@Composable private fun Cell(value: String, accent: Color, chars: Int = 1) {
    val unit = with(LocalDensity.current) { (chars*9).sp.toDp() }
    Box(Modifier.defaultMinSize(minWidth=maxOf(34.dp,unit+15.dp),minHeight=36.dp).clip(RoundedCornerShape(8.dp))
        .background(accent).border(1.5.dp,Ink,RoundedCornerShape(8.dp))
        .padding(horizontal=6.dp,vertical=4.dp),contentAlignment=Alignment.Center) {
        Text(value,fontFamily=FontFamily.Monospace,color=Ink,fontSize=14.sp,fontWeight=FontWeight.Bold)
    }
}

internal data class TreePoint(val value: String, val depth: Int, val parent: Int, var column: Int=0)

// LeetCode encodes only the children of non-null parents. Assign columns in order
// to keep skewed trees linear in width and preserve left/right relationships.
internal fun treeNodes(values: List<String>): List<TreePoint> {
    if (values.isEmpty() || values[0]=="null") return emptyList()
    val nodes = mutableListOf(TreePoint(values.first(),0,-1))
    val children = Array(values.size) { intArrayOf(-1,-1) }
    for (index in 1 until values.size) {
        if (values[index]=="null") continue
        val parent = (index-1)/2
        if (parent>=nodes.size) return emptyList()
        children[parent][(index-1)%2]=nodes.size
        nodes.add(TreePoint(values[index],nodes[parent].depth+1,parent))
    }
    var column=0
    fun visit(i: Int) {
        if (i<0) return
        visit(children[i][0])
        nodes[i].column=column++
        visit(children[i][1])
    }
    visit(0)
    return nodes
}

@Composable private fun TreeDiagram(nodes: List<TreePoint>) {
    val diameter = with(LocalDensity.current) { maxOf(38.dp,(nodes.maxOf { it.value.length }*9).sp.toDp()+14.dp) }
    val dx = diameter+5.dp
    val dy = diameter+24.dp
    val stroke = Muted
    Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), contentAlignment=Alignment.Center) {
        Box(Modifier.size(dx*nodes.size,dy*nodes.maxOf { it.depth }+diameter)) {
            Canvas(Modifier.matchParentSize()) {
                fun center(n: TreePoint) = Offset((dx*n.column+diameter/2).toPx(),(dy*n.depth+diameter/2).toPx())
                for (node in nodes.drop(1)) drawLine(stroke,center(nodes[node.parent]),center(node),2.dp.toPx())
            }
            nodes.forEach { node ->
                Box(Modifier.offset(dx*node.column,dy*node.depth).size(diameter)
                    .plate(Mint,50),contentAlignment=Alignment.Center) {
                    Text(node.value,color=Ink,fontWeight=FontWeight.Black,fontSize=14.sp,textAlign=TextAlign.Center)
                }
            }
        }
    }
}
