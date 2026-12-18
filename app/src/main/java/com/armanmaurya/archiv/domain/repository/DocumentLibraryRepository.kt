package com.armanmaurya.archiv.domain.repository

import android.net.Uri
import com.armanmaurya.archiv.domain.model.Document
import com.armanmaurya.archiv.domain.model.DocumentImportResult
import com.armanmaurya.archiv.domain.model.DocumentSort
import kotlinx.coroutines.flow.Flow

interface DocumentLibraryRepository {
    fun observeDocuments(
        searchQuery: String,
        sort: DocumentSort,
        selectedTags: List<String> = emptyList()
    ): Flow<List<Document>>

    suspend fun savePdf(pdfBytes: ByteArray): Uri
    suspend fun savePdf(pdfBytes: ByteArray, desiredName: String): Uri
    suspend fun importDocument(uri: Uri)
    suspend fun importDocuments(uris: List<Uri>): DocumentImportResult
    suspend fun deleteDocument(documentId: String)
    suspend fun renameDocument(oldDocumentId: String, desiredName: String): Uri
    suspend fun updateLastOpened(documentId: String)
    suspend fun syncStorageFolder()
    suspend fun isDocumentSaved(fileName: String, fileSize: Long): Boolean
    suspend fun saveExternalToDownloadsIfNeeded(uri: Uri): Uri

    fun resolveDocumentUri(documentId: String): Uri?
    fun getShareUri(documentId: String): Uri
    fun getMimeType(documentId: String): String
    fun exportDocument(documentId: String): Uri
}
