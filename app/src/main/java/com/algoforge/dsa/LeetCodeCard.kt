package com.algoforge.dsa

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import java.text.DateFormat
import java.util.Date

@Composable
internal fun LeetCodeCard(vm: AlgoViewModel, nav: NavHostController) {
    val account = vm.leetCode
    val profile = account.profile
    val context = LocalContext.current
    var expanded by rememberSaveable(profile?.username) { mutableStateOf(false) }
    ForgeCard(Paper) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Title("LeetCode", 19)
            if (profile == null) {
                Meta("Sign in to sync your solved problems, streak and submission calendar automatically.")
                ForgeButton("Sign in to LeetCode", { nav.navigate("leetcodeSync") }, fullWidth = true)
            } else {
                val matches = remember(profile, vm.course) {
                    val catalog = vm.course.problems.associateBy { it.leetCodeSlug }
                    profile.slugs.mapNotNull { catalog[it] }
                }
                Text("@${profile.username}  ·  ${profile.total} solved", fontWeight = FontWeight.Black)
                Text("Easy ${profile.easy}   •   Medium ${profile.medium}   •   Hard ${profile.hard}")
                Text("Contest rating  ${profile.rating ?: "Unrated"}", fontWeight = FontWeight.Bold)
                profile.calendar?.let { calendar ->
                    val today = java.time.LocalDate.now(java.time.ZoneOffset.UTC)
                    Row(Modifier.fillMaxWidth().plate(Mint,16).padding(12.dp),
                        verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        FlameBadge()
                        Column(Modifier.weight(1f)) {
                            Label("Submission streak")
                            Title(dayCount(streak(today,calendar.counts.keys)),24)
                            Meta("Best · ${dayCount(calendar.best)}")
                        }
                    }
                    Meta("Each UTC day with a submission counts. Best is the streak shown on your LeetCode profile.")
                }
                Text("${matches.size} of ${vm.course.problems.size} course problems matched", fontWeight = FontWeight.Bold)
                Meta("Last synced " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(profile.updated)))
                Meta(when {
                    account.needsLogin -> "Saved activity · Sign in to resume automatic updates."
                    account.scheduled -> "Auto-sync is on · About once an hour when online."
                    else -> "Background sync unavailable. Updates resume when you open the app."
                })
                Row {
                    if (!account.loading) {
                        if (account.needsLogin) ForgeButton("Sign in again", { nav.navigate("leetcodeSync") })
                        else ForgeButton("Sync now", { account.refresh() })
                    }
                    TextButton(onClick = { account.disconnect() }) { Text("Disconnect") }
                }
                if (matches.isNotEmpty()) {
                    ForgeButton(if (expanded) "Hide matches" else "Show matches", { expanded = !expanded }, Mint)
                    var page by remember(profile) { mutableIntStateOf(0) }
                    if (expanded && matches.size > 10) Row {
                        TextButton({ page-- }, enabled=page>0) { Text("Previous") }
                        TextButton({ page++ }, enabled=(page+1)*10<matches.size) { Text("Next") }
                    }
                    if (expanded) matches.drop(page*10).take(10).forEach { problem ->
                        Row {
                            TextButton(onClick = { nav.navigate("problem/${problem.id}") },
                                modifier = Modifier.weight(1f)) { Text(problem.title) }
                            TextButton(onClick = { context.external(problem.leetcode) }) { Text("LeetCode ↗") }
                        }
                    }
                }
            }
            if (account.loading) Text("Syncing activity and solved problems…")
            account.error?.let { Text(it, fontWeight = FontWeight.Bold) }
        }
    }
}
