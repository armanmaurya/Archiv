package com.armanmaurya.archiv.feature.viewer.core

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

/**
 * Shared helpers for sharing or externally opening a document URI from any viewer plugin.
 */
object ViewerActions {

    fun toShareableUri(context: Context, uri: Uri): Uri {
        return if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                File(uri.path!!)
            )
        } else {
            uri
        }
    }

    fun shareDocument(context: Context, uri: Uri, mimeType: String, title: String = "Share document") {
        val shareUri = toShareableUri(context, uri)
        val intent = Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_STREAM, shareUri)
            type = mimeType
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(intent, title))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No app found to share this document", Toast.LENGTH_SHORT).show()
        }
    }

    fun openWithExternalApp(context: Context, uri: Uri, mimeType: String, title: String = "Open document") {
        val shareUri = toShareableUri(context, uri)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(shareUri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(intent, title))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No app found to open this document", Toast.LENGTH_SHORT).show()
        }
    }
}
