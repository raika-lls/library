package kz.team.bookdiary.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kz.team.bookdiary.data.UserRepository
import kz.team.bookdiary.model.Auth

/** Вход, регистрация и выход. */
class AuthViewModel(private val users: UserRepository) : ViewModel() {
    val user: StateFlow<String?> = users.user

    val ready: StateFlow<Boolean> = users.ready

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun register(name: String, password: String, repeat: String) =
        enter(Auth.checkRegistration(name, password, repeat)) { users.register(name, password) }

    fun login(name: String, password: String) =
        enter(Auth.checkLogin(name, password)) { users.login(name, password) }

    fun clearError() { _error.value = null }

    fun logout() = users.logout()

    private fun enter(invalid: String?, action: suspend () -> String?) {
        _error.value = invalid
        if (invalid != null || _busy.value) return
        _busy.value = true
        viewModelScope.launch {
            _error.value = action()
            _busy.value = false
        }
    }
}
