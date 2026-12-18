package com.armanmaurya.archiv.feature.update

import com.armanmaurya.archiv.MainDispatcherRule
import com.armanmaurya.archiv.domain.model.GithubRelease
import com.armanmaurya.archiv.domain.repository.SettingsRepository
import com.armanmaurya.archiv.domain.repository.UpdateRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `isNewerVersion compares semver and nightly dates accurately`() {
        val vm = UpdateViewModel(
            updateRepository = mockk(relaxed = true),
            settingsRepository = mockk(relaxed = true)
        )

        assertTrue(vm.isNewerVersion("0.2.3", GithubRelease(null, "v0.2.4", "https://example.com", ""), false))
        assertTrue(vm.isNewerVersion("v0.2.3", GithubRelease(null, "0.3.0", "https://example.com", ""), false))
        assertFalse(vm.isNewerVersion("0.2.3", GithubRelease(null, "v0.2.3", "https://example.com", ""), false))
        assertFalse(vm.isNewerVersion("0.3.0", GithubRelease(null, "v0.2.9", "https://example.com", ""), false))

        assertTrue(
            vm.isNewerVersion(
                "nightly-2026-12-01",
                GithubRelease("Nightly 2026-12-10", "nightly", "https://example.com", "", prerelease = true),
                isNightly = true
            )
        )
        assertFalse(
            vm.isNewerVersion(
                "nightly-2026-12-10",
                GithubRelease("Nightly 2026-12-05", "nightly", "https://example.com", "", prerelease = true),
                isNightly = true
            )
        )
    }

    @Test
    fun `checkForUpdates honors disable flag, 24h throttle, force flag, and dismiss`() = runTest {
        val release = GithubRelease("v0.3.0", "v0.3.0", "https://github.com/armanmaurya/Archiv/releases/tag/v0.3.0", "Notes")
        val updateRepo = mockk<UpdateRepository> {
            coEvery { getLatestRelease(false) } returns release
        }
        val settingsRepo = mockk<SettingsRepository>(relaxed = true) {
            every { disableUpdateCheck } returns flowOf(false)
            every { lastUpdateCheckTime } returns flowOf(1_000_000L)
        }
        val twentyFiveHoursLater = 1_000_000L + (25 * 60 * 60 * 1000L)
        val vm = UpdateViewModel(updateRepo, settingsRepo, clock = { twentyFiveHoursLater })

        var callbackResult: Boolean? = null
        vm.checkForUpdates(currentVersion = "0.2.3") { callbackResult = it }
        assertEquals(true, callbackResult)
        assertEquals(release, vm.updateAvailable.value)
        coVerify { settingsRepo.setLastUpdateCheckTime(twentyFiveHoursLater) }

        vm.dismissUpdate()
        assertNull(vm.updateAvailable.value)

        // Within 24h -> skipped when force=false
        val recentSettings = mockk<SettingsRepository>(relaxed = true) {
            every { disableUpdateCheck } returns flowOf(false)
            every { lastUpdateCheckTime } returns flowOf(twentyFiveHoursLater)
        }
        val throttledVm = UpdateViewModel(updateRepo, recentSettings, clock = { twentyFiveHoursLater + 60_000L })
        var skippedResult: Boolean? = null
        throttledVm.checkForUpdates("0.2.3", force = false) { skippedResult = it }
        assertEquals(false, skippedResult)
        assertNull(throttledVm.updateAvailable.value)

        // Force=true ignores throttle
        var forcedResult: Boolean? = null
        throttledVm.checkForUpdates("0.2.3", force = true) { forcedResult = it }
        assertEquals(true, forcedResult)
        assertEquals(release, throttledVm.updateAvailable.value)
    }
}
