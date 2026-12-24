package com.user.ledgerly.ui.email

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.user.ledgerly.ui.components.EmptyState
import com.user.ledgerly.ui.theme.LedgerlySpacing
import com.user.ledgerly.ui.theme.LedgerlyTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val IST_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")
private val SYNC_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH).withZone(IST_ZONE)

@Composable
fun ConnectEmailRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ConnectEmailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val statusMessage = (uiState as? ConnectEmailUiState.Content)?.statusMessage
    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            snackbarHostState.showSnackbar(statusMessage)
            viewModel.onStatusMessageConsumed()
        }
    }

    ConnectEmailScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onProviderSelected = viewModel::onProviderSelected,
        onEmailChanged = viewModel::onEmailChanged,
        onAppPasswordChanged = viewModel::onAppPasswordChanged,
        onConnect = viewModel::onConnect,
        onSyncNow = viewModel::onSyncNow,
        onDisconnect = viewModel::onDisconnect,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectEmailScreen(
    uiState: ConnectEmailUiState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onNavigateBack: () -> Unit = {},
    onProviderSelected: (EmailProviderOption) -> Unit = {},
    onEmailChanged: (String) -> Unit = {},
    onAppPasswordChanged: (String) -> Unit = {},
    onConnect: () -> Unit = {},
    onSyncNow: () -> Unit = {},
    onDisconnect: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var providerMenuExpanded by remember { mutableStateOf(false) }
    var showHowToTip by remember { mutableStateOf(false) }

    val isDark = isSystemInDarkTheme()
    val cardColor = if (isDark) {
        LedgerlyTheme.colorScheme.surfaceContainer
    } else {
        LedgerlyTheme.colorScheme.surfaceContainerLowest
    }
    val inputBg = if (isDark) {
        LedgerlyTheme.colorScheme.surfaceContainerHigh
    } else {
        LedgerlyTheme.colorScheme.surfaceContainerLow
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LedgerlyTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LedgerlySpacing.pageMargin, vertical = LedgerlySpacing.gutterMd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .size(LedgerlySpacing.minTouchTarget)
                        .clip(CircleShape)
                        .background(inputBg)
                        .testTag("connect_email_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = LedgerlyTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = "Connect email",
                    style = LedgerlyTheme.typography.titleLarge,
                    color = LedgerlyTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    ) { innerPadding ->
        when (uiState) {
            ConnectEmailUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LedgerlyTheme.colorScheme.primary)
                }
            }

            is ConnectEmailUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "Could not load email settings",
                        description = uiState.message
                    )
                }
            }

            is ConnectEmailUiState.Content -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = LedgerlySpacing.pageMargin)
                        .padding(bottom = LedgerlySpacing.gutterXl),
                    verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
                ) {
                    // Privacy Guarantee Banner
                    Surface(
                        color = LedgerlyTheme.colorScheme.secondaryContainer,
                        shape = LedgerlyTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(LedgerlySpacing.cardPadding),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = LedgerlyTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Read-only. Only bank emails. Parsed on your phone.",
                                style = LedgerlyTheme.typography.bodyMedium,
                                color = LedgerlyTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    // Error banner if connect/sync failed
                    AnimatedVisibility(visible = uiState.submitError != null) {
                        Surface(
                            color = LedgerlyTheme.colorScheme.errorContainer,
                            shape = LedgerlyTheme.shapes.large,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("connect_email_error_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(LedgerlySpacing.cardPadding),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Warning,
                                    contentDescription = null,
                                    tint = LedgerlyTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = uiState.submitError.orEmpty(),
                                    style = LedgerlyTheme.typography.bodyMedium,
                                    color = LedgerlyTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    // Connect Email Form Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = LedgerlyTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = cardColor),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(LedgerlySpacing.cardPadding),
                            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
                        ) {
                            // Provider Dropdown
                            Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)) {
                                Text(
                                    text = "Email provider",
                                    style = LedgerlyTheme.typography.labelLarge,
                                    color = LedgerlyTheme.colorScheme.onSurface
                                )
                                ExposedDropdownMenuBox(
                                    expanded = providerMenuExpanded,
                                    onExpandedChange = {
                                        if (!uiState.isConnecting) {
                                            providerMenuExpanded = !providerMenuExpanded
                                        }
                                    }
                                ) {
                                    OutlinedTextField(
                                        value = uiState.selectedProvider.label,
                                        onValueChange = {},
                                        readOnly = true,
                                        enabled = !uiState.isConnecting,
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(
                                                expanded = providerMenuExpanded
                                            )
                                        },
                                        shape = LedgerlyTheme.shapes.large,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            unfocusedContainerColor = inputBg,
                                            focusedContainerColor = inputBg,
                                            unfocusedBorderColor = LedgerlyTheme.colorScheme.outlineVariant,
                                            focusedBorderColor = LedgerlyTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                            .testTag("email_provider_dropdown")
                                    )
                                    ExposedDropdownMenu(
                                        expanded = providerMenuExpanded,
                                        onDismissRequest = { providerMenuExpanded = false }
                                    ) {
                                        EmailProviderOption.entries.forEach { option ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = option.label,
                                                        style = LedgerlyTheme.typography.bodyMedium
                                                    )
                                                },
                                                onClick = {
                                                    onProviderSelected(option)
                                                    providerMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // Email Address
                            Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)) {
                                Text(
                                    text = "Email address",
                                    style = LedgerlyTheme.typography.labelLarge,
                                    color = LedgerlyTheme.colorScheme.onSurface
                                )
                                OutlinedTextField(
                                    value = uiState.emailInput,
                                    onValueChange = onEmailChanged,
                                    enabled = !uiState.isConnecting,
                                    placeholder = {
                                        Text(
                                            text = "arjun.mehta@gmail.com",
                                            style = LedgerlyTheme.typography.bodyMedium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Email,
                                            contentDescription = null,
                                            tint = LedgerlyTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    isError = uiState.emailError != null,
                                    supportingText = uiState.emailError?.let { error ->
                                        { Text(text = error, style = LedgerlyTheme.typography.labelMedium) }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        imeAction = ImeAction.Next
                                    ),
                                    shape = LedgerlyTheme.shapes.large,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        unfocusedContainerColor = inputBg,
                                        focusedContainerColor = inputBg,
                                        unfocusedBorderColor = LedgerlyTheme.colorScheme.outlineVariant,
                                        focusedBorderColor = LedgerlyTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("email_address_input")
                                )
                            }

                            // App Password (strictly masked, cleared on submit so it is never shown after entry)
                            Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)) {
                                Text(
                                    text = "App password",
                                    style = LedgerlyTheme.typography.labelLarge,
                                    color = LedgerlyTheme.colorScheme.onSurface
                                )
                                OutlinedTextField(
                                    value = uiState.appPasswordInput,
                                    onValueChange = onAppPasswordChanged,
                                    enabled = !uiState.isConnecting,
                                    placeholder = {
                                        Text(
                                            text = if (uiState.isConnected) {
                                                "Enter new app password to reconnect"
                                            } else {
                                                "16-character app password"
                                            },
                                            style = LedgerlyTheme.typography.bodyMedium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = null,
                                            tint = LedgerlyTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    isError = uiState.passwordError != null,
                                    supportingText = uiState.passwordError?.let { error ->
                                        { Text(text = error, style = LedgerlyTheme.typography.labelMedium) }
                                    },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    textStyle = LedgerlyTheme.typography.bodyMedium.copy(
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    shape = LedgerlyTheme.shapes.large,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        unfocusedContainerColor = inputBg,
                                        focusedContainerColor = inputBg,
                                        unfocusedBorderColor = LedgerlyTheme.colorScheme.outlineVariant,
                                        focusedBorderColor = LedgerlyTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("app_password_input")
                                )
                            }

                            // Helper link
                            Column(verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)) {
                                TextButton(
                                    onClick = { showHowToTip = !showHowToTip },
                                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = null,
                                        tint = LedgerlyTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(LedgerlySpacing.gutterXs))
                                    Text(
                                        text = "How to get an app password",
                                        style = LedgerlyTheme.typography.labelMedium,
                                        color = LedgerlyTheme.colorScheme.primary
                                    )
                                }

                                AnimatedVisibility(visible = showHowToTip) {
                                    Surface(
                                        color = inputBg,
                                        shape = LedgerlyTheme.shapes.small,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Open your Google or Microsoft Account → Security → 2-Step Verification → App passwords, then generate a 16-character password for Ledgerly.",
                                            style = LedgerlyTheme.typography.bodyMedium,
                                            color = LedgerlyTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(LedgerlySpacing.gutterSm)
                                        )
                                    }
                                }
                            }

                            // Connect button
                            Button(
                                onClick = onConnect,
                                enabled = !uiState.isConnecting,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = LedgerlyTheme.colorScheme.primary,
                                    contentColor = LedgerlyTheme.colorScheme.onPrimary,
                                    disabledContainerColor = LedgerlyTheme.colorScheme.surfaceContainerHighest,
                                    disabledContentColor = LedgerlyTheme.colorScheme.outline
                                ),
                                contentPadding = PaddingValues(
                                    horizontal = LedgerlySpacing.gutterLg,
                                    vertical = LedgerlySpacing.gutterSm
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
                                    .testTag("connect_email_submit_button")
                            ) {
                                if (uiState.isConnecting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = LedgerlyTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.size(LedgerlySpacing.gutterSm))
                                    Text(
                                        text = "Connecting...",
                                        style = LedgerlyTheme.typography.labelLarge
                                    )
                                } else {
                                    Text(
                                        text = if (uiState.isConnected) "Reconnect" else "Connect",
                                        style = LedgerlyTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }

                    // Connected Status Card
                    AnimatedVisibility(visible = uiState.isConnected && uiState.connectedEmail != null) {
                        ConnectedEmailStatusCard(
                            email = uiState.connectedEmail.orEmpty(),
                            providerLabel = uiState.connectedProvider.label,
                            lastSyncTimeMillis = uiState.lastSyncTimeMillis,
                            emailsReadToday = uiState.emailsReadToday,
                            isSyncing = uiState.isSyncing,
                            cardColor = cardColor,
                            onSyncNow = onSyncNow,
                            onDisconnect = onDisconnect
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectedEmailStatusCard(
    email: String,
    providerLabel: String,
    lastSyncTimeMillis: Long,
    emailsReadToday: Int,
    isSyncing: Boolean,
    cardColor: Color,
    onSyncNow: () -> Unit,
    onDisconnect: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("connected_email_status_card"),
        shape = LedgerlyTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(LedgerlySpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = LedgerlyTheme.colors.credit,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = email,
                        style = LedgerlyTheme.typography.titleMedium,
                        color = LedgerlyTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Connected • $providerLabel",
                        style = LedgerlyTheme.typography.labelMedium,
                        color = LedgerlyTheme.colors.credit
                    )
                }
            }

            HorizontalDivider(
                color = LedgerlyTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
                ) {
                    Text(
                        text = "Last sync",
                        style = LedgerlyTheme.typography.labelMedium,
                        color = LedgerlyTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatSyncTimeIst(lastSyncTimeMillis),
                        style = LedgerlyTheme.typography.titleMedium,
                        color = LedgerlyTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterXs)
                ) {
                    Text(
                        text = "Emails read today",
                        style = LedgerlyTheme.typography.labelMedium,
                        color = LedgerlyTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = emailsReadToday.toString(),
                        style = LedgerlyTheme.typography.titleMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = LedgerlyTheme.colorScheme.onSurface
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterSm)
            ) {
                Button(
                    onClick = onSyncNow,
                    enabled = !isSyncing,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LedgerlyTheme.colorScheme.secondaryContainer,
                        contentColor = LedgerlyTheme.colorScheme.onSecondaryContainer
                    ),
                    contentPadding = PaddingValues(horizontal = LedgerlySpacing.gutterMd, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("sync_now_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = LedgerlyTheme.colorScheme.onSecondaryContainer
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.size(LedgerlySpacing.gutterXs))
                    Text(
                        text = if (isSyncing) "Syncing..." else "Sync now",
                        style = LedgerlyTheme.typography.labelLarge
                    )
                }

                Button(
                    onClick = onDisconnect,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LedgerlyTheme.colorScheme.errorContainer,
                        contentColor = LedgerlyTheme.colorScheme.onErrorContainer
                    ),
                    contentPadding = PaddingValues(horizontal = LedgerlySpacing.gutterMd, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("disconnect_email_button")
                ) {
                    Text(
                        text = "Disconnect",
                        style = LedgerlyTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

private fun formatSyncTimeIst(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return "Never"
    val diffMs = System.currentTimeMillis() - timestampMillis
    return when {
        diffMs < 60_000L -> "Just now"
        diffMs < 3_600_000L -> "${diffMs / 60_000L} mins ago"
        else -> SYNC_TIME_FORMATTER.format(Instant.ofEpochMilli(timestampMillis))
    }
}

@Preview(name = "Connect Email Light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ConnectEmailLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        ConnectEmailScreen(
            uiState = ConnectEmailUiState.Content(
                selectedProvider = EmailProviderOption.GMAIL,
                emailInput = "arjun.mehta@gmail.com",
                isConnected = true,
                connectedEmail = "arjun.mehta@gmail.com",
                connectedProvider = EmailProviderOption.GMAIL,
                lastSyncTimeMillis = System.currentTimeMillis() - 120_000L,
                emailsReadToday = 4
            )
        )
    }
}

@Preview(name = "Connect Email Dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun ConnectEmailDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        ConnectEmailScreen(
            uiState = ConnectEmailUiState.Content(
                selectedProvider = EmailProviderOption.GMAIL,
                emailInput = "arjun.mehta@gmail.com",
                submitError = "Authentication failed. Check your app password.",
                isConnected = false
            )
        )
    }
}

@Preview(name = "Connect Email Loading", showBackground = true, widthDp = 390, heightDp = 400)
@Composable
private fun ConnectEmailLoadingPreview() {
    LedgerlyTheme(darkTheme = false) {
        ConnectEmailScreen(uiState = ConnectEmailUiState.Loading)
    }
}
