package com.armanmaurya.archiv.feature.documents.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.GetApp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.ui.res.stringResource
import android.net.Uri
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import com.armanmaurya.archiv.R
import com.armanmaurya.archiv.core.format.DocumentFormat
import com.armanmaurya.archiv.core.thumbnail.DocumentThumbnailRequest
import com.armanmaurya.archiv.core.thumbnail.ThumbnailMemoryKeys
import com.armanmaurya.archiv.core.thumbnail.rememberCachedThumbnailPainter
import com.armanmaurya.archiv.domain.model.Document
import com.armanmaurya.archiv.feature.viewer.core.imageHero
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlin.math.ln
import kotlin.math.pow

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DocumentItem(
    document: Document,
    actionEnabled: Boolean,
    compact: Boolean = false,
    onOpen: () -> Unit,
    onOpenWith: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
    onEditTags: () -> Unit,
    onRename: () -> Unit = {},
    onTagClick: (String) -> Unit = {},
    selectedTags: List<String> = emptyList(),
    modifier: Modifier = Modifier
) {
    if (compact) {
        FormatGridCard(
            document = document,
            actions = DocumentCardActions(
                enabled = actionEnabled,
                onOpen = onOpen,
                onOpenWith = onOpenWith,
                onShare = onShare,
                onExport = onExport,
                onDelete = onDelete,
                onEditTags = onEditTags,
                onRename = onRename,
                onTagClick = onTagClick,
                selectedTags = selectedTags
            ),
            modifier = modifier
        )
        return
    }

    if (document.format == DocumentFormat.AUDIO) {
        AudioListItem(
            document = document,
            actionEnabled = actionEnabled,
            onOpen = onOpen,
            onOpenWith = onOpenWith,
            onShare = onShare,
            onExport = onExport,
            onDelete = onDelete,
            onEditTags = onEditTags,
            onRename = onRename,
            onTagClick = onTagClick,
            selectedTags = selectedTags,
            modifier = modifier
        )
        return
    }

    if (document.format == DocumentFormat.ARCHIVE ||
        document.format == DocumentFormat.TEXT ||
        document.format == DocumentFormat.OTHER
    ) {
        FileManagerListItem(
            document = document,
            actionEnabled = actionEnabled,
            onOpen = onOpen,
            onOpenWith = onOpenWith,
            onShare = onShare,
            onExport = onExport,
            onDelete = onDelete,
            onEditTags = onEditTags,
            onRename = onRename,
            onTagClick = onTagClick,
            selectedTags = selectedTags,
            modifier = modifier
        )
        return
    }

    val cardShape = RoundedCornerShape(12.dp)
    val isImage = document.format == DocumentFormat.IMAGE
    val clickModifier = if (isImage) {
        Modifier.combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            enabled = actionEnabled,
            onClick = onOpen,
            onLongClick = onOpenWith
        )
    } else {
        Modifier.combinedClickable(
            enabled = actionEnabled,
            onClick = onOpen,
            onLongClick = onOpenWith
        )
    }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.8f))
            .clip(cardShape)
            .then(clickModifier),
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        run {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                val thumbnailHeroModifier = if (isImage) {
                    Modifier.imageHero(
                        key = "image-hero-${document.filePath}",
                        restCorner = 12.dp,
                        otherEndCorner = 0.dp
                    )
                } else {
                    Modifier
                }
                DocumentThumbnail(
                    document = document,
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(1f / 1.414f) // A4 aspect ratio (1 : √2)
                        .then(thumbnailHeroModifier)
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 10.dp)
                ) {
                    Text(
                        text = formatDisplayName(document.fileName),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold
                        )
                    )
                    val extLabel = remember(document.fileName, document.format) {
                        extractExtension(document.fileName)
                            .uppercase()
                            .take(8)
                            .ifBlank { document.format.displayLabel.uppercase() }
                    }
                    Text(
                        text = "$extLabel • ${formatFileSize(document.fileSizeBytes)} • ${formatTimestamp(document.modifiedAtMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TagRow(
                        tags = document.tags,
                        maxVisible = 3,
                        onTagClick = onTagClick,
                        selectedTags = selectedTags,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconButton(
                            onClick = onShare,
                            enabled = actionEnabled,
                            modifier = Modifier.size(34.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        ) {
                            Icon(
                                Icons.Filled.Share,
                                contentDescription = "Share",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalIconButton(
                            onClick = onEditTags,
                            enabled = actionEnabled,
                            modifier = Modifier.size(34.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        ) {
                            Icon(
                                Icons.Filled.LocalOffer,
                                contentDescription = "Tags",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DocumentOverflowMenu(
                            onOpenWith = onOpenWith,
                            onExport = onExport,
                            onRename = onRename,
                            onDelete = onDelete,
                            enabled = actionEnabled
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AudioListItem(
    document: Document,
    actionEnabled: Boolean,
    onOpen: () -> Unit,
    onOpenWith: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
    onEditTags: () -> Unit,
    onRename: () -> Unit,
    onTagClick: (String) -> Unit,
    selectedTags: List<String>,
    modifier: Modifier = Modifier
) {
    val extLabel = remember(document.fileName, document.format) {
        extractExtension(document.fileName)
            .uppercase()
            .take(8)
            .ifBlank { document.format.displayLabel.uppercase() }
    }
    val model = remember(document.id, document.filePath, document.modifiedAtMillis, document.format) {
        DocumentThumbnailRequest(
            id = document.id,
            filePath = document.filePath,
            fileName = document.fileName,
            modifiedAtMillis = document.modifiedAtMillis,
            format = document.format,
            targetWidthPx = 144,
            targetHeightPx = 144
        )
    }
    val painter = rememberAsyncImagePainter(model = model)
    val state by painter.state.collectAsState()

    val cardShape = RoundedCornerShape(12.dp)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.8f))
            .clip(cardShape)
            .combinedClickable(
                enabled = actionEnabled,
                onClick = onOpen,
                onLongClick = onOpenWith
            ),
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (state is AsyncImagePainter.State.Success) {
                    Image(
                        painter = painter,
                        contentDescription = "Audio artwork",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.AudioFile,
                        contentDescription = extLabel,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = formatDisplayName(document.fileName),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$extLabel • ${formatFileSize(document.fileSizeBytes)} • ${formatTimestamp(document.modifiedAtMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                TagRow(
                    tags = document.tags,
                    maxVisible = 2,
                    onTagClick = onTagClick,
                    selectedTags = selectedTags,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            DocumentOverflowMenu(
                onOpenWith = onOpenWith,
                onShare = onShare,
                onExport = onExport,
                onEditTags = onEditTags,
                onRename = onRename,
                onDelete = onDelete,
                enabled = actionEnabled
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileManagerListItem(
    document: Document,
    actionEnabled: Boolean,
    onOpen: () -> Unit,
    onOpenWith: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
    onEditTags: () -> Unit,
    onRename: () -> Unit,
    onTagClick: (String) -> Unit,
    selectedTags: List<String>,
    modifier: Modifier = Modifier
) {
    val ext = remember(document.fileName) { extractExtension(document.fileName) }
    val extLower = ext.lowercase()
    val extLabel = remember(ext, document.format) {
        ext.uppercase().take(8).ifBlank { document.format.displayLabel.uppercase() }
    }
    val (icon, iconBg, iconTint) = when (document.format) {
        DocumentFormat.ARCHIVE -> Triple(
            Icons.Outlined.FolderZip,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        DocumentFormat.TEXT -> Triple(
            if (extLower == "csv" || extLower == "tsv") Icons.Outlined.TableChart else Icons.Outlined.Description,
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        else -> Triple(
            Icons.AutoMirrored.Outlined.InsertDriveFile,
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    val cardShape = RoundedCornerShape(12.dp)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.8f))
            .clip(cardShape)
            .combinedClickable(
                enabled = actionEnabled,
                onClick = onOpen,
                onLongClick = onOpenWith
            ),
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = extLabel,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = formatDisplayName(document.fileName),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$extLabel • ${formatFileSize(document.fileSizeBytes)} • ${formatTimestamp(document.modifiedAtMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                TagRow(
                    tags = document.tags,
                    maxVisible = 2,
                    onTagClick = onTagClick,
                    selectedTags = selectedTags,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            DocumentOverflowMenu(
                onOpenWith = onOpenWith,
                onShare = onShare,
                onExport = onExport,
                onEditTags = onEditTags,
                onRename = onRename,
                onDelete = onDelete,
                enabled = actionEnabled
            )
        }
    }
}

@Composable
internal fun TagRow(
    tags: List<String>,
    maxVisible: Int,
    onTagClick: (String) -> Unit = {},
    selectedTags: List<String> = emptyList(),
    modifier: Modifier = Modifier
) {
    if (tags.isEmpty()) return
    val visibleTags = tags.take(maxVisible)
    val hiddenCount = tags.size - visibleTags.size
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        visibleTags.forEach { tag ->
            TagChip(
                label = tag,
                onClick = { onTagClick(tag) },
                isSelected = tag in selectedTags
            )
        }
        if (hiddenCount > 0) {
            TagChip(label = "+$hiddenCount")
        }
    }
}

@Composable
private fun TagChip(
    label: String,
    onClick: () -> Unit = {},
    isSelected: Boolean = false
) {
    Surface(
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun DocumentOverflowMenu(
    onOpenWith: () -> Unit,
    onShare: (() -> Unit)? = null,
    onExport: (() -> Unit)? = null,
    onEditTags: (() -> Unit)? = null,
    onRename: () -> Unit = {},
    onDelete: () -> Unit = {},
    enabled: Boolean,
    buttonColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { menuExpanded = true },
            enabled = enabled,
            modifier = Modifier.size(34.dp)
        ) {
            Icon(
                Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.document_tags_more_actions),
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            DropdownMenuItem(
                text = { Text("Open with") },
                leadingIcon = {
                    Icon(
                        Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                onClick = {
                    menuExpanded = false
                    onOpenWith()
                }
            )
            if (onShare != null) {
                DropdownMenuItem(
                    text = { Text("Share") },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onShare()
                    }
                )
            }
            if (onExport != null) {
                DropdownMenuItem(
                    text = { Text("Export") },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.GetApp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onExport()
                    }
                )
            }
            if (onEditTags != null) {
                DropdownMenuItem(
                    text = { Text("Tags") },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.LocalOffer,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onEditTags()
                    }
                )
            }
            DropdownMenuItem(
                text = { Text("Rename") },
                leadingIcon = {
                    Icon(
                        Icons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                onClick = {
                    menuExpanded = false
                    onRename()
                }
            )
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Delete",
                        color = MaterialTheme.colorScheme.error
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                },
                onClick = {
                    menuExpanded = false
                    onDelete()
                }
            )
        }
    }
}

@Composable
internal fun DocumentThumbnail(
    document: Document,
    modifier: Modifier = Modifier,
    showFallbackLabel: Boolean = true
) {
    val isSvg = document.mimeType.equals("image/svg+xml", ignoreCase = true) ||
        document.fileName.endsWith(".svg", ignoreCase = true)
    val model: Any = remember(document.id, document.filePath, document.modifiedAtMillis, document.format, isSvg) {
        if (isSvg) {
            if (document.filePath.startsWith("content://") || document.filePath.startsWith("file://")) {
                Uri.parse(document.filePath)
            } else {
                File(document.filePath)
            }
        } else {
            DocumentThumbnailRequest(
                id = document.id,
                filePath = document.filePath,
                fileName = document.fileName,
                modifiedAtMillis = document.modifiedAtMillis,
                format = document.format,
                targetWidthPx = THUMBNAIL_WIDTH_PX,
                targetHeightPx = THUMBNAIL_HEIGHT_PX
            )
        }
    }
    val painter = rememberAsyncImagePainter(model = model)
    val state by painter.state.collectAsState()
    val cachedPainter = rememberCachedThumbnailPainter(document.filePath)
    LaunchedEffect(state, document.filePath) {
        (state as? AsyncImagePainter.State.Success)?.let { success ->
            ThumbnailMemoryKeys.record(document.filePath, success.result.memoryCacheKey)
        }
    }

    val extensionLabel = remember(document.fileName, document.format) {
        extractExtension(document.fileName)
            .uppercase()
            .take(8)
            .ifBlank { document.format.displayLabel }
    }
    val badgeIcon = when (document.format) {
        DocumentFormat.PDF -> Icons.Outlined.PictureAsPdf
        DocumentFormat.IMAGE -> Icons.Outlined.Image
        DocumentFormat.TEXT -> Icons.Outlined.Description
        DocumentFormat.AUDIO -> Icons.Outlined.AudioFile
        DocumentFormat.ARCHIVE -> Icons.Outlined.FolderZip
        DocumentFormat.OTHER -> Icons.AutoMirrored.Outlined.InsertDriveFile
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (state is AsyncImagePainter.State.Success) {
            Image(
                painter = painter,
                contentDescription = "${document.format.displayLabel} thumbnail",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (cachedPainter != null && state !is AsyncImagePainter.State.Error) {
            // Coil's painter starts empty for a frame even on a memory-cache hit; draw the cached
            // bitmap meanwhile so re-entering the screen (e.g. hero back) never flashes the fallback.
            Image(
                painter = cachedPainter,
                contentDescription = "${document.format.displayLabel} thumbnail",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clip(RoundedCornerShape(8.dp)),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = if (showFallbackLabel) extensionLabel else null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(if (showFallbackLabel) 28.dp else 36.dp)
                )
                if (showFallbackLabel) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = extensionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

internal fun formatTimestamp(timestampMillis: Long): String {
    return DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        .format(Date(timestampMillis))
}

private val COMPOUND_EXTENSIONS = listOf(
    ".tar.gz",
    ".tar.bz2",
    ".tar.xz",
    ".tar.zst"
)

internal fun extractExtension(fileName: String): String {
    val lower = fileName.lowercase()
    val compound = COMPOUND_EXTENSIONS.firstOrNull { lower.endsWith(it) }
    if (compound != null) return fileName.takeLast(compound.length - 1)
    return fileName.substringAfterLast('.', "")
}

internal fun formatDisplayName(fileName: String): String {
    val lower = fileName.lowercase()
    val compound = COMPOUND_EXTENSIONS.firstOrNull { lower.endsWith(it) }
    if (compound != null) return fileName.dropLast(compound.length).ifBlank { fileName }
    return fileName.substringBeforeLast('.', fileName)
}

internal fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroup = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digitGroup.toDouble())
    return String.format("%.1f %s", value, units[digitGroup])
}

private const val THUMBNAIL_WIDTH_PX = 216
private const val THUMBNAIL_HEIGHT_PX = 306  // A4 ratio: 216 × √2 ≈ 306

