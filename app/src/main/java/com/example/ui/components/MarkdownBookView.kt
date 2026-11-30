package com.example.ui.components

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import com.example.data.model.RunResult
import com.example.data.repository.LearningRepository
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBrutalPalette
import kotlinx.coroutines.launch

sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class BulletList(val ordered: Boolean, val items: List<String>) : MdBlock
    data class Table(val header: List<String>, val rows: List<List<String>>) : MdBlock
    data class ImageRef(val alt: String, val src: String) : MdBlock
    data class CodeBlock(
        val code: String?,
        val lang: String,
        val filename: String?,
        val includePath: String? = null,
        val includeSuffix: String? = null,
    ) : MdBlock
}

private val INCLUDE_REGEX = Regex("""\{\{#(rustdoc_include|include|playground)\s+([^}:]+?)(?::([\w:-]+))?\s*\}\}""")

private fun decodeHtmlEntities(text: String): String = text
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&apos;", "'")
    .replace("&amp;", "&")

private fun cleanMarkdownLine(line: String): String = line
    .replace(Regex("""<!--[\s\S]*?-->"""), "")
    .replace(Regex("""<a\s+id="[^"]*"></a>"""), "")
    .replace(Regex("""</?sub>|</?sup>"""), "")

fun parseRustBookMarkdown(md: String): List<MdBlock> {
    val lines = md.replace("\r\n", "\n").split("\n").map(::cleanMarkdownLine)
    val blocks = mutableListOf<MdBlock>()
    var i = 0
    var pendingFilename: String? = null

    fun isFence(l: String) = l.trim().startsWith("```")
    fun isListItem(l: String) = Regex("""^\s*([-*]|\d+\.)\s+""").containsMatchIn(l)
    fun isTableRow(l: String) = Regex("""^\s*\|.*\|\s*$""").containsMatchIn(l)
    fun isLinkDef(l: String) = Regex("""^\[[^\]]+]:\s*\S+""").containsMatchIn(l.trim())
    val filenameRegex = Regex("""<span class="filename">\s*(?:Filename:\s*)?(.*?)\s*</span>""")

    while (i < lines.size) {
        val line = lines[i]
        if (line.trim().isEmpty()) {
            i++
            continue
        }

        val fnMatch = filenameRegex.find(line)
        if (fnMatch != null) {
            pendingFilename = fnMatch.groupValues[1]
            i++
            continue
        }

        if (Regex("""^\s*<!--""").containsMatchIn(line)) {
            while (i < lines.size && !lines[i].contains("-->")) i++
            i++
            continue
        }

        if (Regex("""^\s*</?details\b""", RegexOption.IGNORE_CASE).containsMatchIn(line)) {
            i++
            continue
        }
        if (Regex("""^\s*<summary\b""", RegexOption.IGNORE_CASE).containsMatchIn(line)) {
            val summary = line.replace(Regex("""^\s*<summary[^>]*>|</summary>\s*$""", RegexOption.IGNORE_CASE), "").trim()
            if (summary.isNotEmpty()) blocks.add(MdBlock.Heading(4, summary))
            i++
            continue
        }

        if (Regex("""^\s*<img\b""", RegexOption.IGNORE_CASE).containsMatchIn(line)) {
            var tag = line
            while (!tag.trimEnd().endsWith(">") && i + 1 < lines.size) {
                i++
                tag += " " + lines[i]
            }
            val alt = Regex("""alt="([^"]*)"""").find(tag)?.groupValues?.get(1) ?: "Book illustration"
            val src = Regex("""src="([^"]*)"""").find(tag)?.groupValues?.get(1) ?: ""
            if (src.isNotEmpty()) blocks.add(MdBlock.ImageRef(alt, src))
            i++
            continue
        }

        val mdImg = Regex("""^\s*!\[([^\]]*)]\(([^)\s]+)(?:\s+"[^"]*")?\)\s*$""").find(line)
        if (mdImg != null) {
            val alt = mdImg.groupValues[1].ifBlank { "Book illustration" }
            val src = mdImg.groupValues[2].trim()
            if (src.isNotEmpty()) blocks.add(MdBlock.ImageRef(alt, src))
            i++
            continue
        }

        if (Regex("""^\s*</?[a-zA-Z][^>]*>\s*$""").containsMatchIn(line) && !line.contains("<span class=\"filename\">")) {
            i++
            continue
        }

        if (isFence(line)) {
            val lang = line.trim().removePrefix("```").trim()
            val buf = mutableListOf<String>()
            i++
            while (i < lines.size && !isFence(lines[i])) {
                buf.add(lines[i])
                i++
            }
            i++
            val body = buf.joinToString("\n")
            if (body.contains("manual-regeneration")) {
                pendingFilename = null
                continue
            }
            val inc = INCLUDE_REGEX.find(body)
            if (inc != null) {
                blocks.add(
                    MdBlock.CodeBlock(
                        code = null,
                        lang = lang.ifEmpty { "rust" },
                        filename = pendingFilename,
                        includePath = inc.groupValues[2].replace(Regex("""^(\.\./)+"""), "").trim(),
                        includeSuffix = inc.groupValues[3].takeIf { it.isNotBlank() },
                    )
                )
            } else if (body.isNotBlank()) {
                blocks.add(
                    MdBlock.CodeBlock(
                        code = body,
                        lang = lang,
                        filename = pendingFilename,
                    )
                )
            }
            pendingFilename = null
            continue
        }

        val hMatch = Regex("""^(#{1,4})\s+(.*)$""").find(line)
        if (hMatch != null) {
            val level = hMatch.groupValues[1].length.coerceIn(2, 4)
            blocks.add(MdBlock.Heading(level, hMatch.groupValues[2].trim()))
            i++
            continue
        }

        if (line.startsWith(">")) {
            val buf = mutableListOf<String>()
            while (i < lines.size && lines[i].startsWith(">")) {
                buf.add(lines[i].replace(Regex("""^>\s?"""), ""))
                i++
            }
            blocks.add(MdBlock.Quote(buf.joinToString(" ")))
            continue
        }

        if (isTableRow(line)) {
            val rows = mutableListOf<List<String>>()
            while (i < lines.size && isTableRow(lines[i])) {
                if (!Regex("""^\s*\|[\s:|-]+\|\s*$""").containsMatchIn(lines[i])) {
                    rows.add(
                        lines[i].trim()
                            .removePrefix("|")
                            .removeSuffix("|")
                            .split("|")
                            .map { it.trim() }
                    )
                }
                i++
            }
            val header = rows.firstOrNull().orEmpty()
            val bodyRows = if (rows.size > 1) rows.drop(1) else emptyList()
            blocks.add(MdBlock.Table(header, bodyRows))
            continue
        }

        if (isListItem(line)) {
            val items = mutableListOf<String>()
            val ordered = Regex("""^\s*\d+\.""").containsMatchIn(line)
            while (i < lines.size && isListItem(lines[i])) {
                items.add(lines[i].replace(Regex("""^\s*([-*]|\d+\.)\s+"""), ""))
                i++
            }
            blocks.add(MdBlock.BulletList(ordered, items))
            continue
        }

        if (isLinkDef(line)) {
            i++
            continue
        }

        val para = mutableListOf<String>()
        while (
            i < lines.size &&
            lines[i].trim().isNotEmpty() &&
            !isFence(lines[i]) &&
            !Regex("""^#{1,4}\s""").containsMatchIn(lines[i]) &&
            !lines[i].startsWith(">") &&
            !isListItem(lines[i]) &&
            !isTableRow(lines[i]) &&
            !isLinkDef(lines[i]) &&
            !lines[i].contains("<span class=\"filename\">")
        ) {
            para.add(lines[i])
            i++
        }
        if (para.isNotEmpty()) {
            blocks.add(MdBlock.Paragraph(para.joinToString(" ")))
        }
    }
    return blocks
}

@Composable
fun InlineMarkdownText(
    raw: String,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge,
    textColor: Color = MaterialTheme.colorScheme.onBackground,
) {
    val context = LocalContext.current
    val brutal = LocalBrutalPalette.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val codeBg = brutal.sand

    val annotated = remember(raw, textColor, primaryColor, codeBg) {
        val cleaned = decodeHtmlEntities(raw.replace(Regex("""</?[^>]*>"""), ""))
        buildInlineAnnotated(cleaned, primaryColor, codeBg)
    }

    @Suppress("DEPRECATION")
    ClickableText(
        text = annotated,
        style = style.copy(color = textColor),
        modifier = modifier,
        onClick = { offset ->
            annotated.getStringAnnotations(tag = "URL", start = offset, end = offset)
                .firstOrNull()?.let { ann ->
                    val url = if (ann.item.startsWith("http")) ann.item else "https://doc.rust-lang.org/book/${ann.item}"
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                }
        },
    )
}

private fun buildInlineAnnotated(
    text: String,
    linkColor: Color,
    codeBg: Color,
): AnnotatedString = buildAnnotatedString {
    val tokenRe = Regex("""(`[^`]+`|\*\*[^*]+\*\*|\*[^*]+\*|\[([^\]]+)\]\(([^)]+)\))""")
    var last = 0
    for (match in tokenRe.findAll(text)) {
        if (match.range.first > last) {
            append(text.substring(last, match.range.first))
        }
        val tok = match.value
        when {
            tok.startsWith("`") && tok.endsWith("`") && tok.length > 2 -> {
                val start = length
                append(" ${tok.substring(1, tok.length - 1)} ")
                addStyle(
                    SpanStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        background = codeBg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    start,
                    length,
                )
            }
            tok.startsWith("**") && tok.endsWith("**") && tok.length > 4 -> {
                val start = length
                append(tok.substring(2, tok.length - 2))
                addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, length)
            }
            tok.startsWith("*") && tok.endsWith("*") && tok.length > 2 -> {
                val start = length
                append(tok.substring(1, tok.length - 1))
                addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, length)
            }
            tok.startsWith("[") -> {
                val label = match.groupValues[2]
                val url = match.groupValues[3]
                val start = length
                append(label)
                addStyle(
                    SpanStyle(
                        color = linkColor,
                        textDecoration = TextDecoration.Underline,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    start,
                    length,
                )
                addStringAnnotation("URL", url, start, length)
            }
            else -> append(tok)
        }
        last = match.range.last + 1
    }
    if (last < text.length) {
        append(text.substring(last))
    }
}

@Composable
fun BookMarkdownBlockView(
    block: MdBlock,
    repository: LearningRepository,
    isOnline: Boolean,
    modifier: Modifier = Modifier,
) {
    val brutal = LocalBrutalPalette.current

    when (block) {
        is MdBlock.Heading -> {
            val style = when (block.level) {
                2 -> MaterialTheme.typography.headlineMedium
                3 -> MaterialTheme.typography.titleLarge
                else -> MaterialTheme.typography.titleMedium
            }
            Text(
                text = block.text,
                style = style,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = modifier.padding(top = 12.dp, bottom = 4.dp),
            )
        }

        is MdBlock.Paragraph -> {
            InlineMarkdownText(raw = block.text, modifier = modifier)
        }

        is MdBlock.Quote -> {
            val qShape = RoundedCornerShape(12.dp)
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .clip(qShape)
                    .background(brutal.highlight.copy(alpha = 0.28f))
                    .border(1.dp, brutal.border, qShape)
                    .padding(12.dp),
            ) {
                InlineMarkdownText(
                    raw = block.text,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        is MdBlock.BulletList -> {
            Column(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                block.items.forEachIndexed { idx, item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (block.ordered) "${idx + 1}." else "•",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        InlineMarkdownText(
                            raw = item,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        is MdBlock.Table -> {
            val tShape = RoundedCornerShape(12.dp)
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .clip(tShape)
                    .horizontalScroll(rememberScrollState())
                    .border(1.dp, brutal.border, tShape),
            ) {
                if (block.header.isNotEmpty()) {
                    Row(modifier = Modifier.background(brutal.sand)) {
                        block.header.forEach { cell ->
                            Box(
                                modifier = Modifier
                                    .width(140.dp)
                                    .border(0.5.dp, brutal.border)
                                    .padding(8.dp),
                            ) {
                                InlineMarkdownText(
                                    raw = cell,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
                block.rows.forEach { row ->
                    Row(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                        row.forEach { cell ->
                            Box(
                                modifier = Modifier
                                    .width(140.dp)
                                    .border(0.5.dp, brutal.border)
                                    .padding(8.dp),
                            ) {
                                InlineMarkdownText(
                                    raw = cell,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        }

        is MdBlock.ImageRef -> {
            BundledBookImage(
                src = block.src,
                alt = block.alt,
                repository = repository,
                modifier = modifier,
            )
        }

        is MdBlock.CodeBlock -> {
            BookCodeBlockCard(
                block = block,
                repository = repository,
                isOnline = isOnline,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun BundledBookImage(
    src: String,
    alt: String,
    repository: LearningRepository,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val brutal = LocalBrutalPalette.current
    val cleanSrc = src.removePrefix("./").removePrefix("/")
    val isSvg = cleanSrc.endsWith(".svg", ignoreCase = true)

    var bitmap by remember(cleanSrc) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(cleanSrc) {
        if (!isSvg) {
            bitmap = repository.loadBookBitmap(cleanSrc)
        }
    }

    BrutalCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = Color.White,
        shadowOffset = 0.dp,
        contentPadding = PaddingValues(12.dp),
    ) {
        if (isSvg) {
            val svgRequest = remember(cleanSrc, context) {
                ImageRequest.Builder(context)
                    .data("file:///android_asset/book/$cleanSrc")
                    .decoderFactory(SvgDecoder.Factory())
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = svgRequest,
                contentDescription = alt,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
            )
        } else if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = alt,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(brutal.sand)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = alt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = alt,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF5D5346),
        )
    }
}

@Composable
private fun BookCodeBlockCard(
    block: MdBlock.CodeBlock,
    repository: LearningRepository,
    isOnline: Boolean,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var resolvedCode by remember(block) { mutableStateOf(block.code ?: "// Loading listing...") }
    var includeError by remember(block) { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf(false) }
    var runResult by remember { mutableStateOf<RunResult?>(null) }

    LaunchedEffect(block.includePath, block.includeSuffix) {
        val incPath = block.includePath ?: return@LaunchedEffect
        val res = repository.resolveBookListing(incPath, block.includeSuffix)
        res.onSuccess { text ->
            resolvedCode = text
            includeError = null
        }.onFailure {
            includeError = "Listing not cached locally yet (${incPath.substringAfterLast('/')}). Go online or download the Offline Study Pack."
            resolvedCode = "// $incPath (connect once or download Offline Study Pack)"
        }
    }

    val isRunnable = block.lang.isEmpty() ||
        block.lang.contains("rust", ignoreCase = true) ||
        block.lang.contains("should_panic") ||
        block.lang.contains("no_run")

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RustCodeEditor(
            code = resolvedCode,
            onCodeChange = { resolvedCode = it },
            title = block.filename ?: block.lang.ifEmpty { "rust" },
            minHeight = 76.dp,
            maxHeight = 280.dp,
            readOnly = false,
            showQuickKeys = false,
            isOnline = isOnline,
            isRunning = running,
            runLabel = "Run",
            onRun = if (isRunnable && includeError == null) {
                {
                    scope.launch {
                        running = true
                        runResult = repository.runPlaygroundCode(resolvedCode, "stable", "debug")
                        running = false
                    }
                }
            } else {
                null
            },
        )
        if (includeError != null) {
            Text(
                text = includeError!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        runResult?.let { r ->
            RustOutputConsole(
                stdout = r.stdout,
                stderr = r.stderr,
                passed = if (r.offlineError) null else r.success,
                offlineError = r.offlineError,
            )
        }
    }
}
