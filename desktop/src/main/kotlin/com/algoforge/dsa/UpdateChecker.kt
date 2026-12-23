package com.algoforge.dsa

import android.content.Context
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal data class ReleaseInfo(
    val tag: String,
    val version: String,
    val name: String,
    val notes: String,
    val pageUrl: String,
    val apkUrl: String,
    val sizeBytes: Long,
)

internal fun compareSemVer(a: String, b: String): Int {
    val pa = a.trim().removePrefix("desktop-").removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val pb = b.trim().removePrefix("desktop-").removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val n = maxOf(pa.size, pb.size)
    for (i in 0 until n) {
        val diff = pa.getOrElse(i) { 0 } - pb.getOrElse(i) { 0 }
        if (diff != 0) return diff.coerceIn(-1, 1)
    }
    return 0
}

internal fun parseLatestDesktopReleaseJson(rawJson: String): ReleaseInfo? {
    val list = runCatching { JSONArray(rawJson) }.getOrNull() ?: return null
    var best: ReleaseInfo? = null
    for (i in 0 until list.length()) {
        val json = list.optJSONObject(i) ?: continue
        if (json.optBoolean("draft", false)) continue
        val tag = json.optString("tag_name").trim()
        val assets = json.optJSONArray("assets")
        var debUrl = ""
        var debSize = 0L
        var tarUrl = ""
        var tarSize = 0L
        if (assets != null) {
            for (j in 0 until assets.length()) {
                val a = assets.optJSONObject(j) ?: continue
                val assetName = a.optString("name")
                when {
                    assetName.endsWith(".deb") -> {
                        debUrl = a.optString("browser_download_url", debUrl)
                        debSize = a.optLong("size", 0L)
                    }
                    assetName.endsWith(".tar.gz") -> {
                        tarUrl = a.optString("browser_download_url", tarUrl)
                        tarSize = a.optLong("size", 0L)
                    }
                }
            }
        }
        val isDesktopTag = tag.startsWith("desktop-v") || debUrl.isNotEmpty() || tarUrl.isNotEmpty()
        if (!isDesktopTag) continue
        val version = tag.removePrefix("desktop-").removePrefix("v")
        val downloadUrl = debUrl.ifBlank { tarUrl }
        val size = if (debUrl.isNotEmpty()) debSize else tarSize
        val candidate = ReleaseInfo(
            tag = tag,
            version = version,
            name = json.optString("name", tag),
            notes = json.optString("body", ""),
            pageUrl = json.optString("html_url", "https://github.com/vekariyahetlearner/AlgoForge/releases"),
            apkUrl = downloadUrl,
            sizeBytes = size,
        )
        if (best == null || compareSemVer(candidate.version, best.version) > 0) {
            best = candidate
        }
    }
    return best
}

internal class UpdateChecker(context: Context) {
    private val prefs = context.getSharedPreferences("updates_v1", Context.MODE_PRIVATE)
    private val endpoint = "https://api.github.com/repos/vekariyahetlearner/AlgoForge/releases?per_page=15"

    var checking by mutableStateOf(false)
        private set
    private val cached = decode(prefs.getString("cached_desktop", null))
    var available by mutableStateOf<ReleaseInfo?>(cached?.takeIf {
        compareSemVer(it.version, BuildConfig.VERSION_NAME) > 0
    })
        private set

    private fun resultText() = available?.let { "Update available: v${it.version}" }
        ?: "You’re up to date (v${BuildConfig.VERSION_NAME})"

    var status by mutableStateOf(if (cached == null) "" else resultText())
        private set
    var lastChecked by mutableLongStateOf(prefs.getLong("lastChecked_desktop", 0L))
        private set

    fun shouldAutoCheck(now: Long = System.currentTimeMillis()) =
        now - lastChecked >= 24L * 60 * 60 * 1000

    suspend fun check(manual: Boolean = false) {
        if (checking) return
        if (!manual && !shouldAutoCheck()) return
        checking = true
        try {
            val result = withContext(Dispatchers.IO) { fetchLatest() }
            result.fold(
                onSuccess = { info ->
                    available = info?.takeIf { compareSemVer(it.version, BuildConfig.VERSION_NAME) > 0 }
                    status = resultText()
                    lastChecked = System.currentTimeMillis()
                    if (info != null) {
                        prefs.edit()
                            .putLong("lastChecked_desktop", lastChecked)
                            .putString("cached_desktop", encode(info))
                            .apply()
                    }
                },
                onFailure = { e ->
                    if (manual) status = "Couldn’t check right now (${e.message ?: "offline"})"
                },
            )
        } finally {
            checking = false
        }
    }

    private fun fetchLatest(): Result<ReleaseInfo?> = runCatching {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "AlgoForgeDesktop/${BuildConfig.VERSION_NAME}")
        }
        try {
            val code = conn.responseCode
            require(code in 200..299) { "HTTP $code" }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            parseLatestDesktopReleaseJson(body)
        } finally {
            conn.disconnect()
        }
    }

    private fun encode(r: ReleaseInfo) = JSONObject()
        .put("tag", r.tag).put("version", r.version).put("name", r.name)
        .put("notes", r.notes).put("pageUrl", r.pageUrl).put("apkUrl", r.apkUrl).put("sizeBytes", r.sizeBytes).toString()

    private fun decode(raw: String?): ReleaseInfo? = runCatching {
        val j = JSONObject(raw ?: return null)
        ReleaseInfo(
            j.getString("tag"), j.getString("version"), j.optString("name"), j.optString("notes"),
            j.getString("pageUrl"), j.getString("apkUrl"), j.optLong("sizeBytes"),
        )
    }.getOrNull()
}
