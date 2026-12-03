package com.prasoon.ledgerly.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prasoon.ledgerly.domain.enums.PermissionStatus
import com.prasoon.ledgerly.ui.components.EmptyState
import com.prasoon.ledgerly.ui.components.formatIndianRupees
import com.prasoon.ledgerly.ui.theme.LedgerlySpacing
import com.prasoon.ledgerly.ui.theme.LedgerlyTheme

@Composable
fun SettingsRoute(
    onNavigateToCategoriesAndRules: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreen(
        uiState = uiState,
        onNavigateToCategoriesAndRules = onNavigateToCategoriesAndRules,
        modifier = modifier
    )
}

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onNavigateToCategoriesAndRules: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    when (uiState) {
        SettingsUiState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = LedgerlyTheme.colorScheme.primary)
            }
        }

        SettingsUiState.Empty -> {
            Box(
                modifier = modifier.fillMaxSize(),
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
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                EmptyState(
                    title = "Could not load settings",
                    description = uiState.message
                )
            }
        }

        is SettingsUiState.Content -> {
            val containerColor = if (isSystemInDarkTheme()) {
                LedgerlyTheme.colorScheme.surfaceContainer
            } else {
                LedgerlyTheme.colorScheme.surfaceContainerLowest
            }

            val themeLabel = when (uiState.selectedTheme) {
                1 -> "Light"
                2 -> "Dark"
                else -> "System default"
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(LedgerlySpacing.pageMargin),
                verticalArrangement = Arrangement.spacedBy(LedgerlySpacing.gutterMd)
            ) {
                item {
                    Text(
                        text = "Settings",
                        style = LedgerlyTheme.typography.headlineMedium,
                        color = LedgerlyTheme.colorScheme.onSurface
                    )
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = LedgerlyTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = containerColor),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column {
                            SettingSummaryRow(label = "Appearance", value = themeLabel)
                            HorizontalDivider(
                                color = LedgerlyTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            )
                            SettingSummaryRow(
                                label = "Default monthly budget",
                                value = formatIndianRupees(uiState.defaultMonthlyBudgetPaise)
                            )
                            HorizontalDivider(
                                color = LedgerlyTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            )
                            SettingSummaryRow(
                                label = "Auto-categorize UPI",
                                value = if (uiState.isAutoCategorizeEnabled) "Enabled" else "Off"
                            )
                            HorizontalDivider(
                                color = LedgerlyTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            )
                            SettingSummaryRow(
                                label = "Biometric app lock",
                                value = if (uiState.isBiometricEnabled) "Enabled" else "Off"
                            )
                            HorizontalDivider(
                                color = LedgerlyTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            )
                            SettingSummaryRow(
                                label = "SMS auto-detection",
                                value = uiState.smsPermissionStatus.name.lowercase()
                                    .replace('_', ' ')
                                    .replaceFirstChar { it.uppercase() }
                            )
                        }
                    }
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = LedgerlyTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = containerColor),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 64.dp)
                                .clickable(onClick = onNavigateToCategoriesAndRules)
                                .padding(
                                    horizontal = LedgerlySpacing.cardPadding,
                                    vertical = LedgerlySpacing.gutterMd
                                ),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Categories and rules",
                                    style = LedgerlyTheme.typography.titleMedium,
                                    color = LedgerlyTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Manage merchant auto-categorization",
                                    style = LedgerlyTheme.typography.labelMedium,
                                    color = LedgerlyTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = "Open Categories and rules",
                                tint = LedgerlyTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSummaryRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = LedgerlySpacing.minTouchTarget)
            .padding(horizontal = LedgerlySpacing.cardPadding, vertical = LedgerlySpacing.gutterMd),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = LedgerlyTheme.typography.bodyMedium,
            color = LedgerlyTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = LedgerlyTheme.typography.labelMedium,
            color = LedgerlyTheme.colorScheme.onSurfaceVariant
        )
    }
}

private val previewSettingsState = SettingsUiState.Content(
    selectedTheme = 0,
    isBiometricEnabled = true,
    isAutoCategorizeEnabled = true,
    smsPermissionStatus = PermissionStatus.GRANTED,
    defaultMonthlyBudgetPaise = 3000000L
)

@Preview(name = "SettingsScreen Light", showBackground = true)
@Composable
private fun SettingsScreenLightPreview() {
    LedgerlyTheme(darkTheme = false) {
        Surface(color = LedgerlyTheme.colorScheme.background) {
            SettingsScreen(uiState = previewSettingsState)
        }
    }
}

@Preview(name = "SettingsScreen Dark", showBackground = true)
@Composable
private fun SettingsScreenDarkPreview() {
    LedgerlyTheme(darkTheme = true) {
        Surface(color = LedgerlyTheme.colorScheme.background) {
            SettingsScreen(uiState = previewSettingsState)
        }
    }
}
