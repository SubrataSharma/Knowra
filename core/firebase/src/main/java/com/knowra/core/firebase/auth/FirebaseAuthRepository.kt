package com.knowra.core.firebase.auth

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.knowra.core.common.AppError
import com.knowra.core.common.ErrorMapper
import com.knowra.core.common.Result
import com.knowra.core.common.auth.AuthState
import com.knowra.core.common.auth.AuthUser
import com.knowra.core.firebase.firestore.FirestoreUserRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseAuthRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userRepository: FirestoreUserRepository
) : AuthRepository {

    private val tag = "FirebaseAuthRepository"

    private val isFirebaseInitialized: Boolean
        get() = runCatching {
            FirebaseApp.getApps(context).isNotEmpty()
        }.getOrDefault(false)

    private val firebaseAuth: FirebaseAuth?
        get() = if (isFirebaseInitialized) {
            runCatching { FirebaseAuth.getInstance() }.getOrNull()
        } else {
            null
        }

    private val _authState = MutableStateFlow<AuthState>(AuthState.Initializing)
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    init {
        resolveInitialAuthState()
    }

    private fun resolveInitialAuthState() {
        if (!isFirebaseInitialized) {
            _authState.value = AuthState.Unauthenticated
            return
        }

        val auth = firebaseAuth
        if (auth == null) {
            _authState.value = AuthState.Unauthenticated
            return
        }

        auth.addAuthStateListener { fbAuth ->
            val fbUser = fbAuth.currentUser
            if (fbUser != null) {
                val authUser = fbUser.toAuthUser()
                _authState.value = if (fbUser.isAnonymous) {
                    AuthState.Anonymous(authUser)
                } else {
                    AuthState.Authenticated(authUser)
                }
            } else {
                _authState.value = AuthState.Unauthenticated
            }
        }
    }

    override fun getCurrentUserId(): String? {
        return firebaseAuth?.currentUser?.uid
    }

    override fun getCurrentUser(): AuthUser? {
        return firebaseAuth?.currentUser?.toAuthUser()
    }

    override fun isAuthenticated(): Boolean {
        return firebaseAuth?.currentUser != null
    }

    override suspend fun signInWithEmail(email: String, password: String): Result<AuthUser> {
        val auth = requireFirebaseAuth()
            ?: return Result.failure(AppError.AuthError.OperationNotAllowed("Firebase is not initialized."))

        _authState.value = AuthState.Authenticating
        return try {
            val result = auth.signInWithEmailAndPassword(email, password).await()
            val user = checkNotNull(result.user) { "FirebaseUser is null after sign in" }.toAuthUser()
            _authState.value = AuthState.Authenticated(user)
            Result.success(user)
        } catch (e: Exception) {
            val appError = ErrorMapper.fromThrowable(e)
            Log.e(tag, "Email sign-in failed: ${e.message}")
            _authState.value = AuthState.AuthenticationError(appError, e)
            Result.failure(appError, e)
        }
    }

    override suspend fun signUpWithEmail(
        email: String,
        password: String,
        displayName: String
    ): Result<AuthUser> {
        val auth = requireFirebaseAuth()
            ?: return Result.failure(AppError.AuthError.OperationNotAllowed("Firebase is not initialized."))

        _authState.value = AuthState.Authenticating
        return try {
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            val fbUser = checkNotNull(result.user) { "FirebaseUser is null after registration" }

            if (displayName.isNotBlank()) {
                val profileUpdates = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                    .setDisplayName(displayName)
                    .build()
                fbUser.updateProfile(profileUpdates).await()
            }

            val user = fbUser.toAuthUser()
            _authState.value = AuthState.Authenticated(user)
            Result.success(user)
        } catch (e: Exception) {
            val appError = ErrorMapper.fromThrowable(e)
            Log.e(tag, "Email registration failed: ${e.message}")
            _authState.value = AuthState.AuthenticationError(appError, e)
            Result.failure(appError, e)
        }
    }

    override suspend fun signInAnonymously(): Result<AuthUser> {
        val auth = requireFirebaseAuth()
            ?: return Result.failure(AppError.AuthError.OperationNotAllowed("Firebase is not initialized."))

        _authState.value = AuthState.Authenticating
        return try {
            val result = auth.signInAnonymously().await()
            val user = checkNotNull(result.user) { "FirebaseUser is null after anonymous sign in" }.toAuthUser()
            _authState.value = AuthState.Anonymous(user)
            Result.success(user)
        } catch (e: Exception) {
            val appError = ErrorMapper.fromThrowable(e)
            Log.e(tag, "Anonymous sign-in failed: ${e.message}")
            _authState.value = AuthState.AuthenticationError(appError, e)
            Result.failure(appError, e)
        }
    }

    override suspend fun signInWithGoogle(idToken: String): Result<AuthUser> {
        val auth = requireFirebaseAuth()
            ?: return Result.failure(AppError.AuthError.OperationNotAllowed("Firebase is not initialized."))

        _authState.value = AuthState.Authenticating
        return try {
            val credential = com.google.firebase.auth.GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).await()
            val user = checkNotNull(result.user) { "FirebaseUser is null after Google sign in" }.toAuthUser()
            _authState.value = AuthState.Authenticated(user)
            Result.success(user)
        } catch (e: Exception) {
            val appError = ErrorMapper.fromThrowable(e)
            Log.e(tag, "Google sign-in failed: ${e.message}")
            _authState.value = AuthState.AuthenticationError(appError, e)
            Result.failure(appError, e)
        }
    }

    override suspend fun linkAnonymousAccountWithEmail(email: String, password: String): Result<AuthUser> {
        val auth = requireFirebaseAuth()
            ?: return Result.failure(AppError.AuthError.OperationNotAllowed("Firebase is not initialized."))

        val currentUser = auth.currentUser
            ?: return Result.failure(AppError.AuthError.Unauthenticated())

        return try {
            val credential = EmailAuthProvider.getCredential(email, password)
            val result = currentUser.linkWithCredential(credential).await()
            val linkedUser = checkNotNull(result.user) { "User is null after linking" }.toAuthUser()
            _authState.value = AuthState.Authenticated(linkedUser)
            Result.success(linkedUser)
        } catch (e: Exception) {
            val appError = ErrorMapper.fromThrowable(e)
            Log.e(tag, "Account linking failed", e)
            Result.failure(appError, e)
        }
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> {
        val auth = requireFirebaseAuth()
            ?: return Result.failure(AppError.AuthError.OperationNotAllowed("Firebase is not initialized."))

        return try {
            auth.sendPasswordResetEmail(email).await()
            Result.success(Unit)
        } catch (e: Exception) {
            val appError = ErrorMapper.fromThrowable(e)
            Result.failure(appError, e)
        }
    }

    override suspend fun signOut(): Result<Unit> {
        val auth = requireFirebaseAuth()
        if (auth != null) {
            auth.signOut()
        }
        _authState.value = AuthState.Unauthenticated
        return Result.success(Unit)
    }

    override suspend fun deleteAccount(passwordForReauth: String?): Result<Unit> {
        val auth = requireFirebaseAuth()
            ?: return Result.failure(AppError.AuthError.OperationNotAllowed("Firebase is not initialized."))

        val user = auth.currentUser
            ?: return Result.failure(AppError.AuthError.Unauthenticated())

        return try {
            if (!passwordForReauth.isNullOrBlank() && !user.email.isNullOrBlank()) {
                val credential = EmailAuthProvider.getCredential(user.email!!, passwordForReauth)
                user.reauthenticate(credential).await()
            }

            // Both timestamps come from the server, so a wrong device clock does not matter.
            val token = user.getIdToken(true).await()
            deleteDataThenLogin(
                isAnonymous = user.isAnonymous,
                loginAgeSeconds = token.issuedAtTimestamp - token.authTimestamp,
                deleteData = { userRepository.deleteUserData(user.uid) },
                deleteLogin = {
                    user.delete().await()
                    signOut()
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            Result.failure(AppError.AuthError.RequiresRecentLogin(), e)
        } catch (e: Exception) {
            val appError = ErrorMapper.fromThrowable(e)
            Result.failure(appError, e)
        }
    }

    override suspend fun getIdToken(forceRefresh: Boolean): Result<String> {
        val user = firebaseAuth?.currentUser
            ?: return Result.failure(AppError.AuthError.Unauthenticated())

        return try {
            val tokenResult = user.getIdToken(forceRefresh).await()
            val token = checkNotNull(tokenResult.token) { "ID token is null." }
            Result.success(token)
        } catch (e: Exception) {
            val appError = ErrorMapper.fromThrowable(e)
            Result.failure(appError, e)
        }
    }

    private fun requireFirebaseAuth(): FirebaseAuth? {
        if (!isFirebaseInitialized) return null
        return firebaseAuth
    }

    private fun com.google.firebase.auth.FirebaseUser.toAuthUser(): AuthUser = AuthUser(
        id = uid,
        email = email,
        displayName = displayName ?: email?.substringBefore("@"),
        isAnonymous = isAnonymous,
        photoUrl = photoUrl?.toString()
    )
}
