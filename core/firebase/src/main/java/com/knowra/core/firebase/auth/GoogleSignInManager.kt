package com.knowra.core.firebase.auth

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.knowra.core.common.AppError
import com.knowra.core.common.ErrorMapper
import com.knowra.core.common.Result
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GoogleSignInManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authRepository: AuthRepository
) {
    private val tag = "GoogleSignInManager"
    private val credentialManager = CredentialManager.create(context)

    suspend fun signIn(activityContext: Context): Result<AuthUser> {
        val webClientId = webClientId()
        if (webClientId == null) {
            Log.e(tag, "google-services.json has no web client ID. Turn on Google in Firebase and download it again.")
            return Result.failure(AppError.AuthError.OperationNotAllowed(NOT_SET_UP))
        }

        return try {
            // Made for a "Sign in with Google" button: it always shows the account chooser and can add an
            // account. GetGoogleIdOption is for the automatic sheet, which Google hides after it's dismissed.
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).build())
                .build()
            val credential = credentialManager.getCredential(activityContext, request).credential

            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                authRepository.signInWithGoogle(GoogleIdTokenCredential.createFrom(credential.data).idToken)
            } else {
                Log.e(tag, "Unexpected credential type: ${credential.type}")
                Result.failure(AppError.AuthError.GenericAuthFailure(TRY_AGAIN))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialException) {
            val error = googleSignInError(e)
            if (error !is AppError.AuthError.SignInCancelled) Log.e(tag, "Google sign-in failed: ${e.type}", e)
            if (error is AppError.AuthError.OperationNotAllowed) {
                Log.e(tag, "Add this SHA-1 to ${context.packageName} in the Firebase project settings: ${signingSha1()}")
            }
            Result.failure(error, e)
        } catch (e: Exception) {
            Log.e(tag, "Unexpected failure during Google sign-in", e)
            Result.failure(ErrorMapper.fromThrowable(e), e)
        }
    }

    suspend fun clearCredentialState() {
        runCatching {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }.onFailure { Log.w(tag, "Failed to clear credential manager state", it) }
    }

    /** The google-services plugin creates this text in the app from google-services.json, so the two always match. */
    private fun webClientId(): String? {
        val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        return if (id == 0) null else context.getString(id)
    }

    /** The fingerprint of the key that signed this build. Google sign-in works only if Firebase knows it. */
    private fun signingSha1(): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return "run gradlew signingReport to see it"
        return runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val certificate = info.signingInfo!!.apkContentsSigners.first().toByteArray()
            MessageDigest.getInstance("SHA-1").digest(certificate).joinToString(":") { "%02X".format(it) }
        }.getOrDefault("unknown")
    }
}

private const val NOT_SET_UP = "Google sign-in isn't set up for this version of the app."
private const val TRY_AGAIN = "Couldn't sign in with Google. Please try again."

/**
 * What Play services says when Firebase doesn't know the app's signing key. The exception's type can't be used,
 * because the same problem arrives as "no credential", "cancelled" or "unknown".
 */
private val SETUP_ERROR = Regex("""\[28444]|\[16]|\b10: """)

/** Says what went wrong in plain words. */
internal fun googleSignInError(e: GetCredentialException): AppError {
    val message = e.message.orEmpty()
    return when {
        SETUP_ERROR.containsMatchIn(message) -> AppError.AuthError.OperationNotAllowed(NOT_SET_UP)
        e is GetCredentialCancellationException -> AppError.AuthError.SignInCancelled()
        e is NoCredentialException ->
            AppError.AuthError.GenericAuthFailure("No Google account found. Add one in your phone's settings and try again.")
        e is GetCredentialProviderConfigurationException ->
            AppError.AuthError.GenericAuthFailure("Google sign-in needs Google Play services. Install or update it and try again.")
        else -> AppError.AuthError.GenericAuthFailure(TRY_AGAIN)
    }
}
