package com.habitwork.app.data.repository

import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.AccountabilityContactEntity
import kotlinx.coroutines.flow.Flow

class ContactRepository(private val db: AppDatabase) : com.habitwork.app.domain.repository.ContactRepository {

    override val allContacts: Flow<List<AccountabilityContactEntity>> = db.contactDao().observeAll()

    override suspend fun getAllContacts(): List<AccountabilityContactEntity> = db.contactDao().all()

    override suspend fun getContact(id: Long): AccountabilityContactEntity? = db.contactDao().byId(id)

    override suspend fun insertContact(contact: AccountabilityContactEntity): Long = db.contactDao().insert(contact)

    override suspend fun updateContact(contact: AccountabilityContactEntity) = db.contactDao().update(contact)

    override suspend fun deleteContact(id: Long) = db.contactDao().delete(id)
}
