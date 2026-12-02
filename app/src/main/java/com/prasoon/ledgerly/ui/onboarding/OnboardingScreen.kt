package com.prasoon.ledgerly.ui.onboarding

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prasoon.ledgerly.domain.enums.PermissionStatus
import com.prasoon.ledgerly.ui.components.EmptyState
import com.prasoon.ledgerly.ui.theme.LedgerlySpacing
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme

@Composable
fun OnboardingRoute(
    onOnboardingComplete: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var openedAppSettingsForSms by remember { mutableStateOf(false) }
    var openedNotificationSettings by remember { mutableStateOf(false) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val readGranted = results[Manifest.permission.READ_SMS] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED
        val activity = context as? Activity
        val shouldShowRationale = activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.READ_SMS)
        viewModel.onSmsPermissionResult(
            granted = readGranted,
            shouldShowRationale = shouldShowRationale
        )
    }

    LaunchedEffect(uiState) {
        if ((uiState as? OnboardingUiState.Content)?.isCompleted == true) {
            onOnboardingComplete()
        }
    }

    DisposableEffect(lifecycleOwner, uiState) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val content = uiState as? OnboardingUiState.Content ?: return@LifecycleEventObserver
                if (content.step == OnboardingStep.SMS_ACCESS && openedAppSettingsForSms) {
                    openedAppSettingsForSms = false
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_SMS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        viewModel.onSmsPermissionResult(granted = true, shouldShowRationale = false)
                    }
                }
                if (content.step == OnboardingStep.NOTIFICATION_ACCESS && openedNotificationSettings) {
                    openedNotificationSettings = false
                    val enabled = NotificationManagerCompat.getEnabledListenerPackages(context)
                        .contains(context.packageName)
                    viewModel.onNotificationAccessResult(
                        granted = enabled,
                        userReturnedFromSettings = true
                    )
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    OnboardingScreen(
        uiState = uiState,
        onGetStarted = viewModel::onGetStarted,
        onBack = viewModel::onBack,
        onSkipAll = viewModel::onSkipOnboarding,
        onAllowSms = {
            val content = uiState as? OnboardingUiState.Content
            if (content?.smsPermanentlyDenied == true) {
                openedAppSettingsForSms = true
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                )
                context.startActivity(intent)
            } else {
                smsPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.READ_SMS,
                        Manifest.permission.RECEIVE_SMS
                    )
                )
            }
        },
        onOpenAppSettings = {
            openedAppSettingsForSms = true
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            )
            context.startActivity(intent)
        },
        onSkipSms = viewModel::onSkipSms,
        onAllowNotifications = {
            openedNotificationSettings = true
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            context.startActivity(intent)
        },
        modifier = modifier
    )
}

@Composable
fun OnboardingScreen(
    uiState: OnboardingUiState,
    onGetStarted: () -> Unit = {},
    onBack: () -> Unit = {},
    onSkipAll: () -> Unit = {},
    onAllowSms: () -> Unit = {},
    onOpenAppSettings: () -> Unit = {},
    onSkipSms: () -> Unit = {},
    onAllowNotifications: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        containerColor = LedgerlyTheme.colorScheme.background
    ) { innerPadding ->
        when (uiState) {
            OnboardingUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LedgerlyTheme.colorScheme.primary)
                }
            }

            is OnboardingUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "Unable to start onboarding",
                        description = uiState.message,
                        actionLabel = "Continue",
                        onActionClick = onSkipAll
                    )
                }
            }

            is OnboardingUiState.Content -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = LedgerlySpacing.pageMargin, vertical = LedgerlySpacing.gutterMd),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Header
                    OnboardingHeader(
                        step = uiState.step,
                        onBack = onBack,
                        onSkip = onSkipAll
                    )

                    // Center content
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        when (uiState.step) {
                            OnboardingStep.WELCOME -> WelcomeStepBody()
                            OnboardingStep.SMS_ACCESS -> SmsStepBody(
                                smsDeniedMessage = uiState.smsDeniedMessage,
                                smsPermanentlyDenied = uiState.smsPermanentlyDenied,
                                onOpenAppSettings = onOpenAppSettings
                            )
                            OnboardingStep.NOTIFICATION_ACCESS -> NotificationStepBody(
                                notificationDeniedMessage = uiState.notificationDeniedMessage
                            )
                        }
                    }

                    // Bottom step dots + CTAs
                    OnboardingFooter(
                        step = uiState.step,
                        smsPermanentlyDenied = uiState.smsPermanentlyDenied,
                        onGetStarted = onGetStarted,
                        onAllowSms = onAllowSms,
                        onSkipSms = onSkipSms,
                        onAllowNotifications = onAllowNotifications,
                        onSkipNotifications = onSkipAll
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingHeader(
    step: OnboardingStep,
    onBack: () -> Unit,
    onSkip: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (step == OnboardingStep.WELCOME) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(LedgerlyTheme.shapes.medium)
                        .background(LedgerlyTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountCircle,
                        contentDescription = null,
                        tint = LedgerlyTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = "Ledgerly",
                    style = LedgerlyTheme.typography.titleLarge,
                    color = LedgerlyTheme.colorScheme.onSurface
                )
            }
            TextButton(
                onClick = onSkip,
                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
            ) {
                Text(
                    text = "Skip",
                    style = LedgerlyTheme.typography.labelLarge,
                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(LedgerlySpacing.minTouchTarget)
                    .clip(CircleShape)
                    .background(LedgerlyTheme.colorScheme.surfaceContainerLow)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = LedgerlyTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.size(LedgerlySpacing.minTouchTarget))
        }
    }
}

@Composable
private fun WelcomeStepBody() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd),
        modifier = Modifier.padding(vertical = LedgerlySpacing.gutterMd)
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .clip(CircleShape)
                .background(LedgerlyTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.AccountCircle,
                contentDescription = null,
                tint = LedgerlyTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(56.dp)
            )
        }

        Surface(
            color = LedgerlyTheme.colors.creditContainer,
            shape = CircleShape
        ) {
            Row(
                modifier = Modifier.padding(horizontal = LedgerlySpacing.gutterMd, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = LedgerlyTheme.colors.onCreditContainer,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "100% on-device privacy",
                    style = LedgerlyTheme.typography.labelMedium,
                    color = LedgerlyTheme.colors.onCreditContainer
                )
            }
        }

        Text(
            text = "Track UPI spending automatically, privately",
            style = LedgerlyTheme.typography.headlineMedium,
            color = LedgerlyTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Your GPay, PhonePe, and bank UPI expenses organized in one calm place—with zero bank logins.",
            style = LedgerlyTheme.typography.bodyLarge,
            color = LedgerlyTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SmsStepBody(
    smsDeniedMessage: String?,
    smsPermanentlyDenied: Boolean,
    onOpenAppSettings: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd),
        modifier = Modifier.padding(vertical = LedgerlySpacing.gutterSm)
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(LedgerlyTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = LedgerlyTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(44.dp)
            )
        }

        Text(
            text = "Auto-read bank SMS",
            style = LedgerlyTheme.typography.headlineMedium,
            color = LedgerlyTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Text(
            text = "We read only bank transaction messages on your phone. Data never leaves your device.",
            style = LedgerlyTheme.typography.bodyLarge,
            color = LedgerlyTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        ReassuranceCard(
            firstIcon = Icons.Outlined.Check,
            firstText = "Ignores personal chats, promos, and OTPs",
            secondIcon = Icons.Outlined.Lock,
            secondText = "Processed offline, stored only on this phone"
        )

        if (smsDeniedMessage != null) {
            PermissionFeedbackCard(
                message = smsDeniedMessage,
                isError = smsPermanentlyDenied,
                actionLabel = if (smsPermanentlyDenied) "Open App Settings" else null,
                onAction = onOpenAppSettings
            )
        }
    }
}

@Composable
private fun NotificationStepBody(
    notificationDeniedMessage: String?
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd),
        modifier = Modifier.padding(vertical = LedgerlySpacing.gutterSm)
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(LedgerlyTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Notifications,
                contentDescription = null,
                tint = LedgerlyTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(44.dp)
            )
        }

        Text(
            text = "Instant UPI app alerts",
            style = LedgerlyTheme.typography.headlineMedium,
            color = LedgerlyTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Text(
            text = "We read only payment alerts from GPay, PhonePe, and Paytm on your phone. Nothing is ever uploaded.",
            style = LedgerlyTheme.typography.bodyLarge,
            color = LedgerlyTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        ReassuranceCard(
            firstIcon = Icons.Outlined.Notifications,
            firstText = "Catches wallet & UPI lite payments instantly",
            secondIcon = Icons.Outlined.Settings,
            secondText = "Pause or revoke access anytime in Settings"
        )

        if (notificationDeniedMessage != null) {
            PermissionFeedbackCard(
                message = notificationDeniedMessage,
                isError = false,
                actionLabel = null,
                onAction = {}
            )
        }
    }
}

@Composable
private fun ReassuranceCard(
    firstIcon: ImageVector,
    firstText: String,
    secondIcon: ImageVector,
    secondText: String
) {
    Surface(
        color = LedgerlyTheme.colorScheme.surfaceContainerLow,
        shape = LedgerlyTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(LedgerlySpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
            ) {
                Icon(
                    imageVector = firstIcon,
                    contentDescription = null,
                    tint = LedgerlyTheme.colors.credit,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = firstText,
                    style = LedgerlyTheme.typography.bodyMedium,
                    color = LedgerlyTheme.colorScheme.onSurface
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
            ) {
                Icon(
                    imageVector = secondIcon,
                    contentDescription = null,
                    tint = LedgerlyTheme.colors.credit,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = secondText,
                    style = LedgerlyTheme.typography.bodyMedium,
                    color = LedgerlyTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun PermissionFeedbackCard(
    message: String,
    isError: Boolean,
    actionLabel: String?,
    onAction: () -> Unit
) {
    val containerColor = if (isError) {
        LedgerlyTheme.colorScheme.errorContainer
    } else {
        LedgerlyTheme.colors.warningContainer
    }
    val contentColor = if (isError) {
        LedgerlyTheme.colorScheme.onErrorContainer
    } else {
        LedgerlyTheme.colors.onWarningContainer
    }

    Surface(
        color = containerColor,
        shape = LedgerlyTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("permission_feedback_card")
    ) {
        Column(
            modifier = Modifier.padding(LedgerlySpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
        ) {
            Text(
                text = message,
                style = LedgerlyTheme.typography.bodyMedium,
                color = contentColor
            )
            if (actionLabel != null) {
                TextButton(
                    onClick = onAction,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = LedgerlyTheme.typography.labelLarge,
                        color = contentColor
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingFooter(
    step: OnboardingStep,
    smsPermanentlyDenied: Boolean,
    onGetStarted: () -> Unit,
    onAllowSms: () -> Unit,
    onSkipSms: () -> Unit,
    onAllowNotifications: () -> Unit,
    onSkipNotifications: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = LedgerlySpacing.gutterSm),
        verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StepIndicator(activeIndex = step.index, totalSteps = 3)
        Spacer(modifier = Modifier.height(LedgerlySpacing.gutterXs))

        when (step) {
            OnboardingStep.WELCOME -> {
                Button(
                    onClick = onGetStarted,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LedgerlyTheme.colorScheme.primary,
                        contentColor = LedgerlyTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                        .testTag("onboarding_get_started")
                ) {
                    Text(
                        text = "Get started",
                        style = LedgerlyTheme.typography.labelLarge
                    )
                }
            }

            OnboardingStep.SMS_ACCESS -> {
                Button(
                    onClick = onAllowSms,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LedgerlyTheme.colorScheme.primary,
                        contentColor = LedgerlyTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                        .testTag("onboarding_allow_sms")
                ) {
                    Text(
                        text = if (smsPermanentlyDenied) "Open App Settings" else "Allow",
                        style = LedgerlyTheme.typography.labelLarge
                    )
                }
                TextButton(
                    onClick = onSkipSms,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                        .testTag("onboarding_skip_sms")
                ) {
                    Text(
                        text = "Skip, I will add manually",
                        style = LedgerlyTheme.typography.labelLarge,
                        color = LedgerlyTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OnboardingStep.NOTIFICATION_ACCESS -> {
                Button(
                    onClick = onAllowNotifications,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LedgerlyTheme.colorScheme.primary,
                        contentColor = LedgerlyTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                        .testTag("onboarding_allow_notifications")
                ) {
                    Text(
                        text = "Allow",
                        style = LedgerlyTheme.typography.labelLarge
                    )
                }
                TextButton(
                    onClick = onSkipNotifications,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                        .testTag("onboarding_skip_notifications")
                ) {
                    Text(
                        text = "Skip, I will add manually",
                        style = LedgerlyTheme.typography.labelLarge,
                        color = LedgerlyTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StepIndicator(activeIndex: Int, totalSteps: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(totalSteps) { index ->
            val isActive = index == activeIndex
            Box(
                modifier = Modifier
                    .height(8.dp)
                    .width(if (isActive) 24.dp else 8.dp)
                    .clip(CircleShape)
                    .background(
                        if (isActive) {
                            LedgerlyTheme.colorScheme.primary
                        } else {
                            LedgerlyTheme.colorScheme.outlineVariant
                        }
                    )
            )
        }
    }
}

@Preview(name = "Onboarding Step 1 Light", showBackground = true)
@Composable
private fun OnboardingStep1LightPreview() {
    LedgerlyTheme(darkTheme = false) {
        OnboardingScreen(
            uiState = OnboardingUiState.Content(step = OnboardingStep.WELCOME)
        )
    }
}

@Preview(name = "Onboarding Step 2 Denied Dark", showBackground = true)
@Composable
private fun OnboardingStep2DeniedDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        OnboardingScreen(
            uiState = OnboardingUiState.Content(
                step = OnboardingStep.SMS_ACCESS,
                smsPermissionStatus = PermissionStatus.DENIED,
                smsDeniedMessage = "SMS permission was denied. Ledgerly needs SMS access to read bank alerts, or you can skip and add transactions manually."
            )
        )
    }
}

@Preview(name = "Onboarding Step 3 Light", showBackground = true)
@Composable
private fun OnboardingStep3LightPreview() {
    LedgerlyTheme(darkTheme = false) {
        OnboardingScreen(
            uiState = OnboardingUiState.Content(step = OnboardingStep.NOTIFICATION_ACCESS)
        )
    }
}
