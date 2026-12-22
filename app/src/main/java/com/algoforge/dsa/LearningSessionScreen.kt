package com.algoforge.dsa

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController

internal fun openLearningStep(vm: AlgoViewModel, nav: NavHostController) {
    val session=vm.learning.session ?: return
    val step=session.next ?: return
    val resume=step.key in session.started
    vm.learning.save(session.copy(started=session.started+step.key))
    if (step.kind=="lesson") nav.navigate(if(resume) "article/${step.target}" else "animation/${step.target}/${step.block}")
    else {
        vm.course.exercises[step.target]?.let { p -> nav.currentBackStackEntry?.savedStateHandle?.set("sequence",intArrayOf(p.number)) }
        nav.navigate("problem/${step.target}?review=${step.kind=="review"}&resume=$resume")
    }
}

@Composable internal fun LearningSessionScreen(vm: AlgoViewModel,nav: NavHostController) {
    val session=vm.learning.session
    Column(Modifier.fillMaxSize()) {
        TopLine(nav,if(session?.finished==true) "Session complete" else if(session?.review==true) "Quick revision" else "Learning session")
        LazyColumn(contentPadding=FeedPadding,verticalArrangement=FeedGap) {
            if(session==null) item {
                ForgeCard(Mint) {
                    Title("You’re caught up",23)
                    Meta("There are no unfinished steps to schedule right now.")
                    Spacer(Modifier.height(14.dp))
                    ForgeButton("Study path",{ nav.navigate("roadmap") },fullWidth=true)
                }
            } else {
                item {
                    if (AppStyle == ForgeStyle.STUDIO) {
                        Label(if (session.finished) "WORK COMPLETE" else "YOUR SESSION")
                        Title(if (session.finished) "Well done." else "Stay in flow.", 34, Modifier.padding(top = 9.dp, bottom = 10.dp))
                        Meta("${session.completed.size} of ${session.steps.size} steps · ${if (session.finished) "Saved" else "About ${session.minutes} min remaining"}")
                        Spacer(Modifier.height(16.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            repeat(session.steps.size.coerceAtLeast(1)) { idx ->
                                val filled = idx < session.completed.size
                                val current = idx == session.completed.size
                                Box(Modifier.weight(1f).height(3.dp).background(
                                    when { filled -> Palette.success; current -> Palette.success.copy(alpha = 0.55f); else -> Palette.track },
                                    androidx.compose.foundation.shape.RoundedCornerShape(2.dp)
                                ))
                            }
                        }
                    } else ForgeCard(if (AppStyle == ForgeStyle.PIXEL) Palette.heroBg else Mint) {
                        val hInk = if (AppStyle == ForgeStyle.PIXEL) Palette.heroInk else Ink
                        val hMuted = if (AppStyle == ForgeStyle.PIXEL) Palette.heroMuted else Muted
                        Label(if (session.finished) "Completed" else "Your progress")
                        androidx.compose.material3.Text("${session.completed.size} / ${session.steps.size} steps",
                            color = hInk, fontFamily = DisplayFamily, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            fontSize = androidx.compose.ui.unit.TextUnit(28f, androidx.compose.ui.unit.TextUnitType.Sp),
                            modifier = Modifier.padding(vertical = 10.dp))
                        ProgressBar(session.completed.size, session.steps.size)
                        Spacer(Modifier.height(10.dp))
                        androidx.compose.material3.Text(if (session.finished) "Your work is saved." else "About ${session.minutes} minutes remaining",
                            color = hMuted, fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp))
                    }
                }
                session.steps.forEachIndexed { i, step -> item {
                    val done = step.key in session.completed
                    val active = step == session.next
                    if (AppStyle == ForgeStyle.STUDIO) Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Box(Modifier.size(28.dp).background(
                                if (done) Palette.mint else if (active) Palette.cta else Palette.surfaceHigh,
                                androidx.compose.foundation.shape.CircleShape
                            ).then(if (!active && !done) Modifier.border(1.dp, Outline, androidx.compose.foundation.shape.CircleShape) else Modifier),
                                contentAlignment = Alignment.Center) {
                                if (done) Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = Palette.success)
                                else Text("${i + 1}", color = if (active) Palette.ctaInk else Muted, fontWeight = FontWeight.Bold)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(learningKind(step.kind).uppercase(),
                                    color = if (active) Palette.success else Muted,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = androidx.compose.ui.unit.TextUnit(10f, androidx.compose.ui.unit.TextUnitType.Sp),
                                    letterSpacing = androidx.compose.ui.unit.TextUnit(1.1f, androidx.compose.ui.unit.TextUnitType.Sp))
                                Title(step.title, 20, Modifier.padding(top = 6.dp, bottom = 6.dp))
                                Meta(if (done && step.kind != "lesson") vm.course.exercises[step.target]?.let { p ->
                                    recallEvidence(vm.attempts.filter { it.problemId == p.problemId }).label
                                } ?: "Completed" else if (done) "Completed" else step.reason)
                                if (!done) Meta("${step.minutes} min", Modifier.padding(top = 5.dp))
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = Outline)
                    } else ForgeCard(when {
                        AppStyle == ForgeStyle.PIXEL && active -> Palette.secondaryBg
                        active -> Yellow
                        else -> Paper
                    }) {
                        val cInk = if (AppStyle == ForgeStyle.PIXEL && active) Palette.secondaryInk else Ink
                        val cMuted = if (AppStyle == ForgeStyle.PIXEL && active) Palette.secondaryInk.copy(alpha = 0.8f) else Muted
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (done) Icon(Icons.Outlined.CheckCircle, null, tint = Palette.success)
                            Text("${i + 1}. ${learningKind(step.kind)}", color = cInk, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            if (!done) Text("${step.minutes} min", color = cMuted)
                        }
                        Text(step.title, color = cInk, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
                        if (done && step.kind != "lesson") vm.course.exercises[step.target]?.let { problem ->
                            Text(recallEvidence(vm.attempts.filter { it.problemId == problem.problemId }).label, color = cMuted)
                        } else if (!done) Text(step.reason, color = cMuted)
                    }
                } }
                item {
                    if(!session.finished) ForgeButton(if(session.next?.key in session.started) "Resume step" else "Start step",
                        { openLearningStep(vm,nav) },fullWidth=true)
                    else ForgeButton("Done",{ nav.navigate("today") { popUpTo("today") { inclusive=true }; launchSingleTop=true } },fullWidth=true)
                    TextButton({ nav.navigate("today") { popUpTo("today") { inclusive=true }; launchSingleTop=true } }) {
                        Text(if(session.finished) "Back to Today" else "Finish for now",color=Ink)
                    }
                }
            }
        }
    }
}

@Composable internal fun LearningFeedbackDialog(vm: AlgoViewModel,nav: NavHostController) {
    val feedback=vm.learningFeedback ?: return
    val related=feedback.sessionRelated && vm.learning.session!=null
    AlertDialog(onDismissRequest={ vm.learningFeedback=null },containerColor=Cream,
        icon={ Icon(Icons.Outlined.TaskAlt,null,tint=Ink) },
        title={ Text(feedback.title,color=Ink,fontWeight=FontWeight.Bold) },
        text={ Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(feedback.subject,color=Ink,fontWeight=FontWeight.SemiBold)
            Text(feedback.detail,color=Ink,style=lessonBodyStyle())
            feedback.nextReview?.let { Meta("Next recall check · ${reviewDate(it)}") }
            if (related) Meta("${vm.learning.session!!.completed.size} of ${vm.learning.session!!.steps.size} session steps complete")
        } },
        confirmButton={ TextButton({
            vm.learningFeedback=null
            if (related) {
                if (vm.learning.session!!.finished) nav.navigate("session") { popUpTo("today"); launchSingleTop=true }
                else { nav.popBackStack("session",false); openLearningStep(vm,nav) }
            }
        }) { Text(if (related) if(vm.learning.session!!.finished) "See session recap" else "Next step" else "Continue",color=Ink) } },
        dismissButton={ if (related) TextButton({
            vm.learningFeedback=null
            nav.navigate("today") { popUpTo("today") { inclusive=true }; launchSingleTop=true }
        }) { Text("Finish for now",color=Ink) } })
}

@Composable internal fun RevisionQueueScreen(vm: AlgoViewModel,nav: NavHostController) {
    val due=vm.dueProblems()
    var preparing by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        TopLine(nav,"Ready to recall")
        LazyColumn(contentPadding=FeedPadding,verticalArrangement=Arrangement.spacedBy(14.dp)) {
            item {
                Title(if(due.isEmpty()) "You’re caught up" else "A small review goes a long way",25)
                Spacer(Modifier.height(10.dp))
                Meta(if(due.isEmpty()) "Your next scheduled reviews will appear here." else "Start with up to three problems. Your next review adapts to how each attempt goes.")
                if(due.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    ForgeButton(if(preparing) "Preparing…" else if(vm.learning.session?.next!=null) "Resume current session" else "Start ${minOf(3,due.size)}-problem review",{
                        if(!preparing) { preparing=true; vm.startLearningSession(true) { preparing=false; nav.navigate("session") } }
                    },fullWidth=true)
                }
            }
            due.forEach { p -> item { RecommendationRow(p,vm.reviewReason(p.problemId)) {
                nav.currentBackStackEntry?.savedStateHandle?.set("sequence",intArrayOf(p.number))
                nav.navigate("problem/${p.id}?review=true")
            } } }
        }
    }
}
