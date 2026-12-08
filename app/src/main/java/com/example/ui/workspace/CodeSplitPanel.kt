package com.example.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

@Composable
fun CodeSplitPanel(
    code: String,
    onCopyCode: () -> Unit,
    onExportIno: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lines = remember(code) { code.lines() }
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(PureWhite),
    ) {
        // Deep Teal Top Bar matching screenshot
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .background(BlockoliTealHeader)
                .padding(start = 18.dp, end = 148.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Arduino ESP32 C++ Source",
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = PureWhite,
                maxLines = 1,
            )

            Row {
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(code))
                        onCopyCode()
                    },
                    modifier = Modifier.size(36.dp).testTag("copy_code_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy C++ code",
                        tint = PureWhite,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = onExportIno,
                    modifier = Modifier.size(36.dp).testTag("export_ino_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileDownload,
                        contentDescription = "Export .ino file",
                        tint = PureWhite,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // Line-numbered syntax-highlighted code
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentPadding = PaddingValues(bottom = 90.dp),
        ) {
            itemsIndexed(lines) { index, line ->
                Row(
                    modifier = Modifier.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = String.format("%02d", index + 1),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.sp,
                        color = SyntaxLineNumber,
                        modifier = Modifier.width(34.dp),
                    )
                    Text(
                        text = highlightCppLine(line),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}

private val cppKeywords = setOf(
    "void", "if", "else", "for", "while", "do", "return", "break", "continue",
    "int", "float", "long", "bool", "String", "char", "const", "true", "false",
    "HIGH", "LOW", "INPUT", "OUTPUT", "INPUT_PULLUP", "#include", "#define",
)

private val cppFunctions = setOf(
    "setup", "loop", "pinMode", "digitalWrite", "digitalRead", "analogRead",
    "analogWrite", "delay", "delayMicroseconds", "millis", "micros", "tone",
    "noTone", "map", "random", "Serial", "WiFi", "ArduinoOTA", "begin", "println",
    "print", "available", "read", "handle", "attach", "write", "show",
)

private fun highlightCppLine(line: String): AnnotatedString {
    if (line.trimStart().startsWith("//")) {
        return buildAnnotatedString {
            withStyle(SpanStyle(color = SyntaxComment)) { append(line) }
        }
    }
    return buildAnnotatedString {
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    val end = line.indexOf('"', i + 1).let { if (it == -1) line.length else it + 1 }
                    withStyle(SpanStyle(color = SyntaxString)) { append(line.substring(i, end)) }
                    i = end
                }
                ch.isLetter() || ch == '_' || ch == '#' -> {
                    var end = i + 1
                    while (end < line.length && (line[end].isLetterOrDigit() || line[end] == '_')) end++
                    val word = line.substring(i, end)
                    val color = when {
                        word in cppKeywords -> SyntaxKeyword
                        word in cppFunctions -> SyntaxFunction
                        else -> TextPrimary
                    }
                    withStyle(SpanStyle(color = color)) { append(word) }
                    i = end
                }
                ch.isDigit() -> {
                    var end = i + 1
                    while (end < line.length && (line[end].isDigit() || line[end] == '.' || line[end] == 'x' || line[end] == 'f')) end++
                    withStyle(SpanStyle(color = SyntaxNumber)) { append(line.substring(i, end)) }
                    i = end
                }
                else -> {
                    withStyle(SpanStyle(color = Color(0xFF4B5563))) { append(ch) }
                    i++
                }
            }
        }
    }
}
