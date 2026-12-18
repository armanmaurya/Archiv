package com.armanmaurya.archiv.feature.viewer.core

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.armanmaurya.archiv.core.format.MimeTypeResolver
import com.armanmaurya.archiv.feature.viewer.components.TopBar
import org.koin.compose.koinInject

/**
 * Resolves the first [DocumentViewerPlugin] capable of rendering a [ViewerRequest].
 */
class DocumentViewerRegistry(
    private val plugins: List<DocumentViewerPlugin>
) {
    fun resolve(request: ViewerRequest): DocumentViewerPlugin? {
        return plugins.firstOrNull { it.supports(request.format, request.mimeType) }
    }
}

/**
 * Unified viewer entry point. Resolves MIME type & [DocumentFormat] and delegates to the
 * matching [DocumentViewerPlugin], falling back cleanly to external "Open With" if unsupported.
 */
@Composable
fun ViewerHostScreen(
    uri: Uri,
    title: String,
    isExternal: Boolean,
    onBackClick: () -> Unit,
    registry: DocumentViewerRegistry = koinInject(),
    mimeTypeResolver: MimeTypeResolver = koinInject()
) {
    val request = remember(uri, title, isExternal) {
        val mimeType = mimeTypeResolver.resolveMimeType(uri, fallbackName = title)
        val format = mimeTypeResolver.resolveFormat(fileName = title, mimeType = mimeType)
        ViewerRequest(
            uri = uri,
            title = title,
            mimeType = mimeType,
            format = format,
            isExternal = isExternal
        )
    }

    val plugin = remember(request, registry) { registry.resolve(request) }
    if (plugin != null) {
        plugin.Content(request = request, onBackClick = onBackClick)
    } else {
        UnsupportedFormatViewer(request = request, onBackClick = onBackClick)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UnsupportedFormatViewer(
    request: ViewerRequest,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val extLabel = remember(request.title, request.format) {
        request.title.substringAfterLast('.', "").uppercase().ifBlank { request.format.displayLabel }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = { TopBar(title = request.title, onBackClick = onBackClick) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            ElevatedCard(
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = MaterialShapes.Cookie6Sided.toShape()
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.InsertDriveFile,
                            contentDescription = extLabel,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(44.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = "$extLabel Document",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "No built-in preview for ${request.mimeType}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { ViewerActions.openWithExternalApp(context, request.uri, request.mimeType) },
                            shapes = ButtonDefaults.shapes()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Open With")
                        }

                        FilledTonalButton(
                            onClick = { ViewerActions.shareDocument(context, request.uri, request.mimeType) },
                            shapes = ButtonDefaults.shapes()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }
    }
}
