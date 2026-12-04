package com.prasoon.ledgerly.ui

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prasoon.ledgerly.domain.enums.SettingsRepository
import com.prasoon.ledgerly.ui.lock.AppLockCoordinator
import com.prasoon.ledgerly.ui.navigation.AppNavHost
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var appLockCoordinator: AppLockCoordinator

    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            val selectedTheme by settingsRepository.selectedTheme
                .collectAsStateWithLifecycle(initialValue = 0)
            val darkTheme = when (selectedTheme) {
                1 -> false
                2 -> true
                else -> isSystemInDarkTheme()
            }
            LedgerlyTheme(darkTheme = darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = LedgerlyTheme.colorScheme.background
                ) {
                    AppNavHost()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        appLockCoordinator.onAppForeground()
    }

    override fun onStop() {
        super.onStop()
        appLockCoordinator.onAppBackground()
    }
}
