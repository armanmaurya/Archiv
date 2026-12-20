package com.armanmaurya.archiv.feature.documents.components

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import com.armanmaurya.archiv.feature.viewer.core.imageHero
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.filled.GetApp
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import com.armanmaurya.archiv.core.format.DocumentFormat
import com.armanmaurya.archiv.core.thumbnail.DocumentThumbnailRequest
import com.armanmaurya.archiv.domain.model.Document
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal data class DocumentCardActions(
    val enabled: Boolean,
    val onOpen: () -> Unit,
    val onOpenWith: () -> Unit,
    val onShare: () -> Unit,
    val onExport: () -> Unit,
    val onDelete: () -> Unit,
    val onEditTags: () -> Unit,
    val onRename: () -> Unit,
    val onTagClick: (String) -> Unit,
    val selectedTags: List<String>
)

@Composable
internal fun FormatGridCard(
    document: Document,
    actions: DocumentCardActions,
    modifier: Modifier = Modifier
) {
    when (document.format) {
        DocumentFormat.PDF -> PdfGridCard(document, actions, modifier)
        DocumentFormat.IMAGE -> ImageGridCard(document, actions, modifier)
        DocumentFormat.AUDIO -> AudioGridCard(document, actions, modifier)
        DocumentFormat.ARCHIVE -> ArchiveGridCard(document, actions, modifier)
        DocumentFormat.TEXT -> TextGridCard(document, actions, modifier)
        DocumentFormat.OTHER -> OtherGridCard(document, actions, modifier)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PdfGridCard(
    document: Document,
    actions: DocumentCardActions,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(18.dp)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.8f))
            .clip(cardShape)
            .combinedClickable(
                enabled = actions.enabled,
                onClick = actions.onOpen,
                onLongClick = actions.onOpenWith
            ),
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.707f) // Tall A4 portrait ratio
            ) {
                DocumentThumbnail(
                    document = document,
                    modifier = Modifier.fillMaxSize(),
                    showFallbackLabel = false
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Text(
                    text = formatDisplayName(document.fileName),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                TagRow(
                    tags = document.tags,
                    maxVisible = 2,
                    onTagClick = actions.onTagClick,
                    selectedTags = actions.selectedTags,
                    modifier = Modifier.padding(top = 6.dp)
                )
                CardMetaFooter(
                    document = document,
                    actions = actions,
                    badgeContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    badgeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun ImageGridCard(
    document: Document,
    actions: DocumentCardActions,
    modifier: Modifier = Modifier
) {
    // Rounded like DocumentThumbnail's 12dp clip; squares off as it flies into the viewer.
    val heroModifier = Modifier.imageHero(
        key = "image-hero-${document.filePath}",
        restCorner = 12.dp,
        otherEndCorner = 0.dp
    )

    val cardShape = RoundedCornerShape(22.dp)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.8f))
            .clip(cardShape)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = actions.enabled,
                onClick = actions.onOpen,
                onLongClick = actions.onOpenWith
            ),
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f) // Square photo-first card
            ) {
                DocumentThumbnail(
                    document = document,
                    modifier = heroModifier.fillMaxSize(),
                    showFallbackLabel = false
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = formatDisplayName(document.fileName),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                TagRow(
                    tags = document.tags,
                    maxVisible = 2,
                    onTagClick = actions.onTagClick,
                    selectedTags = actions.selectedTags,
                    modifier = Modifier.padding(top = 6.dp)
                )
                CardMetaFooter(
                    document = document,
                    actions = actions,
                    badgeContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f),
                    badgeContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AudioGridCard(
    document: Document,
    actions: DocumentCardActions,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(26.dp)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.8f))
            .clip(cardShape)
            .combinedClickable(
                enabled = actions.enabled,
                onClick = actions.onOpen,
                onLongClick = actions.onOpenWith
            ),
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Text(
                text = formatDisplayName(document.fileName),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            TagRow(
                tags = document.tags,
                maxVisible = 2,
                onTagClick = actions.onTagClick,
                selectedTags = actions.selectedTags,
                modifier = Modifier.padding(top = 6.dp)
            )
            CardMetaFooter(
                document = document,
                actions = actions,
                badgeContainerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                badgeContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                buttonColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ArchiveGridCard(
    document: Document,
    actions: DocumentCardActions,
    modifier: Modifier = Modifier
) {
    // Stacked bundle silhouette: two narrower layers tucked behind the top edge
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .height(6.dp)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.89f)
                .height(7.dp)
                .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
        )
        val cardShape = RoundedCornerShape(20.dp)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = spring(dampingRatio = 0.8f))
                .clip(cardShape)
                .combinedClickable(
                    enabled = actions.enabled,
                    onClick = actions.onOpen,
                    onLongClick = actions.onOpenWith
                ),
            shape = cardShape,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Text(
                    text = formatDisplayName(document.fileName),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                TagRow(
                    tags = document.tags,
                    maxVisible = 2,
                    onTagClick = actions.onTagClick,
                    selectedTags = actions.selectedTags,
                    modifier = Modifier.padding(top = 6.dp)
                )
                CardMetaFooter(
                    document = document,
                    actions = actions,
                    badgeContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    badgeContentColor = MaterialTheme.colorScheme.primary,
                    buttonColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TextGridCard(
    document: Document,
    actions: DocumentCardActions,
    modifier: Modifier = Modifier
) {
    val ext = document.fileName.substringAfterLast('.', "").lowercase()
    val isCsv = ext == "csv" || ext == "tsv"
    val isMarkdown = ext == "md" || ext == "markdown"
    val isCodeLike = ext == "json" || ext == "xml" || ext == "log"

    var snippet by remember(document.filePath, document.modifiedAtMillis) {
        mutableStateOf<String?>(null)
    }
    LaunchedEffect(document.filePath, document.modifiedAtMillis) {
        snippet = readFileSnippetPreview(document.filePath)
    }

    val cardShape = RoundedCornerShape(18.dp)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.8f))
            .clip(cardShape)
            .combinedClickable(
                enabled = actions.enabled,
                onClick = actions.onOpen,
                onLongClick = actions.onOpenWith
            ),
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            if (!snippet.isNullOrBlank()) {
                if (isCsv) {
                    MiniCsvPreview(
                        snippet = snippet.orEmpty(),
                        delimiter = if (ext == "tsv") '\t' else ','
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        if (isMarkdown || isCodeLike) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                            )
                        }
                        Text(
                            text = snippet.orEmpty(),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = if (isCodeLike) FontFamily.Monospace else FontFamily.Default
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Text(
                text = formatDisplayName(document.fileName),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            TagRow(
                tags = document.tags,
                maxVisible = 2,
                onTagClick = actions.onTagClick,
                selectedTags = actions.selectedTags,
                modifier = Modifier.padding(top = 6.dp)
            )
            CardMetaFooter(
                document = document,
                actions = actions,
                badgeContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                badgeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OtherGridCard(
    document: Document,
    actions: DocumentCardActions,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(16.dp)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.8f))
            .clip(cardShape)
            .combinedClickable(
                enabled = actions.enabled,
                onClick = actions.onOpen,
                onLongClick = actions.onOpenWith
            ),
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Text(
                text = formatDisplayName(document.fileName),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            TagRow(
                tags = document.tags,
                maxVisible = 2,
                onTagClick = actions.onTagClick,
                selectedTags = actions.selectedTags,
                modifier = Modifier.padding(top = 6.dp)
            )
            CardMetaFooter(
                document = document,
                actions = actions,
                badgeContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                badgeContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun MiniCsvPreview(
    snippet: String,
    delimiter: Char
) {
    val rows = remember(snippet, delimiter) {
        snippet.lineSequence()
            .filter { it.isNotBlank() }
            .take(3)
            .map { line -> line.split(delimiter).take(3).map { it.trim().removeSurrounding("\"") } }
            .toList()
    }
    if (rows.isEmpty()) return

    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(0.5.dp, borderColor, RoundedCornerShape(10.dp))
    ) {
        rows.forEachIndexed { rowIndex, cells ->
            val bg = if (rowIndex == 0) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bg)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                cells.forEach { cell ->
                    Text(
                        text = cell.ifBlank { "—" },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (rowIndex == 0) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (rowIndex == 0) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FormatBadgePill(
    label: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = label,
        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = modifier
    )
}

@Composable
private fun CardMetaFooter(
    document: Document,
    actions: DocumentCardActions,
    badgeContainerColor: Color,
    badgeContentColor: Color,
    modifier: Modifier = Modifier,
    buttonColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FormatBadgePill(label = extensionLabel(document))
                Text(
                    text = formatFileSize(document.fileSizeBytes),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = formatTimestamp(document.modifiedAtMillis),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DocumentOverflowMenu(
            onOpenWith = actions.onOpenWith,
            onShare = actions.onShare,
            onExport = actions.onExport,
            onEditTags = actions.onEditTags,
            onRename = actions.onRename,
            onDelete = actions.onDelete,
            enabled = actions.enabled,
            buttonColor = buttonColor
        )
    }
}

private fun extensionLabel(document: Document): String {
    return extractExtension(document.fileName)
        .uppercase()
        .take(8)
        .ifBlank { document.format.displayLabel.uppercase() }
}

private suspend fun readFileSnippetPreview(filePath: String): String? = withContext(Dispatchers.IO) {
    if (filePath.isBlank() || filePath.startsWith("content://")) return@withContext null
    runCatching {
        val file = if (filePath.startsWith("file://")) File(filePath.removePrefix("file://")) else File(filePath)
        if (!file.exists() || !file.isFile || file.length() == 0L) return@withContext null
        val buffer = ByteArray(minOf(640, file.length().toInt()))
        file.inputStream().use { stream ->
            val read = stream.read(buffer)
            if (read <= 0) return@withContext null
            String(buffer, 0, read, Charsets.UTF_8)
                .replace("\r\n", "\n")
                .lineSequence()
                .take(5)
                .joinToString("\n")
                .trim()
                .takeIf { it.isNotEmpty() }
        }
    }.getOrNull()
}
