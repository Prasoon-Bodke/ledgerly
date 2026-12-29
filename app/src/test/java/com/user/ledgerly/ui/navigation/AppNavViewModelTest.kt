package com.user.ledgerly.ui.navigation

import com.user.ledgerly.data.fake.FakeAppLockManager
import com.user.ledgerly.data.fake.FakeCaptureRepository
import com.user.ledgerly.data.fake.FakeSettingsRepository
import com.user.ledgerly.ui.lock.AppLockCoordinator
import com.user.ledgerly.ui.onboarding.OnboardingViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppNavViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun firstLaunch_startsLoadingThenRoutesToOnboarding_secondLaunchRoutesToHome() = runTest {
        val settingsRepository = FakeSettingsRepository()
        val appLockCoordinator = AppLockCoordinator(FakeAppLockManager())

        // First launch: starts null while loading, then emits false -> onboarding
        val firstLaunchViewModel = AppNavViewModel(settingsRepository, appLockCoordinator)
        assertNull(firstLaunchViewModel.isOnboardingCompleted.value)
        assertFalse(firstLaunchViewModel.isOnboardingCompleted.first { it != null }!!)

        // User completes onboarding (e.g. taps Skip)
        val onboardingViewModel = OnboardingViewModel(FakeCaptureRepository(), settingsRepository)
        onboardingViewModel.onSkipOnboarding()
        testDispatcher.scheduler.advanceUntilIdle()
        assertTrue(settingsRepository.isOnboardingCompleted.first())

        // Second launch: new ViewModel reads persisted flag from SettingsRepository -> Home
        val secondLaunchViewModel = AppNavViewModel(settingsRepository, appLockCoordinator)
        assertNull(secondLaunchViewModel.isOnboardingCompleted.value)
        assertTrue(secondLaunchViewModel.isOnboardingCompleted.first { it != null }!!)
    }

    @Test
    fun notificationAccessGrantedOnLastStep_marksOnboardingCompleted() = runTest {
        val settingsRepository = FakeSettingsRepository()
        val onboardingViewModel = OnboardingViewModel(FakeCaptureRepository(), settingsRepository)

        onboardingViewModel.onNotificationAccessResult(
            granted = true,
            userReturnedFromSettings = true
        )
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(settingsRepository.isOnboardingCompleted.first())

        val nextLaunchViewModel = AppNavViewModel(
            settingsRepository,
            AppLockCoordinator(FakeAppLockManager())
        )
        assertEquals(true, nextLaunchViewModel.isOnboardingCompleted.first { it != null })
    }
}
