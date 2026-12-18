package com.armanmaurya.archiv.feature.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.armanmaurya.archiv.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val appTheme: String = "System",
    val pureBlack: Boolean = false,
    val dynamicTheme: Boolean = true,
    val appLanguage: String = "System",
    val importConflictStrategy: String = "RENAME",
    val storageFolderUri: String? = null,
    val disableUpdateCheck: Boolean = false
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val uiState = combine(
        settingsRepository.appTheme,
        settingsRepository.pureBlack,
        settingsRepository.dynamicTheme
    ) { theme, pure, dynamic ->
        Triple(theme, pure, dynamic)
    }.combine(
        combine(
            settingsRepository.appLanguage,
            settingsRepository.importConflictStrategy,
            settingsRepository.storageFolderUri,
            settingsRepository.disableUpdateCheck
        ) { lang, conflict, folderUri, disableUpdate ->
            arrayOf<Any?>(lang, conflict, folderUri, disableUpdate)
        }
    ) { (theme, pure, dynamic), extra ->
        SettingsUiState(
            appTheme = theme,
            pureBlack = pure,
            dynamicTheme = dynamic,
            appLanguage = extra[0] as String,
            importConflictStrategy = extra[1] as String,
            storageFolderUri = extra[2] as String?,
            disableUpdateCheck = extra[3] as Boolean
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun setAppTheme(theme: String) {
        viewModelScope.launch {
            settingsRepository.setAppTheme(theme)
        }
    }

    fun setPureBlack(enable: Boolean) {
        viewModelScope.launch {
            settingsRepository.setPureBlack(enable)
        }
    }

    fun setDynamicTheme(enable: Boolean) {
        viewModelScope.launch {
            settingsRepository.setDynamicTheme(enable)
        }
    }

    fun setAppLanguage(language: String) {
        viewModelScope.launch {
            settingsRepository.setAppLanguage(language)
            val appLocale: LocaleListCompat = if (language == "System") {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(language)
            }
            AppCompatDelegate.setApplicationLocales(appLocale)
        }
    }

    fun setImportConflictStrategy(strategy: String) {
        viewModelScope.launch {
            settingsRepository.setImportConflictStrategy(strategy)
        }
    }

    fun setStorageFolderUri(uri: String?) {
        viewModelScope.launch {
            settingsRepository.setStorageFolderUri(uri)
        }
    }

    fun setDisableUpdateCheck(disable: Boolean) {
        viewModelScope.launch {
            settingsRepository.setDisableUpdateCheck(disable)
        }
    }
}
