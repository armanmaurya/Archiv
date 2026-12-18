package com.armanmaurya.archiv.domain.model

data class DocumentImportResult(
    val imported: Int,
    val failed: Int
)

data class BackupImportResult(
    val imported: Int,
    val skipped: Int,
    val failed: Int
)
