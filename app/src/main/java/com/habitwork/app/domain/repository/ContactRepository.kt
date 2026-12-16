package com.habitwork.app.domain.repository

import com.habitwork.app.data.db.AccountabilityContactEntity
import kotlinx.coroutines.flow.Flow

interface ContactRepository {
    val allContacts: Flow<List<AccountabilityContactEntity>>

    suspend fun getAllContacts(): List<AccountabilityContactEntity>
    suspend fun getContact(id: Long): AccountabilityContactEntity?
    suspend fun insertContact(contact: AccountabilityContactEntity): Long
    suspend fun updateContact(contact: AccountabilityContactEntity)
    suspend fun deleteContact(id: Long)
}
