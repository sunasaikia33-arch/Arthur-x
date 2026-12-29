package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.IcePearl
import com.example.ui.theme.JetBrainsMonoFontFamily

/**
 * Lightweight Compose renderer for Gemini-style structured answers (headings, bullets,
 * bold emphasis, italics, and inline code spans) with crisp typography and zero HTML injection.
 */
@Composable
fun StructuredAssistantText(
    markdown: String,
    textColor: Color = IcePearl,
    modifier: Modifier = Modifier
) {
    val lines = remember(markdown) { markdown.lines() }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        lines.forEach { rawLine ->
            val line = rawLine.trimEnd()
            when {
                line.isBlank() -> Unit
                line.startsWith("### ") -> {
                    Text(
                        text = parseInlineStyles(line.removePrefix("### "), CyanGlow),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = CyanGlow,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                line.startsWith("## ") || line.startsWith("# ") -> {
                    val stripped = line.removePrefix("## ").removePrefix("# ")
                    Text(
                        text = parseInlineStyles(stripped, IcePearl),
                        style = MaterialTheme.typography.titleLarge,
                        color = IcePearl,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                line.trimStart().startsWith("- ") ||
                    line.trimStart().startsWith("* ") ||
                    line.trimStart().startsWith("• ") -> {
                    val content = line.trimStart()
                        .removePrefix("- ")
                        .removePrefix("* ")
                        .removePrefix("• ")
                    Row(modifier = Modifier.padding(start = 4.dp)) {
                        Text(
                            text = "•  ",
                            style = MaterialTheme.typography.bodyLarge,
                            color = CyanGlow
                        )
                        Text(
                            text = parseInlineStyles(content, textColor),
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor
                        )
                    }
                }
                else -> {
                    Text(
                        text = parseInlineStyles(line, textColor),
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor
                    )
                }
            }
        }
    }
}

private fun parseInlineStyles(input: String, defaultColor: Color): AnnotatedString =
    buildAnnotatedString {
        var i = 0
        while (i < input.length) {
            when {
                input.startsWith("**", i) -> {
                    val end = input.indexOf("**", i + 2)
                    if (end > i + 2) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = IcePearl)) {
                            append(input.substring(i + 2, end))
                        }
                        i = end + 2
                    } else {
                        append("**")
                        i += 2
                    }
                }
                input[i] == '`' -> {
                    val end = input.indexOf('`', i + 1)
                    if (end > i + 1) {
                        withStyle(
                            SpanStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                color = CyanGlow,
                                background = Color(0x2838BDF8)
                            )
                        ) {
                            append(" ${input.substring(i + 1, end)} ")
                        }
                        i = end + 1
                    } else {
                        append('`')
                        i++
                    }
                }
                input[i] == '*' && i + 1 < input.length && input[i + 1] != ' ' -> {
                    val end = input.indexOf('*', i + 1)
                    if (end > i + 1) {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = defaultColor)) {
                            append(input.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        append('*')
                        i++
                    }
                }
                else -> {
                    append(input[i])
                    i++
                }
            }
        }
    }
