package com.armanmaurya.archiv.domain.repository

import kotlinx.coroutines.flow.Flow

interface TagRepository {
    fun observeTagNames(): Flow<List<String>>
    suspend fun updateDocumentTags(documentId: String, rawTags: List<String>)
}
