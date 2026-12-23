package com.algoforge.dsa

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font as PlatformFont

object R {
    object font {
        const val jakarta_extra = 1
        const val source_sans_regular = 2
        const val source_sans_semibold = 3
        const val source_sans_bold = 4
    }

    object drawable {
        const val forge_mark = 101
        const val ic_chatgpt = 102
    }
}

object BuildConfig {
    const val VERSION_NAME = "0.5.10"
    const val VERSION_CODE = 27
    const val APPLICATION_ID = "com.algoforge.dsa"
}

internal fun desktopFont(resourcePath: String, weight: FontWeight): Font {
    val bytes = Thread.currentThread().contextClassLoader
        .getResourceAsStream(resourcePath)
        ?.use { it.readBytes() }
        ?: R::class.java.classLoader
            ?.getResourceAsStream(resourcePath)
            ?.use { it.readBytes() }
        ?: error("Missing bundled font resource: $resourcePath")
    return PlatformFont(identity = resourcePath, data = bytes, weight = weight)
}

internal val DesktopDisplayFont = FontFamily(desktopFont("font/jakarta_extra.ttf", FontWeight.ExtraBold))
internal val DesktopStudioDisplayFont = FontFamily(desktopFont("font/source_sans_bold.ttf", FontWeight.Bold))
internal val DesktopReadingFont = FontFamily(
    desktopFont("font/source_sans_regular.ttf", FontWeight.Normal),
    desktopFont("font/source_sans_semibold.ttf", FontWeight.SemiBold),
    desktopFont("font/source_sans_bold.ttf", FontWeight.Bold),
)
