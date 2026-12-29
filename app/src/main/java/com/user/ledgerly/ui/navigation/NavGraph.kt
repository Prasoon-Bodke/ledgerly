package com.user.ledgerly.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.user.ledgerly.domain.enums.SettingsRepository
import com.user.ledgerly.ui.add.AddTransactionRoute
import com.user.ledgerly.ui.analytics.AnalyticsRoute
import com.user.ledgerly.ui.budgets.BudgetsRoute
import com.user.ledgerly.ui.email.ConnectEmailRoute
import com.user.ledgerly.ui.home.HomeRoute
import com.user.ledgerly.ui.importexport.ImportExportRoute
import com.user.ledgerly.ui.lock.AppLockCoordinator
import com.user.ledgerly.ui.lock.LockRoute
import com.user.ledgerly.ui.onboarding.OnboardingRoute
import com.user.ledgerly.ui.review.ReviewQueueRoute
import com.user.ledgerly.ui.rules.CategoriesAndRulesRoute
import com.user.ledgerly.ui.savings.SavingsTipsRoute
import com.user.ledgerly.ui.settings.SettingsRoute
import com.user.ledgerly.ui.theme.LedgerlyTheme
import com.user.ledgerly.ui.transactions.TransactionsRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class LedgerlyTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    Home("home", "Home", Icons.Outlined.Home),
    Transactions("transactions", "Transactions", Icons.Outlined.List),
    Analytics("analytics", "Analytics", Icons.Outlined.Star),
    Settings("settings", "Settings", Icons.Outlined.Settings)
}

private const val ADD_TRANSACTION_ROUTE = "add_transaction"
private const val ADD_TRANSACTION_REVIEW_ROUTE = "add_transaction?reviewItemId={reviewItemId}"
private const val ONBOARDING_ROUTE = "onboarding"
private const val CATEGORIES_AND_RULES_ROUTE = "categories_and_rules"
private const val BUDGETS_ROUTE = "budgets"
private const val IMPORT_EXPORT_ROUTE = "import_export"
private const val SAVINGS_TIPS_ROUTE = "savings_tips"
private const val CONNECT_EMAIL_ROUTE = "connect_email"
private const val REVIEW_QUEUE_ROUTE = "review_queue"

@HiltViewModel
class AppNavViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    appLockCoordinator: AppLockCoordinator
) : ViewModel() {
    val isOnboardingCompleted: StateFlow<Boolean?> = settingsRepository.isOnboardingCompleted
        .map<Boolean, Boolean?> { it }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    val isLockRequired: StateFlow<Boolean> = appLockCoordinator.isLockRequired
}

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navigateToHomeEvent: Boolean = false,
    onHomeEventConsumed: () -> Unit = {},
    navViewModel: AppNavViewModel = hiltViewModel()
) {
    val isOnboardingCompleted by navViewModel.isOnboardingCompleted.collectAsStateWithLifecycle()
    val isLockRequired by navViewModel.isLockRequired.collectAsStateWithLifecycle()

    if (isOnboardingCompleted == null) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = LedgerlyTheme.colorScheme.primary)
        }
        return
    }

    val initialStartDestination = remember {
        if (isOnboardingCompleted == true) {
            LedgerlyTab.Home.route
        } else {
            ONBOARDING_ROUTE
        }
    }

    val navController = rememberNavController()
    androidx.compose.runtime.LaunchedEffect(navigateToHomeEvent) {
        if (navigateToHomeEvent) {
            navController.navigate(LedgerlyTab.Home.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
            onHomeEventConsumed()
        }
    }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val hideBottomBar = currentDestination?.route == ADD_TRANSACTION_ROUTE ||
        currentDestination?.route == ADD_TRANSACTION_REVIEW_ROUTE ||
        currentDestination?.route == ONBOARDING_ROUTE ||
        currentDestination?.route == CATEGORIES_AND_RULES_ROUTE ||
        currentDestination?.route == BUDGETS_ROUTE ||
        currentDestination?.route == IMPORT_EXPORT_ROUTE ||
        currentDestination?.route == SAVINGS_TIPS_ROUTE ||
        currentDestination?.route == CONNECT_EMAIL_ROUTE ||
        currentDestination?.route == REVIEW_QUEUE_ROUTE
    val showFab = currentDestination?.route == LedgerlyTab.Home.route ||
        currentDestination?.route == LedgerlyTab.Transactions.route

    Scaffold(
        modifier = modifier,
        containerColor = LedgerlyTheme.colorScheme.background,
        floatingActionButton = {
            if (showFab) {
                FloatingActionButton(
                    onClick = { navController.navigate(ADD_TRANSACTION_ROUTE) },
                    shape = LedgerlyTheme.shapes.large,
                    containerColor = LedgerlyTheme.colorScheme.primaryContainer,
                    contentColor = LedgerlyTheme.colorScheme.onPrimaryContainer
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Add transaction"
                    )
                }
            }
        },
        bottomBar = {
            if (!hideBottomBar) {
                NavigationBar(
                    containerColor = LedgerlyTheme.colorScheme.surfaceContainerLow
                ) {
                    LedgerlyTab.entries.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    style = LedgerlyTheme.typography.labelMedium
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = LedgerlyTheme.colorScheme.onSecondaryContainer,
                                selectedTextColor = LedgerlyTheme.colorScheme.primary,
                                indicatorColor = LedgerlyTheme.colorScheme.secondaryContainer,
                                unselectedIconColor = LedgerlyTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = LedgerlyTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = initialStartDestination,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(ONBOARDING_ROUTE) {
                OnboardingRoute(
                    onOnboardingComplete = {
                        navController.navigate(LedgerlyTab.Home.route) {
                            popUpTo(ONBOARDING_ROUTE) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(LedgerlyTab.Home.route) {
                HomeRoute(
                    onNavigateToTransactions = {
                        navController.navigate(LedgerlyTab.Transactions.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onNavigateToAddTransaction = {
                        navController.navigate(ADD_TRANSACTION_ROUTE)
                    },
                    onNavigateToBudgets = {
                        navController.navigate(BUDGETS_ROUTE)
                    },
                    onNavigateToReviewQueue = {
                        navController.navigate(REVIEW_QUEUE_ROUTE)
                    },
                    onNavigateToSavingsTips = {
                        navController.navigate(SAVINGS_TIPS_ROUTE)
                    }
                )
            }
            composable(LedgerlyTab.Transactions.route) {
                TransactionsRoute(
                    onNavigateToAddTransaction = {
                        navController.navigate(ADD_TRANSACTION_ROUTE)
                    }
                )
            }
            composable(
                route = ADD_TRANSACTION_REVIEW_ROUTE,
                arguments = listOf(
                    navArgument("reviewItemId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    }
                )
            ) {
                AddTransactionRoute(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(ADD_TRANSACTION_ROUTE) {
                AddTransactionRoute(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(CONNECT_EMAIL_ROUTE) {
                ConnectEmailRoute(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(REVIEW_QUEUE_ROUTE) {
                ReviewQueueRoute(
                    onNavigateBack = { navController.popBackStack() },
                    onEditReviewItem = { itemId ->
                        navController.navigate("add_transaction?reviewItemId=$itemId")
                    }
                )
            }
            composable(LedgerlyTab.Analytics.route) {
                AnalyticsRoute()
            }
            composable(LedgerlyTab.Settings.route) {
                SettingsRoute(
                    onNavigateToCategoriesAndRules = {
                        navController.navigate(CATEGORIES_AND_RULES_ROUTE)
                    },
                    onNavigateToBudgets = {
                        navController.navigate(BUDGETS_ROUTE)
                    },
                    onNavigateToImportExport = {
                        navController.navigate(IMPORT_EXPORT_ROUTE)
                    },
                    onNavigateToSavingsTips = {
                        navController.navigate(SAVINGS_TIPS_ROUTE)
                    },
                    onNavigateToConnectEmail = {
                        navController.navigate(CONNECT_EMAIL_ROUTE)
                    },
                    onNavigateToReviewQueue = {
                        navController.navigate(REVIEW_QUEUE_ROUTE)
                    }
                )
            }
            composable(SAVINGS_TIPS_ROUTE) {
                SavingsTipsRoute(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenTransactions = {
                        navController.navigate(LedgerlyTab.Transactions.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
            composable(IMPORT_EXPORT_ROUTE) {
                ImportExportRoute(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(CATEGORIES_AND_RULES_ROUTE) {
                CategoriesAndRulesRoute(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(BUDGETS_ROUTE) {
                BudgetsRoute(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }

    if (isLockRequired && isOnboardingCompleted == true) {
        LockRoute()
    }
}
