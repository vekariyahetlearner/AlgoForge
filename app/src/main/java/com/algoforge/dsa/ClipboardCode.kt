package com.algoforge.dsa

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import java.security.MessageDigest
import kotlinx.coroutines.*
import org.json.JSONObject

internal class ClipboardCode(context: Context) {
    private val copies = context.assets.open("clipboard.json").bufferedReader().use { JSONObject(it.readText()) }

    fun lookup(language: String, text: String): String {
        if (language.isBlank() || language == "Plaintext") return text
        val digest = MessageDigest.getInstance("SHA-256").digest("$language\n$text".toByteArray())
        val key = java.math.BigInteger(1,digest).toString(16).padStart(64,'0')
        return copies.optString(key,text)
    }
}

private var index: ClipboardCode? = null
@Synchronized private fun clipboardIndex(context: Context) =
    index ?: ClipboardCode(context).also { index = it }

@Composable internal fun copyAction(language: String, text: String, label: String, done: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return {
        scope.launch {
            val clean = withContext(Dispatchers.IO) { clipboardIndex(context).lookup(language,text) }
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label,clean))
            done()
        }
    }
}
