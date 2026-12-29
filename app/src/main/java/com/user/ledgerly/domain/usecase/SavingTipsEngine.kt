package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.model.SavingTip
import com.user.ledgerly.domain.model.SavingTipSeverity
import com.user.ledgerly.domain.model.SavingTipType
import com.user.ledgerly.domain.model.SpendLimit
import com.user.ledgerly.domain.model.Transaction
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Rule engine for saving tips. Every rule uses the user's own numbers and runs
 * on the device. There is no network call and no AI service.
 */
object SavingTipsEngine {

    private val IST: ZoneId = ZoneId.of("Asia/Kolkata")
    private const val MAX_TIPS = 6
    private const val SMALL_PAYMENT_PAISE = 10_000L // ₹100

    fun generate(
        currentMonthTransactions: List<Transaction>,
        baselineTransactions: List<Transaction>,
        baselineMonths: Int,
        categoryNames: Map<Long, String>,
        spendLimit: SpendLimit,
        today: LocalDate
    ): List<SavingTip> {
        val months = baselineMonths.coerceAtLeast(1)
        val current = currentMonthTransactions.expenses()
        if (current.isEmpty()) return emptyList()
        val baseline = baselineTransactions.expenses()
        val tips = mutableListOf<SavingTip>()

        paceTip(spendLimit)?.let { tips += it }
        tips += categoryJumps(current, baseline, months, categoryNames)
        repeatMerchantTip(current)?.let { tips += it }
        smallSpendsTip(current)?.let { tips += it }
        weekendGapTip(current, today)?.let { tips += it }
        subscriptionTip(current, baseline, months)?.let { tips += it }
        savingProjectionTip(current, categoryNames)?.let { tips += it }

        return tips
            .sortedWith(
                compareByDescending<SavingTip> { it.severity.ordinal }
                    .thenByDescending { it.potentialSavingPaise ?: 0L }
            )
            .take(MAX_TIPS)
    }

    // 1. The month is heading over the limit.
    private fun paceTip(limit: SpendLimit): SavingTip? {
        if (!limit.isReady || limit.limitPaise <= 0L) return null
        if (limit.projectedMonthSpendPaise <= limit.limitPaise) return null
        val over = limit.projectedMonthSpendPaise - limit.limitPaise
        return SavingTip(
            id = "pace",
            type = SavingTipType.PACE,
            severity = SavingTipSeverity.WARNING,
            title = "You are on pace to cross your limit",
            description = "At ${rupees(limit.currentDailyAveragePaise)} a day you will spend " +
                "${rupees(limit.projectedMonthSpendPaise)} by month end. That is " +
                "${rupees(over)} over your ${rupees(limit.limitPaise)} limit.",
            actionLabel = "View spending",
            potentialSavingPaise = over
        )
    }

    // 2. A category is well above its normal month.
    private fun categoryJumps(
        current: List<Transaction>,
        baseline: List<Transaction>,
        months: Int,
        categoryNames: Map<Long, String>
    ): List<SavingTip> {
        val currentByCategory = current
            .filter { it.categoryId != null }
            .groupBy { it.categoryId!! }
            .mapValues { entry -> entry.value.sumOf { it.amountPaise } }
        val baselineByCategory = baseline
            .filter { it.categoryId != null }
            .groupBy { it.categoryId!! }
            .mapValues { entry -> entry.value.sumOf { it.amountPaise } }

        return currentByCategory.mapNotNull { (categoryId, currentTotal) ->
            if (currentTotal < 50_000L) return@mapNotNull null
            val name = categoryNames[categoryId] ?: return@mapNotNull null
            val normalMonth = (baselineByCategory[categoryId] ?: 0L) / months
            if (normalMonth <= 0L) return@mapNotNull null

            val ratio = currentTotal.toFloat() / normalMonth.toFloat()
            if (ratio < 1.25f) return@mapNotNull null

            val extra = currentTotal - normalMonth
            SavingTip(
                id = "category_$categoryId",
                type = SavingTipType.CATEGORY_JUMP,
                severity = SavingTipSeverity.WARNING,
                title = "$name is up ${((ratio - 1f) * 100f).roundToInt()}%",
                description = "You spent ${rupees(currentTotal)} on $name this month. " +
                    "A normal month is ${rupees(normalMonth)}.",
                actionLabel = "View $name",
                potentialSavingPaise = extra
            )
        }
            .sortedByDescending { it.potentialSavingPaise ?: 0L }
            .take(2)
    }

    // 3. One merchant takes many payments.
    private fun repeatMerchantTip(current: List<Transaction>): SavingTip? {
        val top = current
            .filter { isRealMerchant(it.merchantName()) }
            .groupBy { it.merchantName() }
            .filter { it.value.size >= 3 }
            .maxByOrNull { entry -> entry.value.sumOf { it.amountPaise } }
            ?: return null

        val total = top.value.sumOf { it.amountPaise }
        return SavingTip(
            id = "merchant_${top.key.lowercase()}",
            type = SavingTipType.REPEAT_MERCHANT,
            title = "You paid ${top.key} ${top.value.size} times",
            description = "Those ${top.value.size} payments made ${rupees(total)} this month. " +
                "One fewer payment a week saves ${rupees(total / 4)}.",
            actionLabel = "View payments",
            potentialSavingPaise = total / 4
        )
    }

    private fun isRealMerchant(name: String): Boolean {
        val normalized = name.trim().lowercase()
        return normalized.isNotEmpty() &&
            normalized != "unknown" &&
            normalized != "unknown merchant" &&
            normalized != "unknown sender"
    }

    // 4. Many small payments.
    private fun smallSpendsTip(current: List<Transaction>): SavingTip? {
        val small = current.filter { it.amountPaise < SMALL_PAYMENT_PAISE }
        if (small.size < 8) return null
        val total = small.sumOf { it.amountPaise }
        return SavingTip(
            id = "small_spends",
            type = SavingTipType.SMALL_SPENDS,
            title = "Small payments add up",
            description = "${small.size} payments under ₹100 made ${rupees(total)} this month. " +
                "Set two of them aside and you keep ${rupees(total / 4)}.",
            actionLabel = "Review small spends",
            potentialSavingPaise = total / 4
        )
    }

    // 5. Weekends cost much more than weekdays.
    private fun weekendGapTip(current: List<Transaction>, today: LocalDate): SavingTip? {
        if (current.isEmpty()) return null
        val monthStart = today.withDayOfMonth(1)
        var weekendDays = 0
        var weekdayDays = 0
        var date = monthStart
        while (!date.isAfter(today)) {
            if (date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY) {
                weekendDays++
            } else {
                weekdayDays++
            }
            date = date.plusDays(1)
        }
        if (weekendDays == 0 || weekdayDays == 0) return null

        val weekend = current.filter { it.localDate().isWeekend() }
        val weekday = current - weekend.toSet()
        val weekendPerDay = weekend.sumOf { it.amountPaise } / weekendDays
        val weekdayPerDay = weekday.sumOf { it.amountPaise } / weekdayDays
        if (weekdayPerDay <= 0L || weekendPerDay < weekdayPerDay * 1.5f) return null

        val ratio = (weekendPerDay.toFloat() / weekdayPerDay.toFloat() * 10f).roundToInt() / 10f
        val extra = (weekendPerDay - weekdayPerDay) * weekendDays
        return SavingTip(
            id = "weekend_gap",
            type = SavingTipType.WEEKEND_GAP,
            title = "Weekends cost ${ratio}x more",
            description = "You spend ${rupees(weekendPerDay)} on a weekend day and " +
                "${rupees(weekdayPerDay)} on a weekday. One cheaper weekend saves ${rupees(extra)}.",
            actionLabel = "See weekend spends",
            potentialSavingPaise = extra
        )
    }

    // 6. The same amount leaves every month.
    private fun subscriptionTip(
        current: List<Transaction>,
        baseline: List<Transaction>,
        months: Int
    ): SavingTip? {
        val all = current + baseline
        val top = all
            .groupBy { it.merchantName().lowercase() to it.amountPaise }
            .filter { (_, txs) -> txs.map { YearMonth.from(it.localDate()) }.distinct().size >= 3 }
            .maxByOrNull { (_, txs) -> txs.first().amountPaise }
            ?: return null

        val (merchant, amount) = top.key
        val monthCount = top.value.map { YearMonth.from(it.localDate()) }.distinct().size
        val totalMonths = months + 1
        return SavingTip(
            id = "subscription_$merchant",
            type = SavingTipType.SUBSCRIPTION,
            severity = SavingTipSeverity.WARNING,
            title = "A repeat payment to ${top.value.first().merchantName()}",
            description = "${rupees(amount)} left your account in $monthCount of the last " +
                "$totalMonths months. Cancel it and you keep ${rupees(amount)} a month.",
            actionLabel = "See payments",
            potentialSavingPaise = amount
        )
    }

    // 7. A small cut on the top category, projected forward.
    private fun savingProjectionTip(
        current: List<Transaction>,
        categoryNames: Map<Long, String>
    ): SavingTip? {
        val top = current
            .filter { it.categoryId != null }
            .groupBy { it.categoryId!! }
            .maxByOrNull { entry -> entry.value.sumOf { it.amountPaise } }
            ?: return null
        val name = categoryNames[top.key] ?: return null
        val total = top.value.sumOf { it.amountPaise }
        val monthlyCut = total / 10
        if (monthlyCut <= 0L) return null

        return SavingTip(
            id = "projection_${top.key}",
            type = SavingTipType.SAVING_PROJECTION,
            title = "Cut $name by 10%",
            description = "A 10% cut on $name saves ${rupees(monthlyCut)} a month. " +
                "That is ${rupees(monthlyCut * 3)} in 3 months.",
            actionLabel = "Set a budget",
            potentialSavingPaise = monthlyCut * 3
        )
    }

    // Helpers

    private fun List<Transaction>.expenses(): List<Transaction> =
        filter { it.derivedIsExpense && it.amountPaise > 0L }

    private fun Transaction.localDate(): LocalDate =
        Instant.ofEpochMilli(timestamp).atZone(IST).toLocalDate()

    private fun LocalDate.isWeekend(): Boolean =
        dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY

    private fun Transaction.merchantName(): String =
        (merchantClean ?: merchantRaw ?: note ?: "Unknown merchant").trim()

    /** Plain Indian grouping, because tips are plain text. */
    private fun rupees(paise: Long): String {
        val absPaise = kotlin.math.abs(paise)
        val rupees = absPaise / 100
        val digits = rupees.toString()
        val grouped = if (digits.length <= 3) {
            digits
        } else {
            val lastThree = digits.takeLast(3)
            val rest = digits.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
            "$rest,$lastThree"
        }
        val sign = if (paise < 0) "-" else ""
        return "$sign₹$grouped"
    }
}
