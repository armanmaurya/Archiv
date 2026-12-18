package com.armanmaurya.archiv.feature.viewer.markdown

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.armanmaurya.archiv.feature.viewer.components.TopBar
import com.armanmaurya.archiv.feature.viewer.core.ViewerActions
import com.armanmaurya.archiv.feature.viewer.text.TextViewerViewModel
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MarkdownViewerScreen(
    uri: Uri,
    title: String,
    mimeType: String,
    isExternal: Boolean,
    onBackClick: () -> Unit,
    viewModel: TextViewerViewModel = koinViewModel()
) {
    val context = LocalContext.current
    var showRaw by remember { mutableStateOf(false) }

    LaunchedEffect(uri, title, isExternal) {
        viewModel.load(uri = uri, title = title, isExternal = isExternal)
    }

    val blocks = remember(viewModel.content, showRaw) {
        if (showRaw || viewModel.content.isEmpty()) emptyList() else MarkdownParser.parse(viewModel.content)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopBar(
                title = title,
                onBackClick = onBackClick,
                actions = {
                    if (viewModel.isExternalDocument && !viewModel.isAlreadySaved) {
                        if (viewModel.isSaving) {
                            LoadingIndicator(
                                modifier = Modifier
                                    .size(24.dp)
                                    .padding(4.dp),
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            IconButton(
                                onClick = {
                                    viewModel.saveExternalDocument(uri) {
                                        Toast.makeText(context, "Saved to Archiv", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shapes = IconButtonDefaults.shapes()
                            ) {
                                Icon(Icons.Default.Save, contentDescription = "Save to Archiv", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    FilledTonalIconToggleButton(
                        checked = showRaw,
                        onCheckedChange = { showRaw = it },
                        shapes = IconButtonDefaults.toggleableShapes()
                    ) {
                        Icon(
                            imageVector = if (showRaw) Icons.AutoMirrored.Filled.Article else Icons.Default.Code,
                            contentDescription = if (showRaw) "Show rendered Markdown" else "Show raw source"
                        )
                    }
                    IconButton(
                        onClick = { ViewerActions.shareDocument(context, uri, mimeType, "Share Markdown") },
                        shapes = IconButtonDefaults.shapes()
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                viewModel.isLoading -> {
                    LoadingIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                viewModel.isError -> {
                    Text(
                        text = "Unable to read Markdown file",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                else -> {
                    SelectionContainer {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (viewModel.isTruncated) {
                                Text(
                                    text = "Showing first 1.5 MB of this file.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (showRaw) {
                                Text(
                                    text = viewModel.content,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            } else {
                                MarkdownBlockList(blocks = blocks)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownBlockList(blocks: List<MarkdownBlock>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        blocks.forEach { block ->
            MarkdownBlockItem(block)
        }
    }
}

@Composable
private fun MarkdownBlockItem(block: MarkdownBlock) {
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val linkColor = MaterialTheme.colorScheme.primary

    when (block) {
        is MarkdownBlock.Heading -> {
            val style = when (block.level) {
                1 -> MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                2 -> MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                3 -> MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                4 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                else -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
            }
            Text(
                text = rememberSpans(block.spans, codeBg, linkColor),
                style = style,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = if (block.level <= 2) 6.dp else 2.dp)
            )
            if (block.level == 1) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        is MarkdownBlock.Paragraph -> {
            Text(
                text = rememberSpans(block.spans, codeBg, linkColor),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        is MarkdownBlock.CodeBlock -> {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    if (!block.language.isNullOrBlank()) {
                        Text(
                            text = block.language,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                    Text(
                        text = block.code,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    )
                }
            }
        }

        is MarkdownBlock.BlockQuote -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(8.dp))
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp))
                )
                Box(modifier = Modifier.padding(12.dp)) {
                    MarkdownBlockList(blocks = block.blocks)
                }
            }
        }

        is MarkdownBlock.BulletList -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                block.items.forEach { itemBlocks ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 6.dp, end = 10.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            MarkdownBlockList(blocks = itemBlocks)
                        }
                    }
                }
            }
        }

        is MarkdownBlock.OrderedList -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                block.items.forEachIndexed { idx, itemBlocks ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "${block.startNumber + idx}.",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp, end = 8.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            MarkdownBlockList(blocks = itemBlocks)
                        }
                    }
                }
            }
        }

        is MarkdownBlock.Table -> {
            val borderColor = MaterialTheme.colorScheme.outlineVariant
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            ) {
                if (block.headers.isNotEmpty()) {
                    Row(
                        modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        block.headers.forEach { cell ->
                            TableCellText(
                                text = rememberSpans(cell, codeBg, linkColor),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                borderColor = borderColor
                            )
                        }
                    }
                }
                block.rows.forEach { row ->
                    Row {
                        row.forEach { cell ->
                            TableCellText(
                                text = rememberSpans(cell, codeBg, linkColor),
                                style = MaterialTheme.typography.bodyMedium,
                                borderColor = borderColor
                            )
                        }
                    }
                }
            }
        }

        MarkdownBlock.Divider -> {
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

@Composable
private fun TableCellText(
    text: AnnotatedString,
    style: TextStyle,
    borderColor: Color
) {
    Text(
        text = text,
        style = style,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .width(150.dp)
            .border(0.5.dp, borderColor)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    )
}

@Composable
private fun rememberSpans(
    spans: List<MarkdownSpan>,
    codeBackground: Color,
    linkColor: Color
): AnnotatedString {
    return remember(spans, codeBackground, linkColor) {
        buildAnnotatedString {
            appendMarkdownSpans(spans, codeBackground, linkColor)
        }
    }
}

private fun AnnotatedString.Builder.appendMarkdownSpans(
    spans: List<MarkdownSpan>,
    codeBackground: Color,
    linkColor: Color
) {
    for (span in spans) {
        when (span) {
            is MarkdownSpan.Text -> append(span.value)
            is MarkdownSpan.Bold -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                appendMarkdownSpans(span.children, codeBackground, linkColor)
            }
            is MarkdownSpan.Italic -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                appendMarkdownSpans(span.children, codeBackground, linkColor)
            }
            is MarkdownSpan.Code -> withStyle(
                SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    background = codeBackground
                )
            ) {
                append(" ${span.value} ")
            }
            is MarkdownSpan.Link -> withLink(
                LinkAnnotation.Url(
                    url = span.url,
                    styles = TextLinkStyles(
                        style = SpanStyle(
                            color = linkColor,
                            textDecoration = TextDecoration.Underline
                        )
                    )
                )
            ) {
                appendMarkdownSpans(span.children, codeBackground, linkColor)
            }
        }
    }
}
