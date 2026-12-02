package com.prasoon.ledgerly.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import com.prasoon.ledgerly.ui.navigation.AppNavHost
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            LedgerlyTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = LedgerlyTheme.colorScheme.background
                ) {
                    AppNavHost()
                }
            }
        }
    }
}
