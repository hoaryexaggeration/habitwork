package com.habitwork.app.contacts.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.data.db.AccountabilityContactEntity
import com.habitwork.app.data.repository.ContactRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ContactsState(
    val contacts: List<AccountabilityContactEntity> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

class ContactsViewModel(private val repository: ContactRepository) : ViewModel() {

    private val _state = MutableStateFlow(ContactsState(isLoading = true))
    val state = _state

    init {
        loadContacts()
    }

    private fun loadContacts() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            repository.allContacts.collect { contacts ->
                _state.update { it.copy(contacts = contacts, isLoading = false) }
            }
        }
    }

    fun addContact(name: String, phone: String, message: String, sendDaily: Boolean, dailyHour: Int, dailyMinute: Int) {
        viewModelScope.launch {
            repository.insertContact(
                AccountabilityContactEntity(
                    name = name,
                    phone = phone,
                    message = message,
                    sendDaily = sendDaily,
                    dailyHour = dailyHour,
                    dailyMinute = dailyMinute
                )
            )
        }
    }

    fun updateContact(contact: AccountabilityContactEntity) {
        viewModelScope.launch {
            repository.updateContact(contact)
        }
    }

    fun deleteContact(contactId: Long) {
        viewModelScope.launch {
            repository.deleteContact(contactId)
        }
    }

    fun toggleDaily(contact: AccountabilityContactEntity) {
        viewModelScope.launch {
            repository.updateContact(contact.copy(sendDaily = !contact.sendDaily))
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                ContactsViewModel(ContactRepository(app.getDatabase()))
            }
        }
    }
}
