package com.algoforge.dsa

import android.content.Context
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    val sizeBytes: Long
)

internal fun compareSemVer(a: String, b: String): Int {
    val pa = a.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val pb = b.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val n = maxOf(pa.size, pb.size)
    for (i in 0 until n) {
        val diff = pa.getOrElse(i) { 0 } - pb.getOrElse(i) { 0 }
        if (diff != 0) return diff.coerceIn(-1, 1)
    }
    return 0
}

internal class UpdateChecker(context: Context) {
    private val prefs = context.getSharedPreferences("updates_v1", Context.MODE_PRIVATE)
    private val endpoint = "https://api.github.com/repos/vekariyahetlearner/AlgoForge/releases/latest"

    var checking by mutableStateOf(false)
        private set
    private val cached = decode(prefs.getString("cached", null))
    var available by mutableStateOf<ReleaseInfo?>(cached?.takeIf {
        compareSemVer(it.version, BuildConfig.VERSION_NAME) > 0
    })
        private set
    private fun resultText() = available?.let { "Update available: v${it.version}" }
        ?: "You’re up to date (v${BuildConfig.VERSION_NAME})"
    var status by mutableStateOf(if (cached == null) "" else resultText())
        private set
    var lastChecked by mutableLongStateOf(prefs.getLong("lastChecked", 0L))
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
                    available = info.takeIf { compareSemVer(it.version, BuildConfig.VERSION_NAME) > 0 }
                    status = resultText()
                    lastChecked = System.currentTimeMillis()
                    prefs.edit().putLong("lastChecked", lastChecked).putString("cached", encode(info)).apply()
                },
                onFailure = { e ->
                    if (manual) status = "Couldn’t check right now (${e.message ?: "offline"})"
                }
            )
        } finally {
            checking = false
        }
    }

    private fun fetchLatest(): Result<ReleaseInfo> = runCatching {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "AlgoForge/${BuildConfig.VERSION_NAME}")
        }
        try {
            val code = conn.responseCode
            require(code in 200..299) { "HTTP $code" }
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val tag = json.getString("tag_name")
            val version = tag.removePrefix("v")
            val pageUrl = json.optString("html_url", "https://github.com/vekariyahetlearner/AlgoForge/releases/latest")
            val assets = json.optJSONArray("assets")
            var apkUrl = ""
            var size = 0L
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.optString("name").endsWith(".apk")) {
                        apkUrl = a.optString("browser_download_url", apkUrl)
                        size = a.optLong("size", 0L)
                        break
                    }
                }
            }
            ReleaseInfo(tag, version, json.optString("name", tag), json.optString("body", ""), pageUrl, apkUrl, size)
        } finally {
            conn.disconnect()
        }
    }

    private fun encode(r: ReleaseInfo) = JSONObject()
        .put("tag", r.tag).put("version", r.version).put("name", r.name)
        .put("notes", r.notes).put("pageUrl", r.pageUrl).put("apkUrl", r.apkUrl).put("sizeBytes", r.sizeBytes).toString()

    private fun decode(raw: String?): ReleaseInfo? = runCatching {
        val j = JSONObject(raw ?: return null)
        ReleaseInfo(j.getString("tag"), j.getString("version"), j.optString("name"), j.optString("notes"),
            j.getString("pageUrl"), j.getString("apkUrl"), j.optLong("sizeBytes"))
    }.getOrNull()
}
