package com.armanmaurya.archiv.navigation

import android.net.Uri

object Screen {
    const val SCANNER_FLOW = "scanner_flow"
    const val CAMERA = "camera"
    const val EDITOR = "editor"
    const val DOCUMENTS = "documents"
    const val RECENTS = "recents"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val VIEWER = "viewer"
    const val VIEWER_DOCUMENT_ID = "documentId"
    const val EXTERNAL_VIEWER = "external_viewer"
    const val EXTERNAL_VIEWER_URI = "uri"
    const val EDITOR_START_ARG = "startIndex"
    const val EDITOR_ROUTE = "$EDITOR/{$EDITOR_START_ARG}"
    const val VIEWER_ROUTE = "$VIEWER/{$VIEWER_DOCUMENT_ID}"
    const val EXTERNAL_VIEWER_ROUTE = "$EXTERNAL_VIEWER/{$EXTERNAL_VIEWER_URI}"

    fun editorRoute(startIndex: Int): String = "$EDITOR/$startIndex"

    fun viewerRoute(documentId: String): String {
        return "$VIEWER/${Uri.encode(documentId)}"
    }

    fun externalViewerRoute(uri: Uri): String {
        return "$EXTERNAL_VIEWER/${Uri.encode(uri.toString())}"
    }
}
