package org.flexidev.alasales.screens

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.launch
import com.rickclephas.kmp.observableviewmodel.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.flexidev.alasales.data.local.AlaSalesRepository
import org.flexidev.alasales.data.model.AuthSession
import org.flexidev.alasales.data.model.CheckEmailResponse
import org.flexidev.alasales.data.remote.AlaSalesApi
import org.flexidev.alasales.data.sync.SyncManager

sealed class AuthUiState {
    object Idle : AuthUiState()
    object Loading : AuthUiState()
    data class EmailVerified(val info: CheckEmailResponse) : AuthUiState()
    data class Authenticated(val session: AuthSession) : AuthUiState()
    data class Error(val message: String) : AuthUiState()
}

class AuthViewModel(
    private val api: AlaSalesApi,
    private val repository: AlaSalesRepository,
    private val syncManager: SyncManager
) : ViewModel() {

    private val _uiState = MutableStateFlow<AuthUiState>(viewModelScope, AuthUiState.Idle)
    @NativeCoroutinesState
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _verifiedEmailInfo = MutableStateFlow<CheckEmailResponse?>(viewModelScope, null)
    @NativeCoroutinesState
    val verifiedEmailInfo: StateFlow<CheckEmailResponse?> = _verifiedEmailInfo.asStateFlow()

    @NativeCoroutinesState
    val currentSession: StateFlow<AuthSession?> = repository.currentSession
        .stateIn(viewModelScope, SharingStarted.Eagerly, repository.currentSession.value)

    fun clearError() {
        if (_uiState.value is AuthUiState.Error) {
            _uiState.value = AuthUiState.Idle
        }
    }

    fun resetRegistration() {
        _verifiedEmailInfo.value = null
        _uiState.value = AuthUiState.Idle
    }

    fun checkEmail(email: String) {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank()) {
            _uiState.value = AuthUiState.Error("Please enter your official company email.")
            return
        }
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                val res = api.checkEmailForRegistration(trimmedEmail)
                if (res.success && res.eligible) {
                    _verifiedEmailInfo.value = res
                    _uiState.value = AuthUiState.EmailVerified(res)
                } else {
                    _uiState.value = AuthUiState.Error(res.error ?: "Registration not eligible.")
                }
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Error(e.message ?: "Failed to verify email.")
            }
        }
    }

    fun completeRegistration(email: String, username: String, pass: String) {
        val trimmedEmail = email.trim()
        val trimmedUsername = username.trim()
        if (trimmedEmail.isBlank()) {
            _uiState.value = AuthUiState.Error("Company email is missing. Please verify your email again.")
            return
        }
        if (trimmedUsername.isBlank()) {
            _uiState.value = AuthUiState.Error("Please choose a username.")
            return
        }
        if (pass.isBlank()) {
            _uiState.value = AuthUiState.Error("Please choose a password.")
            return
        }
        val serverOtp = _verifiedEmailInfo.value?.otpCode
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                val session = api.completeRegistration(trimmedEmail, trimmedUsername, pass, serverOtp)
                repository.setSession(session)
                _verifiedEmailInfo.value = null
                _uiState.value = AuthUiState.Authenticated(session)
                try {
                    syncManager.performFullSync()
                } catch (_: Exception) {}
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Error(e.message ?: "Failed to complete registration.")
            }
        }
    }

    fun login(username: String, pass: String) {
        val trimmedUsername = username.trim()
        if (trimmedUsername.isBlank() || pass.isBlank()) {
            _uiState.value = AuthUiState.Error("Username and password are required.")
            return
        }
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                val session = api.login(trimmedUsername, pass)
                repository.setSession(session)
                _uiState.value = AuthUiState.Authenticated(session)
                // Pull initial clients, vehicles, follow-ups, and showroom catalogue
                try {
                    syncManager.performFullSync()
                } catch (_: Exception) {}
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Error(e.message ?: "Invalid credentials or account revoked.")
            }
        }
    }

    fun logout() {
        repository.setSession(null)
        syncManager.resetState()
        _verifiedEmailInfo.value = null
        _uiState.value = AuthUiState.Idle
    }

    fun setServerUrl(url: String) {
        api.baseUrl = url.trim().trimEnd('/')
    }

    fun getServerUrl(): String = api.baseUrl
}
