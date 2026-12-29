package com.user.ledgerly.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.user.ledgerly.domain.enums.SettingsRepository
import com.user.ledgerly.ui.lock.AppLockCoordinator
import com.user.ledgerly.ui.navigation.AppNavHost
import com.user.ledgerly.ui.theme.LedgerlyTheme
import com.user.ledgerly.worker.AndroidBudgetAlertNotifier
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var appLockCoordinator: AppLockCoordinator

    @Inject
    lateinit var settingsRepository: SettingsRepository

    private val openHomeFromNotification = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openHomeFromNotification.value =
            intent?.getBooleanExtra(AndroidBudgetAlertNotifier.EXTRA_NAVIGATE_TO_HOME, false) == true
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
                    AppNavHost(
                        navigateToHomeEvent = openHomeFromNotification.value,
                        onHomeEventConsumed = { openHomeFromNotification.value = false }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(AndroidBudgetAlertNotifier.EXTRA_NAVIGATE_TO_HOME, false)) {
            openHomeFromNotification.value = true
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
