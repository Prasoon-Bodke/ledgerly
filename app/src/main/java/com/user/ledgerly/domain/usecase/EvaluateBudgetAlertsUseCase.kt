package com.user.ledgerly.domain.usecase

import com.user.ledgerly.data.dao.BudgetAlertStateDao
import com.user.ledgerly.data.entity.BudgetAlertStateEntity
import com.user.ledgerly.domain.enums.BudgetRepository
import com.user.ledgerly.domain.enums.SettingsRepository
import com.user.ledgerly.domain.enums.TransactionFilter
import com.user.ledgerly.domain.enums.TransactionRepository
import com.user.ledgerly.domain.model.TransactionType
import com.user.ledgerly.worker.BudgetAlertLevel
import com.user.ledgerly.worker.BudgetAlertNotifier
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single entry point that evaluates the overall monthly budget and all configured
 * per-category budgets for the current IST month.
 *
 * State is tracked per `(monthKey, scope, limitPaise, level)` where `scope` is
 * `"OVERALL"` or the string form of a category ID.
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
        data class Fired(
            val level: BudgetAlertLevel,
            val spentPaise: Long,
            val limitPaise: Long,
            val scope: String = BudgetAlertStateEntity.SCOPE_OVERALL
        ) : Result()
        data class Skipped(val reason: String) : Result()
    }

    suspend operator fun invoke(
        triggerTimestampMs: Long? = null,
        nowMs: Long = System.currentTimeMillis()
    ): Result {
        val alertsEnabled = settingsRepository.budgetAlertsEnabled.first()
        if (!alertsEnabled) return Result.Skipped("alerts_disabled")

        val overallLimit = budgetRepository.observeOverallLimit().first()?.takeIf { it > 0L }
        val categoryBudgets = budgetRepository.observeCategoryBudgets().first().filter { it.limitPaise > 0L }

        if (overallLimit == null && categoryBudgets.isEmpty()) {
            return Result.Skipped("no_limit")
        }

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

        val monthKey = currentMonth.toString()
        val monthStart = currentMonth.atDay(1).atStartOfDay(IST).toInstant().toEpochMilli()
        val monthEnd = currentMonth.plusMonths(1).atDay(1).atStartOfDay(IST).toInstant().toEpochMilli() - 1L
        val warnPercent = settingsRepository.warnThresholdPercent.first().coerceIn(50, 95)

        var firstFired: Result.Fired? = null

        // 1. Evaluate OVERALL budget (all DEBITs in current IST month, including uncategorized)
        if (overallLimit != null) {
            val spentPaise = transactionRepository.getTotalExpenseInRange(monthStart, monthEnd)
            val fired = evaluateSingleScope(
                monthKey = monthKey,
                scope = BudgetAlertStateEntity.SCOPE_OVERALL,
                scopeLabel = "Overall",
                spentPaise = spentPaise,
                limitPaise = overallLimit,
                warnPercent = warnPercent,
                nowMs = nowMs
            )
            if (fired != null && firstFired == null) firstFired = fired
        }

        // 2. Evaluate each configured category budget (DEBITs in that category only)
        if (categoryBudgets.isNotEmpty()) {
            val monthTxs = transactionRepository
                .observeAll(TransactionFilter(startDate = monthStart, endDate = monthEnd, limit = 5_000))
                .first()
                .filter { it.type == TransactionType.DEBIT && it.amountPaise > 0L }

            for (catBudget in categoryBudgets) {
                val catSpent = monthTxs
                    .filter { it.categoryId == catBudget.categoryId }
                    .sumOf { it.amountPaise }
                val fired = evaluateSingleScope(
                    monthKey = monthKey,
                    scope = catBudget.categoryId.toString(),
                    scopeLabel = "Category",
                    spentPaise = catSpent,
                    limitPaise = catBudget.limitPaise,
                    warnPercent = warnPercent,
                    nowMs = nowMs
                )
                if (fired != null && firstFired == null) firstFired = fired
            }
        }

        return firstFired ?: Result.None
    }

    private suspend fun evaluateSingleScope(
        monthKey: String,
        scope: String,
        scopeLabel: String,
        spentPaise: Long,
        limitPaise: Long,
        warnPercent: Int,
        nowMs: Long
    ): Result.Fired? {
        val crossedLimit = spentPaise >= limitPaise
        val crossedWarn = spentPaise * 100L >= limitPaise * warnPercent.toLong()

        if (crossedLimit) {
            val alreadyFired = alertStateDao.getFired(
                monthKey = monthKey,
                scope = scope,
                limitPaise = limitPaise,
                level = BudgetAlertLevel.LIMIT.dbValue
            ) != null
            if (alreadyFired) return null

            // Mark BOTH WARN and LIMIT fired so WARN never fires after LIMIT.
            alertStateDao.insert(
                BudgetAlertStateEntity(
                    monthKey = monthKey,
                    scope = scope,
                    limitPaise = limitPaise,
                    level = BudgetAlertLevel.WARN.dbValue,
                    firedAt = nowMs
                )
            )
            alertStateDao.insert(
                BudgetAlertStateEntity(
                    monthKey = monthKey,
                    scope = scope,
                    limitPaise = limitPaise,
                    level = BudgetAlertLevel.LIMIT.dbValue,
                    firedAt = nowMs
                )
            )
            notifier.postAlert(BudgetAlertLevel.LIMIT, spentPaise, limitPaise, warnPercent, scopeLabel)
            return Result.Fired(BudgetAlertLevel.LIMIT, spentPaise, limitPaise, scope)
        }

        if (crossedWarn) {
            val alreadyFired = alertStateDao.getFired(
                monthKey = monthKey,
                scope = scope,
                limitPaise = limitPaise,
                level = BudgetAlertLevel.WARN.dbValue
            ) != null
            if (alreadyFired) return null

            alertStateDao.insert(
                BudgetAlertStateEntity(
                    monthKey = monthKey,
                    scope = scope,
                    limitPaise = limitPaise,
                    level = BudgetAlertLevel.WARN.dbValue,
                    firedAt = nowMs
                )
            )
            notifier.postAlert(BudgetAlertLevel.WARN, spentPaise, limitPaise, warnPercent, scopeLabel)
            return Result.Fired(BudgetAlertLevel.WARN, spentPaise, limitPaise, scope)
        }

        return null
    }

    companion object {
        val IST: ZoneId = ZoneId.of("Asia/Kolkata")
    }
}
