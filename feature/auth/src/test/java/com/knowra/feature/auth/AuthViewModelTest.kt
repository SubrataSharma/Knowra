package com.knowra.feature.auth

import android.content.ContextWrapper
import com.knowra.core.common.AppError
import com.knowra.core.common.Result
import com.knowra.core.common.auth.AuthRepository
import com.knowra.core.common.auth.AuthState
import com.knowra.core.common.auth.AuthUser
import com.knowra.core.firebase.auth.GoogleSignInManager
import com.knowra.feature.auth.domain.usecase.DeleteAccountUseCase
import com.knowra.feature.auth.domain.usecase.ObserveAuthStateUseCase
import com.knowra.feature.auth.domain.usecase.SendPasswordResetUseCase
import com.knowra.feature.auth.domain.usecase.SignInAnonymouslyUseCase
import com.knowra.feature.auth.domain.usecase.SignInWithEmailUseCase
import com.knowra.feature.auth.domain.usecase.SignInWithGoogleUseCase
import com.knowra.feature.auth.domain.usecase.SignOutUseCase
import com.knowra.feature.auth.domain.usecase.SignUpWithEmailUseCase
import com.knowra.feature.auth.presentation.AuthViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val fakeAuthRepository = FakeAuthRepository()
    private lateinit var viewModel: AuthViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val mockContext = object : ContextWrapper(null) {}
        val googleSignInManager = GoogleSignInManager(mockContext, fakeAuthRepository)

        viewModel = AuthViewModel(
            observeAuthStateUseCase = ObserveAuthStateUseCase(fakeAuthRepository),
            signInWithEmailUseCase = SignInWithEmailUseCase(fakeAuthRepository),
            signUpWithEmailUseCase = SignUpWithEmailUseCase(fakeAuthRepository),
            signInAnonymouslyUseCase = SignInAnonymouslyUseCase(fakeAuthRepository),
            signInWithGoogleUseCase = SignInWithGoogleUseCase(googleSignInManager),
            sendPasswordResetUseCase = SendPasswordResetUseCase(fakeAuthRepository),
            signOutUseCase = SignOutUseCase(fakeAuthRepository, googleSignInManager),
            deleteAccountUseCase = DeleteAccountUseCase(fakeAuthRepository, googleSignInManager)
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun emailValidation_rejectsInvalidFormats() = runTest {
        viewModel.onEmailChanged("not-an-email")
        viewModel.onPasswordChanged("password123")

        viewModel.signInWithEmail()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNotNull(state.emailError)
        assertEquals("Please enter a valid email address.", state.emailError)
    }

    @Test
    fun passwordValidation_rejectsShortPasswords() = runTest {
        viewModel.onEmailChanged("researcher@knowra.ai")
        viewModel.onPasswordChanged("123")

        viewModel.signInWithEmail()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNotNull(state.passwordError)
        assertEquals("Password must be at least 6 characters.", state.passwordError)
    }

    @Test
    fun signInWithEmail_withValidCredentials_succeeds() = runTest {
        viewModel.onEmailChanged("researcher@knowra.ai")
        viewModel.onPasswordChanged("securePassword123")

        var successCalled = false
        viewModel.signInWithEmail(onSuccess = { successCalled = true })

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.generalError)
        assertTrue(successCalled)
        assertTrue(viewModel.authState.value is AuthState.Authenticated)
    }

    @Test
    fun signIn_forgetsTheTypedEmailAndPassword() = runTest {
        viewModel.onEmailChanged("researcher@knowra.ai")
        viewModel.onPasswordChanged("securePassword123")

        viewModel.signInWithEmail()
        advanceUntilIdle()

        assertEquals("", viewModel.uiState.value.email)
        assertEquals("", viewModel.uiState.value.password)
    }

    @Test
    fun signUpWithEmail_passwordsDoNotMatch_setsGeneralError() = runTest {
        viewModel.onEmailChanged("researcher@knowra.ai")
        viewModel.onPasswordChanged("password123")
        viewModel.onConfirmPasswordChanged("mismatchedPassword")

        viewModel.signUpWithEmail()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Passwords do not match.", state.generalError)
    }

    @Test
    fun signInAnonymously_succeedsAndSetsGuestUser() = runTest {
        var successCalled = false
        viewModel.signInAnonymously(onSuccess = { successCalled = true })

        advanceUntilIdle()

        assertTrue(successCalled)
        val authState = viewModel.authState.value
        assertTrue(authState is AuthState.Anonymous)
        val user = (authState as AuthState.Anonymous).user
        assertTrue(user.isAnonymous)
    }
}

class FakeAuthRepository : AuthRepository {
    private val _authState = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
    override val authState: StateFlow<AuthState> = _authState

    private var currentUser: AuthUser? = null

    override fun getCurrentUserId(): String? = currentUser?.id

    override fun getCurrentUser(): AuthUser? = currentUser

    override fun isAuthenticated(): Boolean = currentUser != null

    override suspend fun signInWithEmail(email: String, password: String): Result<AuthUser> {
        val user = AuthUser(id = "user-123", email = email, displayName = "Researcher")
        currentUser = user
        _authState.value = AuthState.Authenticated(user)
        return Result.success(user)
    }

    override suspend fun signUpWithEmail(
        email: String,
        password: String,
        displayName: String
    ): Result<AuthUser> {
        val user = AuthUser(id = "user-new", email = email, displayName = displayName)
        currentUser = user
        _authState.value = AuthState.Authenticated(user)
        return Result.success(user)
    }

    override suspend fun signInAnonymously(): Result<AuthUser> {
        val guest = AuthUser(id = "guest-123", email = null, displayName = "Guest Researcher", isAnonymous = true)
        currentUser = guest
        _authState.value = AuthState.Anonymous(guest)
        return Result.success(guest)
    }

    override suspend fun signInWithGoogle(idToken: String): Result<AuthUser> {
        val googleUser = AuthUser(id = "google-123", email = "google@knowra.ai", displayName = "Google User")
        currentUser = googleUser
        _authState.value = AuthState.Authenticated(googleUser)
        return Result.success(googleUser)
    }

    override suspend fun linkAnonymousAccountWithEmail(email: String, password: String): Result<AuthUser> {
        val linked = AuthUser(id = "guest-123", email = email, displayName = "Linked User", isAnonymous = false)
        currentUser = linked
        _authState.value = AuthState.Authenticated(linked)
        return Result.success(linked)
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> {
        return Result.success(Unit)
    }

    override suspend fun signOut(): Result<Unit> {
        currentUser = null
        _authState.value = AuthState.Unauthenticated
        return Result.success(Unit)
    }

    override suspend fun deleteAccount(passwordForReauth: String?): Result<Unit> {
        signOut()
        return Result.success(Unit)
    }

    override suspend fun getIdToken(forceRefresh: Boolean): Result<String> {
        return Result.success("mock-firebase-id-token")
    }
}
