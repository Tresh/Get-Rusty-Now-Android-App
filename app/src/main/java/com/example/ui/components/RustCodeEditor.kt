package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CodeComment
import com.example.ui.theme.CodeDarkBg
import com.example.ui.theme.CodeDarkGutter
import com.example.ui.theme.CodeKeyword
import com.example.ui.theme.CodeNumber
import com.example.ui.theme.CodeString
import com.example.ui.theme.CodeTextMuted
import com.example.ui.theme.CodeTextPrimary
import com.example.ui.theme.CodeType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBrutalPalette

private val RUST_KEYWORDS = setOf(
    "fn", "let", "mut", "const", "static", "pub", "struct", "enum", "impl", "trait",
    "match", "if", "else", "loop", "while", "for", "in", "return", "break", "continue",
    "use", "mod", "crate", "self", "super", "where", "as", "ref", "move", "async",
    "await", "dyn", "type", "unsafe", "extern", "true", "false",
)

private val RUST_TYPES = setOf(
    "i8", "i16", "i32", "i64", "i128", "isize",
    "u8", "u16", "u32", "u64", "u128", "usize",
    "f32", "f64", "bool", "char", "str", "String",
    "Vec", "Option", "Result", "Some", "None", "Ok", "Err",
    "Box", "Rc", "Arc", "Cell", "RefCell", "HashMap", "HashSet", "Self",
)

private val TOKEN_REGEX = Regex(
    """(//[^\n]*|"(?:\\.|[^"\\])*"|\b\d+(?:_\d+)*(?:\.\d+)?\b|\b[a-zA-Z_][a-zA-Z0-9_]*!?)"""
)

fun highlightRustCode(text: String): AnnotatedString = buildAnnotatedString {
    append(text)
    addStyle(SpanStyle(color = CodeTextPrimary), 0, text.length)
    for (match in TOKEN_REGEX.findAll(text)) {
        val tok = match.value
        val start = match.range.first
        val end = match.range.last + 1
        val color = when {
            tok.startsWith("//") -> CodeComment
            tok.startsWith("\"") -> CodeString
            tok.first().isDigit() -> CodeNumber
            tok.endsWith("!") -> CodeKeyword
            RUST_KEYWORDS.contains(tok) -> CodeKeyword
            RUST_TYPES.contains(tok) -> CodeType
            else -> null
        }
        if (color != null) {
            addStyle(SpanStyle(color = color), start, end)
        }
    }
}

class RustSyntaxTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        return TransformedText(highlightRustCode(text.text), OffsetMapping.Identity)
    }
}

@Composable
fun RustCodeEditor(
    code: String,
    onCodeChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "main.rs",
    minHeight: Dp = 200.dp,
    maxHeight: Dp = 360.dp,
    readOnly: Boolean = false,
    showQuickKeys: Boolean = !readOnly,
    onReset: (() -> Unit)? = null,
    onRun: (() -> Unit)? = null,
    isRunning: Boolean = false,
    runLabel: String = "Run",
    isOnline: Boolean = true,
) {
    val context = LocalContext.current
    val brutal = LocalBrutalPalette.current
    val visualTransformation = remember { RustSyntaxTransformation() }

    var fieldValue by remember { mutableStateOf(TextFieldValue(code, TextRange(code.length))) }
    LaunchedEffect(code) {
        if (code != fieldValue.text) {
            val pos = fieldValue.selection.start.coerceIn(0, code.length)
            fieldValue = TextFieldValue(code, TextRange(pos))
        }
    }

    val linesCount = remember(code) { code.count { it == '\n' } + 1 }
    val lineNumbers = remember(linesCount) { (1..linesCount).joinToString("\n") }

    val editorShape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(editorShape)
            .border(1.dp, brutal.border, editorShape)
            .background(CodeDarkBg),
    ) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CodeDarkGutter)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = CodeType,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Rust code", code))
                        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("editor_copy_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy Rust code",
                        tint = CodeTextPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                if (onReset != null) {
                    IconButton(
                        onClick = onReset,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("editor_reset_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reset code",
                            tint = CodeTextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (onRun != null) {
                    Spacer(Modifier.width(4.dp))
                    val runBtnShape = RoundedCornerShape(10.dp)
                    Box(
                        modifier = Modifier
                            .testTag("editor_run_button")
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(runBtnShape)
                            .background(if (isOnline) MaterialTheme.colorScheme.primary else brutal.sand)
                            .clickable(enabled = !isRunning, onClick = onRun)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isRunning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = runLabel,
                                    tint = if (isOnline) Color.White else Color(0xFF211B14),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isRunning) "..." else runLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isOnline) Color.White else Color(0xFF211B14),
                            )
                        }
                    }
                }
            }
        }

        // Vertically + Horizontally Scrollable Gutter & Code Editor
        val vScroll = rememberScrollState()
        val hScroll = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight, max = maxHeight)
                .verticalScroll(vScroll)
                .padding(vertical = 10.dp),
        ) {
            Text(
                text = lineNumbers,
                style = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    color = CodeTextMuted,
                ),
                modifier = Modifier.padding(start = 10.dp, end = 8.dp),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(hScroll)
                    .padding(end = 12.dp),
            ) {
                BasicTextField(
                    value = fieldValue,
                    onValueChange = { updated ->
                        if (!readOnly) {
                            fieldValue = updated
                            if (updated.text != code) {
                                onCodeChange(updated.text)
                            }
                        }
                    },
                    readOnly = readOnly,
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        color = CodeTextPrimary,
                    ),
                    cursorBrush = SolidColor(CodeType),
                    visualTransformation = visualTransformation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rust_code_input"),
                )
            }
        }

        // Cursor-aware Quick Symbol Insertion Bar
        if (showQuickKeys) {
            val symbols = listOf(
                "    " to "TAB",
                "{" to "{",
                "}" to "}",
                "(" to "(",
                ")" to ")",
                ";" to ";",
                "->" to "->",
                "::" to "::",
                "&mut " to "&mut",
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CodeDarkGutter)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                symbols.forEach { (insertText, label) ->
                    val keyShape = RoundedCornerShape(8.dp)
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 40.dp, minHeight = 36.dp)
                            .clip(keyShape)
                            .background(CodeDarkBg)
                            .border(1.dp, CodeTextMuted.copy(alpha = 0.5f), keyShape)
                            .clickable {
                                val selStart = fieldValue.selection.min.coerceIn(0, fieldValue.text.length)
                                val selEnd = fieldValue.selection.max.coerceIn(0, fieldValue.text.length)
                                val newText = buildString {
                                    append(fieldValue.text.substring(0, selStart))
                                    append(insertText)
                                    append(fieldValue.text.substring(selEnd))
                                }
                                val newCursor = selStart + insertText.length
                                fieldValue = TextFieldValue(newText, TextRange(newCursor))
                                onCodeChange(newText)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = CodeTextPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RustOutputConsole(
    stdout: String,
    stderr: String,
    passed: Boolean? = null,
    offlineError: Boolean = false,
    expected: String? = null,
    modifier: Modifier = Modifier,
) {
    val brutal = LocalBrutalPalette.current
    val statusBg = when {
        offlineError -> brutal.highlight
        passed == true -> brutal.successContainer
        passed == false -> brutal.errorContainer
        stderr.isNotBlank() && stdout.isBlank() -> brutal.errorContainer
        else -> brutal.sand
    }
    val statusText = when {
        offlineError -> "OFFLINE — CODE DRAFT SAVED LOCALLY"
        passed == true -> "PASSED"
        passed == false -> "CHECK OUTPUT"
        stderr.isNotBlank() && stdout.isBlank() -> "COMPILER OUTPUT"
        else -> "PROGRAM OUTPUT"
    }
    val statusFg = when {
        offlineError -> Color(0xFF211B14)
        passed == true -> brutal.success
        passed == false -> brutal.error
        else -> MaterialTheme.colorScheme.onSurface
    }

    BrutalCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = statusBg,
        shadowOffset = 3.dp,
        contentPadding = PaddingValues(12.dp),
        testTag = "rust_output_console",
    ) {
        Text(
            text = statusText,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = statusFg,
        )
        SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (stdout.isNotBlank()) {
                    Column(modifier = Modifier.padding(top = 6.dp)) {
                        Text(
                            text = "STDOUT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stdout.trimEnd(),
                            style = TextStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                if (stderr.isNotBlank()) {
                    Column(modifier = Modifier.padding(top = 4.dp)) {
                        Text(
                            text = "STDERR / COMPILER",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stderr.trimEnd(),
                            style = TextStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                if (passed == false && !expected.isNullOrBlank()) {
                    Column(modifier = Modifier.padding(top = 4.dp)) {
                        Text(
                            text = "EXPECTED STDOUT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = expected.trimEnd(),
                            style = TextStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}
