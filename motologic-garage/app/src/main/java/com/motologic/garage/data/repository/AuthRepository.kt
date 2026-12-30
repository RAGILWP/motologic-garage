package com.motologic.garage.data.repository

import com.motologic.garage.data.SupabaseClientProvider
import io.github.jan.supabase.auth.SignOutScope
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

data class AuthUser(
    val id: String,
    val email: String,
    val fullName: String? = null,
    val phone: String? = null,
) {
    val displayName: String
        get() = fullName?.trim()?.takeIf { it.isNotBlank() }
            ?: email.substringBefore("@").ifBlank { "Pemilik Motor" }
}

sealed interface AuthSessionEvent {
    data object Initializing : AuthSessionEvent
    data class Authenticated(val user: AuthUser?) : AuthSessionEvent
    data class NotAuthenticated(val isSignOut: Boolean) : AuthSessionEvent
    data class RefreshFailure(val message: String?) : AuthSessionEvent
}

sealed interface AuthSignUpResult {
    data class Authenticated(val user: AuthUser) : AuthSignUpResult
    data class NeedsEmailVerification(val email: String) : AuthSignUpResult
}

interface AuthRepository {
    val isConfigured: Boolean
    fun observeSessionStatus(): Flow<AuthSessionEvent>
    suspend fun signIn(email: String, password: String): AuthUser
    suspend fun signUp(
        fullName: String,
        phone: String,
        email: String,
        password: String,
    ): AuthSignUpResult

    suspend fun updatePassword(newPassword: String): Result<Unit>

    suspend fun signOutSafely()
}

class SupabaseAuthRepository : AuthRepository {

    override val isConfigured: Boolean
        get() = SupabaseClientProvider.isConfigured

    override fun observeSessionStatus(): Flow<AuthSessionEvent> {
        val client = SupabaseClientProvider.client
        return client.auth.sessionStatus.map { status ->
            when (status) {
                is SessionStatus.Initializing -> AuthSessionEvent.Initializing
                is SessionStatus.Authenticated -> {
                    val userInfo = status.session.user ?: client.auth.currentUserOrNull()
                    val metadata = userInfo?.userMetadata
                    val metaName = (metadata?.get("full_name") as? JsonPrimitive)?.contentOrNull
                    val metaPhone = (metadata?.get("phone") as? JsonPrimitive)?.contentOrNull
                    AuthSessionEvent.Authenticated(
                        user = userInfo?.let {
                            AuthUser(
                                id = it.id,
                                email = it.email.orEmpty(),
                                fullName = metaName,
                                phone = metaPhone,
                            )
                        }
                    )
                }
                is SessionStatus.NotAuthenticated -> AuthSessionEvent.NotAuthenticated(
                    isSignOut = status.isSignOut,
                )
                is SessionStatus.RefreshFailure -> AuthSessionEvent.RefreshFailure(
                    message = "Gagal menyegarkan sesi login.",
                )
            }
        }
    }

    override suspend fun signIn(email: String, password: String): AuthUser {
        val client = SupabaseClientProvider.client
        client.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
        val currentUser = client.auth.currentUserOrNull()
            ?: throw IllegalStateException("Sesi pengguna tidak ditemukan setelah login.")
        val metadata = currentUser.userMetadata
        val metaName = (metadata?.get("full_name") as? JsonPrimitive)?.contentOrNull
        val metaPhone = (metadata?.get("phone") as? JsonPrimitive)?.contentOrNull

        return AuthUser(
            id = currentUser.id,
            email = currentUser.email ?: email,
            fullName = metaName,
            phone = metaPhone,
        )
    }

    override suspend fun signUp(
        fullName: String,
        phone: String,
        email: String,
        password: String,
    ): AuthSignUpResult {
        val client = SupabaseClientProvider.client
        client.auth.signUpWith(Email) {
            this.email = email
            this.password = password
            data = buildJsonObject {
                put("full_name", fullName)
                put("phone", phone)
            }
        }

        val currentUser = client.auth.currentUserOrNull()
        return if (currentUser != null) {
            AuthSignUpResult.Authenticated(
                AuthUser(
                    id = currentUser.id,
                    email = currentUser.email ?: email,
                    fullName = fullName,
                    phone = phone,
                )
            )
        } else {
            AuthSignUpResult.NeedsEmailVerification(email = email)
        }
    }

    override suspend fun updatePassword(newPassword: String): Result<Unit> {
        if (!isConfigured) {
            return Result.failure(IllegalStateException("Konfigurasi Supabase belum tersedia."))
        }
        return try {
            SupabaseClientProvider.client.auth.updateUser {
                password = newPassword
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun signOutSafely() {
        if (!isConfigured) return
        val auth = SupabaseClientProvider.client.auth
        val globalSignOut = runCatching { auth.signOut(SignOutScope.GLOBAL) }
        if (globalSignOut.isFailure) {
            runCatching { auth.signOut(SignOutScope.LOCAL) }
            runCatching { auth.clearSession() }
        }
    }
}
