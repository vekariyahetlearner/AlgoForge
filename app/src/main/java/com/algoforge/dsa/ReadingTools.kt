package com.algoforge.dsa

import android.app.Application
import androidx.compose.runtime.*
import java.text.BreakIterator
import java.util.Locale

internal data class ReadingMark(val lesson: String, val block: Int, val kind: String, val offset: Int = 0) {
    val key get() = "$kind/$lesson/$block/$offset"
}

class ReadingTools(app: Application) {
    private val prefs = app.getSharedPreferences("reading_tools", 0)
    private val completions = mutableStateMapOf<String, Long>()
    val completedAt: Map<String, Long> get() = completions
    private val marks = mutableStateMapOf<ReadingMark, String>()
    val savedCount get() = marks.size
    internal val saved get() = marks.toMap()

    var fontSize by mutableIntStateOf(prefs.getInt("font", DEFAULT_READING_SIZE).coerceIn(14, 24))
        private set
    var spacing by mutableIntStateOf(prefs.getInt("spacing", DEFAULT_READING_GAP).coerceIn(5, 15))
        private set

    init {
        prefs.all.forEach { (key, value) ->
            if (key.startsWith("done/") && value is Long) completions[key.removePrefix("done/")] = value
            val parts = key.split('/')
            if (parts.size == 4 && value is String) {
                marks[ReadingMark(parts[1], parts[2].toInt(), parts[0], parts[3].toInt())] = value
            }
        }
    }

    internal fun reloadFromPrefs() {
        completions.clear()
        marks.clear()
        fontSize = prefs.getInt("font", DEFAULT_READING_SIZE).coerceIn(14, 24)
        spacing = prefs.getInt("spacing", DEFAULT_READING_GAP).coerceIn(5, 15)
        prefs.all.forEach { (key, value) ->
            if (key.startsWith("done/") && value is Long) completions[key.removePrefix("done/")] = value
            val parts = key.split('/')
            if (parts.size == 4 && value is String) {
                marks[ReadingMark(parts[1], parts[2].toInt(), parts[0], parts[3].toInt())] = value
            }
        }
    }

    internal fun typography(size: Int, extra: Int) {
        fontSize = size.coerceIn(14, 24)
        spacing = extra.coerceIn(5, 15)
        prefs.edit().putInt("font", fontSize).putInt("spacing", spacing).apply()
    }

    internal fun toggleChapter(id: String) {
        val edit = prefs.edit()
        if (completions.remove(id) != null) edit.remove("done/$id")
        else {
            val now = System.currentTimeMillis()
            completions[id] = now
            edit.putLong("done/$id", now)
        }
        edit.apply()
    }

    internal operator fun get(mark: ReadingMark) = marks[mark]

    internal fun save(mark: ReadingMark, value: String?) {
        if (value.isNullOrBlank()) {
            marks.remove(mark)
            prefs.edit().remove(mark.key).apply()
        } else {
            marks[mark] = value
            prefs.edit().putString(mark.key, value).apply()
        }
    }

    internal fun frame(label: String) = prefs.getInt("frame/$label", 0)
    internal fun rememberFrame(label: String, frame: Int) {
        prefs.edit().putInt("frame/$label", frame).apply()
    }
}

// Offsets refer to rendered text, after inline formatting markers have been removed.
internal fun readingSentences(text: String): List<IntRange> {
    val iterator = BreakIterator.getSentenceInstance(Locale.ENGLISH)
    iterator.setText(text)
    return buildList {
        var start = iterator.first()
        var end = iterator.next()
        while (end != BreakIterator.DONE) {
            val sentence = text.substring(start, end).trimEnd()
            if (sentence.isNotBlank()) add(start until start + sentence.length)
            start = end
            end = iterator.next()
        }
    }
}

internal fun remainingMinutes(words: Int) = (words.coerceAtLeast(0) + 199) / 200
