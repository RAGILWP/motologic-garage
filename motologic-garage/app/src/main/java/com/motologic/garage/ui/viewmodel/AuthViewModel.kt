package com.motologic.garage.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.motologic.garage.data.repository.AuthRepository
import com.motologic.garage.data.repository.AuthSessionEvent
import com.motologic.garage.data.repository.AuthSignUpResult
import com.motologic.garage.data.repository.AuthUser
import com.motologic.garage.data.repository.SupabaseAuthRepository
import com.motologic.garage.data.util.ErrorMessageMapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface AuthUiState {
    data object Loading : AuthUiState

    data class Unauthenticated(
        val isSubmitting: Boolean = false,
        val errorMessage: String? = null,
        val infoMessage: String? = null,
    ) : AuthUiState

    data class Authenticated(
        val user: AuthUser,
        val isLoggingOut: Boolean = false,
    ) : AuthUiState
}

data class PasswordUpdateUiState(
    val isUpdating: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
)

class AuthViewModel(
    private val repository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<AuthUiState>(AuthUiState.Loading)
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _passwordUpdateState = MutableStateFlow(PasswordUpdateUiState())
    val passwordUpdateState: StateFlow<PasswordUpdateUiState> = _passwordUpdateState.asStateFlow()

    private var authJob: Job? = null
    private var logoutJob: Job? = null
    private var passwordJob: Job? = null

    init {
        observeAutoLoginSession()
    }

    private fun observeAutoLoginSession() {
        if (!repository.isConfigured) {
            _uiState.value = AuthUiState.Unauthenticated(
                errorMessage = "Konfigurasi SUPABASE_URL / SUPABASE_ANON_KEY belum tersedia di local.properties."
            )
            return
        }

        viewModelScope.launch {
            try {
                repository.observeSessionStatus().collect { event ->
                    when (event) {
                        is AuthSessionEvent.Initializing -> {
                            if (_uiState.value !is AuthUiState.Authenticated) {
                                _uiState.value = AuthUiState.Loading
                            }
                        }

                        is AuthSessionEvent.Authenticated -> {
                            val user = event.user
                            if (user != null) {
                                _uiState.value = AuthUiState.Authenticated(user = user)
                            } else {
                                _uiState.value = AuthUiState.Unauthenticated()
                            }
                        }

                        is AuthSessionEvent.NotAuthenticated -> {
                            val current = _uiState.value
                            if (current !is AuthUiState.Unauthenticated || current.isSubmitting) {
                                _uiState.value = AuthUiState.Unauthenticated(
                                    errorMessage = if (current is AuthUiState.Authenticated && !event.isSignOut) {
                                        "Sesi Anda telah berakhir. Silakan masuk kembali."
                                    } else {
                                        null
                                    }
                                )
                            }
                        }

                        is AuthSessionEvent.RefreshFailure -> {
                            if (_uiState.value is AuthUiState.Loading) {
                                _uiState.value = AuthUiState.Unauthenticated(
                                    errorMessage = "Gagal menyegarkan sesi otomatis. Silakan masuk kembali."
                                )
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Unauthenticated(
                    errorMessage = ErrorMessageMapper.map(
                        error = e,
                        fallback = "Gagal memeriksa sesi login. Silakan masuk manual.",
                    )
                )
            }
        }
    }

    fun clearMessages() {
        val current = _uiState.value as? AuthUiState.Unauthenticated ?: return
        if (current.errorMessage != null || current.infoMessage != null) {
            _uiState.value = current.copy(errorMessage = null, infoMessage = null)
        }
    }

    fun login(email: String, password: String) {
        if (authJob?.isActive == true) return
        val current = _uiState.value
        if (current is AuthUiState.Unauthenticated && current.isSubmitting) return

        val trimmedEmail = email.trim()
        val validationError = validateLoginInput(trimmedEmail, password)
        if (validationError != null) {
            _uiState.value = AuthUiState.Unauthenticated(errorMessage = validationError)
            return
        }

        if (!repository.isConfigured) {
            _uiState.value = AuthUiState.Unauthenticated(
                errorMessage = "Konfigurasi Supabase belum tersedia di local.properties."
            )
            return
        }

        _uiState.value = AuthUiState.Unauthenticated(isSubmitting = true)

        authJob = viewModelScope.launch {
            try {
                val user = repository.signIn(email = trimmedEmail, password = password)
                _uiState.value = AuthUiState.Authenticated(user = user)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Unauthenticated(
                    isSubmitting = false,
                    errorMessage = ErrorMessageMapper.map(
                        error = e,
                        fallback = "Gagal masuk. Periksa email dan password Anda.",
                    ),
                )
            }
        }
    }

    fun register(
        fullName: String,
        phone: String,
        email: String,
        password: String,
    ) {
        if (authJob?.isActive == true) return
        val current = _uiState.value
        if (current is AuthUiState.Unauthenticated && current.isSubmitting) return

        val trimmedName = fullName.trim()
        val trimmedPhone = phone.trim()
        val trimmedEmail = email.trim()

        val validationError = validateRegisterInput(
            fullName = trimmedName,
            phone = trimmedPhone,
            email = trimmedEmail,
            password = password,
        )
        if (validationError != null) {
            _uiState.value = AuthUiState.Unauthenticated(errorMessage = validationError)
            return
        }

        if (!repository.isConfigured) {
            _uiState.value = AuthUiState.Unauthenticated(
                errorMessage = "Konfigurasi Supabase belum tersedia di local.properties."
            )
            return
        }

        _uiState.value = AuthUiState.Unauthenticated(isSubmitting = true)

        authJob = viewModelScope.launch {
            try {
                when (
                    val result = repository.signUp(
                        fullName = trimmedName,
                        phone = trimmedPhone,
                        email = trimmedEmail,
                        password = password,
                    )
                ) {
                    is AuthSignUpResult.Authenticated -> {
                        _uiState.value = AuthUiState.Authenticated(user = result.user)
                    }

                    is AuthSignUpResult.NeedsEmailVerification -> {
                        _uiState.value = AuthUiState.Unauthenticated(
                            isSubmitting = false,
                            infoMessage = "Pendaftaran berhasil untuk ${result.email}. Silakan verifikasi email Anda lalu masuk.",
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Unauthenticated(
                    isSubmitting = false,
                    errorMessage = ErrorMessageMapper.map(
                        error = e,
                        fallback = "Pendaftaran gagal. Silakan periksa data Anda lalu coba lagi.",
                    ),
                )
            }
        }
    }

    fun clearPasswordUpdateStatus() {
        _passwordUpdateState.value = PasswordUpdateUiState()
    }

    fun updatePassword(newPassword: String, confirmPassword: String) {
        if (passwordJob?.isActive == true) return

        val validationError = validatePasswordChange(newPassword, confirmPassword)
        if (validationError != null) {
            _passwordUpdateState.value = PasswordUpdateUiState(
                isUpdating = false,
                errorMessage = validationError,
                successMessage = null,
            )
            return
        }

        if (!repository.isConfigured) {
            _passwordUpdateState.value = PasswordUpdateUiState(
                isUpdating = false,
                errorMessage = "Konfigurasi Supabase belum tersedia.",
            )
            return
        }

        _passwordUpdateState.value = PasswordUpdateUiState(isUpdating = true)
        passwordJob = viewModelScope.launch {
            val result = repository.updatePassword(newPassword)
            if (result.isSuccess) {
                _passwordUpdateState.value = PasswordUpdateUiState(
                    isUpdating = false,
                    errorMessage = null,
                    successMessage = "Kata sandi berhasil diperbarui",
                )
            } else {
                val err = result.exceptionOrNull()
                _passwordUpdateState.value = PasswordUpdateUiState(
                    isUpdating = false,
                    errorMessage = ErrorMessageMapper.map(
                        error = err ?: IllegalStateException("Gagal memperbarui kata sandi."),
                        fallback = "Gagal memperbarui kata sandi. Silakan coba lagi.",
                    ),
                    successMessage = null,
                )
            }
        }
    }

    fun logout() {
        if (logoutJob?.isActive == true) return
        authJob?.cancel()
        authJob = null
        passwordJob?.cancel()
        passwordJob = null
        _passwordUpdateState.value = PasswordUpdateUiState()

        val current = _uiState.value
        if (current is AuthUiState.Authenticated) {
            _uiState.value = current.copy(isLoggingOut = true)
        }

        logoutJob = viewModelScope.launch {
            repository.signOutSafely()
            _uiState.value = AuthUiState.Unauthenticated()
        }
    }

    companion object {
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        private val PHONE_REGEX = Regex("^[0-9+\\-\\s]{8,20}$")

        fun validatePasswordChange(newPassword: String, confirmPassword: String): String? = when {
            newPassword.isBlank() -> "Kata sandi baru wajib diisi."
            newPassword.length < 6 -> "Kata sandi minimal 6 karakter."
            newPassword != confirmPassword -> "Konfirmasi kata sandi tidak cocok."
            else -> null
        }

        fun validateLoginInput(email: String, password: String): String? = when {
            email.isBlank() -> "Email wajib diisi."
            !EMAIL_REGEX.matches(email) -> "Format email tidak valid."
            password.isBlank() -> "Password wajib diisi."
            else -> null
        }

        fun validateRegisterInput(
            fullName: String,
            phone: String,
            email: String,
            password: String,
        ): String? = when {
            fullName.isBlank() -> "Nama lengkap wajib diisi."
            phone.isBlank() -> "Nomor WhatsApp / HP wajib diisi."
            !PHONE_REGEX.matches(phone) -> "Format nomor WhatsApp / HP tidak valid (8–20 digit)."
            email.isBlank() -> "Email wajib diisi."
            !EMAIL_REGEX.matches(email) -> "Format email tidak valid."
            password.length < 6 -> "Password minimal terdiri dari 6 karakter."
            else -> null
        }

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                AuthViewModel(SupabaseAuthRepository())
            }
        }
    }
}
