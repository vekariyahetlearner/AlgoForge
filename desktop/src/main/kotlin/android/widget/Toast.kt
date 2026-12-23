package android.widget

import android.content.Context

class Toast private constructor(private val message: CharSequence) {
    fun show() {
        DesktopToastHost.show(message.toString())
    }

    companion object {
        const val LENGTH_SHORT = 0
        const val LENGTH_LONG = 1

        fun makeText(@Suppress("UNUSED_PARAMETER") context: Context, text: CharSequence, @Suppress("UNUSED_PARAMETER") duration: Int): Toast =
            Toast(text)
    }
}

object DesktopToastHost {
    @Volatile
    var handler: ((String) -> Unit)? = null

    fun show(message: String) {
        handler?.invoke(message) ?: println("[AlgoForge] $message")
    }
}
