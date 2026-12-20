package com.armanmaurya.archiv.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.armanmaurya.archiv.domain.repository.SettingsRepository as SettingsRepositoryContract
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DataStoreSettingsRepository(
    private val dataStore: DataStore<Preferences>
) : SettingsRepositoryContract {

    override val appTheme: Flow<String> = dataStore.getOrDefault(APP_THEME, "System")
    override val pureBlack: Flow<Boolean> = dataStore.getOrDefault(PURE_BLACK, false)
    override val dynamicTheme: Flow<Boolean> = dataStore.getOrDefault(DYNAMIC_THEME, true)
    override val appLanguage: Flow<String> = dataStore.getOrDefault(APP_LANGUAGE, "System")
    override val documentListGridView: Flow<Boolean> = dataStore.getOrDefault(DOCUMENT_LIST_GRID_VIEW, true)
    override val recentsGridView: Flow<Boolean> = dataStore.getOrDefault(RECENTS_GRID_VIEW, true)
    override val documentSort: Flow<String> = dataStore.getOrDefault(DOCUMENT_SORT, "NAME_ASC")
    override val documentSortAscending: Flow<Boolean> = dataStore.getOrDefault(DOCUMENT_SORT_ASCENDING, true)
    override val importConflictStrategy: Flow<String> = dataStore.getOrDefault(IMPORT_CONFLICT_STRATEGY, "RENAME")
    override val storageFolderUri: Flow<String?> = dataStore.data.map { prefs -> prefs[STORAGE_FOLDER_URI] }
    override val disableUpdateCheck: Flow<Boolean> = dataStore.getOrDefault(DISABLE_UPDATE_CHECK, false)
    override val lastUpdateCheckTime: Flow<Long> = dataStore.getOrDefault(LAST_UPDATE_CHECK_TIME, 0L)

    override suspend fun setAppTheme(theme: String) = dataStore.setOrUpdate(APP_THEME, theme)
    override suspend fun setPureBlack(enable: Boolean) = dataStore.setOrUpdate(PURE_BLACK, enable)
    override suspend fun setDynamicTheme(enable: Boolean) = dataStore.setOrUpdate(DYNAMIC_THEME, enable)
    override suspend fun setAppLanguage(language: String) = dataStore.setOrUpdate(APP_LANGUAGE, language)
    override suspend fun setDocumentListGridView(enabled: Boolean) =
        dataStore.setOrUpdate(DOCUMENT_LIST_GRID_VIEW, enabled)
    override suspend fun setRecentsGridView(enabled: Boolean) =
        dataStore.setOrUpdate(RECENTS_GRID_VIEW, enabled)
    override suspend fun setDocumentSort(sort: String) = dataStore.setOrUpdate(DOCUMENT_SORT, sort)
    override suspend fun setDocumentSortAscending(ascending: Boolean) =
        dataStore.setOrUpdate(DOCUMENT_SORT_ASCENDING, ascending)
    override suspend fun setImportConflictStrategy(strategy: String) =
        dataStore.setOrUpdate(IMPORT_CONFLICT_STRATEGY, strategy)

    override suspend fun setStorageFolderUri(uri: String?) {
        dataStore.edit { preferences ->
            if (uri.isNullOrBlank()) {
                preferences.remove(STORAGE_FOLDER_URI)
            } else {
                preferences[STORAGE_FOLDER_URI] = uri
            }
        }
    }

    override suspend fun setDisableUpdateCheck(disable: Boolean) =
        dataStore.setOrUpdate(DISABLE_UPDATE_CHECK, disable)

    override suspend fun setLastUpdateCheckTime(timeMillis: Long) =
        dataStore.setOrUpdate(LAST_UPDATE_CHECK_TIME, timeMillis)

    private companion object {
        val APP_THEME = stringPreferencesKey("app_theme")
        val PURE_BLACK = booleanPreferencesKey("pure_black")
        val DYNAMIC_THEME = booleanPreferencesKey("dynamic_theme")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val DOCUMENT_LIST_GRID_VIEW = booleanPreferencesKey("document_list_grid_view")
        val RECENTS_GRID_VIEW = booleanPreferencesKey("recents_grid_view")
        val DOCUMENT_SORT = stringPreferencesKey("document_sort")
        val DOCUMENT_SORT_ASCENDING = booleanPreferencesKey("document_sort_ascending")
        val IMPORT_CONFLICT_STRATEGY = stringPreferencesKey("import_conflict_strategy")
        val STORAGE_FOLDER_URI = stringPreferencesKey("storage_folder_uri")
        val DISABLE_UPDATE_CHECK = booleanPreferencesKey("disable_update_check")
        val LAST_UPDATE_CHECK_TIME = longPreferencesKey("last_update_check_time")
    }
}

private fun <T> DataStore<Preferences>.getOrDefault(key: Preferences.Key<T>, default: T): Flow<T> {
    return data.map { preferences -> preferences[key] ?: default }
}

private suspend fun <T> DataStore<Preferences>.setOrUpdate(key: Preferences.Key<T>, value: T) {
    edit { preferences -> preferences[key] = value }
}
