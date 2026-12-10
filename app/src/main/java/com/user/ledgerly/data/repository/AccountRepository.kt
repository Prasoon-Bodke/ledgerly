package com.user.ledgerly.data.repository

import com.user.ledgerly.data.dao.AccountDao
import com.user.ledgerly.data.entity.AccountEntity
import com.user.ledgerly.domain.model.Account
import com.user.ledgerly.domain.model.AccountType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AccountRepository @Inject constructor(
    private val accountDao: AccountDao
) {
    fun getAllAccounts(): Flow<List<Account>> =
        accountDao.getAll().map { entities ->
            entities.map { entityToDomain(it) }
        }

    fun getDefaultAccount(): Flow<Account?> =
        accountDao.getDefault().map { it?.let { entityToDomain(it) } }

    fun getAccountById(id: Long): Flow<Account?> =
        accountDao.getById(id).map { it?.let { entityToDomain(it) } }

    fun getAccountByVpa(vpa: String): Flow<Account?> =
        accountDao.getByVpa(vpa).map { it?.let { entityToDomain(it) } }

    suspend fun insertAll(accounts: List<Account>): List<Long> =
        accountDao.insertAll(accounts.map { domainToEntity(it) })

    suspend fun insert(account: Account): Long =
        accountDao.insert(domainToEntity(account))

    suspend fun update(account: Account): Int =
        accountDao.update(domainToEntity(account))

    suspend fun delete(account: Account): Int =
        accountDao.delete(domainToEntity(account))

    suspend fun setDefaultAccount(id: Long) {
        accountDao.clearDefault()
        accountDao.setDefault(id)
    }

    suspend fun getAccountsByIds(ids: List<Long>): List<Account> =
        accountDao.getByIds(ids).map { entityToDomain(it) }

    private fun entityToDomain(entity: AccountEntity): Account =
        Account(
            id = entity.id,
            name = entity.name,
            vpa = entity.vpa,
            bankName = entity.bankName,
            accountType = runCatching { AccountType.valueOf(entity.accountType) }
                .getOrDefault(AccountType.OTHER),
            isDefault = entity.isDefault,
            color = entity.color,
            icon = entity.icon,
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt
        )

    private fun domainToEntity(domain: Account): AccountEntity =
        AccountEntity(
            id = domain.id,
            name = domain.name,
            vpa = domain.vpa,
            bankName = domain.bankName,
            accountType = domain.accountType.name,
            isDefault = domain.isDefault,
            color = domain.color,
            icon = domain.icon,
            createdAt = domain.createdAt,
            updatedAt = domain.updatedAt
        )
}