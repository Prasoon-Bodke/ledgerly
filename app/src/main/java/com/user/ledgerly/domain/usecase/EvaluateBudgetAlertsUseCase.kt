package com.user.ledgerly.domain.usecase

import com.user.ledgerly.data.dao.BudgetAlertStateDao
import com.user.ledgerly.data.entity.BudgetAlertStateEntity
import com.user.ledgerly.domain.enums.BudgetRepository
import com.user.ledgerly.domain.enums.SettingsRepository
import com.user.ledgerly.domain.enums.TransactionRepository
import com.user.ledgerly.worker.BudgetAlertLevel
import com.user.ledgerly.worker.BudgetAlertNotifier
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single entry point that evaluates whether the user's manual monthly limit has
 * crossed the warning threshold (default 80%) or 100% limit for the current IST month.
 *
 * Call this after:
 * - any new debit inserted from any source (SMS, notification, manual, email)
 * - once at the end of a bulk/CSV import
 * - any limit change, delete, or edit affecting the amount
 * - the daily WorkManager fallback check
 */
@Singleton
class EvaluateBudgetAlertsUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val budgetRepository: BudgetRepository,
    private val settingsRepository: SettingsRepository,
    private val alertStateDao: BudgetAlertStateDao,
    private val notifier: BudgetAlertNotifier
) {
    sealed class Result {
        data object None : Result()
        data class Fired(val level: BudgetAlertLevel, val spentPaise: Long, val limitPaise: Long) : Result()
        data class Skipped(val reason: String) : Result()
    }

    suspend operator fun invoke(
        triggerTimestampMs: Long? = null,
        nowMs: Long = System.currentTimeMillis()
    ): Result {
        val alertsEnabled = settingsRepository.budgetAlertsEnabled.first()
        if (!alertsEnabled) return Result.Skipped("alerts_disabled")

        val limitPaise = budgetRepository.observeMonthlyLimit().first()
            ?.takeIf { it > 0L }
            ?: return Result.Skipped("no_limit")

        if (!notifier.areNotificationsAllowed()) {
            return Result.Skipped("notifications_not_allowed")
        }

        val currentMonth = Instant.ofEpochMilli(nowMs).atZone(IST).let { YearMonth.from(it) }
        if (triggerTimestampMs != null) {
            val txMonth = Instant.ofEpochMilli(triggerTimestampMs).atZone(IST).let { YearMonth.from(it) }
            if (txMonth != currentMonth) {
                return Result.Skipped("not_current_month")
            }
        }

        val monthKey = currentMonth.toString() // yyyy-MM
        val monthStart = currentMonth.atDay(1).atStartOfDay(IST).toInstant().toEpochMilli()
        val monthEnd = currentMonth.plusMonths(1).atDay(1).atStartOfDay(IST).toInstant().toEpochMilli() - 1L

        // Spent = DEBIT transactions only; credits do not reduce it.
        val spentPaise = transactionRepository.getTotalExpenseInRange(monthStart, monthEnd)
        val warnPercent = settingsRepository.warnThresholdPercent.first().coerceIn(50, 95)

        val crossedLimit = spentPaise >= limitPaise
        val crossedWarn = spentPaise * 100L >= limitPaise * warnPercent.toLong()

        if (crossedLimit) {
            val alreadyFired = alertStateDao.getFired(
                monthKey = monthKey,
                limitPaise = limitPaise,
                level = BudgetAlertLevel.LIMIT.dbValue
            ) != null
            if (alreadyFired) return Result.None

            // Mark BOTH WARN and LIMIT as fired so WARN never fires after LIMIT.
            alertStateDao.insert(
                BudgetAlertStateEntity(
                    monthKey = monthKey,
                    limitPaise = limitPaise,
                    level = BudgetAlertLevel.WARN.dbValue,
                    firedAt = nowMs
                )
            )
            alertStateDao.insert(
                BudgetAlertStateEntity(
                    monthKey = monthKey,
                    limitPaise = limitPaise,
                    level = BudgetAlertLevel.LIMIT.dbValue,
                    firedAt = nowMs
                )
            )
            notifier.postAlert(BudgetAlertLevel.LIMIT, spentPaise, limitPaise, warnPercent)
            return Result.Fired(BudgetAlertLevel.LIMIT, spentPaise, limitPaise)
        }

        if (crossedWarn) {
            val alreadyFired = alertStateDao.getFired(
                monthKey = monthKey,
                limitPaise = limitPaise,
                level = BudgetAlertLevel.WARN.dbValue
            ) != null
            if (alreadyFired) return Result.None

            alertStateDao.insert(
                BudgetAlertStateEntity(
                    monthKey = monthKey,
                    limitPaise = limitPaise,
                    level = BudgetAlertLevel.WARN.dbValue,
                    firedAt = nowMs
                )
            )
            notifier.postAlert(BudgetAlertLevel.WARN, spentPaise, limitPaise, warnPercent)
            return Result.Fired(BudgetAlertLevel.WARN, spentPaise, limitPaise)
        }

        return Result.None
    }

    companion object {
        val IST: ZoneId = ZoneId.of("Asia/Kolkata")
    }
}
