package com.armanmaurya.archiv.data.repository

import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.data.local.dao.DocumentTagDao
import com.armanmaurya.archiv.data.local.dao.TagDao
import com.armanmaurya.archiv.data.local.entities.TagEntity
import com.armanmaurya.archiv.domain.repository.TagRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class RoomTagRepository(
    private val tagDao: TagDao,
    private val documentTagDao: DocumentTagDao,
    private val dispatchers: DispatcherProvider
) : TagRepository {

    override fun observeTagNames(): Flow<List<String>> = tagDao.observeAllNames()

    override suspend fun updateDocumentTags(documentId: String, rawTags: List<String>) =
        withContext(dispatchers.io) {
            val tags = rawTags.asSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .toList()

            if (tags.isEmpty()) {
                documentTagDao.replaceTags(documentId, emptyList())
                tagDao.deleteOrphanedTags()
                return@withContext
            }

            tagDao.insertAll(tags.map { TagEntity(name = it) })
            val storedTags = tagDao.getByNames(tags)
            documentTagDao.replaceTags(documentId, storedTags.map { it.id })
            tagDao.deleteOrphanedTags()
        }
}
