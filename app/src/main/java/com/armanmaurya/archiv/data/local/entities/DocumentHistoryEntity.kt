package com.armanmaurya.archiv.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Represents a single document access event for the Recents screen.
 * This is a pure history log — it is separate from the library (`documents` table).
 *
 * - [uri]         Stable primary key. For internal Archiv docs this is the document ID (filename).
 *                 For external docs this is the full URI string (content:// or file://).
 * - [externalUri] null  → this is an internal document managed by Archiv.
 *                 non-null → this is an external document; value is the URI to open.
 */
@Entity(
    tableName = "document_history",
    indices = [Index(value = ["accessedAtMillis"])]
)
data class DocumentHistoryEntity(
    @PrimaryKey val uri: String,
    val displayName: String,
    val fileSizeBytes: Long,
    val accessedAtMillis: Long,
    val externalUri: String? = null
)
