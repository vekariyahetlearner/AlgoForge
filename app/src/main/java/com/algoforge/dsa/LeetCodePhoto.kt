package com.algoforge.dsa

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import java.io.ByteArrayOutputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.*

internal fun photoUrl(raw: String): URL? = runCatching {
    URL(raw).takeIf { it.protocol == "https" && it.userInfo == null && it.port in listOf(-1,443) &&
        it.host.lowercase() in setOf("assets.leetcode.com","leetcode.com","s3-us-west-1.amazonaws.com") &&
        (it.host != "s3-us-west-1.amazonaws.com" || it.path.startsWith("/s3-lc-upload/")) }
}.getOrNull()

private fun downloadPhoto(url: URL): ByteArray {
    val connection = url.openConnection() as HttpsURLConnection
    return try {
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 5000
        connection.readTimeout = 8000
        require(connection.responseCode == 200)
        connection.inputStream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                require(output.size() + n <= 2_097_152)
                output.write(buffer,0,n)
            }
            output.toByteArray()
        }
    } finally { connection.disconnect() }
}

@Composable internal fun LeetCodePhoto(profile: LeetCodeProfile?, size: Int) {
    val raw = profile?.identity?.userAvatar.orEmpty()
    val file = androidx.compose.ui.platform.LocalContext.current.cacheDir.resolve("leetcode-photo")
    val photo = key(profile?.username,raw) {
        produceState<androidx.compose.ui.graphics.ImageBitmap?>(null,profile?.updated) {
            val url = photoUrl(raw) ?: return@produceState
            val header = (profile?.username + "\n" + raw + "\n").toByteArray()
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val cached = runCatching { file.readBytes() }.getOrNull()?.takeIf {
                        it.size > header.size && it.copyOf(header.size).contentEquals(header)
                    }
                    val bytes = cached?.copyOfRange(header.size,cached.size) ?: downloadPhoto(url)
                    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
                    require(options.outWidth > 0 && options.outHeight > 0)
                    while (maxOf(options.outWidth,options.outHeight)/options.inSampleSize.coerceAtLeast(1) > 512)
                        options.inSampleSize = options.inSampleSize.coerceAtLeast(1)*2
                    options.inJustDecodeBounds = false
                    val image = BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)!!.asImageBitmap()
                    currentCoroutineContext().ensureActive()
                    if (cached == null) runCatching { file.writeBytes(header + bytes) }
                    image
                }.getOrNull()
            }
        }.value
    }
    Box(Modifier.size(size.dp).plate(Paper,size/2+1).padding(3.dp).clip(CircleShape),
        contentAlignment=Alignment.Center) {
        if (photo != null) Image(photo,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
        else if (profile != null) Title(profile.username.take(1).uppercase(),size/2)
        else Icon(Icons.Outlined.Person,null,Modifier.size((size*0.55f).dp))
    }
}
