package com.armanmaurya.archiv.feature.viewer.audio

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.armanmaurya.archiv.feature.viewer.components.TopBar
import com.armanmaurya.archiv.feature.viewer.core.ViewerActions
import org.koin.androidx.compose.koinViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AudioViewerScreen(
    uri: Uri,
    title: String,
    mimeType: String,
    isExternal: Boolean,
    onBackClick: () -> Unit,
    viewModel: AudioViewerViewModel = koinViewModel()
) {
    val context = LocalContext.current

    LaunchedEffect(uri, title, isExternal) {
        viewModel.load(uri = uri, fallbackTitle = title, isExternal = isExternal)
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
                    IconButton(
                        onClick = { ViewerActions.openWithExternalApp(context, uri, mimeType) },
                        shapes = IconButtonDefaults.shapes()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open with", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(
                        onClick = { ViewerActions.shareDocument(context, uri, mimeType, "Share audio") },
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
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                viewModel.isLoading -> {
                    LoadingIndicator(color = MaterialTheme.colorScheme.primary)
                }
                viewModel.isError -> {
                    Text(
                        text = "Unable to play this audio file",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 420.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        val art = viewModel.albumArt
                        if (art != null) {
                            ElevatedCard(
                                shape = RoundedCornerShape(28.dp),
                                modifier = Modifier
                                    .size(240.dp)
                                    .aspectRatio(1f)
                            ) {
                                Image(
                                    bitmap = art.asImageBitmap(),
                                    contentDescription = "Album art",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(240.dp)
                                    .background(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = MaterialShapes.Cookie9Sided.toShape()
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(84.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(28.dp))

                        Text(
                            text = viewModel.trackTitle,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        val subtitle = listOfNotNull(viewModel.artist, viewModel.album)
                            .joinToString(" • ")
                        if (subtitle.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.height(28.dp))

                        val maxDuration = viewModel.durationMs.coerceAtLeast(1L)
                        val progressFraction = (viewModel.positionMs.toFloat() / maxDuration.toFloat()).coerceIn(0f, 1f)
                        val sliderState = rememberSliderState(
                            value = progressFraction,
                            trackRange = 0f..1f
                        )
                        LaunchedEffect(progressFraction) {
                            sliderState.value = progressFraction
                        }
                        Slider(
                            state = sliderState,
                            onValueChange = { fraction ->
                                viewModel.onScrubStart()
                                viewModel.onScrubChange((fraction * maxDuration).toLong())
                            },
                            onValueChangeFinished = { viewModel.onScrubFinished() },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatAudioTime(viewModel.positionMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatAudioTime(viewModel.durationMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalIconToggleButton(
                                checked = viewModel.isLooping,
                                onCheckedChange = { viewModel.toggleLoop() },
                                shapes = IconButtonDefaults.toggleableShapes()
                            ) {
                                Icon(
                                    imageVector = if (viewModel.isLooping) Icons.Default.RepeatOne else Icons.Default.Repeat,
                                    contentDescription = "Loop"
                                )
                            }

                            FilledTonalIconButton(
                                onClick = { viewModel.skipBy(-10_000L) },
                                shapes = IconButtonDefaults.shapes(),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Replay10,
                                    contentDescription = "Back 10 seconds",
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            FilledIconToggleButton(
                                checked = viewModel.isPlaying,
                                onCheckedChange = { viewModel.togglePlayPause() },
                                shapes = IconButtonDefaults.toggleableShapes(),
                                modifier = Modifier.size(72.dp)
                            ) {
                                Icon(
                                    imageVector = if (viewModel.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (viewModel.isPlaying) "Pause" else "Play",
                                    modifier = Modifier.size(36.dp)
                                )
                            }

                            FilledTonalIconButton(
                                onClick = { viewModel.skipBy(10_000L) },
                                shapes = IconButtonDefaults.shapes(),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Forward10,
                                    contentDescription = "Forward 10 seconds",
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            FilledTonalButton(
                                onClick = { viewModel.cycleSpeed() },
                                shapes = ButtonDefaults.shapes()
                            ) {
                                Text(
                                    text = "${viewModel.playbackSpeed}x",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun formatAudioTime(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}
