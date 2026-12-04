package com.prasoon.ledgerly.ui.lock

import com.prasoon.ledgerly.data.fake.FakeAppLockManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppLockCoordinatorTest {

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
    fun backgroundUnder30Seconds_keepsSessionUnlocked() = runTest {
        val manager = FakeAppLockManager()
        val coordinator = AppLockCoordinator(manager)
        coordinator.enableAppLock()
        testDispatcher.scheduler.advanceUntilIdle()

        assertFalse(coordinator.isLockRequired.first { !it })

        coordinator.onAppBackground(nowMs = 10_000L)
        coordinator.onAppForeground(nowMs = 39_999L)
        testDispatcher.scheduler.advanceUntilIdle()

        assertFalse(coordinator.isLockRequired.value)
    }

    @Test
    fun backgroundAtOrOver30Seconds_locksSession() = runTest {
        val manager = FakeAppLockManager()
        val coordinator = AppLockCoordinator(manager)
        coordinator.enableAppLock()
        testDispatcher.scheduler.advanceUntilIdle()

        coordinator.onAppBackground(nowMs = 10_000L)
        coordinator.onAppForeground(nowMs = 40_000L)
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(coordinator.isLockRequired.first { it })
    }
}
