package com.bahnseninstitute.android.ui.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.bahnseninstitute.android.ui.theme.Portal

object HighlightHtml {
    fun toAnnotated(
        html: String?,
        fallback: String,
        markColor: Color = Portal.Mark,
        boldMatches: Boolean = true,
    ): AnnotatedString {
        val source = html?.takeIf { it.isNotBlank() } ?: fallback
        return buildAnnotatedString {
            var i = 0
            val text = source
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
            val lower = text.lowercase()
            while (i < text.length) {
                val markStart = lower.indexOf("<mark", i)
                val strongStart = lower.indexOf("<strong", i)
                val next = listOf(markStart, strongStart).filter { it >= 0 }.minOrNull()
                if (next == null) {
                    append(stripTags(text.substring(i)))
                    break
                }
                if (next > i) append(stripTags(text.substring(i, next)))
                val isMark = next == markStart
                val openEnd = text.indexOf('>', next)
                if (openEnd < 0) {
                    append(stripTags(text.substring(next)))
                    break
                }
                val closeTag = if (isMark) "</mark>" else "</strong>"
                val close = lower.indexOf(closeTag, openEnd + 1)
                val inner = if (close >= 0) text.substring(openEnd + 1, close) else text.substring(openEnd + 1)
                withStyle(
                    SpanStyle(
                        background = if (isMark) markColor else Color.Transparent,
                        fontWeight = if (boldMatches || !isMark) FontWeight.SemiBold else FontWeight.Normal,
                        color = Portal.Ink,
                    ),
                ) {
                    append(stripTags(inner))
                }
                i = if (close >= 0) close + closeTag.length else text.length
            }
        }
    }

    private fun stripTags(value: String): String = value.replace(Regex("<[^>]+>"), "")
}
