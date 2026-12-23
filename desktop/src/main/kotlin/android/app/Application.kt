package android.app

import android.content.Context
import java.io.File

open class Application(dataDir: File = android.content.resolveDesktopDataDir()) : Context(dataDir) {
    override val applicationContext: Context get() = this
}

open class Activity : Context()
