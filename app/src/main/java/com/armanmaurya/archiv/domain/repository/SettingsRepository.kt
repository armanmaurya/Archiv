package com.armanmaurya.archiv.domain.repository

import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val appTheme: Flow<String>
    val pureBlack: Flow<Boolean>
    val dynamicTheme: Flow<Boolean>
    val appLanguage: Flow<String>
    val documentListGridView: Flow<Boolean>
    val recentsGridView: Flow<Boolean>
    val documentSort: Flow<String>
    val documentSortAscending: Flow<Boolean>
    val importConflictStrategy: Flow<String>
    val storageFolderUri: Flow<String?>
    val disableUpdateCheck: Flow<Boolean>
    val lastUpdateCheckTime: Flow<Long>

    suspend fun setAppTheme(theme: String)
    suspend fun setPureBlack(enable: Boolean)
    suspend fun setDynamicTheme(enable: Boolean)
    suspend fun setAppLanguage(language: String)
    suspend fun setDocumentListGridView(enabled: Boolean)
    suspend fun setRecentsGridView(enabled: Boolean)
    suspend fun setDocumentSort(sort: String)
    suspend fun setDocumentSortAscending(ascending: Boolean)
    suspend fun setImportConflictStrategy(strategy: String)
    suspend fun setStorageFolderUri(uri: String?)
    suspend fun setDisableUpdateCheck(disable: Boolean)
    suspend fun setLastUpdateCheckTime(timeMillis: Long)
}
