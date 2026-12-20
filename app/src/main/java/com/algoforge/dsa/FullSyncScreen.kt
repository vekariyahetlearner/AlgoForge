package com.algoforge.dsa

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavHostController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@SuppressLint("SetJavaScriptEnabled")
@Composable internal fun FullSyncScreen(account: LeetCodeAccount, nav: NavHostController) {
    val scope = rememberCoroutineScope()
    var domain by remember { mutableStateOf("leetcode.com") }
    var checked by remember { mutableStateOf(false) }
    var attempted by remember { mutableStateOf(false) }
    fun connect() {
        if (account.loading) return
        attempted = true
        scope.launch {
            withContext(Dispatchers.IO) { CookieManager.getInstance().flush() }
            if (account.sync(signingIn=true)) nav.popBackStack()
        }
    }
    Column(Modifier.fillMaxSize()) {
        TopLine(nav,"Sign in · $domain")
        Column(Modifier.fillMaxWidth().heightIn(max=190.dp).verticalScroll(rememberScrollState()).padding(horizontal=18.dp)) {
            val name = account.profile?.let { " as @${it.username}" }.orEmpty()
            Meta(when {
                account.loading -> "Syncing your activity and solved problems…"
                attempted && account.error != null -> account.error.orEmpty()
                else -> "Sign in$name below. AlgoForge uses this session to sync your problemset and activity about once an hour."
            })
            if (!account.loading) ForgeButton("Finish sign-in", { connect() },modifier=Modifier.padding(vertical=6.dp))
        }
        AndroidView(modifier=Modifier.fillMaxWidth().weight(1f), factory={ ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled=true
                settings.domStorageEnabled=true
                settings.allowFileAccess=false
                settings.allowContentAccess=false
                webViewClient=object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val uri=request.url
                        return uri.scheme!="https" || (request.isForMainFrame &&
                            uri.host !in setOf("leetcode.com","www.leetcode.com","github.com","accounts.google.com"))
                    }
                    override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                        domain=Uri.parse(url).host.orEmpty()
                    }
                    override fun onPageFinished(view: WebView, url: String) {
                        val uri = Uri.parse(url)
                        if (!checked && uri.scheme=="https" && uri.host=="leetcode.com" &&
                            uri.path?.startsWith("/problemset") == true) {
                            checked = true
                            connect()
                        }
                    }
                }
                loadUrl("https://leetcode.com/accounts/login/?next=/problemset/")
            }
        }, onRelease={ it.stopLoading(); it.destroy() })
    }
}
