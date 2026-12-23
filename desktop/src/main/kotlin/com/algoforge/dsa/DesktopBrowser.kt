package com.algoforge.dsa

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.openUrlInBrowser
import android.widget.DesktopToastHost
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import me.friwi.jcefmaven.CefAppBuilder
import me.friwi.jcefmaven.EnumProgress
import me.friwi.jcefmaven.MavenCefAppHandlerAdapter
import org.cef.CefApp
import org.cef.CefClient
import org.cef.browser.CefBrowser
import org.cef.browser.CefFrame
import org.cef.browser.CefMessageRouter
import org.cef.callback.CefAuthCallback
import org.cef.callback.CefCookieVisitor
import org.cef.callback.CefNativeAdapter
import org.cef.callback.CefQueryCallback
import org.cef.callback.CefURLRequestClient
import org.cef.handler.CefDisplayHandlerAdapter
import org.cef.handler.CefLifeSpanHandlerAdapter
import org.cef.handler.CefLoadHandlerAdapter
import org.cef.handler.CefMessageRouterHandlerAdapter
import org.cef.handler.CefRequestHandlerAdapter
import org.cef.misc.BoolRef
import org.cef.network.CefCookie
import org.cef.network.CefCookieManager
import org.cef.network.CefRequest
import org.cef.network.CefURLRequest
import org.json.JSONArray
import org.json.JSONObject
import java.awt.BorderLayout
import java.awt.Cursor
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import javax.swing.JPanel
import javax.swing.SwingUtilities

internal enum class BrowserServiceAccount(
    val id: String,
    val title: String,
    val subtitle: String,
    val loginUrl: String,
    val launchUrl: String,
    val cookieDomains: List<String>,
    val sessionCookieNames: Set<String>,
) {
    LEETCODE(
        id = "leetcode",
        title = "LeetCode",
        subtitle = "Sign in with Google to sync submissions & streak",
        loginUrl = "https://leetcode.com/accounts/login/?next=/problemset/",
        launchUrl = "https://leetcode.com/problemset/",
        cookieDomains = listOf("https://leetcode.com", "https://www.leetcode.com"),
        sessionCookieNames = setOf("LEETCODE_SESSION"),
    ),
    CHATGPT(
        id = "chatgpt",
        title = "ChatGPT",
        subtitle = "Sign in with Google for AI explanations & chat",
        loginUrl = "https://chatgpt.com/",
        launchUrl = "https://chatgpt.com/",
        cookieDomains = listOf("https://chatgpt.com", "https://auth.openai.com", "https://openai.com"),
        sessionCookieNames = setOf("__Secure-next-auth.session-token", "__Secure-next-auth.session-token.0", "_puid"),
    ),
    YOUTUBE(
        id = "youtube",
        title = "YouTube",
        subtitle = "Uses your active Google account directly",
        loginUrl = "https://accounts.google.com/AddSession?hl=en&continue=https%3A%2F%2Fwww.youtube.com%2F",
        launchUrl = "https://www.youtube.com/",
        cookieDomains = listOf("https://youtube.com", "https://www.youtube.com"),
        sessionCookieNames = setOf("SID", "HSID", "SAPISID", "__Secure-1PSID", "__Secure-3PSID"),
    ),
    GITHUB(
        id = "github",
        title = "GitHub",
        subtitle = "Developer repositories & SSO",
        loginUrl = "https://github.com/login",
        launchUrl = "https://github.com/",
        cookieDomains = listOf("https://github.com"),
        sessionCookieNames = setOf("user_session", "logged_in"),
    ),
}

internal data class GoogleAccountProfile(
    val email: String,
    val displayName: String,
    val avatarUrl: String = "",
    val authUserIndex: Int = 0,
    val signedIn: Boolean = true,
)

internal data class GoogleAccountsStoreData(
    val defaultEmail: String? = null,
    val accounts: List<GoogleAccountProfile> = emptyList(),
    val appBindings: Map<String, String> = emptyMap(),
)

private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
private val GOOGLE_COOKIE_DOMAINS = listOf(
    "https://accounts.google.com",
    "https://google.com",
    "https://www.google.com",
    "https://myaccount.google.com",
)
private val GOOGLE_SESSION_COOKIES = setOf("SID", "HSID", "SAPISID", "__Secure-1PSID", "__Secure-3PSID")

internal fun isValidWebNavigationUrl(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty() || trimmed == "about:blank") return true
    if (trimmed.startsWith("devtools://") || trimmed.startsWith("data:") || trimmed.startsWith("blob:")) return true
    val scheme = runCatching { URI(trimmed).scheme?.lowercase() }.getOrNull() ?: return false
    return scheme == "https" || scheme == "http"
}

internal fun isTrustedGoogleAccountOrigin(rawUrl: String): Boolean {
    val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    val host = uri.host?.lowercase() ?: return false
    return host == "accounts.google.com" ||
        host == "myaccount.google.com" ||
        host == "www.google.com" ||
        host == "www.youtube.com"
}

internal fun buildGoogleAccountSwitchUrl(email: String, continueUrl: String): String {
    val encodedEmail = URLEncoder.encode(email.trim(), StandardCharsets.UTF_8)
    val encodedContinue = URLEncoder.encode(continueUrl.trim(), StandardCharsets.UTF_8)
    return "https://accounts.google.com/AccountChooser?Email=$encodedEmail&continue=$encodedContinue"
}

internal fun parseGoogleListAccountsResponse(raw: String): List<GoogleAccountProfile> {
    val cleaned = raw.trim().let { text ->
        if (text.startsWith(")]}'")) text.substringAfter('\n', missingDelimiterValue = "").trim() else text
    }
    if (cleaned.isEmpty() || !cleaned.startsWith("[")) return emptyList()
    val root = runCatching { JSONArray(cleaned) }.getOrNull() ?: return emptyList()
    val candidates = when {
        root.length() >= 2 && root.optJSONArray(1) != null -> root.getJSONArray(1)
        else -> root
    }
    val seen = linkedSetOf<String>()
    val result = mutableListOf<GoogleAccountProfile>()
    for (i in 0 until candidates.length()) {
        val row = candidates.optJSONArray(i) ?: continue
        var emailIndex = -1
        for (j in 0 until row.length()) {
            val s = row.opt(j) as? String ?: continue
            if (EMAIL_REGEX.matches(s.trim())) {
                emailIndex = j
                break
            }
        }
        if (emailIndex < 0) continue
        val email = row.getString(emailIndex).trim()
        val key = email.lowercase()
        if (!seen.add(key)) continue
        val rawName = if (emailIndex > 0) (row.opt(emailIndex - 1) as? String)?.trim().orEmpty() else ""
        val displayName = if (rawName.isNotBlank() && rawName != "gaia.l.a") rawName else email.substringBefore('@')
        val avatar = (emailIndex + 1 until row.length()).asSequence()
            .mapNotNull { idx -> row.opt(idx) as? String }
            .firstOrNull { it.startsWith("https://") || it.startsWith("//") }
            ?.let { if (it.startsWith("//")) "https:$it" else it }
            .orEmpty()
        val validFlag = if (row.optString(0) == "gaia.l.a" && row.length() > 1) row.optInt(1, 1) else 1
        val signedOutField = if (row.optString(0) == "gaia.l.a" && row.length() > 9) row.optInt(9, 0) else 0
        val isSignedIn = validFlag != 0 && signedOutField != 1
        result += GoogleAccountProfile(
            email = email,
            displayName = displayName,
            avatarUrl = avatar,
            authUserIndex = result.size,
            signedIn = isSignedIn,
        )
    }
    return result
}

internal fun parseExtractedGoogleAccountsJson(payload: String): List<GoogleAccountProfile> {
    val obj = runCatching { JSONObject(payload) }.getOrNull() ?: return emptyList()
    if (obj.optString("type") == "listAccounts") {
        return parseGoogleListAccountsResponse(obj.optString("raw"))
    }
    val arr = obj.optJSONArray("accounts") ?: return emptyList()
    val seen = linkedSetOf<String>()
    return buildList {
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val email = item.optString("email").trim()
            if (!EMAIL_REGEX.matches(email)) continue
            if (!seen.add(email.lowercase())) continue
            val name = item.optString("displayName").trim().ifBlank { email.substringBefore('@') }
            val avatar = item.optString("avatarUrl").trim()
            val signedIn = item.optBoolean("signedIn", true)
            add(
                GoogleAccountProfile(
                    email = email,
                    displayName = name,
                    avatarUrl = avatar,
                    authUserIndex = size,
                    signedIn = signedIn,
                ),
            )
        }
    }
}

internal fun serializeGoogleAccountsStore(data: GoogleAccountsStoreData): String {
    val root = JSONObject()
    root.put("defaultEmail", data.defaultEmail ?: JSONObject.NULL)
    val accountsArr = JSONArray()
    data.accounts.forEach { acct ->
        accountsArr.put(
            JSONObject()
                .put("email", acct.email)
                .put("displayName", acct.displayName)
                .put("avatarUrl", acct.avatarUrl)
                .put("authUserIndex", acct.authUserIndex)
                .put("signedIn", acct.signedIn),
        )
    }
    root.put("accounts", accountsArr)
    val bindingsObj = JSONObject()
    data.appBindings.forEach { (svc, email) -> bindingsObj.put(svc, email) }
    root.put("appBindings", bindingsObj)
    return root.toString(2)
}

internal fun parseGoogleAccountsStore(raw: String): GoogleAccountsStoreData {
    val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return GoogleAccountsStoreData()
    val defaultEmail = obj.optString("defaultEmail").trim().takeIf { it.isNotEmpty() }
    val seen = linkedSetOf<String>()
    val accounts = mutableListOf<GoogleAccountProfile>()
    val arr = obj.optJSONArray("accounts")
    if (arr != null) {
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val email = item.optString("email").trim()
            if (!EMAIL_REGEX.matches(email) || !seen.add(email.lowercase())) continue
            accounts += GoogleAccountProfile(
                email = email,
                displayName = item.optString("displayName").trim().ifBlank { email.substringBefore('@') },
                avatarUrl = item.optString("avatarUrl").trim(),
                authUserIndex = item.optInt("authUserIndex", accounts.size),
                signedIn = item.optBoolean("signedIn", true),
            )
        }
    }
    val bindings = linkedMapOf<String, String>()
    val bindingsObj = obj.optJSONObject("appBindings")
    bindingsObj?.keys()?.forEach { key ->
        val value = bindingsObj.optString(key).trim()
        if (value.isNotEmpty()) bindings[key] = value
    }
    return GoogleAccountsStoreData(defaultEmail, accounts, bindings)
}

private fun isOAuthPopupUrl(rawUrl: String): Boolean {
    val lower = rawUrl.lowercase()
    return lower.contains("accounts.google.com") ||
        lower.contains("appleid.apple.com") ||
        lower.contains("login.live.com") ||
        lower.contains("auth.openai.com") ||
        lower.contains("github.com/login") ||
        lower.contains("oauth")
}

internal data class QuickBookmark(
    val title: String,
    val subtitle: String,
    val url: String,
    val icon: ImageVector,
)

internal val desktopBrowserBookmarks = listOf(
    QuickBookmark("LeetCode", "Problems & submissions", "https://leetcode.com/problemset/", Icons.Outlined.Code),
    QuickBookmark("ChatGPT", "AI study assistant", "https://chatgpt.com/", Icons.Outlined.AutoAwesome),
    QuickBookmark("YouTube", "Video explanations", "https://www.youtube.com/", Icons.Outlined.PlayCircle),
    QuickBookmark("Google", "Search the web", "https://www.google.com/", Icons.Outlined.Public),
    QuickBookmark("GitHub", "Code & repositories", "https://github.com/", Icons.Outlined.Terminal),
    QuickBookmark("cppreference", "C++17 standard library", "https://en.cppreference.com/w/", Icons.AutoMirrored.Outlined.MenuBook),
)

internal class BrowserTabState(
    val id: String = UUID.randomUUID().toString(),
    initialTitle: String = "New Tab",
    initialUrl: String = "",
    initialHome: Boolean = true,
) {
    var title by mutableStateOf(initialTitle)
    var url by mutableStateOf(initialUrl)
    var isHome by mutableStateOf(initialHome)
    var isLoading by mutableStateOf(false)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var pendingLoadUrl: String? = null
    var browser: CefBrowser? = null
    var panel: JPanel? by mutableStateOf(null)
}

internal class DesktopBrowserController(private val app: Application) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val googleAccountsFile = File(app.dataDir, "google-accounts.json")

    var isOpen by mutableStateOf(false)
        private set
    var showAccountCenter by mutableStateOf(false)
        private set
    var splitFraction by mutableFloatStateOf(0.46f)
        private set

    val tabs = mutableStateListOf(BrowserTabState())
    var activeTabId by mutableStateOf(tabs.first().id)
        private set

    var engineReady by mutableStateOf(false)
        private set
    var initStatus by mutableStateOf("Starting Chromium…")
        private set
    var initError by mutableStateOf<String?>(null)
        private set

    var hasLeetCodeSession by mutableStateOf(false)
        private set
    var hasGoogleSession by mutableStateOf(false)
        private set
    var signedInServices by mutableStateOf<Set<String>>(emptySet())
        private set
    var googleAccounts by mutableStateOf<List<GoogleAccountProfile>>(emptyList())
        private set
    var defaultGoogleEmail by mutableStateOf<String?>(null)
        private set
    var appGoogleBindings by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var syncingGoogleAccounts by mutableStateOf(false)
        private set

    private var cefApp: CefApp? = null
    private var cefClient: CefClient? = null
    private var messageRouter: CefMessageRouter? = null
    private var initializing = false
    private var pendingChatPrompt: String? = null
    private var onLeetCodeLoginDetected: (() -> Unit)? = null
    private var autoSyncedThisSession = false

    val activeTab: BrowserTabState
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    val currentUrl: String get() = if (activeTab.isHome) "" else activeTab.url
    val isLoading: Boolean get() = !activeTab.isHome && activeTab.isLoading
    val canGoBack: Boolean get() = !activeTab.isHome && activeTab.canGoBack
    val canGoForward: Boolean get() = !activeTab.isHome && activeTab.canGoForward

    init {
        loadGoogleAccountsStore()
    }

    private fun loadGoogleAccountsStore() {
        val raw = runCatching {
            if (googleAccountsFile.exists()) googleAccountsFile.readText() else ""
        }.getOrDefault("")
        if (raw.isBlank()) return
        val data = parseGoogleAccountsStore(raw)
        googleAccounts = data.accounts
        defaultGoogleEmail = data.defaultEmail ?: data.accounts.firstOrNull { it.signedIn }?.email
        appGoogleBindings = data.appBindings
    }

    private fun saveGoogleAccountsStore() {
        val data = GoogleAccountsStoreData(
            defaultEmail = defaultGoogleEmail,
            accounts = googleAccounts,
            appBindings = appGoogleBindings,
        )
        runCatching {
            googleAccountsFile.parentFile?.mkdirs()
            googleAccountsFile.writeText(serializeGoogleAccountsStore(data))
        }
    }

    internal fun applyDetectedGoogleAccounts(detected: List<GoogleAccountProfile>) {
        if (detected.isEmpty()) return
        val existingByEmail = googleAccounts.associateBy { it.email.lowercase() }
        val newlyAdded = detected.filter { it.signedIn && it.email.lowercase() !in existingByEmail }
        val updatedList = buildList {
            detected.forEachIndexed { idx, acct ->
                val prior = existingByEmail[acct.email.lowercase()]
                add(
                    acct.copy(
                        displayName = acct.displayName.ifBlank { prior?.displayName ?: acct.email.substringBefore('@') },
                        avatarUrl = acct.avatarUrl.ifBlank { prior?.avatarUrl.orEmpty() },
                        authUserIndex = idx,
                    ),
                )
            }
            val detectedEmails = detected.map { it.email.lowercase() }.toSet()
            googleAccounts.filter { it.email.lowercase() !in detectedEmails }.forEach { stale ->
                add(stale.copy(signedIn = false))
            }
        }
        googleAccounts = updatedList
        if (defaultGoogleEmail == null || updatedList.none { it.signedIn && it.email.equals(defaultGoogleEmail, ignoreCase = true) }) {
            defaultGoogleEmail = updatedList.firstOrNull { it.signedIn }?.email
        }
        saveGoogleAccountsStore()
        newlyAdded.firstOrNull()?.let { acct ->
            DesktopToastHost.show("Google account ready: ${acct.email}")
        }
    }

    fun setLeetCodeLoginListener(listener: (() -> Unit)?) {
        onLeetCodeLoginDetected = listener
    }

    fun toggle() {
        if (isOpen) close() else open()
    }

    fun open() {
        showAccountCenter = false
        isOpen = true
        if (!activeTab.isHome) ensureEngineInitialized()
    }

    fun close() {
        isOpen = false
    }

    fun openHome() {
        showAccountCenter = false
        isOpen = true
        activeTab.isHome = true
    }

    fun openAccountCenter() {
        showAccountCenter = true
        isOpen = true
        if (engineReady) {
            refreshAccountStatuses()
            syncGoogleAccounts(openBrowserIfEmpty = false)
        }
    }

    fun closeAccountCenter() {
        showAccountCenter = false
    }

    fun resizeBy(deltaPx: Float, totalWidthPx: Float) {
        if (totalWidthPx <= 0f) return
        val deltaFrac = -deltaPx / totalWidthPx
        splitFraction = (splitFraction + deltaFrac).coerceIn(0.30f, 0.72f)
    }

    fun selectTab(tabId: String) {
        showAccountCenter = false
        if (tabs.any { it.id == tabId }) {
            activeTabId = tabId
            if (!activeTab.isHome) ensureEngineInitialized()
        }
    }

    fun newTab(url: String? = null, title: String? = null): BrowserTabState {
        val tab = if (url.isNullOrBlank()) {
            BrowserTabState()
        } else {
            BrowserTabState(
                initialTitle = title ?: hostLabel(url),
                initialUrl = url,
                initialHome = false,
            ).apply { pendingLoadUrl = url }
        }
        tabs.add(tab)
        activeTabId = tab.id
        showAccountCenter = false
        isOpen = true
        if (!tab.isHome) attachOrCreateBrowser(tab)
        return tab
    }

    fun closeTab(tabId: String) {
        val idx = tabs.indexOfFirst { it.id == tabId }
        if (idx < 0) return
        val removed = tabs[idx]
        runCatching { removed.browser?.close(true) }
        removed.browser = null
        removed.panel = null
        if (tabs.size == 1) {
            val fresh = BrowserTabState()
            tabs[0] = fresh
            activeTabId = fresh.id
            showAccountCenter = false
            isOpen = false
            return
        }
        tabs.removeAt(idx)
        if (activeTabId == tabId) {
            activeTabId = tabs[idx.coerceAtMost(tabs.lastIndex)].id
        }
    }

    fun openInCurrentTab(url: String, title: String? = null) {
        if (!isValidWebNavigationUrl(url)) {
            DesktopToastHost.show("Unsupported URL scheme.")
            return
        }
        showAccountCenter = false
        isOpen = true
        val tab = activeTab
        tab.isHome = false
        tab.url = url
        if (title != null) tab.title = title
        else if (tab.title == "New Tab") tab.title = hostLabel(url)
        tab.pendingLoadUrl = url
        attachOrCreateBrowser(tab)
    }

    fun openInAppBrowser(url: String) {
        if (!isValidWebNavigationUrl(url)) {
            DesktopToastHost.show("Unsupported URL scheme.")
            return
        }
        showAccountCenter = false
        isOpen = true
        val targetHost = runCatching { URI(url).host?.lowercase()?.removePrefix("www.") }.getOrNull()
        val matching = targetHost?.let { host ->
            tabs.firstOrNull { t ->
                !t.isHome && runCatching { URI(t.url).host?.lowercase()?.removePrefix("www.") }.getOrNull() == host
            }
        }
        when {
            matching != null -> {
                activeTabId = matching.id
                openInCurrentTab(url)
            }
            activeTab.isHome && activeTab.browser == null -> {
                openInCurrentTab(url)
            }
            else -> {
                newTab(url)
            }
        }
    }

    fun openLeetCode(url: String = "https://leetcode.com/problemset/") {
        openInAppBrowser(url)
    }

    fun openYouTube(url: String = "https://www.youtube.com/") {
        val defaultAcct = googleAccounts.firstOrNull {
            it.signedIn && it.email.equals(appGoogleBindings[BrowserServiceAccount.YOUTUBE.id] ?: defaultGoogleEmail, ignoreCase = true)
        }
        if (url == "https://www.youtube.com/" && defaultAcct != null && googleAccounts.count { it.signedIn } > 1) {
            openInAppBrowser(buildGoogleAccountSwitchUrl(defaultAcct.email, url))
        } else {
            openInAppBrowser(url)
        }
    }

    fun openYouTubeSearch(query: String) {
        val encoded = URLEncoder.encode(query.trim(), StandardCharsets.UTF_8)
        openInAppBrowser("https://www.youtube.com/results?search_query=$encoded")
    }

    fun openChatGpt(prompt: String? = null) {
        if (!prompt.isNullOrBlank()) {
            app.getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("AlgoForge question", prompt))
            pendingChatPrompt = prompt
        }
        val existingChatGpt = tabs.firstOrNull { t ->
            !t.isHome && t.url.contains("chatgpt.com", ignoreCase = true)
        }
        if (existingChatGpt != null) {
            showAccountCenter = false
            isOpen = true
            activeTabId = existingChatGpt.id
            val b = existingChatGpt.browser
            if (!prompt.isNullOrBlank() && b != null && !existingChatGpt.isLoading) {
                injectChatGptPrompt(b, prompt)
                pendingChatPrompt = null
                DesktopToastHost.show("Prompt filled and copied in ChatGPT.")
            }
            ensureEngineInitialized()
        } else {
            openInAppBrowser("https://chatgpt.com/")
            if (!prompt.isNullOrBlank()) {
                DesktopToastHost.show("Opening ChatGPT… prompt copied to clipboard.")
            }
        }
    }

    fun navigateAddress(input: String) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return
        if (trimmed.equals("home", ignoreCase = true) || trimmed == "about:home") {
            openHome()
            return
        }
        val normalized = when {
            trimmed.startsWith("https://") || trimmed.startsWith("http://") -> trimmed
            trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
            else -> {
                val q = URLEncoder.encode(trimmed, StandardCharsets.UTF_8)
                "https://www.google.com/search?q=$q"
            }
        }
        openInCurrentTab(normalized)
    }

    fun goBack() {
        val tab = activeTab
        if (tab.isHome && tab.browser != null) {
            tab.isHome = false
            return
        }
        tab.browser?.takeIf { it.canGoBack() }?.goBack()
    }

    fun goForward() {
        activeTab.browser?.takeIf { it.canGoForward() }?.goForward()
    }

    fun reload() {
        val tab = activeTab
        if (!tab.isHome) tab.browser?.reload()
    }

    fun openCurrentExternally() {
        val url = currentUrl
        if (url.startsWith("https://") || url.startsWith("http://")) openUrlInBrowser(url)
    }

    fun addGoogleAccount() {
        openInAppBrowser("https://accounts.google.com/AddSession?hl=en&continue=https%3A%2F%2Fmyaccount.google.com%2F")
    }

    fun openGoogleAccountSettings(account: GoogleAccountProfile) {
        openInAppBrowser(buildGoogleAccountSwitchUrl(account.email, "https://myaccount.google.com/"))
    }

    fun signInSpecificGoogleAccount(account: GoogleAccountProfile) {
        val encoded = URLEncoder.encode(account.email, StandardCharsets.UTF_8)
        openInAppBrowser("https://accounts.google.com/ServiceLogin?Email=$encoded&continue=https%3A%2F%2Fmyaccount.google.com%2F")
    }

    fun setDefaultGoogleAccount(email: String) {
        val match = googleAccounts.firstOrNull { it.email.equals(email, ignoreCase = true) } ?: return
        defaultGoogleEmail = match.email
        saveGoogleAccountsStore()
        DesktopToastHost.show("Default Google account: ${match.email}")
    }

    fun removeGoogleAccount(email: String) {
        val remaining = googleAccounts.filterNot { it.email.equals(email, ignoreCase = true) }
        googleAccounts = remaining
        appGoogleBindings = appGoogleBindings.filterValues { !it.equals(email, ignoreCase = true) }
        if (defaultGoogleEmail.equals(email, ignoreCase = true)) {
            defaultGoogleEmail = remaining.firstOrNull { it.signedIn }?.email
        }
        saveGoogleAccountsStore()
        DesktopToastHost.show("Removed $email from Account Center.")
    }

    internal fun bindAppToGoogleAccount(service: BrowserServiceAccount, email: String) {
        if (defaultGoogleEmail == null) defaultGoogleEmail = email
        appGoogleBindings = appGoogleBindings + (service.id to email)
        saveGoogleAccountsStore()
    }

    fun useGoogleAccountForApp(
        service: BrowserServiceAccount,
        account: GoogleAccountProfile,
        forceSwitch: Boolean = true,
    ) {
        val previousBinding = appGoogleBindings[service.id]
        bindAppToGoogleAccount(service, account.email)

        when (service) {
            BrowserServiceAccount.YOUTUBE -> {
                val switchUrl = buildGoogleAccountSwitchUrl(account.email, service.launchUrl)
                val ytTab = tabs.firstOrNull { !it.isHome && it.url.contains("youtube.com", ignoreCase = true) }
                if (ytTab != null) {
                    activeTabId = ytTab.id
                    openInCurrentTab(switchUrl, "YouTube")
                } else {
                    openInAppBrowser(switchUrl)
                }
                DesktopToastHost.show("Switched YouTube to ${account.email}")
            }
            BrowserServiceAccount.CHATGPT -> {
                val signedIn = service.id in signedInServices
                val sameAccount = signedIn && previousBinding.equals(account.email, ignoreCase = true)
                if (sameAccount) {
                    openChatGpt(pendingChatPrompt)
                    return
                }
                if (forceSwitch && signedIn) {
                    clearServiceCookiesOnly(BrowserServiceAccount.CHATGPT, reloadTabs = false)
                }
                openInAppBrowser(service.loginUrl)
                DesktopToastHost.show("Click Log in → Continue with Google → ${account.email}")
            }
            BrowserServiceAccount.LEETCODE -> {
                val lcAccount = (app as? AlgoForgeApplication)?.leetCode
                val signedIn = service.id in signedInServices || hasLeetCodeSession || (lcAccount?.profile != null && !lcAccount.needsLogin)
                val sameAccount = signedIn && previousBinding.equals(account.email, ignoreCase = true)
                if (sameAccount) {
                    openLeetCode(service.launchUrl)
                    return
                }
                if (forceSwitch && signedIn) {
                    lcAccount?.disconnect()
                    clearServiceCookiesOnly(BrowserServiceAccount.LEETCODE, reloadTabs = false)
                }
                openInAppBrowser(service.loginUrl)
                DesktopToastHost.show("Click Google on LeetCode → pick ${account.email}")
            }
            BrowserServiceAccount.GITHUB -> {
                val signedIn = service.id in signedInServices
                val sameAccount = signedIn && previousBinding.equals(account.email, ignoreCase = true)
                if (sameAccount) openInAppBrowser(service.launchUrl)
                else {
                    if (forceSwitch && signedIn) clearServiceCookiesOnly(BrowserServiceAccount.GITHUB, reloadTabs = false)
                    openInAppBrowser(service.loginUrl)
                }
            }
        }
    }

    fun syncGoogleAccounts(openBrowserIfEmpty: Boolean = false) {
        if (!engineReady) {
            ensureEngineInitialized()
            if (openBrowserIfEmpty) {
                openInAppBrowser("https://accounts.google.com/AccountChooser?continue=https%3A%2F%2Fmyaccount.google.com%2F")
            }
            return
        }
        if (syncingGoogleAccounts) return
        syncingGoogleAccounts = true
        scope.launch(Dispatchers.IO) {
            val detected = fetchGoogleListAccountsViaCef()
            scope.launch {
                syncingGoogleAccounts = false
                if (detected.isNotEmpty()) {
                    applyDetectedGoogleAccounts(detected)
                } else {
                    refreshAccountStatuses()
                    if (openBrowserIfEmpty) {
                        openInAppBrowser("https://accounts.google.com/AccountChooser?continue=https%3A%2F%2Fmyaccount.google.com%2F")
                    }
                }
            }
        }
    }

    fun signInService(service: BrowserServiceAccount) {
        if (service == BrowserServiceAccount.YOUTUBE) {
            val defaultAcct = googleAccounts.firstOrNull {
                it.signedIn && it.email.equals(appGoogleBindings[service.id] ?: defaultGoogleEmail, ignoreCase = true)
            }
            if (defaultAcct != null) {
                useGoogleAccountForApp(service, defaultAcct, forceSwitch = false)
                return
            }
        }
        openInAppBrowser(service.loginUrl)
    }

    fun signOutService(service: BrowserServiceAccount) {
        if (service == BrowserServiceAccount.YOUTUBE) {
            signOutGoogleAccounts()
            return
        }
        if (service == BrowserServiceAccount.LEETCODE) {
            (app as? AlgoForgeApplication)?.leetCode?.disconnect()
        }
        clearServiceCookiesOnly(service, reloadTabs = true)
        appGoogleBindings = appGoogleBindings - service.id
        saveGoogleAccountsStore()
        DesktopToastHost.show("Signed out of ${service.title}.")
    }

    private fun clearServiceCookiesOnly(service: BrowserServiceAccount, reloadTabs: Boolean) {
        if (engineReady) {
            runCatching {
                val manager = CefCookieManager.getGlobalManager()
                service.cookieDomains.forEach { domain -> manager?.deleteCookies(domain, "") }
                manager?.flushStore(null)
                val matchingTabs = tabs.filter { t ->
                    !t.isHome && service.cookieDomains.any { d ->
                        t.url.contains(d.removePrefix("https://").removePrefix("www."), ignoreCase = true)
                    }
                }
                if (service == BrowserServiceAccount.CHATGPT) {
                    matchingTabs.forEach { t ->
                        t.browser?.executeJavaScript(
                            "try { localStorage.clear(); sessionStorage.clear(); } catch(e) {}",
                            t.url,
                            0,
                        )
                    }
                }
                if (reloadTabs) matchingTabs.forEach { it.browser?.reload() }
            }
            if (reloadTabs) refreshAccountStatuses()
        }
        signedInServices = signedInServices - service.id
        if (service == BrowserServiceAccount.LEETCODE) hasLeetCodeSession = false
    }

    fun signOutGoogleAccounts() {
        hasGoogleSession = false
        googleAccounts = googleAccounts.map { it.copy(signedIn = false) }
        appGoogleBindings = appGoogleBindings - BrowserServiceAccount.YOUTUBE.id
        saveGoogleAccountsStore()
        if (engineReady) {
            runCatching {
                val manager = CefCookieManager.getGlobalManager()
                (GOOGLE_COOKIE_DOMAINS + BrowserServiceAccount.YOUTUBE.cookieDomains).forEach { domain ->
                    manager?.deleteCookies(domain, "")
                }
                manager?.flushStore(null)
                tabs.filter { t ->
                    !t.isHome && (t.url.contains("google.com", true) || t.url.contains("youtube.com", true))
                }.forEach { it.browser?.reload() }
            }
            refreshAccountStatuses()
        }
        signedInServices = signedInServices - BrowserServiceAccount.YOUTUBE.id
        DesktopToastHost.show("Signed out of Google sessions in browser.")
    }

    fun refreshAccountStatuses() {
        if (!engineReady) return
        scope.launch(Dispatchers.IO) {
            val (detected, googleCookieActive) = readSignedInServiceIds()
            scope.launch {
                signedInServices = detected
                hasLeetCodeSession = BrowserServiceAccount.LEETCODE.id in detected
                hasGoogleSession = googleCookieActive
                if (!googleCookieActive && googleAccounts.any { it.signedIn }) {
                    googleAccounts = googleAccounts.map { it.copy(signedIn = false) }
                    saveGoogleAccountsStore()
                }
            }
        }
    }

    private fun readSignedInServiceIds(): Pair<Set<String>, Boolean> {
        val manager = runCatching { CefCookieManager.getGlobalManager() }.getOrNull() ?: return emptySet<String>() to false
        val future = CompletableFuture<Pair<Set<String>, Boolean>>()
        val found = mutableSetOf<String>()
        var googleActive = false
        val started = manager.visitAllCookies(object : CefCookieVisitor {
            override fun visit(cookie: CefCookie, count: Int, total: Int, delete: BoolRef): Boolean {
                val domain = cookie.domain.orEmpty().lowercase()
                val name = cookie.name.orEmpty()
                if (name in GOOGLE_SESSION_COOKIES && (domain == "google.com" || domain.endsWith(".google.com"))) {
                    googleActive = true
                    found += BrowserServiceAccount.YOUTUBE.id
                }
                BrowserServiceAccount.entries.forEach { svc ->
                    if (name in svc.sessionCookieNames && svc.cookieDomains.any { d ->
                            val host = d.removePrefix("https://").removePrefix("www.")
                            domain == host || domain.endsWith(".$host")
                        }
                    ) {
                        found += svc.id
                    }
                }
                if (count + 1 >= total) future.complete(found.toSet() to googleActive)
                return true
            }
        })
        if (!started) return emptySet<String>() to false
        return runCatching { future.get(700, TimeUnit.MILLISECONDS) }.getOrElse { found.toSet() to googleActive }
    }

    private suspend fun fetchGoogleListAccountsViaCef(): List<GoogleAccountProfile> {
        val deferred = CompletableDeferred<String?>()
        SwingUtilities.invokeLater {
            try {
                val req = CefRequest.create()
                req.url = "https://accounts.google.com/ListAccounts?gpsia=1&source=ChromiumBrowser&json=standard"
                req.method = "POST"
                req.flags = CefRequest.CefUrlRequestFlags.UR_FLAG_ALLOW_CACHED_CREDENTIALS
                req.setHeaderByName("Origin", "https://accounts.google.com", true)
                req.setHeaderByName("Content-Type", "application/x-www-form-urlencoded", true)

                val body = ByteArrayOutputStream()
                var urlReq: CefURLRequest? = null
                val client = object : CefNativeAdapter(), CefURLRequestClient {
                    override fun onRequestComplete(request: CefURLRequest?) {
                        val text = runCatching { body.toString(StandardCharsets.UTF_8.name()) }.getOrNull()
                        deferred.complete(text)
                        urlReq = null
                    }

                    override fun onUploadProgress(request: CefURLRequest?, current: Int, total: Int) = Unit
                    override fun onDownloadProgress(request: CefURLRequest?, current: Int, total: Int) = Unit
                    override fun onDownloadData(request: CefURLRequest?, data: ByteArray?, dataLength: Int) {
                        if (data != null && dataLength > 0) body.write(data, 0, dataLength)
                    }

                    override fun getAuthCredentials(
                        isProxy: Boolean,
                        host: String?,
                        port: Int,
                        realm: String?,
                        scheme: String?,
                        callback: CefAuthCallback?,
                    ): Boolean = false
                }
                urlReq = CefURLRequest.create(req, client)
                if (urlReq == null) deferred.complete(null)
            } catch (_: Throwable) {
                deferred.complete(null)
            }
        }
        val raw = withTimeoutOrNull(3500) { deferred.await() } ?: return emptyList()
        return parseGoogleListAccountsResponse(raw)
    }

    private fun attachOrCreateBrowser(tab: BrowserTabState) {
        if (!engineReady) {
            ensureEngineInitialized()
            return
        }
        val existing = tab.browser
        if (existing != null) {
            val url = tab.pendingLoadUrl
            if (!url.isNullOrBlank()) {
                tab.pendingLoadUrl = null
                existing.loadURL(url)
            }
            return
        }
        val client = cefClient ?: return
        val startUrl = tab.pendingLoadUrl ?: tab.url.ifBlank { "https://www.google.com/" }
        tab.pendingLoadUrl = null
        val browser = client.createBrowser(startUrl, false, false)
        val panel = JPanel(BorderLayout()).apply { add(browser.uiComponent, BorderLayout.CENTER) }
        tab.browser = browser
        tab.panel = panel
    }

    fun ensureEngineInitialized() {
        if (engineReady) {
            tabs.filter { !it.isHome && it.browser == null }.forEach(::attachOrCreateBrowser)
            return
        }
        if (initializing) return
        initializing = true
        initError = null
        initStatus = "Starting Chromium…"
        scope.launch(Dispatchers.IO) {
            try {
                val builder = CefAppBuilder()
                val installDir = File(app.dataDir, "jcef-runtime").apply { mkdirs() }
                val rootCache = File(app.dataDir, "jcef-cache").apply { mkdirs() }
                val profileCache = File(rootCache, "profile").apply { mkdirs() }
                builder.setInstallDir(installDir)
                builder.cefSettings.windowless_rendering_enabled = false
                builder.cefSettings.root_cache_path = rootCache.absolutePath
                builder.cefSettings.cache_path = profileCache.absolutePath
                builder.cefSettings.persist_session_cookies = true
                builder.addJcefArgs("--no-sandbox")
                if (System.getProperty("os.name").lowercase().contains("linux")) {
                    // Keep Chromium cookie encryption self-contained across restarts without keyring lockouts.
                    builder.addJcefArgs("--password-store=basic")
                }
                builder.setAppHandler(object : MavenCefAppHandlerAdapter() {
                    override fun stateHasChanged(state: CefApp.CefAppState?) = Unit
                })
                builder.setProgressHandler { state, percent ->
                    val label = when (state) {
                        EnumProgress.LOCATING -> "Locating Chromium…"
                        EnumProgress.DOWNLOADING -> "Downloading Chromium…"
                        EnumProgress.EXTRACTING -> "Unpacking Chromium…"
                        EnumProgress.INSTALL -> "Installing Chromium…"
                        EnumProgress.INITIALIZING -> "Starting Chromium…"
                        EnumProgress.INITIALIZED -> "Ready"
                        else -> "Preparing browser…"
                    }
                    val pctText = if (percent in 0f..100f) " ${percent.toInt()}%" else ""
                    scope.launch { initStatus = "$label$pctText" }
                }
                val builtApp = builder.build()
                val client = builtApp.createClient()

                val routerConfig = CefMessageRouter.CefMessageRouterConfig("algoforgeQuery", "algoforgeCancel")
                val router = CefMessageRouter.create(
                    routerConfig,
                    object : CefMessageRouterHandlerAdapter() {
                        override fun onQuery(
                            browser: CefBrowser?,
                            frame: CefFrame?,
                            queryId: Long,
                            request: String?,
                            persistent: Boolean,
                            callback: CefQueryCallback?,
                        ): Boolean {
                            val frameUrl = frame?.url.orEmpty()
                            if (!isTrustedGoogleAccountOrigin(frameUrl)) {
                                callback?.failure(403, "Untrusted origin")
                                return true
                            }
                            val extracted = parseExtractedGoogleAccountsJson(request.orEmpty())
                            if (extracted.isNotEmpty()) {
                                scope.launch { applyDetectedGoogleAccounts(extracted) }
                            }
                            callback?.success("ok")
                            return true
                        }
                    },
                )
                client.addMessageRouter(router)

                client.addRequestHandler(object : CefRequestHandlerAdapter() {
                    override fun onBeforeBrowse(
                        browser: CefBrowser?,
                        frame: CefFrame?,
                        request: CefRequest?,
                        userGesture: Boolean,
                        isRedirect: Boolean,
                    ): Boolean {
                        val url = request?.url.orEmpty()
                        if (frame != null && !frame.isMain) return false
                        return !isValidWebNavigationUrl(url)
                    }
                })

                client.addLifeSpanHandler(object : CefLifeSpanHandlerAdapter() {
                    override fun onBeforePopup(
                        browser: CefBrowser?,
                        frame: CefFrame?,
                        targetUrl: String?,
                        targetFrameName: String?,
                    ): Boolean {
                        val url = targetUrl.orEmpty()
                        if (url.isBlank() || isOAuthPopupUrl(url)) {
                            return false
                        }
                        if (isValidWebNavigationUrl(url)) {
                            scope.launch { newTab(url) }
                            return true
                        }
                        return true
                    }
                })

                client.addDisplayHandler(object : CefDisplayHandlerAdapter() {
                    override fun onAddressChange(browser: CefBrowser?, frame: CefFrame?, url: String?) {
                        if (frame == null || !frame.isMain || url.isNullOrBlank()) return
                        scope.launch {
                            tabs.firstOrNull { it.browser === browser }?.let { tab ->
                                tab.url = url
                            }
                        }
                    }

                    override fun onTitleChange(browser: CefBrowser?, title: String?) {
                        if (title.isNullOrBlank()) return
                        scope.launch {
                            tabs.firstOrNull { it.browser === browser }?.let { tab ->
                                tab.title = title.trim()
                            }
                        }
                    }
                })

                client.addLoadHandler(object : CefLoadHandlerAdapter() {
                    override fun onLoadingStateChange(
                        browser: CefBrowser?,
                        isLoading: Boolean,
                        canGoBack: Boolean,
                        canGoForward: Boolean,
                    ) {
                        scope.launch {
                            tabs.firstOrNull { it.browser === browser }?.let { tab ->
                                tab.isLoading = isLoading
                                tab.canGoBack = canGoBack
                                tab.canGoForward = canGoForward
                            }
                        }
                    }

                    override fun onLoadEnd(browser: CefBrowser?, frame: CefFrame?, httpStatusCode: Int) {
                        if (frame == null || !frame.isMain) return
                        runCatching { CefCookieManager.getGlobalManager()?.flushStore(null) }
                        refreshAccountStatuses()
                        val url = browser?.url.orEmpty()
                        if (isTrustedGoogleAccountOrigin(url) && browser != null) {
                            extractGoogleAccountsFromPage(browser, url)
                            scope.launch(Dispatchers.IO) {
                                val listAccts = fetchGoogleListAccountsViaCef()
                                if (listAccts.isNotEmpty()) {
                                    scope.launch { applyDetectedGoogleAccounts(listAccts) }
                                }
                            }
                        }
                        if (url.contains("leetcode.com", ignoreCase = true)) {
                            scope.launch {
                                val cookies = readLeetCodeCookies()
                                val loggedIn = !cookies.isNullOrBlank() && cookies.contains("LEETCODE_SESSION=")
                                hasLeetCodeSession = loggedIn
                                if (loggedIn) {
                                    val account = (app as? AlgoForgeApplication)?.leetCode
                                    val shouldAutoSync = !autoSyncedThisSession &&
                                        (account?.profile == null || account.needsLogin || !url.contains("/accounts/login"))
                                    if (shouldAutoSync && account != null && !account.loading) {
                                        autoSyncedThisSession = true
                                        onLeetCodeLoginDetected?.invoke()
                                        if (account.needsLogin || account.profile == null) {
                                            account.sync(force = true, signingIn = true)
                                        }
                                    }
                                }
                            }
                        } else if (url.startsWith("https://chatgpt.com") && browser != null) {
                            val prompt = pendingChatPrompt
                            if (!prompt.isNullOrBlank()) {
                                pendingChatPrompt = null
                                scope.launch { injectChatGptPrompt(browser, prompt) }
                            }
                        }
                    }
                })

                scope.launch {
                    cefApp = builtApp
                    cefClient = client
                    messageRouter = router
                    engineReady = true
                    initializing = false
                    tabs.filter { !it.isHome && it.browser == null }.forEach(::attachOrCreateBrowser)
                    refreshAccountStatuses()
                    syncGoogleAccounts(openBrowserIfEmpty = false)
                }
            } catch (t: Throwable) {
                scope.launch {
                    initializing = false
                    initError = t.message ?: t::class.simpleName ?: "Could not start embedded browser"
                }
            }
        }
    }

    private fun extractGoogleAccountsFromPage(browser: CefBrowser, url: String) {
        val script = """
            (function() {
              if (!window.algoforgeQuery) return;
              const host = (location.hostname || '').toLowerCase();
              const out = [];
              const seen = new Set();
              const emailRe = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;
              function pushAccount(email, name, avatar) {
                if (!email) return;
                const clean = String(email).trim();
                if (!emailRe.test(clean)) return;
                const k = clean.toLowerCase();
                if (seen.has(k)) return;
                seen.add(k);
                out.push({
                  email: clean,
                  displayName: (name || '').trim() || clean.split('@')[0],
                  avatarUrl: avatar || '',
                  signedIn: true
                });
              }

              if (host === 'accounts.google.com') {
                fetch('https://accounts.google.com/ListAccounts?json=standard&source=ogb&md=1&cc=1&mn=1&mo=1', {
                  method: 'POST',
                  credentials: 'include'
                }).then(r => r.text()).then(raw => {
                  if (raw && raw.includes('@')) {
                    window.algoforgeQuery({ request: JSON.stringify({ type: 'listAccounts', raw }) });
                  }
                }).catch(() => {});

                const path = (location.pathname || '').toLowerCase();
                if (path.includes('accountchooser') || path.includes('signoutoptions')) {
                  document.querySelectorAll('[data-identifier], [data-email]').forEach(el => {
                    const email = el.getAttribute('data-identifier') || el.getAttribute('data-email');
                    const txt = (el.innerText || '').trim();
                    const signedOut = txt.toLowerCase().includes('signed out');
                    if (email && !signedOut) {
                      const img = el.querySelector('img');
                      const nameEl = el.querySelector('[data-name], .wLBAL, .yAlK0b');
                      const lines = txt.split('\n').map(s => s.trim()).filter(Boolean);
                      const guessName = (nameEl && nameEl.textContent) || lines.find(l => !l.includes('@')) || '';
                      pushAccount(email, guessName, img ? img.src : '');
                    }
                  });
                }
              }

              if (host === 'myaccount.google.com' || host === 'www.google.com' || host === 'www.youtube.com') {
                document.querySelectorAll('a[aria-label*="Google Account"], button[aria-label*="Google Account"]').forEach(el => {
                  const aria = el.getAttribute('aria-label') || '';
                  const m = aria.match(/Google Account:\s*([^\n(]+?)\s*\(([^)\s]+@[^)\s]+)\)/i)
                    || aria.match(/([A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,})/);
                  if (m && m.length >= 3) pushAccount(m[2], m[1], '');
                  else if (m && m.length >= 2) pushAccount(m[1], '', '');
                });
                if (host === 'myaccount.google.com') {
                  document.querySelectorAll('[data-email]').forEach(el => {
                    pushAccount(el.getAttribute('data-email'), '', '');
                  });
                }
              }

              if (out.length > 0) {
                window.algoforgeQuery({ request: JSON.stringify({ type: 'dom', accounts: out }) });
              }
            })();
        """.trimIndent()
        browser.executeJavaScript(script, url, 0)
    }

    private fun injectChatGptPrompt(browser: CefBrowser, prompt: String) {
        val quoted = JSONObject.quote(prompt)
        val script = """
            (function() {
              const text = $quoted;
              let attempts = 0;
              function tryFill() {
                const el = document.querySelector('#prompt-textarea')
                  || document.querySelector('textarea[data-id="root"]')
                  || document.querySelector('div[contenteditable="true"]');
                if (!el) {
                  if (attempts++ < 15) setTimeout(tryFill, 350);
                  return;
                }
                el.focus();
                if (el.tagName === 'TEXTAREA') {
                  const setter = Object.getOwnPropertyDescriptor(window.HTMLTextAreaElement.prototype, 'value')?.set;
                  if (setter) setter.call(el, text); else el.value = text;
                  el.dispatchEvent(new Event('input', { bubbles: true }));
                } else {
                  try {
                    document.execCommand('selectAll', false, null);
                    document.execCommand('insertText', false, text);
                  } catch (e) {
                    el.innerText = text;
                    el.dispatchEvent(new InputEvent('input', { bubbles: true, inputType: 'insertText', data: text }));
                  }
                }
              }
              tryFill();
            })();
        """.trimIndent()
        browser.executeJavaScript(script, browser.url ?: "https://chatgpt.com/", 0)
    }

    suspend fun readLeetCodeCookies(): String? {
        if (!engineReady) return null
        val manager = runCatching { CefCookieManager.getGlobalManager() }.getOrNull() ?: return null
        val flushed = CompletableDeferred<Unit>()
        if (!manager.flushStore { flushed.complete(Unit) }) {
            flushed.complete(Unit)
        }
        withTimeoutOrNull(800) { flushed.await() }

        val future = CompletableFuture<List<Pair<String, String>>>()
        val pairs = mutableListOf<Pair<String, String>>()
        val started = manager.visitUrlCookies(
            "https://leetcode.com/graphql/",
            true,
            object : CefCookieVisitor {
                override fun visit(cookie: CefCookie, count: Int, total: Int, delete: BoolRef): Boolean {
                    pairs += cookie.name to cookie.value
                    if (count + 1 >= total) future.complete(pairs.toList())
                    return true
                }
            },
        )
        if (!started) return null
        val collected = runCatching { future.get(600, TimeUnit.MILLISECONDS) }.getOrElse { pairs.toList() }
        if (collected.isEmpty()) return null
        val deduplicated = linkedMapOf<String, String>()
        collected.forEach { (k, v) -> deduplicated[k] = v }
        if ("LEETCODE_SESSION" !in deduplicated && "csrftoken" !in deduplicated) return null
        return deduplicated.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    fun clearLeetCodeCookies() {
        hasLeetCodeSession = false
        autoSyncedThisSession = false
        signedInServices = signedInServices - BrowserServiceAccount.LEETCODE.id
        appGoogleBindings = appGoogleBindings - BrowserServiceAccount.LEETCODE.id
        saveGoogleAccountsStore()
        if (!engineReady) return
        runCatching {
            val manager = CefCookieManager.getGlobalManager()
            manager?.deleteCookies("https://leetcode.com", "")
            manager?.deleteCookies("https://www.leetcode.com", "")
            manager?.flushStore(null)
            tabs.filter { !it.isHome && it.url.contains("leetcode.com", true) }
                .forEach { it.browser?.reload() }
        }
    }

    fun clearAllBrowserData() {
        hasLeetCodeSession = false
        hasGoogleSession = false
        autoSyncedThisSession = false
        signedInServices = emptySet()
        googleAccounts = emptyList()
        defaultGoogleEmail = null
        appGoogleBindings = emptyMap()
        saveGoogleAccountsStore()
        if (engineReady) {
            runCatching {
                val manager = CefCookieManager.getGlobalManager()
                manager?.deleteCookies("", "")
                manager?.flushStore(null)
                tabs.filter { !it.isHome }.forEach { tab ->
                    tab.browser?.executeJavaScript("try { localStorage.clear(); sessionStorage.clear(); } catch(e) {}", tab.url, 0)
                    tab.browser?.reload()
                }
            }
            DesktopToastHost.show("Signed out of all Google and app sessions.")
        } else {
            runCatching {
                File(app.dataDir, "jcef-cache/profile/Cookies").delete()
            }
            DesktopToastHost.show("Saved browser sessions cleared.")
        }
    }

    fun shutdown() {
        runCatching {
            CefCookieManager.getGlobalManager()?.flushStore(null)
            tabs.forEach { it.browser?.close(true) }
            messageRouter?.let { cefClient?.removeMessageRouter(it); it.dispose() }
            cefClient?.dispose()
            cefApp?.dispose()
        }
        tabs.forEach {
            it.browser = null
            it.panel = null
        }
        messageRouter = null
        cefApp = null
        cefClient = null
        engineReady = false
    }

    private fun hostLabel(url: String): String =
        runCatching { URI(url).host?.removePrefix("www.") }.getOrNull() ?: "Web"
}

@Composable
internal fun SplitBrowserPane(
    controller: DesktopBrowserController,
    account: LeetCodeAccount,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val currentTab = controller.activeTab
    var addressInput by remember(currentTab.id, currentTab.url, currentTab.isHome) {
        mutableStateOf(if (currentTab.isHome) "" else currentTab.url)
    }
    val signedInGoogleCount = controller.googleAccounts.count { it.signedIn }

    Column(modifier.fillMaxHeight().background(Cream)) {
        Column(Modifier.fillMaxWidth().background(Palette.navBg)) {
            // Row 1: Browser tabs + New Tab (+) + Google Accounts + Close
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    controller.tabs.forEach { tab ->
                        val active = !controller.showAccountCenter && controller.activeTabId == tab.id
                        val bg = when {
                            !active -> Paper.copy(alpha = 0.65f)
                            AppStyle == ForgeStyle.CLASSIC -> SelectionFill
                            AppStyle == ForgeStyle.STUDIO -> Palette.surfaceHigh
                            else -> Palette.navIndicator
                        }
                        val fg = when {
                            !active -> Muted
                            AppStyle == ForgeStyle.CLASSIC -> AccentInk
                            AppStyle == ForgeStyle.STUDIO -> Ink
                            else -> Palette.navActiveInk
                        }
                        Row(
                            Modifier
                                .widthIn(min = 90.dp, max = 168.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(bg)
                                .border(1.dp, if (active) Outline else Outline.copy(alpha = 0.25f), RoundedCornerShape(7.dp))
                                .clickable { controller.selectTab(tab.id) }
                                .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                if (tab.isHome) "Home" else tab.title,
                                color = fg,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                Icons.Outlined.Close,
                                "Close tab",
                                Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).clickable { controller.closeTab(tab.id) },
                                tint = fg.copy(alpha = 0.75f),
                            )
                        }
                    }
                    IconButton({ controller.newTab() }, Modifier.size(26.dp)) {
                        Icon(Icons.Outlined.Add, "New tab", Modifier.size(16.dp), tint = Ink)
                    }
                }

                if (!currentTab.isHome && currentTab.url.contains("leetcode.com", true) && !controller.showAccountCenter) {
                    val syncLabel = if (account.loading) "Syncing…" else if (controller.hasLeetCodeSession) "Sync ✓" else "Sync"
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(Mint)
                            .border(1.dp, Outline.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
                            .clickable(enabled = !account.loading) {
                                scope.launch {
                                    val synced = account.sync(force = true, signingIn = true)
                                    if (synced) DesktopToastHost.show("LeetCode synced")
                                    else account.error?.let { DesktopToastHost.show(it) }
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(syncLabel, color = if (AppStyle == ForgeStyle.PIXEL) Palette.secondaryInk else Ink, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                    }
                }

                val acctActive = controller.showAccountCenter
                Box(
                    Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (acctActive) SelectionFill else Paper)
                        .border(1.dp, Outline.copy(alpha = 0.4f), RoundedCornerShape(7.dp))
                        .clickable {
                            if (acctActive) controller.closeAccountCenter()
                            else controller.openAccountCenter()
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.ManageAccounts, "Account Center", Modifier.size(14.dp), tint = if (acctActive) AccentInk else Ink)
                        Text(
                            if (signedInGoogleCount > 0) "Google ($signedInGoogleCount)" else "Accounts",
                            color = if (acctActive) AccentInk else Ink,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                        )
                    }
                }
                IconButton({ controller.close() }, Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.Close, "Close split browser", Modifier.size(16.dp), tint = Ink)
                }
            }

            // Row 2: Back / Forward / Reload / Home + Address Bar + Quick Sites (LeetCode / ChatGPT / YouTube)
            Row(
                Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                IconButton({ controller.goBack() }, Modifier.size(28.dp), enabled = (controller.canGoBack || (currentTab.isHome && currentTab.browser != null)) && !controller.showAccountCenter) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", Modifier.size(15.dp), tint = if ((controller.canGoBack || (currentTab.isHome && currentTab.browser != null)) && !controller.showAccountCenter) Ink else Muted.copy(alpha = 0.4f))
                }
                IconButton({ controller.goForward() }, Modifier.size(28.dp), enabled = controller.canGoForward && !controller.showAccountCenter) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, "Forward", Modifier.size(15.dp), tint = if (controller.canGoForward && !controller.showAccountCenter) Ink else Muted.copy(alpha = 0.4f))
                }
                IconButton({ controller.reload() }, Modifier.size(28.dp), enabled = !currentTab.isHome && controller.engineReady && !controller.showAccountCenter) {
                    Icon(Icons.Outlined.Refresh, "Reload", Modifier.size(15.dp), tint = if (!currentTab.isHome && !controller.showAccountCenter) Ink else Muted.copy(alpha = 0.4f))
                }
                IconButton({ controller.openHome() }, Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.Home, "Browser homepage", Modifier.size(15.dp), tint = if (currentTab.isHome && !controller.showAccountCenter) Ink else Muted)
                }
                Box(
                    Modifier.weight(1f)
                        .height(28.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Paper)
                        .border(1.dp, Outline.copy(alpha = 0.35f), RoundedCornerShape(7.dp))
                        .padding(horizontal = 9.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (addressInput.isEmpty()) {
                        Text("Search web or enter URL…", color = Muted.copy(alpha = 0.7f), fontSize = 12.sp)
                    }
                    BasicTextField(
                        value = addressInput,
                        onValueChange = { addressInput = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Ink, fontSize = 12.sp),
                        cursorBrush = SolidColor(Ink),
                        modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown && (ev.key == Key.Enter || ev.key == Key.NumPadEnter)) {
                                controller.navigateAddress(addressInput)
                                true
                            } else false
                        },
                    )
                }
                listOf(
                    "LeetCode" to "https://leetcode.com/problemset/",
                    "ChatGPT" to "https://chatgpt.com/",
                    "YouTube" to "https://www.youtube.com/",
                ).forEach { (label, url) ->
                    val onSite = !currentTab.isHome && currentTab.url.contains(
                        when (label) {
                            "LeetCode" -> "leetcode.com"
                            "ChatGPT" -> "chatgpt.com"
                            else -> "youtube.com"
                        },
                        ignoreCase = true,
                    )
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (onSite) SelectionFill else Paper)
                            .border(1.dp, Outline.copy(alpha = if (onSite) 0.7f else 0.3f), RoundedCornerShape(6.dp))
                            .clickable {
                                if (label == "YouTube") controller.openYouTube(url)
                                else controller.openInCurrentTab(url, label)
                            }
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                    ) {
                        Text(label, color = if (onSite) AccentInk else Ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                IconButton({ controller.openCurrentExternally() }, Modifier.size(26.dp), enabled = !currentTab.isHome) {
                    Icon(Icons.Outlined.OpenInBrowser, "Open in system browser", Modifier.size(14.dp), tint = if (!currentTab.isHome) Ink else Muted.copy(alpha = 0.4f))
                }
            }

            if (controller.isLoading && !controller.showAccountCenter) {
                LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = SelectionFill, trackColor = Palette.track)
            } else {
                HorizontalDivider(color = Outline.copy(alpha = if (AppStyle == ForgeStyle.CLASSIC) 0.25f else 1f))
            }
        }

        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            when {
                controller.showAccountCenter -> {
                    BrowserAccountCenterPane(controller, account) { controller.closeAccountCenter() }
                }
                currentTab.isHome -> {
                    BrowserHomepagePane(controller, account)
                }
                controller.initError != null -> {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Title("Browser unavailable", 18)
                        Meta(controller.initError.orEmpty())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ForgeButton("Retry", { controller.ensureEngineInitialized() })
                            ForgeButton("Open externally", { controller.openCurrentExternally() }, Paper)
                        }
                    }
                }
                !controller.engineReady || currentTab.panel == null -> {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Ink)
                        Meta(controller.initStatus)
                    }
                }
                else -> {
                    key(currentTab.id) {
                        val panel = currentTab.panel!!
                        SwingPanel(
                            background = Color.White,
                            modifier = Modifier.fillMaxSize(),
                            factory = {
                                SwingUtilities.invokeLater { panel.revalidate(); panel.repaint() }
                                panel
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun BrowserHomepagePane(controller: DesktopBrowserController, account: LeetCodeAccount) {
    var search by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label("IN-APP BROWSER")
                Title("Browser Home", 20)
            }
            ForgeButton("Account Center", { controller.openAccountCenter() }, Yellow)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Paper)
                    .border(1.dp, Outline.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (search.isEmpty()) Text("Search Google or enter any URL…", color = Muted, fontSize = 13.sp)
                BasicTextField(
                    value = search,
                    onValueChange = { search = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Ink, fontSize = 13.5.sp),
                    cursorBrush = SolidColor(Ink),
                    modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown && (ev.key == Key.Enter || ev.key == Key.NumPadEnter)) {
                            controller.navigateAddress(search)
                            true
                        } else false
                    },
                )
            }
            ForgeButton("Go", { controller.navigateAddress(search) }, Yellow)
        }

        Label("Bookmarks")
        desktopBrowserBookmarks.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { bm ->
                    ForgeCard(Paper, Modifier.weight(1f).clickable {
                        if (bm.title == "YouTube") controller.openYouTube(bm.url)
                        else controller.openInCurrentTab(bm.url, bm.title)
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(32.dp).plate(Mint, 8), contentAlignment = Alignment.Center) {
                                Icon(bm.icon, null, Modifier.size(17.dp), tint = Ink)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(bm.title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Meta(bm.subtitle)
                            }
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        ForgeCard(Paper) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Title("Google accounts for app sign-in", 16)
                    Meta("Add multiple Google accounts and pick any one when signing into apps.")
                }
                TextButton({ controller.openAccountCenter() }) { Text("Manage →", fontSize = 12.5.sp) }
            }
            Spacer(Modifier.height(8.dp))
            val activeGoogle = controller.googleAccounts.filter { it.signedIn }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (activeGoogle.isEmpty()) {
                    Box(Modifier.clickable { controller.addGoogleAccount() }) {
                        Chip("+ Add Google account", Yellow)
                    }
                } else {
                    activeGoogle.forEach { acct ->
                        val isDef = acct.email.equals(controller.defaultGoogleEmail, ignoreCase = true)
                        Box(Modifier.clickable { controller.openAccountCenter() }) {
                            Chip(
                                if (isDef) "${acct.email} (Default)" else acct.email,
                                if (isDef) Mint else Cream,
                            )
                        }
                    }
                    Box(Modifier.clickable { controller.addGoogleAccount() }) {
                        Chip("+ Add Google", Paper)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(BrowserServiceAccount.LEETCODE, BrowserServiceAccount.CHATGPT, BrowserServiceAccount.YOUTUBE).forEach { svc ->
                    val signedIn = svc.id in controller.signedInServices ||
                        (svc == BrowserServiceAccount.LEETCODE && account.profile != null && !account.needsLogin)
                    Chip("${svc.title}: ${if (signedIn) "Connected" else "Off"}", if (signedIn) Mint else Cream)
                }
            }
        }
    }
}

@Composable
internal fun BrowserAccountCenterPane(
    controller: DesktopBrowserController,
    account: LeetCodeAccount,
    onClose: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    var pickForApp by remember { mutableStateOf<BrowserServiceAccount?>(null) }

    LaunchedEffect(controller.engineReady) {
        if (controller.engineReady) {
            controller.refreshAccountStatuses()
            controller.syncGoogleAccounts(openBrowserIfEmpty = false)
        }
    }

    val signedInGoogle = controller.googleAccounts.filter { it.signedIn }

    pickForApp?.let { service ->
        DesktopModalDialog(
            onDismissRequest = { pickForApp = null },
            properties = DialogProperties(usePlatformDefaultWidth = true),
            title = "Sign in to ${service.title} with Google",
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Label("GOOGLE ACCOUNT PICKER")
                Title("Choose Google account for ${service.title}", 19)
                Meta("Your Google accounts remain signed in. Switching only replaces the ${service.title} session.")
                signedInGoogle.forEach { acct ->
                    val bound = controller.appGoogleBindings[service.id].equals(acct.email, ignoreCase = true)
                    ForgeCard(Paper, Modifier.clickable {
                        pickForApp = null
                        controller.useGoogleAccountForApp(service, acct, forceSwitch = true)
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GoogleAvatarBadge(acct)
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(acct.displayName, color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    if (bound) Chip("Current", Mint)
                                }
                                Meta(acct.email)
                            }
                            ForgeButton("Use", {
                                pickForApp = null
                                controller.useGoogleAccountForApp(service, acct, forceSwitch = true)
                            }, Yellow)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ForgeButton("+ Add another Google account", {
                        pickForApp = null
                        controller.addGoogleAccount()
                    }, Paper, Modifier.weight(1f), fullWidth = true)
                    ForgeButton("Cancel", { pickForApp = null }, Cream)
                }
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Label("BROWSER ACCOUNT CENTER")
                Title("Google Accounts", 20)
                Meta("Add multiple Google accounts here, then sign in to YouTube, ChatGPT, or LeetCode with any of them.")
            }
            ForgeButton("+ Add Google", { controller.addGoogleAccount() }, Yellow)
            if (onClose != null) ForgeButton("Back", onClose, Paper)
        }

        if (controller.hasGoogleSession && signedInGoogle.isEmpty()) {
            ForgeCard(Mint) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Title("Google session detected", 15)
                        Meta("Sync your signed-in Google accounts from Chromium so they appear below.")
                    }
                    ForgeButton(
                        if (controller.syncingGoogleAccounts) "Detecting…" else "Detect accounts",
                        { controller.syncGoogleAccounts(openBrowserIfEmpty = true) },
                        Yellow,
                    )
                }
            }
        }

        if (controller.googleAccounts.isEmpty()) {
            ForgeCard(Paper) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(36.dp).clip(CircleShape).background(Yellow).border(1.dp, Outline, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.PersonAdd, null, Modifier.size(18.dp), tint = DayColors.ink)
                        }
                        Column(Modifier.weight(1f)) {
                            Title("No Google accounts added yet", 16)
                            Meta("Add personal, study, or work Google accounts. Every app in this browser can use them to sign in.")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ForgeButton("+ Add Google account", { controller.addGoogleAccount() }, Yellow)
                        ForgeButton("Check Chromium session", { controller.syncGoogleAccounts(openBrowserIfEmpty = true) }, Paper)
                    }
                }
            }
        } else {
            controller.googleAccounts.forEach { acct ->
                val isDefault = acct.signedIn && acct.email.equals(controller.defaultGoogleEmail, ignoreCase = true)
                ForgeCard(if (acct.signedIn) Paper else Cream) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GoogleAvatarBadge(acct)
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(acct.displayName, color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (isDefault) Chip("Default", Mint)
                                if (!acct.signedIn) Chip("Needs sign-in", Coral)
                            }
                            Meta(acct.email + if (acct.signedIn) " · Google slot #${acct.authUserIndex + 1}" else "")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (acct.signedIn) {
                                if (!isDefault) {
                                    ForgeButton("Set default", { controller.setDefaultGoogleAccount(acct.email) }, Paper)
                                }
                                IconButton({ controller.openGoogleAccountSettings(acct) }, Modifier.size(30.dp)) {
                                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, "Manage Google account", Modifier.size(16.dp), tint = Ink)
                                }
                            } else {
                                ForgeButton("Sign in", { controller.signInSpecificGoogleAccount(acct) }, Yellow)
                            }
                            IconButton({ controller.removeGoogleAccount(acct.email) }, Modifier.size(30.dp)) {
                                Icon(Icons.Outlined.Close, "Remove account", Modifier.size(16.dp), tint = Muted)
                            }
                        }
                    }
                    if (acct.signedIn) {
                        HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Outline.copy(alpha = 0.25f))
                        Label("USE THIS GOOGLE ACCOUNT TO SIGN IN")
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                BrowserServiceAccount.YOUTUBE,
                                BrowserServiceAccount.CHATGPT,
                                BrowserServiceAccount.LEETCODE,
                            ).forEach { svc ->
                                val appSignedIn = svc.id in controller.signedInServices ||
                                    (svc == BrowserServiceAccount.LEETCODE && (controller.hasLeetCodeSession || (account.profile != null && !account.needsLogin)))
                                val bound = controller.appGoogleBindings[svc.id].equals(acct.email, ignoreCase = true)
                                val actionLabel = when {
                                    svc == BrowserServiceAccount.YOUTUBE -> if (bound) "Open YouTube" else "YouTube"
                                    appSignedIn && bound -> "Open ${svc.title}"
                                    appSignedIn -> "Switch ${svc.title}"
                                    else -> "Sign in ${svc.title}"
                                }
                                ForgeButton(
                                    label = actionLabel,
                                    onClick = { controller.useGoogleAccountForApp(svc, acct, forceSwitch = true) },
                                    color = if (bound && appSignedIn) Mint else Paper,
                                    modifier = Modifier.weight(1f),
                                    fullWidth = true,
                                )
                            }
                        }
                    }
                }
            }
        }

        Label("Connected Apps")
        val displayedServices = buildList {
            add(BrowserServiceAccount.LEETCODE)
            add(BrowserServiceAccount.CHATGPT)
            add(BrowserServiceAccount.YOUTUBE)
            if (BrowserServiceAccount.GITHUB.id in controller.signedInServices) add(BrowserServiceAccount.GITHUB)
        }
        displayedServices.forEach { svc ->
            val lcProfile = if (svc == BrowserServiceAccount.LEETCODE) account.profile else null
            val signedIn = svc.id in controller.signedInServices ||
                (svc == BrowserServiceAccount.LEETCODE && lcProfile != null && !account.needsLogin)
            val boundEmail = controller.appGoogleBindings[svc.id]
                ?: if (svc == BrowserServiceAccount.YOUTUBE) controller.defaultGoogleEmail else null
            ForgeCard(Paper) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Title(svc.title, 16)
                            Chip(if (signedIn) "Signed in" else "Not signed in", if (signedIn) Mint else Cream)
                        }
                        val subtitleText = when {
                            svc == BrowserServiceAccount.LEETCODE && lcProfile != null && !boundEmail.isNullOrBlank() ->
                                "@${lcProfile.username} · ${lcProfile.total} solved · $boundEmail"
                            svc == BrowserServiceAccount.LEETCODE && lcProfile != null ->
                                "@${lcProfile.username} · ${lcProfile.total} solved on LeetCode"
                            signedIn && !boundEmail.isNullOrBlank() ->
                                "Signed in via $boundEmail"
                            else -> svc.subtitle
                        }
                        Meta(subtitleText)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (svc == BrowserServiceAccount.LEETCODE && signedIn) {
                                ForgeButton(if (account.loading) "Syncing…" else "Sync", {
                                    scope.launch { account.sync(force = true, signingIn = true) }
                                }, Mint)
                            }
                            if (signedIn) {
                                ForgeButton("Open", {
                                    if (svc == BrowserServiceAccount.YOUTUBE) controller.openYouTube()
                                    else controller.openInAppBrowser(svc.launchUrl)
                                }, Paper)
                            }
                            if (signedInGoogle.isNotEmpty() && svc != BrowserServiceAccount.GITHUB) {
                                ForgeButton(
                                    if (signedIn) "Switch Google" else "Sign in with Google",
                                    {
                                        if (signedInGoogle.size == 1 && !signedIn) {
                                            controller.useGoogleAccountForApp(svc, signedInGoogle.first(), forceSwitch = true)
                                        } else {
                                            pickForApp = svc
                                        }
                                    },
                                    if (signedIn) Paper else Yellow,
                                )
                            } else {
                                ForgeButton(if (signedIn) "Switch" else "Sign in", {
                                    controller.signInService(svc)
                                }, if (signedIn) Paper else Yellow)
                            }
                            if (signedIn && svc != BrowserServiceAccount.YOUTUBE) {
                                ForgeButton("Sign out", { controller.signOutService(svc) }, Coral)
                            }
                        }
                    }
                }
        }

        ForgeCard(Cream) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column {
                    Title("Browser sessions", 15)
                    Meta("Google accounts & app logins stay signed in across restarts.")
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ForgeButton("Refresh", {
                        controller.syncGoogleAccounts(openBrowserIfEmpty = false)
                    }, Paper)
                    ForgeButton("Manage on Google", {
                        controller.openInAppBrowser("https://accounts.google.com/SignOutOptions")
                    }, Paper)
                    ForgeButton("Sign out Google", {
                        controller.signOutGoogleAccounts()
                    }, Paper)
                    ForgeButton("Sign out all", {
                        account.disconnect()
                        controller.clearAllBrowserData()
                    }, Coral)
                }
            }
        }
    }
}

@Composable
private fun GoogleAvatarBadge(acct: GoogleAccountProfile) {
    val avatarColors = listOf(DayColors.mint, DayColors.yellow, DayColors.lavender, DayColors.pink, DayColors.coral)
    val swatch = avatarColors[kotlin.math.abs(acct.email.lowercase().hashCode()) % avatarColors.size]
    val initial = acct.displayName.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString()
        ?: acct.email.firstOrNull()?.uppercaseChar()?.toString()
        ?: "G"
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(if (acct.signedIn) swatch else Cream).border(1.dp, Outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(initial, color = if (acct.signedIn) DayColors.ink else Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
internal fun SplitDragHandle(totalWidthPx: Float, controller: DesktopBrowserController) {
    Box(
        Modifier
            .width(6.dp)
            .fillMaxHeight()
            .background(Palette.navBg)
            .pointerHoverIcon(PointerIcon(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR)))
            .draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { delta -> controller.resizeBy(delta, totalWidthPx) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.width(1.dp).fillMaxHeight().background(Outline.copy(alpha = 0.35f)))
        Box(Modifier.width(2.dp).height(34.dp).clip(RoundedCornerShape(2.dp)).background(Muted.copy(alpha = 0.45f)))
    }
}
