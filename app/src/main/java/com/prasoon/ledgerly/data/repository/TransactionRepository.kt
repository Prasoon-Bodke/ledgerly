package com.prasoon.ledgerly.data.repository

import com.prasoon.ledgerly.data.dao.TransactionDao
import com.prasoon.ledgerly.data.entity.TransactionEntity
import com.prasoon.ledgerly.domain.model.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepository @Inject constructor(
    private val transactionDao: TransactionDao
) {
    fun getAllTransactions(): Flow<List<Transaction>> =
        transactionDao.getAllPaged(100, 0).map { entities ->
            entities.map { entityToDomain(it) }
        }

    fun getTransactionsPaged(limit: Int, offset: Int): Flow<List<Transaction>> =
        transactionDao.getAllPaged(limit, offset).map { entities ->
            entities.map { entityToDomain(it) }
        }

    fun getTransactionsByDateRange(startTime: Long, endTime: Long): Flow<List<Transaction>> =
        transactionDao.getByDateRange(startTime, endTime).map { entities ->
            entities.map { entityToDomain(it) }
        }

    fun getTransactionsByAccount(accountId: Long): Flow<List<Transaction>> =
        transactionDao.getByAccountId(accountId).map { entities ->
            entities.map { entityToDomain(it) }
        }

    fun getTransactionsByCategory(categoryId: Long): Flow<List<Transaction>> =
        transactionDao.getByCategoryId(categoryId).map { entities ->
            entities.map { entityToDomain(it) }
        }

    fun getTransactionsByType(isExpense: Boolean): Flow<List<Transaction>> =
        transactionDao.getByType(isExpense).map { entities ->
            entities.map { entityToDomain(it) }
        }

    fun getByUpiRef(upiRef: String): Flow<Transaction?> =
        transactionDao.getByUpiRef(upiRef).map { it?.let { entityToDomain(it) } }

    suspend fun insertAll(transactions: List<Transaction>): List<Long> =
        transactionDao.insertAll(transactions.map { domainToEntity(it) })

    suspend fun insert(transaction: Transaction): Long =
        transactionDao.insert(domainToEntity(transaction))

    suspend fun update(transaction: Transaction): Int =
        transactionDao.update(domainToEntity(transaction))

    suspend fun delete(transaction: Transaction): Int =
        transactionDao.delete(domainToEntity(transaction))

    suspend fun deleteById(id: Long): Int =
        transactionDao.deleteById(id)

    suspend fun getTotalExpenseInRange(startTime: Long, endTime: Long): Long =
        transactionDao.getTotalExpenseInRange(startTime, endTime) ?: 0L

    suspend fun getTotalIncomeInRange(startTime: Long, endTime: Long): Long =
        transactionDao.getTotalIncomeInRange(startTime, endTime) ?: 0L

    suspend fun getMonthlyExpenseSummary(): List<TransactionDao.MonthlySummary> =
        transactionDao.getMonthlyExpenseSummary()

    suspend fun getMonthlyIncomeSummary(): List<TransactionDao.MonthlySummary> =
        transactionDao.getMonthlyIncomeSummary()

    suspend fun getCategoryExpenseSummary(startTime: Long, endTime: Long): List<TransactionDao.CategorySummary> =
        transactionDao.getCategoryExpenseSummary(startTime, endTime)

    suspend fun getTotalCount(): Int =
        transactionDao.getTotalCount()

    suspend fun getByUpiRefs(upiRefs: List<String>): List<Transaction> =
        transactionDao.getByUpiRefs(upiRefs).map { entityToDomain(it) }

    private fun entityToDomain(entity: TransactionEntity): Transaction =
        Transaction(
            id = entity.id,
            upiRef = entity.upiRef,
            amountPaise = entity.amountPaise,
            currency = entity.currency,
            timestamp = entity.timestamp,
            senderName = entity.senderName,
            senderVpa = entity.senderVpa,
            receiverName = entity.receiverName,
            receiverVpa = entity.receiverVpa,
            bankName = entity.bankName,
            accountId = entity.accountId,
            categoryId = entity.categoryId,
            notes = entity.notes,
            source = entity.source,
            rawTextHash = entity.rawTextHash,
            isExpense = entity.isExpense,
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt
        )

    private fun domainToEntity(domain: Transaction): TransactionEntity =
        TransactionEntity(
            id = domain.id,
            upiRef = domain.upiRef,
            amountPaise = domain.amountPaise,
            currency = domain.currency,
            timestamp = domain.timestamp,
            senderName = domain.senderName,
            senderVpa = domain.senderVpa,
            receiverName = domain.receiverName,
            receiverVpa = domain.receiverVpa,
            bankName = domain.bankName,
            accountId = domain.accountId,
            categoryId = domain.categoryId,
            notes = domain.notes,
            source = domain.source,
            rawTextHash = domain.rawTextHash,
            isExpense = domain.isExpense,
            createdAt = domain.createdAt,
            updatedAt = domain.updatedAt
        )
}