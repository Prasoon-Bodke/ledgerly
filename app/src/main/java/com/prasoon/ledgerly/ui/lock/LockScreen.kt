package com.prasoon.ledgerly.ui.lock

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prasoon.ledgerly.ui.components.EmptyState
import com.prasoon.ledgerly.ui.theme.LedgerlySpacing
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme

@Composable
fun LockRoute(
    modifier: Modifier = Modifier,
    viewModel: LockViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? FragmentActivity

    val launchBiometricPrompt = remember(activity, viewModel) {
        {
            if (activity != null) {
                val biometricManager = BiometricManager.from(activity)
                val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
                val canAuth = biometricManager.canAuthenticate(authenticators)
                if (canAuth == BiometricManager.BIOMETRIC_SUCCESS) {
                    val executor = ContextCompat.getMainExecutor(activity)
                    val prompt = BiometricPrompt(
                        activity,
                        executor,
                        object : BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(
                                result: BiometricPrompt.AuthenticationResult
                            ) {
                                viewModel.onBiometricSucceeded()
                            }

                            override fun onAuthenticationError(
                                errorCode: Int,
                                errString: CharSequence
                            ) {
                                val switchToPin =
                                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                                        errorCode == BiometricPrompt.ERROR_NO_BIOMETRICS ||
                                        errorCode == BiometricPrompt.ERROR_HW_NOT_PRESENT
                                viewModel.onBiometricError(
                                    message = errString.toString(),
                                    switchToPin = switchToPin
                                )
                            }

                            override fun onAuthenticationFailed() {
                                viewModel.onBiometricError(
                                    message = "Fingerprint not recognized. Try again.",
                                    switchToPin = false
                                )
                            }
                        }
                    )
                    val promptInfo = BiometricPrompt.PromptInfo.Builder()
                        .setTitle("Unlock Ledgerly")
                        .setSubtitle("Verify your identity to continue")
                        .setNegativeButtonText("Use PIN")
                        .build()
                    prompt.authenticate(promptInfo)
                } else {
                    viewModel.onBiometricError(
                        message = "Biometric unavailable",
                        switchToPin = true
                    )
                }
            } else {
                viewModel.onBiometricSucceeded()
            }
        }
    }

    val contentState = uiState as? LockUiState.Content
    LaunchedEffect(contentState?.biometricAvailable, contentState?.showPinEntry) {
        if (contentState != null && contentState.biometricAvailable && !contentState.showPinEntry) {
            launchBiometricPrompt()
        }
    }

    LockScreen(
        uiState = uiState,
        onFingerprintClick = launchBiometricPrompt,
        onUsePinClick = viewModel::switchToPinMode,
        onUseBiometricClick = viewModel::switchToBiometricMode,
        onPinDigit = { digit ->
            val hasPin = (uiState as? LockUiState.Content)?.hasPin ?: false
            viewModel.onPinDigitEntered(digit, hasPin)
        },
        onPinBackspace = viewModel::onPinBackspace,
        modifier = modifier
    )
}

@Composable
fun LockScreen(
    uiState: LockUiState,
    onFingerprintClick: () -> Unit = {},
    onUsePinClick: () -> Unit = {},
    onUseBiometricClick: () -> Unit = {},
    onPinDigit: (Char) -> Unit = {},
    onPinBackspace: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = LedgerlyTheme.colorScheme.surface
    ) {
        when (uiState) {
            LockUiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LedgerlyTheme.colorScheme.primary)
                }
            }

            LockUiState.Empty -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "App lock inactive",
                        description = "Enable app lock in Settings to protect your data."
                    )
                }
            }

            is LockUiState.Error -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "Lock error",
                        description = uiState.message
                    )
                }
            }

            is LockUiState.Content -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(
                            horizontal = LedgerlySpacing.pageMargin,
                            vertical = LedgerlySpacing.gutterXl
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Spacer(modifier = Modifier.height(LedgerlySpacing.gutterLg))

                    // App logo & heading
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(LedgerlyTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = LedgerlyTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(40.dp)
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
                        ) {
                            Text(
                                text = "Ledgerly",
                                style = LedgerlyTheme.typography.titleLarge,
                                color = LedgerlyTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when {
                                    !uiState.showPinEntry -> "Unlock to continue"
                                    uiState.hasPin -> "Enter PIN"
                                    else -> "Create 4-digit PIN"
                                },
                                style = LedgerlyTheme.typography.headlineMedium,
                                color = LedgerlyTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                        }

                        if (!uiState.errorMessage.isNullOrBlank()) {
                            Text(
                                text = uiState.errorMessage,
                                style = LedgerlyTheme.typography.bodyMedium,
                                color = LedgerlyTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("lock_error_text")
                            )
                        }
                    }

                    if (!uiState.showPinEntry) {
                        // Biometric prompt trigger & Use PIN fallback
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd),
                            modifier = Modifier.padding(bottom = LedgerlySpacing.gutterLg)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(80.dp)
                                    .clip(CircleShape)
                                    .background(LedgerlyTheme.colorScheme.secondaryContainer)
                                    .clickable(
                                        role = Role.Button,
                                        onClick = onFingerprintClick
                                    )
                                    .semantics {
                                        contentDescription = "Unlock with fingerprint"
                                    }
                                    .testTag("fingerprint_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                FingerprintGlyph(
                                    color = LedgerlyTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(36.dp)
                                )
                            }

                            TextButton(
                                onClick = onUsePinClick,
                                shape = CircleShape,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                                    .testTag("use_pin_button")
                            ) {
                                Text(
                                    text = "Use PIN",
                                    style = LedgerlyTheme.typography.labelLarge,
                                    color = LedgerlyTheme.colorScheme.primary
                                )
                            }
                        }
                    } else {
                        // PIN Fallback Keypad
                        PinEntrySection(
                            pinLength = uiState.pinInput.length,
                            hasError = !uiState.errorMessage.isNullOrBlank(),
                            biometricAvailable = uiState.biometricAvailable,
                            onDigit = onPinDigit,
                            onBackspace = onPinBackspace,
                            onUseBiometric = onUseBiometricClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PinEntrySection(
    pinLength: Int,
    hasError: Boolean,
    biometricAvailable: Boolean,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onUseBiometric: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val keyBg = if (isDark) {
        LedgerlyTheme.colorScheme.surfaceContainerHigh
    } else {
        LedgerlyTheme.colorScheme.surfaceContainerLow
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterLg),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pin_entry_section")
    ) {
        // 4 PIN dots
        Row(
            horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(4) { index ->
                val filled = index < pinLength
                val dotColor = when {
                    hasError -> LedgerlyTheme.colorScheme.error
                    filled -> LedgerlyTheme.colorScheme.primary
                    else -> LedgerlyTheme.colorScheme.outlineVariant
                }
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }

        // 3x4 keypad
        val rows = listOf(
            listOf('1', '2', '3'),
            listOf('4', '5', '6'),
            listOf('7', '8', '9')
        )
        Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)) {
            rows.forEach { rowDigits ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterLg),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowDigits.forEach { digit ->
                        PinKeyButton(
                            label = digit.toString(),
                            containerColor = keyBg,
                            onClick = { onDigit(digit) }
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterLg),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (biometricAvailable) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onUseBiometric)
                            .testTag("use_fingerprint_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        FingerprintGlyph(
                            color = LedgerlyTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(64.dp))
                }

                PinKeyButton(
                    label = "0",
                    containerColor = keyBg,
                    onClick = { onDigit('0') }
                )

                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBackspace)
                        .testTag("pin_backspace_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Backspace",
                        tint = LedgerlyTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PinKeyButton(
    label: String,
    containerColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("pin_key_$label"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = LedgerlyTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
            color = LedgerlyTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun FingerprintGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.08f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        val cx = size.width / 2f
        val cy = size.height / 2f

        // Concentric fingerprint arcs
        val radii = listOf(0.45f, 0.32f, 0.19f)
        radii.forEachIndexed { idx, factor ->
            val r = size.minDimension * factor
            drawArc(
                color = color,
                startAngle = 200f + idx * 12f,
                sweepAngle = 140f - idx * 12f,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2f, r * 2f),
                style = stroke
            )
            drawArc(
                color = color,
                startAngle = 20f,
                sweepAngle = 120f - idx * 15f,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2f, r * 2f),
                style = stroke
            )
        }
        drawLine(
            color = color,
            start = Offset(cx, cy - size.minDimension * 0.06f),
            end = Offset(cx, cy + size.minDimension * 0.22f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}

@Preview(name = "LockScreen Biometric Light", showBackground = true)
@Composable
private fun LockScreenBiometricLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        LockScreen(
            uiState = LockUiState.Content(
                biometricAvailable = true,
                hasPin = true,
                showPinEntry = false,
                pinInput = ""
            )
        )
    }
}

@Preview(name = "LockScreen Biometric Dark", showBackground = true)
@Composable
private fun LockScreenBiometricDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        LockScreen(
            uiState = LockUiState.Content(
                biometricAvailable = true,
                hasPin = true,
                showPinEntry = false,
                pinInput = ""
            )
        )
    }
}

@Preview(name = "LockScreen PIN Light", showBackground = true)
@Composable
private fun LockScreenPinLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        LockScreen(
            uiState = LockUiState.Content(
                biometricAvailable = true,
                hasPin = true,
                showPinEntry = true,
                pinInput = "12"
            )
        )
    }
}
