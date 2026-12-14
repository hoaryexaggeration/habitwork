package com.habitwork.app.data.repository

import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.AccountabilityContactEntity
import kotlinx.coroutines.flow.Flow

class ContactRepository(private val db: AppDatabase) {

    val allContacts: Flow<List<AccountabilityContactEntity>> = db.contactDao().observeAll()

    suspend fun getAllContacts(): List<AccountabilityContactEntity> = db.contactDao().all()

    suspend fun getContact(id: Long): AccountabilityContactEntity? = db.contactDao().byId(id)

    suspend fun insertContact(contact: AccountabilityContactEntity): Long = db.contactDao().insert(contact)

    suspend fun updateContact(contact: AccountabilityContactEntity) = db.contactDao().update(contact)

    suspend fun deleteContact(id: Long) = db.contactDao().delete(id)
}