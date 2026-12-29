package com.syarifai.app.t3_feature.chat

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle

/**
 * Renderer rumus matematika aman tanpa crash/bug: menata blok `$...$` dan `$$...$$`
 * dengan tipografi monospace italic yang bersih dan mudah di-copy.
 */
@Composable
fun MathTextView(
    text: String,
    modifier: Modifier = Modifier
) {
    val mathRegex = Regex("""(\$\$.*?\$\$|\$.*?\$)""", setOf(RegexOption.DOT_MATCHES_ALL))
    val annotated = buildAnnotatedString {
        var lastIndex = 0
        mathRegex.findAll(text).forEach { match ->
            if (match.range.first > lastIndex) {
                append(text.substring(lastIndex, match.range.first))
            }
            val cleaned = match.value.trim('$').trim()
            withStyle(
                SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    fontStyle = FontStyle.Italic
                )
            ) {
                append(cleaned)
            }
            lastIndex = match.range.last + 1
        }
        if (lastIndex < text.length) {
            append(text.substring(lastIndex))
        }
    }

    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyMedium,
        modifier = modifier
    )
}