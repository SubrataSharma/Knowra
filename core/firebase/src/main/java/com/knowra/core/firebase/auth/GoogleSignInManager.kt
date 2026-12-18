package com.knowra.core.firebase.auth

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.knowra.core.common.AppError
import com.knowra.core.common.ErrorMapper
import com.knowra.core.common.Result
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GoogleSignInManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authRepository: AuthRepository
) {
    private val tag = "GoogleSignInManager"
    private val credentialManager = CredentialManager.create(context)

    var webClientId: String = "873103657582-b5qt9urm4h55416sdc3t86c8o70kng6b.apps.googleusercontent.com"

    suspend fun signIn(activityContext: Context): Result<AuthUser> {
        return try {
            val rawNonce = UUID.randomUUID().toString()
            val md = MessageDigest.getInstance("SHA-256")
            val digest = md.digest(rawNonce.toByteArray())
            val hashedNonce = digest.fold("") { str, it -> str + "%02x".format(it) }

            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .setNonce(hashedNonce)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                context = activityContext,
                request = request
            )

            val credential = result.credential
            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val idToken = googleIdTokenCredential.idToken
                authRepository.signInWithGoogle(idToken)
            } else {
                Result.failure(AppError.AuthError.GenericAuthFailure("Unexpected credential type returned from Credential Manager."))
            }
        } catch (e: GetCredentialCancellationException) {
            Log.d(tag, "Google Sign-In was cancelled by the user.")
            Result.failure(AppError.AuthError.GenericAuthFailure("Google Sign-In was cancelled."))
        } catch (e: NoCredentialException) {
            Log.w(tag, "No saved Google credentials found on device.")
            Result.failure(AppError.AuthError.GenericAuthFailure("No Google accounts found on device."))
        } catch (e: GetCredentialException) {
            Log.e(tag, "Credential Manager error during Google Sign-In", e)
            Result.failure(ErrorMapper.fromThrowable(e))
        } catch (e: Exception) {
            Log.e(tag, "Unexpected failure during Google Sign-In", e)
            Result.failure(ErrorMapper.fromThrowable(e))
        }
    }

    suspend fun clearCredentialState() {
        runCatching {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }.onFailure { Log.w(tag, "Failed to clear credential manager state", it) }
    }
}
