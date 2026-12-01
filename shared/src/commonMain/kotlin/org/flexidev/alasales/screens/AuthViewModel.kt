package org.flexidev.alasales.screens

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.rickclephas.kmp.observableviewmodel.launch
import org.flexidev.alasales.data.local.AlaSalesRepository
import org.flexidev.alasales.data.model.AuthSession
import org.flexidev.alasales.data.model.CheckEmailResponse
import org.flexidev.alasales.data.remote.AlaSalesApi

sealed class AuthUiState {
    object Idle : AuthUiState()
    object Loading : AuthUiState()
    data class EmailVerified(val info: CheckEmailResponse) : AuthUiState()
    data class Authenticated(val session: AuthSession) : AuthUiState()
    data class Error(val message: String) : AuthUiState()
}

class AuthViewModel(
    private val api: AlaSalesApi,
    private val repository: AlaSalesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<AuthUiState>(viewModelScope, AuthUiState.Idle)
    @NativeCoroutinesState
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    @NativeCoroutinesState
    val currentSession: StateFlow<AuthSession?> = repository.currentSession
        .stateIn(viewModelScope, SharingStarted.Eagerly, repository.currentSession.value)

    fun checkEmail(email: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                val res = api.checkEmailForRegistration(email)
                if (res.success && res.eligible) {
                    _uiState.value = AuthUiState.EmailVerified(res)
                } else {
                    _uiState.value = AuthUiState.Error(res.error ?: "Registration not eligible.")
                }
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Error(e.message ?: "Failed to verify email.")
            }
        }
    }

    fun completeRegistration(email: String, otp: String, username: String, pass: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                val session = api.completeRegistration(email, otp, username, pass)
                repository.setSession(session)
                _uiState.value = AuthUiState.Authenticated(session)
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Error(e.message ?: "Failed to complete registration.")
            }
        }
    }

    fun login(username: String, pass: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                val session = api.login(username, pass)
                repository.setSession(session)
                _uiState.value = AuthUiState.Authenticated(session)
                // Fetch fresh showroom catalogue asynchronously
                try {
                    val catRes = api.fetchCatalogueMaster(null)
                    if (catRes.success && catRes.catalogue.isNotEmpty()) {
                        repository.setCatalogueMaster(catRes.catalogue)
                    }
                } catch (_: Exception) {}
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Error(e.message ?: "Invalid credentials or account revoked.")
            }
        }
    }

    fun logout() {
        repository.setSession(null)
        _uiState.value = AuthUiState.Idle
    }

    fun setServerUrl(url: String) {
        api.baseUrl = url.trim().trimEnd('/')
    }

    fun getServerUrl(): String = api.baseUrl
}
