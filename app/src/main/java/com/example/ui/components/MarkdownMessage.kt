package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPrExtras
import com.example.ui.theme.PrSmartbotExtras
import kotlinx.coroutines.delay

private sealed interface MdBlock {
    data class TextBlock(val text: String) : MdBlock
    data class CodeBlockData(val language: String, val code: String) : MdBlock
}

@Composable
fun MarkdownMessage(
    content: String,
    modifier: Modifier = Modifier
) {
    val blocks = remember(content) { parseMarkdownBlocks(content) }
    SelectionContainer(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            blocks.forEach { block ->
                when (block) {
                    is MdBlock.TextBlock -> MarkdownTextSection(block.text)
                    is MdBlock.CodeBlockData -> SyntaxCodeBlock(
                        language = block.language,
                        code = block.code
                    )
                }
            }
        }
    }
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    val blocks = mutableListOf<MdBlock>()
    val fenceRegex = Regex("""```([a-zA-Z0-9_+#-]*)\n([\s\S]*?)```""")
    var lastIndex = 0
    for (match in fenceRegex.findAll(raw)) {
        if (match.range.first > lastIndex) {
            val before = raw.substring(lastIndex, match.range.first).trim('\n')
            if (before.isNotBlank()) blocks.add(MdBlock.TextBlock(before))
        }
        val lang = match.groupValues[1].ifBlank { "code" }
        val code = match.groupValues[2].trimEnd('\n')
        blocks.add(MdBlock.CodeBlockData(lang, code))
        lastIndex = match.range.last + 1
    }
    if (lastIndex < raw.length) {
        val rest = raw.substring(lastIndex).trim('\n')
        if (rest.isNotBlank()) {
            // Handle unclosed fence gracefully during streaming
            val openIdx = rest.indexOf("```")
            if (openIdx >= 0) {
                val before = rest.substring(0, openIdx).trim('\n')
                if (before.isNotBlank()) blocks.add(MdBlock.TextBlock(before))
                val fenceBody = rest.substring(openIdx + 3)
                val firstNewLine = fenceBody.indexOf('\n')
                if (firstNewLine >= 0) {
                    val lang = fenceBody.substring(0, firstNewLine).trim().ifBlank { "code" }
                    val code = fenceBody.substring(firstNewLine + 1)
                    blocks.add(MdBlock.CodeBlockData(lang, code))
                } else {
                    blocks.add(MdBlock.CodeBlockData("code", fenceBody))
                }
            } else {
                blocks.add(MdBlock.TextBlock(rest))
            }
        }
    }
    return blocks
}

@Composable
private fun MarkdownTextSection(text: String) {
    val extras = LocalPrExtras.current
    val textColor = MaterialTheme.colorScheme.onSurface
    val primaryColor = MaterialTheme.colorScheme.primary
    val codeBg = extras.codeBg
    val mutedColor = extras.textMuted

    val lines = remember(text) { text.lines() }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        lines.forEach { rawLine ->
            val line = rawLine.trimEnd()
            when {
                line.isBlank() -> Spacer(Modifier.height(4.dp))
                line.startsWith("### ") -> Text(
                    text = renderInlineMarkdown(line.removePrefix("### "), codeBg, primaryColor),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = textColor,
                    modifier = Modifier.padding(top = 4.dp)
                )
                line.startsWith("## ") -> Text(
                    text = renderInlineMarkdown(line.removePrefix("## "), codeBg, primaryColor),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = textColor,
                    modifier = Modifier.padding(top = 6.dp)
                )
                line.startsWith("# ") -> Text(
                    text = renderInlineMarkdown(line.removePrefix("# "), codeBg, primaryColor),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = textColor,
                    modifier = Modifier.padding(top = 6.dp)
                )
                line.startsWith("> ") -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                ) {
                    Spacer(
                        Modifier
                            .width(3.dp)
                            .height(20.dp)
                            .background(primaryColor.copy(alpha = 0.6f), RoundedCornerShape(2.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = renderInlineMarkdown(line.removePrefix("> "), codeBg, primaryColor),
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                        color = mutedColor
                    )
                }
                line.trimStart().startsWith("- ") || line.trimStart().startsWith("* ") -> {
                    val item = line.trimStart().drop(2)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyLarge,
                            color = primaryColor,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = renderInlineMarkdown(item, codeBg, primaryColor),
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor
                        )
                    }
                }
                else -> Text(
                    text = renderInlineMarkdown(line, codeBg, primaryColor),
                    style = MaterialTheme.typography.bodyLarge,
                    color = textColor
                )
            }
        }
    }
}

private fun renderInlineMarkdown(
    text: String,
    codeBg: androidx.compose.ui.graphics.Color,
    accent: androidx.compose.ui.graphics.Color
): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold))
                    append(text.substring(i + 2, end))
                    pop()
                    i = end + 2
                } else {
                    append(text[i])
                    i++
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    pushStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 13.sp,
                            background = codeBg,
                            color = accent
                        )
                    )
                    append(" ${text.substring(i + 1, end)} ")
                    pop()
                    i = end + 1
                } else {
                    append(text[i])
                    i++
                }
            }
            text[i] == '*' -> {
                val end = text.indexOf('*', i + 1)
                if (end > i + 1 && !text.substring(i + 1, end).contains('\n')) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(text.substring(i + 1, end))
                    pop()
                    i = end + 1
                } else {
                    append(text[i])
                    i++
                }
            }
            else -> {
                append(text[i])
                i++
            }
        }
    }
}

@Composable
private fun SyntaxCodeBlock(
    language: String,
    code: String
) {
    val extras = LocalPrExtras.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800L)
            copied = false
        }
    }

    val highlighted = remember(code, extras) { highlightCode(code, extras) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = extras.codeBg,
        border = BorderStroke(1.dp, extras.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extras.codeHeader)
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = language.lowercase(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    color = extras.textMuted
                )
                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(code))
                        copied = true
                    },
                    modifier = Modifier.testTag("copy_code_button")
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = if (copied) "Copied" else "Copy code",
                        modifier = Modifier.size(16.dp),
                        tint = if (copied) MaterialTheme.colorScheme.primary else extras.textMuted
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (copied) "Copied" else "Copy",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (copied) MaterialTheme.colorScheme.primary else extras.textMuted
                    )
                }
            }

            Text(
                text = highlighted,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(14.dp)
            )
        }
    }
}

private val codeKeywords = setOf(
    "fun", "val", "var", "class", "object", "interface", "data", "sealed", "return", "if", "else",
    "when", "for", "while", "try", "catch", "finally", "import", "package", "private", "public",
    "override", "suspend", "async", "await", "function", "const", "let", "def", "from", "export",
    "default", "new", "true", "false", "null", "None", "True", "False", "SELECT", "FROM", "WHERE",
    "INSERT", "UPDATE", "DELETE", "struct", "fn", "impl", "pub", "use", "switch", "case", "break"
)

private fun highlightCode(code: String, extras: PrSmartbotExtras): AnnotatedString = buildAnnotatedString {
    val tokenRegex = Regex("""(//[^\n]*|#[^\n]*|/\*[\s\S]*?\*/|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|\b\d+(?:\.\d+)?\b|\b[A-Za-z_][A-Za-z0-9_]*\b)""")
    var last = 0
    for (match in tokenRegex.findAll(code)) {
        if (match.range.first > last) {
            pushStyle(SpanStyle(color = extras.codeText))
            append(code.substring(last, match.range.first))
            pop()
        }
        val token = match.value
        val color = when {
            token.startsWith("//") || token.startsWith("/*") || (token.startsWith("#") && !token.startsWith("#include")) ->
                extras.codeComment
            token.startsWith("\"") || token.startsWith("'") -> extras.codeString
            token[0].isDigit() -> extras.codeNumber
            token in codeKeywords -> extras.codeKeyword
            token[0].isUpperCase() && token.length > 1 -> extras.codeType
            else -> extras.codeText
        }
        pushStyle(SpanStyle(color = color))
        append(token)
        pop()
        last = match.range.last + 1
    }
    if (last < code.length) {
        pushStyle(SpanStyle(color = extras.codeText))
        append(code.substring(last))
        pop()
    }
}
