package com.algoforge.dsa

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

internal const val DEFAULT_READING_SIZE = 17
internal const val DEFAULT_READING_GAP = 10

internal val ReadingFont = DesktopReadingFont

internal fun lessonBodyStyle(
    size: Int = DEFAULT_READING_SIZE,
    gap: Int = DEFAULT_READING_GAP,
) = TextStyle(
    fontFamily = ReadingFont,
    fontWeight = FontWeight.Normal,
    fontSize = size.sp,
    lineHeight = (size + gap).sp,
    letterSpacing = 0.1.sp,
    lineBreak = LineBreak.Paragraph,
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    ),
)

@Composable internal fun LessonHeading(text: String, size: Int = DEFAULT_READING_SIZE, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.semantics { heading() },
        color = Ink,
        style = lessonBodyStyle(size + 3, 8).copy(
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.2).sp,
            lineBreak = LineBreak.Heading,
        ),
    )
}
