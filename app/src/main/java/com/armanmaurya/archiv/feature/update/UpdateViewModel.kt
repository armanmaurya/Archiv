package com.armanmaurya.archiv.feature.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.armanmaurya.archiv.domain.model.GithubRelease
import com.armanmaurya.archiv.domain.repository.SettingsRepository
import com.armanmaurya.archiv.domain.repository.UpdateRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class UpdateViewModel(
    private val updateRepository: UpdateRepository,
    private val settingsRepository: SettingsRepository,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val _updateAvailable = MutableStateFlow<GithubRelease?>(null)
    val updateAvailable: StateFlow<GithubRelease?> = _updateAvailable.asStateFlow()

    fun checkForUpdates(
        currentVersion: String,
        force: Boolean = false,
        onResult: ((Boolean) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val disabled = settingsRepository.disableUpdateCheck.first()
            if (!force && disabled) {
                onResult?.invoke(false)
                return@launch
            }

            val lastCheckTime = settingsRepository.lastUpdateCheckTime.first()
            val currentTime = clock()
            val twentyFourHours = 24 * 60 * 60 * 1000L

            if (force || currentTime - lastCheckTime > twentyFourHours) {
                val isNightly = currentVersion.contains("nightly", ignoreCase = true)
                val release = updateRepository.getLatestRelease(isNightly)
                var hasUpdate = false
                if (release != null) {
                    if (isNewerVersion(currentVersion, release, isNightly)) {
                        _updateAvailable.value = release
                        hasUpdate = true
                    }
                    settingsRepository.setLastUpdateCheckTime(currentTime)
                }
                onResult?.invoke(hasUpdate)
            } else {
                onResult?.invoke(false)
            }
        }
    }

    fun dismissUpdate() {
        _updateAvailable.value = null
    }

    internal fun isNewerVersion(
        current: String,
        release: GithubRelease,
        isNightly: Boolean
    ): Boolean {
        if (isNightly) {
            val currentMatch = DATE_REGEX.find(current)
            val releaseMatch = DATE_REGEX.find(release.name ?: release.tag_name)
            if (currentMatch != null && releaseMatch != null) {
                val currentDate = currentMatch.groupValues[1].replace("-", "").toIntOrNull() ?: 0
                val releaseDate = releaseMatch.groupValues[1].replace("-", "").toIntOrNull() ?: 0
                return releaseDate > currentDate
            }
            return false
        }

        val currentParts = current.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
        val latestParts = release.tag_name.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }

        val maxLen = maxOf(currentParts.size, latestParts.size)
        for (i in 0 until maxLen) {
            val c = currentParts.getOrElse(i) { 0 }
            val l = latestParts.getOrElse(i) { 0 }
            if (l > c) return true
            if (l < c) return false
        }
        return false
    }

    private companion object {
        val DATE_REGEX = Regex("""(\d{4}-\d{2}-\d{2})""")
    }
}
