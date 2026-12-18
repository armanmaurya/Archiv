package com.armanmaurya.archiv.feature.documents.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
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
    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.8f))
            .combinedClickable(
                enabled = actions.enabled,
                onClick = actions.onOpen,
                onLongClick = actions.onOpenWith
            ),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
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
                FormatBadgePill(
                    label = extensionLabel(document),
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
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
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${formatFileSize(document.fileSizeBytes)} • ${formatTimestamp(document.modifiedAtMillis)}",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TagRow(
                    tags = document.tags,
                    maxVisible = 2,
                    onTagClick = actions.onTagClick,
                    selectedTags = actions.selectedTags,
                    modifier = Modifier.padding(top = 6.dp)
                )
                CardActionRow(
                    actions = actions,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ImageGridCard(
    document: Document,
    actions: DocumentCardActions,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.8f))
            .combinedClickable(
                enabled = actions.enabled,
                onClick = actions.onOpen,
                onLongClick = actions.onOpenWith
            ),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(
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
                    modifier = Modifier.fillMaxSize(),
                    showFallbackLabel = false
                )
                FormatBadgePill(
                    label = extensionLabel(document),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f),
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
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
                Text(
                    text = formatFileSize(document.fileSizeBytes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TagRow(
                    tags = document.tags,
                    maxVisible = 2,
                    onTagClick = actions.onTagClick,
                    selectedTags = actions.selectedTags,
                    modifier = Modifier.padding(top = 6.dp)
                )
                CardActionRow(
                    actions = actions,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AudioGridCard(
    document: Document,
    actions: DocumentCardActions,
    modifier: Modifier = Modifier
) {
    val artShape = MaterialShapes.Cookie9Sided.toShape()
    val model = remember(document.id, document.filePath, document.modifiedAtMillis, document.format) {
        DocumentThumbnailRequest(
            id = document.id,
            filePath = document.filePath,
            fileName = document.fileName,
            modifiedAtMillis = document.modifiedAtMillis,
            format = document.format,
            targetWidthPx = 192,
            targetHeightPx = 192
        )
    }
    val painter = rememberAsyncImagePainter(model = model)
    val state by painter.state.collectAsState()

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.8f))
            .combinedClickable(
                enabled = actions.enabled,
                onClick = actions.onOpen,
                onLongClick = actions.onOpenWith
            ),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(artShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    if (state is AsyncImagePainter.State.Success) {
                        Image(
                            painter = painter,
                            contentDescription = "Audio thumbnail",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = extensionLabel(document),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    FormatBadgePill(
                        label = extensionLabel(document),
                        containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatDisplayName(document.fileName),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Expressive waveform strip hinting at audio playback
            WaveformStrip(
                seed = document.fileName.hashCode(),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 6.dp)
                    .height(16.dp)
            )

            Text(
                text = "${formatFileSize(document.fileSizeBytes)} • ${formatTimestamp(document.modifiedAtMillis)}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TagRow(
                tags = document.tags,
                maxVisible = 2,
                onTagClick = actions.onTagClick,
                selectedTags = actions.selectedTags,
                modifier = Modifier.padding(top = 6.dp)
            )
            CardActionRow(
                actions = actions,
                modifier = Modifier.padding(top = 8.dp),
                buttonColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ArchiveGridCard(
    document: Document,
    actions: DocumentCardActions,
    modifier: Modifier = Modifier
) {
    val badgeShape = MaterialShapes.Clover4Leaf.toShape()

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.8f))
            .combinedClickable(
                enabled = actions.enabled,
                onClick = actions.onOpen,
                onLongClick = actions.onOpenWith
            ),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Subtle top accent strip evoking an archive folder tab
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(badgeShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderZip,
                            contentDescription = extensionLabel(document),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        FormatBadgePill(
                            label = extensionLabel(document),
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatFileSize(document.fileSizeBytes),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = formatDisplayName(document.fileName),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = formatTimestamp(document.modifiedAtMillis),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TagRow(
                    tags = document.tags,
                    maxVisible = 2,
                    onTagClick = actions.onTagClick,
                    selectedTags = actions.selectedTags,
                    modifier = Modifier.padding(top = 6.dp)
                )
                CardActionRow(
                    actions = actions,
                    modifier = Modifier.padding(top = 8.dp),
                    buttonColor = MaterialTheme.colorScheme.surfaceContainerHighest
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

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.8f))
            .combinedClickable(
                enabled = actions.enabled,
                onClick = actions.onOpen,
                onLongClick = actions.onOpenWith
            ),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (isCsv) Icons.Outlined.TableChart else Icons.Outlined.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                FormatBadgePill(
                    label = extensionLabel(document),
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = formatFileSize(document.fileSizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!snippet.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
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
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = formatDisplayName(document.fileName),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = formatTimestamp(document.modifiedAtMillis),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TagRow(
                tags = document.tags,
                maxVisible = 2,
                onTagClick = actions.onTagClick,
                selectedTags = actions.selectedTags,
                modifier = Modifier.padding(top = 6.dp)
            )
            CardActionRow(
                actions = actions,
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
    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.8f))
            .combinedClickable(
                enabled = actions.enabled,
                onClick = actions.onOpen,
                onLongClick = actions.onOpenWith
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.InsertDriveFile,
                        contentDescription = extensionLabel(document),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    FormatBadgePill(
                        label = extensionLabel(document),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatFileSize(document.fileSizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = formatDisplayName(document.fileName),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = formatTimestamp(document.modifiedAtMillis),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TagRow(
                tags = document.tags,
                maxVisible = 2,
                onTagClick = actions.onTagClick,
                selectedTags = actions.selectedTags,
                modifier = Modifier.padding(top = 6.dp)
            )
            CardActionRow(
                actions = actions,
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
private fun WaveformStrip(
    seed: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    val barCount = 18
    val heights = remember(seed) {
        val positive = (seed and Int.MAX_VALUE)
        List(barCount) { idx ->
            val hash = ((positive + idx * 37) * 2654435761L).toInt()
            0.28f + ((hash and 0xFF) / 255f) * 0.72f
        }
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        heights.forEach { fraction ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(fraction)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
private fun FormatBadgePill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        contentColor = contentColor
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun CardActionRow(
    actions: DocumentCardActions,
    modifier: Modifier = Modifier,
    buttonColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledTonalIconButton(
            onClick = actions.onShare,
            enabled = actions.enabled,
            modifier = Modifier.size(34.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = buttonColor)
        ) {
            Icon(
                Icons.Filled.Share,
                contentDescription = "Share",
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FilledTonalIconButton(
            onClick = actions.onExport,
            enabled = actions.enabled,
            modifier = Modifier.size(34.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = buttonColor)
        ) {
            Icon(
                Icons.Filled.GetApp,
                contentDescription = "Export",
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FilledTonalIconButton(
            onClick = actions.onEditTags,
            enabled = actions.enabled,
            modifier = Modifier.size(34.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = buttonColor)
        ) {
            Icon(
                Icons.Filled.LocalOffer,
                contentDescription = "Tags",
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DocumentOverflowMenu(
            onOpenWith = actions.onOpenWith,
            onRename = actions.onRename,
            onDelete = actions.onDelete,
            enabled = actions.enabled,
            buttonColor = buttonColor
        )
    }
}

private fun extensionLabel(document: Document): String {
    return document.fileName.substringAfterLast('.', "")
        .uppercase()
        .take(6)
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
