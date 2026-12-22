package com.algoforge.dsa

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable internal fun LearningProgressCard(vm: AlgoViewModel) {
    val evidence=remember(vm.attempts) { vm.attempts.groupBy { it.problemId }.mapValues { recallEvidence(it.value) } }
    val independent=evidence.count { it.value.label=="Independent" }
    val retained=evidence.count { it.value.label=="Retained" }
    val helped=evidence.count { it.value.label=="With help" }
    var criteria by rememberSaveable { mutableStateOf(false) }
    val weekAgo=System.currentTimeMillis()-7*LEARNING_DAY
    val newThisWeek=vm.attempts.filter { it.unassisted }.groupBy { it.problemId }.count { (_,a) -> a.minOf { it.at } >= weekAgo }
    ForgeCard(Paper) {
        Title("Growing independence",21)
        Spacer(Modifier.height(10.dp))
        Text(if(newThisWeek>0) "$newThisWeek ${if(newThisWeek==1) "problem" else "problems"} solved independently for the first time in the last 7 days."
            else "Record how you solved a problem to see your independence grow.",color=Ink,style=lessonBodyStyle())
        Spacer(Modifier.height(16.dp))
        listOf("Independent" to independent,"With help" to helped,"Retained" to retained).forEach { (label,count) ->
            Row(Modifier.fillMaxWidth().padding(vertical=7.dp),verticalAlignment=Alignment.CenterVertically) {
                Text(label,Modifier.weight(1f),color=Ink)
                Text(count.toString(),color=Ink,fontWeight=FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        Meta("Based on the latest recorded attempt for each problem.")
        TextButton({ criteria=!criteria }) { Text(if(criteria) "Hide assessment details" else "How progress is assessed",color=Ink) }
        if(criteria) Meta("Retained means an independent review at least 3 days after an independent solve. Viewing hints, walkthroughs, code or the ChatGPT help prompt counts as assistance. LeetCode imports contribute to accepted totals.")
    }
}
