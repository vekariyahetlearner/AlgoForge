package com.algoforge.dsa

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch

@Composable
internal fun FullSyncScreen(account: LeetCodeAccount, nav: NavHostController) {
    val scope = rememberCoroutineScope()
    val app = LocalContext.current.applicationContext as AlgoForgeApplication
    val browser = app.browser
    var username by remember { mutableStateOf(account.profile?.username.orEmpty()) }
    var mode by remember { mutableStateOf("In-app browser") }
    var attempted by remember { mutableStateOf(false) }

    fun finishSignIn() {
        if (account.loading) return
        attempted = true
        scope.launch {
            if (account.sync(force = true, signingIn = true)) {
                nav.popBackStack()
            }
        }
    }

    DisposableEffect(mode) {
        if (mode == "In-app browser") {
            browser.openLeetCode("https://leetcode.com/accounts/login/?next=/problemset/")
            browser.setLeetCodeLoginListener {
                if (!account.loading && (account.profile == null || account.needsLogin)) {
                    finishSignIn()
                }
            }
        }
        onDispose {
            browser.setLeetCodeLoginListener(null)
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopLine(nav, "Connect LeetCode")
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(FeedPadding),
            verticalArrangement = FeedGap,
        ) {
            Choices(listOf("In-app browser", "Public username"), mode) { mode = it }

            if (mode == "In-app browser") {
                ForgeCard(Paper) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Title("Sign in via split browser", 20)
                        Meta(
                            when {
                                account.loading -> "Syncing your LeetCode activity and solved problems…"
                                attempted && account.error != null -> account.error.orEmpty()
                                else -> "Sign in to LeetCode in the right split pane. AlgoForge reads your Chromium session directly and auto-syncs once login finishes."
                            },
                        )
                        if (!browser.isOpen || browser.activeTab.isHome || !browser.currentUrl.contains("leetcode.com", ignoreCase = true)) {
                            ForgeButton(
                                "Open LeetCode login in split pane",
                                { browser.openLeetCode("https://leetcode.com/accounts/login/?next=/problemset/") },
                                Paper,
                                fullWidth = true,
                            )
                        }
                        val googleAccounts = browser.googleAccounts.filter { it.signedIn }
                        if (googleAccounts.isNotEmpty()) {
                            Meta("Or switch directly with a Google account from your browser Account Center:")
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                googleAccounts.forEach { acct ->
                                    ForgeButton(
                                        acct.email,
                                        { browser.useGoogleAccountForApp(BrowserServiceAccount.LEETCODE, acct, forceSwitch = true) },
                                        Paper,
                                    )
                                }
                            }
                        }
                        if (!account.loading) {
                            ForgeButton("Finish sign-in & sync", { finishSignIn() }, Yellow, fullWidth = true)
                        }
                    }
                }
            } else {
                ForgeCard(Paper) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Title("Quick public sync", 20)
                        Meta("Syncs your public profile, contest rating, submission calendar, streak, avatar, and recent accepted solves without signing in.")
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("LeetCode username") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ForgeButton(
                            label = if (account.loading) "Syncing…" else "Connect profile",
                            onClick = {
                                if (!account.loading) scope.launch {
                                    if (account.connectPublic(username)) nav.popBackStack()
                                }
                            },
                            fullWidth = true,
                        )
                    }
                }
            }

            account.error?.let {
                ForgeCard(Coral) {
                    Text(it, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
