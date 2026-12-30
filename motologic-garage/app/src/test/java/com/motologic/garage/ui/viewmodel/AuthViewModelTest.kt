package com.motologic.garage.ui.viewmodel

import com.motologic.garage.data.repository.AuthSessionEvent
import com.motologic.garage.data.repository.AuthSignUpResult
import com.motologic.garage.data.repository.AuthUser
import com.motologic.garage.domain.PlateNumberFormatter
import com.motologic.garage.fake.FakeAuthRepository
import com.motologic.garage.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.net.UnknownHostException

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `auto-login transitions directly to Authenticated when active session exists`() = runTest {
        val repo = FakeAuthRepository(
            initialEvent = AuthSessionEvent.Authenticated(
                AuthUser(
                    id = "auto-1",
                    email = "pemilik@motologic.id",
                    fullName = "Budi Santoso",
                    phone = "081234567890",
                )
            )
        )

        val vm = AuthViewModel(repo)
        advanceUntilIdle()

        val state = vm.uiState.value as AuthUiState.Authenticated
        assertEquals("auto-1", state.user.id)
        assertEquals("Budi Santoso", state.user.displayName)
    }

    @Test
    fun `login validates email and password and maps network error cleanly`() = runTest {
        val repo = FakeAuthRepository()
        val vm = AuthViewModel(repo)
        advanceUntilIdle()

        vm.login(email = "bukan-email", password = "secret")
        assertTrue(requireNotNull((vm.uiState.value as AuthUiState.Unauthenticated).errorMessage).contains("Format email"))

        vm.login(email = "user@test.com", password = "")
        assertTrue(requireNotNull((vm.uiState.value as AuthUiState.Unauthenticated).errorMessage).contains("Password wajib"))

        // Error jaringan -> pesan ramah pengguna
        repo.signInError = UnknownHostException("offline")
        vm.login(email = "user@test.com", password = "password123")
        advanceUntilIdle()
        assertTrue(requireNotNull((vm.uiState.value as AuthUiState.Unauthenticated).errorMessage).contains("Periksa koneksi internet"))

        // Login valid -> Authenticated
        repo.signInError = null
        vm.login(email = "user@test.com", password = "password123")
        advanceUntilIdle()
        val authed = vm.uiState.value as AuthUiState.Authenticated
        assertEquals("user@test.com", authed.user.email)
    }

    @Test
    fun `register validates fullName phone email password and persists metadata`() = runTest {
        val repo = FakeAuthRepository()
        val vm = AuthViewModel(repo)
        advanceUntilIdle()

        vm.register(fullName = "", phone = "08123456789", email = "a@b.com", password = "password1")
        assertTrue(requireNotNull((vm.uiState.value as AuthUiState.Unauthenticated).errorMessage).contains("Nama lengkap"))

        vm.register(fullName = "Ragil", phone = "123", email = "a@b.com", password = "password1")
        assertTrue(requireNotNull((vm.uiState.value as AuthUiState.Unauthenticated).errorMessage).contains("WhatsApp"))

        vm.register(fullName = "Ragil", phone = "08123456789", email = "a@b.com", password = "123")
        assertTrue(requireNotNull((vm.uiState.value as AuthUiState.Unauthenticated).errorMessage).contains("minimal"))

        // Register sukses dengan kebutuhan verifikasi email
        repo.signUpResult = AuthSignUpResult.NeedsEmailVerification("ragil@motologic.id")
        vm.register(fullName = "Ragil Pratama", phone = "08123456789", email = "ragil@motologic.id", password = "password123")
        advanceUntilIdle()

        assertEquals("Ragil Pratama", repo.lastRegisteredFullName)
        assertEquals("08123456789", repo.lastRegisteredPhone)
        val unauth = vm.uiState.value as AuthUiState.Unauthenticated
        assertTrue(requireNotNull(unauth.infoMessage).contains("ragil@motologic.id"))
    }

    @Test
    fun `logout clears session and returns to Unauthenticated`() = runTest {
        val repo = FakeAuthRepository(
            initialEvent = AuthSessionEvent.Authenticated(
                AuthUser(id = "u-1", email = "rider@motologic.id")
            )
        )
        val vm = AuthViewModel(repo)
        advanceUntilIdle()
        assertTrue(vm.uiState.value is AuthUiState.Authenticated)

        vm.logout()
        advanceUntilIdle()

        assertEquals(1, repo.signOutCalls)
        assertTrue(vm.uiState.value is AuthUiState.Unauthenticated)
    }

    @Test
    fun `PlateNumberFormatter formats uppercase and clean Indonesian spacing`() {
        assertEquals("AB 1234 CD", PlateNumberFormatter.format("ab1234cd"))
        assertEquals("B 4192 KMR", PlateNumberFormatter.format("b  4192kmr"))
        assertEquals("D 123 A", PlateNumberFormatter.format("d-123-a"))
        assertEquals("AB 2050 GG", PlateNumberFormatter.format("  ab 2050 gg "))
    }

    @Test
    fun `updatePassword validates length confirmation match and succeeds cleanly`() = runTest {
        val repo = FakeAuthRepository(
            initialEvent = AuthSessionEvent.Authenticated(
                AuthUser(id = "u-1", email = "rider@motologic.id")
            )
        )
        val vm = AuthViewModel(repo)
        advanceUntilIdle()

        // Terlalu pendek
        vm.updatePassword("12345", "12345")
        assertTrue(requireNotNull(vm.passwordUpdateState.value.errorMessage).contains("minimal 6 karakter"))
        assertEquals(0, repo.updatePasswordCalls)

        // Konfirmasi tidak cocok
        vm.updatePassword("rahasia123", "rahasia999")
        assertTrue(requireNotNull(vm.passwordUpdateState.value.errorMessage).contains("tidak cocok"))
        assertEquals(0, repo.updatePasswordCalls)

        // Gagal jaringan -> pesan ramah
        repo.updatePasswordError = UnknownHostException("offline")
        vm.updatePassword("rahasia123", "rahasia123")
        advanceUntilIdle()
        assertFalse(vm.passwordUpdateState.value.isUpdating)
        assertNull(vm.passwordUpdateState.value.successMessage)
        assertTrue(requireNotNull(vm.passwordUpdateState.value.errorMessage).contains("Periksa koneksi internet"))

        // Sukses
        repo.updatePasswordError = null
        vm.updatePassword("rahasiaBaru99", "rahasiaBaru99")
        advanceUntilIdle()
        assertFalse(vm.passwordUpdateState.value.isUpdating)
        assertNull(vm.passwordUpdateState.value.errorMessage)
        assertEquals("Kata sandi berhasil diperbarui", vm.passwordUpdateState.value.successMessage)
        assertEquals("rahasiaBaru99", repo.lastUpdatedPassword)
    }
}
