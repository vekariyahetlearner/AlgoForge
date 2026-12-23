package android.content

import android.content.res.AssetManager
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap

class ActivityNotFoundException(message: String? = null) : RuntimeException(message)

class ClipData(val label: CharSequence?, val text: CharSequence?) {
    companion object {
        fun newPlainText(label: CharSequence?, text: CharSequence?): ClipData = ClipData(label, text)
    }
}

class ClipboardManager {
    fun setPrimaryClip(clip: ClipData) {
        val value = clip.text?.toString().orEmpty()
        runCatching {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(value), null)
        }
    }
}

class Intent(var action: String? = null, var data: Uri? = null) {
    private val extras = mutableMapOf<String, Any?>()
    private var packageName: String? = null
    var type: String? = null

    fun setPackage(pkg: String?): Intent {
        packageName = pkg
        return this
    }

    fun setAction(value: String?): Intent {
        action = value
        return this
    }

    fun putExtra(name: String, value: String?): Intent {
        extras[name] = value
        return this
    }

    fun getStringExtra(name: String): String? = extras[name] as? String

    companion object {
        const val ACTION_VIEW = "android.intent.action.VIEW"
        const val ACTION_SEND = "android.intent.action.SEND"
        const val EXTRA_TEXT = "android.intent.extra.TEXT"
    }
}

class PackageManager {
    fun getLaunchIntentForPackage(@Suppress("UNUSED_PARAMETER") packageName: String): Intent? = null
}

class ContentResolver {
    fun openInputStream(uri: Uri): InputStream? = runCatching { uri.toFile().inputStream() }.getOrNull()
    fun openOutputStream(uri: Uri): OutputStream? = runCatching {
        val file = uri.toFile()
        file.parentFile?.mkdirs()
        file.outputStream()
    }.getOrNull()
}

interface SharedPreferences {
    val all: Map<String, Any?>
    fun contains(key: String): Boolean
    fun getBoolean(key: String, defValue: Boolean): Boolean
    fun getInt(key: String, defValue: Int): Int
    fun getLong(key: String, defValue: Long): Long
    fun getFloat(key: String, defValue: Float): Float
    fun getString(key: String, defValue: String?): String?
    fun getStringSet(key: String, defValues: Set<String>?): Set<String>?
    fun edit(): Editor

    interface Editor {
        fun putBoolean(key: String, value: Boolean): Editor
        fun putInt(key: String, value: Int): Editor
        fun putLong(key: String, value: Long): Editor
        fun putFloat(key: String, value: Float): Editor
        fun putString(key: String, value: String?): Editor
        fun putStringSet(key: String, values: Set<String>?): Editor
        fun remove(key: String): Editor
        fun clear(): Editor
        fun apply()
        fun commit(): Boolean
    }
}

internal class FileSharedPreferences(private val file: File) : SharedPreferences {
    private val lock = Any()
    private val values = mutableMapOf<String, Any>()

    init {
        load()
    }

    private fun load() {
        if (!file.exists()) return
        runCatching {
            val root = JSONObject(file.readText())
            root.keys().forEach { k ->
                val entry = root.optJSONObject(k) ?: return@forEach
                when (entry.optString("t")) {
                    "b" -> values[k] = entry.getBoolean("v")
                    "i" -> values[k] = entry.getInt("v")
                    "l" -> values[k] = entry.getLong("v")
                    "f" -> values[k] = entry.getDouble("v").toFloat()
                    "s" -> values[k] = entry.getString("v")
                    "ss" -> {
                        val arr = entry.getJSONArray("v")
                        values[k] = (0 until arr.length()).map { arr.getString(it) }.toSet()
                    }
                }
            }
        }
    }

    private fun persistLocked() {
        file.parentFile?.mkdirs()
        val out = JSONObject()
        values.forEach { (k, v) ->
            val entry = JSONObject()
            when (v) {
                is Boolean -> entry.put("t", "b").put("v", v)
                is Int -> entry.put("t", "i").put("v", v)
                is Long -> entry.put("t", "l").put("v", v)
                is Float -> entry.put("t", "f").put("v", v.toDouble())
                is String -> entry.put("t", "s").put("v", v)
                is Set<*> -> entry.put("t", "ss").put("v", JSONArray(v.filterIsInstance<String>()))
                else -> return@forEach
            }
            out.put(k, entry)
        }
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(out.toString(2))
        runCatching {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }.onFailure {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    override val all: Map<String, Any?>
        get() = synchronized(lock) { values.toMap() }

    override fun contains(key: String): Boolean =
        synchronized(lock) { values.containsKey(key) }

    override fun getBoolean(key: String, defValue: Boolean): Boolean =
        synchronized(lock) { values[key] as? Boolean ?: defValue }

    override fun getInt(key: String, defValue: Int): Int =
        synchronized(lock) {
            when (val v = values[key]) {
                is Int -> v
                is Long -> v.toInt()
                else -> defValue
            }
        }

    override fun getLong(key: String, defValue: Long): Long =
        synchronized(lock) {
            when (val v = values[key]) {
                is Long -> v
                is Int -> v.toLong()
                else -> defValue
            }
        }

    override fun getFloat(key: String, defValue: Float): Float =
        synchronized(lock) {
            when (val v = values[key]) {
                is Float -> v
                is Double -> v.toFloat()
                else -> defValue
            }
        }

    override fun getString(key: String, defValue: String?): String? =
        synchronized(lock) { values[key] as? String ?: defValue }

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: Set<String>?): Set<String>? =
        synchronized(lock) { (values[key] as? Set<String>)?.toSet() ?: defValues }

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private var shouldClear = false
        private val pending = mutableMapOf<String, Any?>()

        override fun putBoolean(key: String, value: Boolean) = apply { pending[key] = value }
        override fun putInt(key: String, value: Int) = apply { pending[key] = value }
        override fun putLong(key: String, value: Long) = apply { pending[key] = value }
        override fun putFloat(key: String, value: Float) = apply { pending[key] = value }
        override fun putString(key: String, value: String?) = apply { pending[key] = value }
        override fun putStringSet(key: String, values: Set<String>?) = apply { pending[key] = values?.toSet() }
        override fun remove(key: String) = apply { pending[key] = null }
        override fun clear() = apply { shouldClear = true; pending.clear() }

        override fun apply() {
            commit()
        }

        override fun commit(): Boolean = synchronized(lock) {
            if (shouldClear) values.clear()
            pending.forEach { (k, v) ->
                if (v == null) values.remove(k) else values[k] = v
            }
            runCatching { persistLocked() }.isSuccess
        }
    }
}

open class Context(val dataDir: File = resolveDesktopDataDir()) {
    open val applicationContext: Context get() = this
    val packageName: String = "com.algoforge.dsa"
    val assets: AssetManager = AssetManager()
    val contentResolver: ContentResolver = ContentResolver()
    val packageManager: PackageManager = PackageManager()
    val cacheDir: File = File(dataDir, "cache").apply { mkdirs() }
    private val clipboard = ClipboardManager()
    private val prefsCache = ConcurrentHashMap<String, SharedPreferences>()

    fun getSharedPreferences(name: String, @Suppress("UNUSED_PARAMETER") mode: Int = MODE_PRIVATE): SharedPreferences {
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return prefsCache.getOrPut(safe) {
            FileSharedPreferences(File(dataDir, "prefs/$safe.json"))
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> getSystemService(serviceClass: Class<T>): T = when (serviceClass) {
        ClipboardManager::class.java -> clipboard as T
        else -> error("Unsupported desktop service: ${serviceClass.name}")
    }

    fun startActivity(intent: Intent) {
        if (intent.action == Intent.ACTION_VIEW) {
            val raw = intent.data?.raw ?: throw ActivityNotFoundException("No URL specified")
            val app = applicationContext as? com.algoforge.dsa.AlgoForgeApplication
            if (app != null && (raw.startsWith("https://") || raw.startsWith("http://"))) {
                app.browser.openInAppBrowser(raw)
                return
            }
            if (!openUrlInBrowser(raw)) {
                throw ActivityNotFoundException("No browser available")
            }
            return
        }
        throw ActivityNotFoundException("Unsupported desktop action: ${intent.action}")
    }

    companion object {
        const val MODE_PRIVATE = 0
    }
}

internal fun resolveDesktopDataDir(): File {
    System.getProperty("algoforge.dataDir")?.takeIf { it.isNotBlank() }?.let { return File(it).apply { mkdirs() } }
    val os = System.getProperty("os.name").lowercase()
    val home = System.getProperty("user.home")
    val base = when {
        os.contains("win") -> System.getenv("APPDATA")?.takeIf { it.isNotBlank() }?.let(::File) ?: File(home, "AppData/Roaming")
        os.contains("mac") -> File(home, "Library/Application Support")
        else -> System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }?.let(::File) ?: File(home, ".local/share")
    }
    return File(base, "AlgoForge").apply { mkdirs() }
}

internal fun openUrlInBrowser(url: String): Boolean {
    if (!url.startsWith("https://") && !url.startsWith("http://")) return false
    val os = System.getProperty("os.name").lowercase()
    if (runCatching {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI(url))
                true
            } else false
        }.getOrDefault(false)
    ) return true
    val cmd = when {
        os.contains("linux") -> listOf("xdg-open", url)
        os.contains("mac") -> listOf("open", url)
        os.contains("win") -> listOf("rundll32", "url.dll,FileProtocolHandler", url)
        else -> return false
    }
    return runCatching {
        ProcessBuilder(cmd).start()
        true
    }.getOrDefault(false)
}
