package android.net

import java.io.File
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class Uri private constructor(val raw: String) {
    private val parsed: URI? = runCatching { URI(raw) }.getOrNull()

    val scheme: String? get() = parsed?.scheme
    val host: String? get() = parsed?.host
    val path: String? get() = parsed?.path

    fun toFile(): File = when {
        scheme.equals("file", ignoreCase = true) -> File(parsed!!)
        else -> File(raw)
    }

    override fun toString(): String = raw
    override fun equals(other: Any?): Boolean = other is Uri && other.raw == raw
    override fun hashCode(): Int = raw.hashCode()

    companion object {
        fun parse(uriString: String): Uri = Uri(uriString)
        fun fromFile(file: File): Uri = Uri(file.toURI().toString())
        fun encode(s: String): String = URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20")
        fun decode(s: String): String = URLDecoder.decode(s, StandardCharsets.UTF_8)
    }
}
