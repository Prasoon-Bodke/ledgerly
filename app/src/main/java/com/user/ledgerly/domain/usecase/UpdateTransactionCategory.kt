package com.user.ledgerly.domain.usecase

import com.user.ledgerly.domain.enums.MerchantRuleRepository
import com.user.ledgerly.domain.enums.TransactionFilter
import com.user.ledgerly.domain.enums.TransactionRepository
import com.user.ledgerly.domain.model.MerchantRule
import com.user.ledgerly.domain.model.Transaction
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Updates the category of an existing transaction and marks it as locked by the user
 * so bulk merchant re-categorization never overwrites it later.
 *
 * When [applyToSameMerchant] is true and the transaction has a real counterparty,
 * a [MerchantRule] is created or updated for that counterparty and all existing
 * unlocked transactions matching that counterparty are updated as well.
 */
class UpdateTransactionCategory @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val merchantRuleRepository: MerchantRuleRepository
) {
    suspend operator fun invoke(
        transactionId: Long,
        categoryId: Long,
        applyToSameMerchant: Boolean
    ): Result {
        val target = transactionRepository.getById(transactionId)
            ?: return Result(updatedCount = 0, ruleSaved = false)

        val now = System.currentTimeMillis()
        transactionRepository.update(
            target.copy(
                categoryId = categoryId,
                categoryLockedByUser = true,
                updatedAt = now
            )
        )

        var updatedCount = 1
        var ruleSaved = false

        if (applyToSameMerchant) {
            val counterparty = extractCleanCounterparty(target)
            if (counterparty != null) {
                val existingRule = merchantRuleRepository.findMatchingRule(
                    merchantName = counterparty,
                    merchantVpa = target.receiverVpa ?: target.senderVpa
                )
                if (existingRule != null) {
                    merchantRuleRepository.update(
                        existingRule.copy(
                            categoryId = categoryId,
                            isActive = true,
                            priority = maxOf(existingRule.priority, 100),
                            updatedAt = now
                        )
                    )
                } else {
                    merchantRuleRepository.insert(
                        MerchantRule(
                            merchantName = counterparty,
                            merchantVpa = target.receiverVpa ?: target.senderVpa,
                            categoryId = categoryId,
                            isActive = true,
                            priority = 100,
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                }
                ruleSaved = true

                val allTransactions = transactionRepository
                    .observeAll(TransactionFilter(limit = 5_000))
                    .first()

                for (tx in allTransactions) {
                    if (tx.id == target.id) continue
                    if (tx.categoryLockedByUser) continue
                    val txCounterparty = extractCleanCounterparty(tx) ?: continue
                    if (txCounterparty.equals(counterparty, ignoreCase = true)) {
                        transactionRepository.update(
                            tx.copy(
                                categoryId = categoryId,
                                updatedAt = now
                            )
                        )
                        updatedCount++
                    }
                }
            }
        }

        return Result(updatedCount = updatedCount, ruleSaved = ruleSaved)
    }

    private fun extractCleanCounterparty(tx: Transaction): String? {
        val candidate = (tx.merchantClean ?: tx.merchantRaw ?: tx.receiverName ?: tx.senderName)
            ?.trim()
            ?: return null
        val lower = candidate.lowercase()
        return if (
            candidate.isEmpty() ||
            lower == "unknown" ||
            lower == "unknown merchant" ||
            lower == "unknown sender"
        ) {
            null
        } else {
            candidate
        }
    }

    data class Result(
        val updatedCount: Int,
        val ruleSaved: Boolean
    )
}
