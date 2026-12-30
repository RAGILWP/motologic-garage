package com.motologic.garage.fake

import com.motologic.garage.data.repository.AuthRepository
import com.motologic.garage.data.repository.AuthSessionEvent
import com.motologic.garage.data.repository.AuthSignUpResult
import com.motologic.garage.data.repository.AuthUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeAuthRepository(
    override var isConfigured: Boolean = true,
    initialEvent: AuthSessionEvent = AuthSessionEvent.NotAuthenticated(isSignOut = false),
) : AuthRepository {

    val sessionFlow = MutableStateFlow(initialEvent)

    var signInResult: AuthUser = AuthUser(
        id = "user-1",
        email = "rider@motologic.id",
        fullName = "Ragil Rider",
        phone = "081234567890",
    )
    var signUpResult: AuthSignUpResult? = null
    var signInError: Throwable? = null
    var signUpError: Throwable? = null
    var updatePasswordError: Throwable? = null

    var lastRegisteredFullName: String? = null
    var lastRegisteredPhone: String? = null
    var lastUpdatedPassword: String? = null
    var updatePasswordCalls: Int = 0
        private set
    var signOutCalls: Int = 0
        private set

    override fun observeSessionStatus(): Flow<AuthSessionEvent> = sessionFlow

    override suspend fun signIn(email: String, password: String): AuthUser {
        signInError?.let { throw it }
        return signInResult.copy(email = email)
    }

    override suspend fun signUp(
        fullName: String,
        phone: String,
        email: String,
        password: String,
    ): AuthSignUpResult {
        signUpError?.let { throw it }
        lastRegisteredFullName = fullName
        lastRegisteredPhone = phone
        return signUpResult ?: AuthSignUpResult.Authenticated(
            AuthUser(
                id = "user-new",
                email = email,
                fullName = fullName,
                phone = phone,
            )
        )
    }

    override suspend fun updatePassword(newPassword: String): Result<Unit> {
        updatePasswordCalls++
        updatePasswordError?.let { return Result.failure(it) }
        lastUpdatedPassword = newPassword
        return Result.success(Unit)
    }

    override suspend fun signOutSafely() {
        signOutCalls++
        sessionFlow.value = AuthSessionEvent.NotAuthenticated(isSignOut = true)
    }
}
