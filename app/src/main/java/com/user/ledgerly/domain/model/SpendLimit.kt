package com.user.ledgerly.domain.model

/**
 * A spending limit that Ledgerly learns from the user's own history.
 *
 * - [baselineMonthlyPaise] is the normal monthly spend, built from the last
 *   [baselineMonthsUsed] full months. The largest 5% of payments are ignored, so
 *   rent or a one-off purchase does not raise the average.
 * - [limitPaise] is the baseline reduced by [cutPercent]. A manual limit wins.
 * - [dailyAllowancePaise] is the limit spread over the month.
 * - [safeToSpendPerDayPaise] is what is left spread over the days that remain.
 */
data class SpendLimit(
    val baselineMonthlyPaise: Long = 0L,
    val baselineDailyPaise: Long = 0L,
    val limitPaise: Long = 0L,
    val spentPaise: Long = 0L,
    val todaySpentPaise: Long = 0L,
    val dailyAllowancePaise: Long = 0L,
    val currentDailyAveragePaise: Long = 0L,
    val projectedMonthSpendPaise: Long = 0L,
    val daysInMonth: Int = 30,
    val daysRemaining: Int = 0,
    val cutPercent: Int = 10,
    val baselineMonthsUsed: Int = 3,
    val transactionCount: Int = 0,
    val isManualLimit: Boolean = false,
    val isReady: Boolean = false
) {
    /** Positive when money is left, negative when the limit is crossed. */
    val remainingPaise: Long
        get() = limitPaise - spentPaise

    val percentUsed: Float
        get() = if (limitPaise > 0L) (spentPaise.toFloat() / limitPaise.toFloat()) * 100f else 0f

    val isOverLimit: Boolean
        get() = limitPaise > 0L && spentPaise > limitPaise

    val status: BudgetStatus
        get() = when {
            limitPaise <= 0L -> BudgetStatus.GREEN
            percentUsed >= 100f -> BudgetStatus.RED
            percentUsed >= 80f -> BudgetStatus.AMBER
            else -> BudgetStatus.GREEN
        }

    val safeToSpendPerDayPaise: Long
        get() = if (daysRemaining <= 0) {
            0L
        } else {
            (limitPaise - spentPaise).coerceAtLeast(0L) / daysRemaining
        }

    val isTodayOverAllowance: Boolean
        get() = dailyAllowancePaise > 0L && todaySpentPaise > dailyAllowancePaise

    companion object {
        /** Below this, the average is not trustworthy. */
        const val MIN_TRANSACTIONS = 20
        const val MIN_DATA_DAYS = 21

        val NotReady = SpendLimit()
    }
}
