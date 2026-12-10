package com.user.ledgerly.domain.model

enum class SavingTipType {
    PACE,
    CATEGORY_JUMP,
    REPEAT_MERCHANT,
    SMALL_SPENDS,
    WEEKEND_GAP,
    SUBSCRIPTION,
    SAVING_PROJECTION
}

enum class SavingTipSeverity {
    INFO,
    WARNING
}

/**
 * One saving suggestion, built on the device from the user's own transactions.
 * There is no AI service and no network call.
 */
data class SavingTip(
    val id: String,
    val type: SavingTipType,
    val severity: SavingTipSeverity = SavingTipSeverity.INFO,
    val title: String,
    val description: String,
    val actionLabel: String = "View transactions",
    val potentialSavingPaise: Long? = null
)
