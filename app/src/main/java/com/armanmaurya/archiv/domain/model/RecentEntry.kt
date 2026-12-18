package com.armanmaurya.archiv.domain.model

data class RecentEntry(
    val uri: String,
    val displayName: String,
    val fileSizeBytes: Long,
    val accessedAtMillis: Long,
    val isExternal: Boolean,
    val filePath: String
)
