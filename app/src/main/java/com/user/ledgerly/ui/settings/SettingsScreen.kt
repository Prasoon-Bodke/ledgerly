package com.user.ledgerly.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.user.ledgerly.BuildConfig
import com.user.ledgerly.domain.enums.PermissionStatus
import com.user.ledgerly.ui.components.EmptyState
import com.user.ledgerly.ui.theme.LedgerlySpacing
import com.user.ledgerly.ui.theme.LedgerlyTheme
import kotlinx.coroutines.launch

@Composable
fun SettingsRoute(
    onNavigateToCategoriesAndRules: () -> Unit = {},
    onNavigateToBudgets: () -> Unit = {},
    onNavigateToImportExport: () -> Unit = {},
    onNavigateToSavingsTips: () -> Unit = {},
    onNavigateToConnectEmail: () -> Unit = {},
    onNavigateToReviewQueue: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showLimitSheet by remember { mutableStateOf(false) }
    var showNotifExplainer by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.onNotificationAccessUpdated(
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        )
    }

    fun isNotificationAccessEnabled(): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
    }

    fun hasSmsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECEIVE_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.RECEIVE_SMS] == true ||
            permissions[Manifest.permission.READ_SMS] == true
        viewModel.onSmsPermissionResult(granted)
        if (!granted) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("SMS permission is needed for automatic capture.")
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.onNotificationAccessUpdated(isNotificationAccessEnabled())
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onNotificationAccessUpdated(isNotificationAccessEnabled())
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    SettingsScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onNavigateToCategoriesAndRules = onNavigateToCategoriesAndRules,
        onNavigateToBudgets = onNavigateToBudgets,
        onNavigateToImportExport = onNavigateToImportExport,
        onNavigateToSavingsTips = onNavigateToSavingsTips,
        onNavigateToConnectEmail = onNavigateToConnectEmail,
        onNavigateToReviewQueue = onNavigateToReviewQueue,
        onToggleAppLock = viewModel::onToggleAppLock,
        onToggleBiometricUnlock = viewModel::onToggleBiometricUnlock,
        onToggleSmsCapture = { enabled ->
            if (enabled && !hasSmsPermission()) {
                smsPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.RECEIVE_SMS,
                        Manifest.permission.READ_SMS
                    )
                )
            } else {
                viewModel.onToggleSmsCapture(enabled)
            }
        },
        onOpenNotificationAccess = {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }.onFailure {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Unable to open Notification Access settings.")
                }
            }
        },
        onOpenBatteryOptimizationSettings = {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }.onFailure {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Open Android Settings → Apps → Ledgerly → Battery.")
                }
            }
        },
        onThemeSelected = viewModel::onThemeSelected,
        onOpenLimitSheet = { showLimitSheet = true },
        onToggleBudgetAlerts = viewModel::onToggleBudgetAlerts,
        onWarnThresholdSelected = viewModel::onWarnThresholdSelected,
        onOpenAppNotificationSettings = {
            com.user.ledgerly.ui.components.openAppNotificationSettings(context)
        },
        onSendTestBudgetAlert = {
            viewModel.sendTestBudgetAlert()
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Test budget alert sent.")
            }
        },
        onDataAction = { message ->
            coroutineScope.launch {
                snackbarHostState.showSnackbar(message)
            }
        },
        modifier = modifier
    )

    if (showLimitSheet && uiState is SettingsUiState.Content) {
        val content = uiState as SettingsUiState.Content
        val wasUnset = content.manualMonthlyLimitPaise == null
        com.user.ledgerly.ui.components.MonthlyLimitBottomSheet(
            currentLimitPaise = content.manualMonthlyLimitPaise,
            onDismiss = { showLimitSheet = false },
            onSave = { limitPaise ->
                viewModel.setMonthlyLimit(limitPaise)
                if (wasUnset &&
                    android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                    !content.notificationsAllowed
                ) {
                    showNotifExplainer = true
                }
            },
            onClear = viewModel::clearMonthlyLimit
        )
    }

    if (showNotifExplainer) {
        com.user.ledgerly.ui.components.NotificationExplainerDialog(
            onAllow = {
                showNotifExplainer = false
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onDismiss = { showNotifExplainer = false }
        )
    }
}

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onNavigateToCategoriesAndRules: () -> Unit = {},
    onNavigateToBudgets: () -> Unit = {},
    onNavigateToImportExport: () -> Unit = {},
    onNavigateToSavingsTips: () -> Unit = {},
    onNavigateToConnectEmail: () -> Unit = {},
    onNavigateToReviewQueue: () -> Unit = {},
    onToggleAppLock: (Boolean) -> Unit = {},
    onToggleBiometricUnlock: (Boolean) -> Unit = {},
    onToggleSmsCapture: (Boolean) -> Unit = {},
    onOpenNotificationAccess: () -> Unit = {},
    onOpenBatteryOptimizationSettings: () -> Unit = {},
    onThemeSelected: (Int) -> Unit = {},
    onOpenLimitSheet: () -> Unit = {},
    onToggleBudgetAlerts: (Boolean) -> Unit = {},
    onWarnThresholdSelected: (Int) -> Unit = {},
    onOpenAppNotificationSettings: () -> Unit = {},
    onSendTestBudgetAlert: () -> Unit = {},
    onDataAction: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showBatteryHelpDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LedgerlyTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        when (uiState) {
            SettingsUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LedgerlyTheme.colorScheme.primary)
                }
            }

            SettingsUiState.Empty -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "No settings available",
                        description = "Preferences will appear once initialized."
                    )
                }
            }

            is SettingsUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "Could not load settings",
                        description = uiState.message
                    )
                }
            }

            is SettingsUiState.Content -> {
                val isDark = isSystemInDarkTheme()
                val containerColor = if (isDark) {
                    LedgerlyTheme.colorScheme.surfaceContainer
                } else {
                    LedgerlyTheme.colorScheme.surfaceContainerLowest
                }
                val segmentedBg = if (isDark) {
                    LedgerlyTheme.colorScheme.surfaceContainerHigh
                } else {
                    LedgerlyTheme.colorScheme.surfaceContainerLow
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        horizontal = LedgerlySpacing.pageMargin,
                        vertical = LedgerlySpacing.gutterMd
                    ),
                    verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterLg)
                ) {
                    // Header
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Settings",
                                style = LedgerlyTheme.typography.headlineMedium,
                                color = LedgerlyTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Preferences & privacy",
                                style = LedgerlyTheme.typography.labelMedium,
                                color = LedgerlyTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // 1. Security
                    item {
                        SettingsSection(title = "Security", containerColor = containerColor) {
                            SettingsSwitchRow(
                                icon = Icons.Outlined.Lock,
                                title = "App lock",
                                checked = uiState.isAppLockEnabled,
                                onCheckedChange = onToggleAppLock,
                                testTag = "switch_app_lock"
                            )
                            SectionDivider()
                            SettingsSwitchRow(
                                icon = Icons.Outlined.CheckCircle,
                                title = "Biometric unlock",
                                checked = uiState.isBiometricEnabled,
                                onCheckedChange = onToggleBiometricUnlock,
                                testTag = "switch_biometric_unlock"
                            )
                        }
                    }

                    // 2. Auto-capture
                    item {
                        SettingsSection(title = "Auto-capture", containerColor = containerColor) {
                            SettingsSwitchRow(
                                icon = Icons.Outlined.Notifications,
                                title = "SMS auto-capture",
                                subtitle = if (uiState.isSmsCaptureEnabled) {
                                    "Active • On-device"
                                } else {
                                    "Paused"
                                },
                                subtitleColor = if (uiState.isSmsCaptureEnabled) {
                                    LedgerlyTheme.colors.credit
                                } else {
                                    LedgerlyTheme.colorScheme.onSurfaceVariant
                                },
                                checked = uiState.isSmsCaptureEnabled,
                                onCheckedChange = onToggleSmsCapture,
                                testTag = "switch_sms_capture"
                            )
                            SectionDivider()
                            SettingsStatusRow(
                                icon = Icons.Outlined.Notifications,
                                title = "Notification access",
                                statusText = if (uiState.isNotificationAccessGranted) {
                                    "Granted • Instant alerts"
                                } else {
                                    "Not granted • Tap to enable"
                                },
                                statusColor = if (uiState.isNotificationAccessGranted) {
                                    LedgerlyTheme.colors.credit
                                } else {
                                    LedgerlyTheme.colors.warning
                                },
                                onClick = onOpenNotificationAccess,
                                testTag = "row_notification_access"
                            )
                            SectionDivider()
                            SettingsStatusRow(
                                icon = Icons.Outlined.Email,
                                title = "Email",
                                statusText = if (uiState.isEmailConnected && !uiState.connectedEmail.isNullOrBlank()) {
                                    "Connected • ${uiState.connectedEmail}"
                                } else if (uiState.isEmailConnected) {
                                    "Connected"
                                } else {
                                    "Not connected • Tap to link"
                                },
                                statusColor = if (uiState.isEmailConnected) {
                                    LedgerlyTheme.colors.credit
                                } else {
                                    LedgerlyTheme.colorScheme.onSurfaceVariant
                                },
                                onClick = onNavigateToConnectEmail,
                                testTag = "row_email_connect"
                            )
                            if (uiState.isEmailConnected) {
                                SectionDivider()
                                SettingsStatusRow(
                                    icon = Icons.Outlined.Notifications,
                                    title = "Review queue",
                                    statusText = if (uiState.pendingReviewCount > 0) {
                                        "${uiState.pendingReviewCount} pending"
                                    } else {
                                        "Nothing to review"
                                    },
                                    statusColor = if (uiState.pendingReviewCount > 0) {
                                        LedgerlyTheme.colors.warning
                                    } else {
                                        LedgerlyTheme.colorScheme.onSurfaceVariant
                                    },
                                    onClick = onNavigateToReviewQueue,
                                    testTag = "row_review_queue"
                                )
                            }
                            SectionDivider()
                            SettingsStatusRow(
                                icon = Icons.Outlined.Info,
                                title = "Disable battery optimization",
                                statusText = "Keep background capture reliable",
                                statusColor = LedgerlyTheme.colorScheme.onSurfaceVariant,
                                onClick = { showBatteryHelpDialog = true },
                                testTag = "row_battery_optimization_help"
                            )
                        }
                    }

                    // 3. Data
                    item {
                        SettingsSection(title = "Data", containerColor = containerColor) {
                            SettingsActionRow(
                                icon = Icons.Outlined.List,
                                title = "Import bank CSV",
                                onClick = onNavigateToImportExport,
                                testTag = "row_import_csv"
                            )
                            SectionDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.List,
                                title = "Export CSV / PDF",
                                onClick = onNavigateToImportExport,
                                testTag = "row_export_data"
                            )
                            SectionDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.Settings,
                                title = "Backup",
                                trailingText = "On-device",
                                onClick = {
                                    onDataAction("Your data is stored locally in an on-device database.")
                                }
                            )
                            SectionDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.Settings,
                                title = "Restore",
                                onClick = {
                                    onDataAction("Select a previously exported CSV file to restore.")
                                }
                            )
                        }
                    }

                    // 4. Categories and Rules (+ Budgets)
                    item {
                        SettingsSection(
                            title = "Categories and Rules",
                            containerColor = containerColor
                        ) {
                            SettingsActionRow(
                                icon = Icons.Outlined.Star,
                                title = "Manage categories & rules",
                                trailingText = "${uiState.ruleCount} rules",
                                onClick = onNavigateToCategoriesAndRules,
                                testTag = "row_categories_and_rules"
                            )
                            SectionDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.List,
                                title = "Monthly budgets",
                                trailingText = "Configure",
                                onClick = onNavigateToBudgets,
                                testTag = "row_monthly_budgets"
                            )
                        }
                    }

                    // 5. Saving & Budget alerts
                    item {
                        SettingsSection(title = "Saving", containerColor = containerColor) {
                            SettingsActionRow(
                                icon = Icons.Outlined.Star,
                                title = "Monthly limit",
                                trailingText = uiState.manualMonthlyLimitPaise?.let {
                                    com.user.ledgerly.ui.components.formatIndianRupees(it)
                                } ?: "Not set",
                                onClick = onOpenLimitSheet,
                                testTag = "row_monthly_limit"
                            )
                            SectionDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.Star,
                                title = "Spending limit & saving tips",
                                trailingText = "From your average",
                                onClick = onNavigateToSavingsTips,
                                testTag = "row_savings_tips"
                            )
                        }
                    }

                    // 5b. Budget alerts
                    item {
                        SettingsSection(title = "Budget alerts", containerColor = containerColor) {
                            if (!uiState.notificationsAllowed) {
                                com.user.ledgerly.ui.components.NotificationsOffBanner(
                                    onOpenSettings = onOpenAppNotificationSettings,
                                    modifier = Modifier.padding(LedgerlySpacing.cardPadding)
                                )
                                SectionDivider()
                            }
                            SettingsSwitchRow(
                                icon = Icons.Outlined.Notifications,
                                title = "Alert me",
                                subtitle = "Always alert at 100%",
                                checked = uiState.budgetAlertsEnabled,
                                onCheckedChange = onToggleBudgetAlerts,
                                testTag = "switch_budget_alerts"
                            )
                            SectionDivider()
                            Column(
                                modifier = Modifier.padding(LedgerlySpacing.cardPadding),
                                verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
                            ) {
                                Text(
                                    text = "Warn me at",
                                    style = LedgerlyTheme.typography.bodyMedium,
                                    color = LedgerlyTheme.colorScheme.onSurface
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(LedgerlyTheme.shapes.medium)
                                        .background(segmentedBg)
                                        .padding(LedgerlySpacing.gutterXs),
                                    horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
                                ) {
                                    listOf(50, 70, 80, 90).forEach { percent ->
                                        val selected = uiState.warnThresholdPercent == percent
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 36.dp)
                                                .clip(LedgerlyTheme.shapes.small)
                                                .background(if (selected) containerColor else Color.Transparent)
                                                .clickable { onWarnThresholdSelected(percent) }
                                                .testTag("warn_threshold_$percent"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$percent%",
                                                style = LedgerlyTheme.typography.labelMedium,
                                                color = if (selected) {
                                                    LedgerlyTheme.colorScheme.primary
                                                } else {
                                                    LedgerlyTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            if (com.user.ledgerly.BuildConfig.DEBUG) {
                                SectionDivider()
                                SettingsActionRow(
                                    icon = Icons.Outlined.Notifications,
                                    title = "Send test budget alert",
                                    trailingText = "Debug",
                                    onClick = onSendTestBudgetAlert,
                                    testTag = "row_send_test_budget_alert"
                                )
                            }
                        }
                    }

                    // 6. Appearance
                    item {
                        SettingsSection(title = "Appearance", containerColor = containerColor) {
                            Column(
                                modifier = Modifier.padding(LedgerlySpacing.cardPadding),
                                verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Settings,
                                        contentDescription = null,
                                        tint = LedgerlyTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Theme",
                                        style = LedgerlyTheme.typography.bodyMedium,
                                        color = LedgerlyTheme.colorScheme.onSurface
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(LedgerlyTheme.shapes.medium)
                                        .background(segmentedBg)
                                        .padding(LedgerlySpacing.gutterXs),
                                    horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
                                ) {
                                    listOf(
                                        0 to "System",
                                        1 to "Light",
                                        2 to "Dark"
                                    ).forEach { (themeIndex, label) ->
                                        val selected = uiState.selectedTheme == themeIndex
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 36.dp)
                                                .clip(LedgerlyTheme.shapes.small)
                                                .background(
                                                    if (selected) containerColor else Color.Transparent
                                                )
                                                .clickable { onThemeSelected(themeIndex) }
                                                .testTag("theme_option_$label"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                style = LedgerlyTheme.typography.labelMedium,
                                                color = if (selected) {
                                                    LedgerlyTheme.colorScheme.primary
                                                } else {
                                                    LedgerlyTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 7. About
                    item {
                        SettingsSection(title = "About", containerColor = containerColor) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .padding(
                                        horizontal = LedgerlySpacing.cardPadding,
                                        vertical = LedgerlySpacing.gutterMd
                                    ),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = null,
                                        tint = LedgerlyTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Version",
                                        style = LedgerlyTheme.typography.bodyMedium,
                                        color = LedgerlyTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    style = LedgerlyTheme.typography.labelMedium.copy(
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            SectionDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.Lock,
                                title = "Privacy",
                                trailingText = "On-device",
                                onClick = { showPrivacyDialog = true }
                            )
                            SectionDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.Info,
                                title = "Open source",
                                trailingText = "MIT",
                                onClick = {
                                    onDataAction("Ledgerly is free and open-source software.")
                                }
                            )
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(LedgerlySpacing.gutterMd))
                    }
                }
            }
        }
    }

    if (showBatteryHelpDialog) {
        AlertDialog(
            onDismissRequest = { showBatteryHelpDialog = false },
            title = {
                Text(
                    text = "Disable battery optimization",
                    style = LedgerlyTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "Some Android phones pause background SMS and UPI notification listeners to save battery.\n\n" +
                        "To keep auto-capture reliable:\n" +
                        "1. Tap Open battery settings below.\n" +
                        "2. Find Ledgerly in the app list.\n" +
                        "3. Choose Unrestricted or Don't optimize.",
                    style = LedgerlyTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBatteryHelpDialog = false
                        onOpenBatteryOptimizationSettings()
                    }
                ) {
                    Text("Open battery settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatteryHelpDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = {
                Text(
                    text = "On-device privacy",
                    style = LedgerlyTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "All bank SMS parsing, UPI notification capture, and spending analytics run 100% locally on your device. No financial data is sent to external servers.",
                    style = LedgerlyTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text("Got it")
                }
            }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    containerColor: Color,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)) {
        Text(
            text = title,
            style = LedgerlyTheme.typography.labelLarge,
            color = LedgerlyTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = LedgerlySpacing.gutterXs)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = LedgerlyTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = containerColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column {
                content()
            }
        }
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        color = LedgerlyTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    )
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
    subtitleColor: Color = LedgerlyTheme.colorScheme.onSurfaceVariant,
    testTag: String = ""
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(
                horizontal = LedgerlySpacing.cardPadding,
                vertical = LedgerlySpacing.gutterSm
            )
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LedgerlyTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = LedgerlyTheme.typography.bodyMedium,
                    color = LedgerlyTheme.colorScheme.onSurface
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = LedgerlyTheme.typography.labelMedium,
                        color = subtitleColor
                    )
                }
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SettingsStatusRow(
    icon: ImageVector,
    title: String,
    statusText: String,
    statusColor: Color,
    onClick: () -> Unit,
    testTag: String = ""
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .clickable(onClick = onClick)
            .padding(
                horizontal = LedgerlySpacing.cardPadding,
                vertical = LedgerlySpacing.gutterMd
            )
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LedgerlyTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = LedgerlyTheme.typography.bodyMedium,
                    color = LedgerlyTheme.colorScheme.onSurface
                )
                Text(
                    text = statusText,
                    style = LedgerlyTheme.typography.labelMedium,
                    color = statusColor
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = LedgerlyTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    trailingText: String? = null,
    testTag: String = ""
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable(onClick = onClick)
            .padding(
                horizontal = LedgerlySpacing.cardPadding,
                vertical = LedgerlySpacing.gutterMd
            )
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LedgerlyTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = LedgerlyTheme.typography.bodyMedium,
                color = LedgerlyTheme.colorScheme.onSurface
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
        ) {
            if (trailingText != null) {
                Text(
                    text = trailingText,
                    style = LedgerlyTheme.typography.labelMedium,
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = LedgerlyTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private val previewSettingsState = SettingsUiState.Content(
    selectedTheme = 0,
    isAppLockEnabled = true,
    isBiometricEnabled = true,
    isSmsCaptureEnabled = true,
    isNotificationAccessGranted = false,
    smsPermissionStatus = PermissionStatus.GRANTED,
    defaultMonthlyBudgetPaise = 3000000L,
    ruleCount = 12
)

@Preview(name = "SettingsScreen Light", showBackground = true)
@Composable
private fun SettingsScreenLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        SettingsScreen(uiState = previewSettingsState)
    }
}

@Preview(name = "SettingsScreen Dark", showBackground = true)
@Composable
private fun SettingsScreenDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        SettingsScreen(uiState = previewSettingsState)
    }
}
