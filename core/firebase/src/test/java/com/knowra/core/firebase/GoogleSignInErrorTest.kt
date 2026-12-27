package com.knowra.core.firebase

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.NoCredentialException
import com.knowra.core.common.AppError
import com.knowra.core.firebase.auth.googleSignInError
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleSignInErrorTest {
    @Test
    fun closingTheAccountChooser_isACancellation() {
        val error = googleSignInError(GetCredentialCancellationException("activity is cancelled by the user."))
        assertTrue(error is AppError.AuthError.SignInCancelled)
    }

    @Test
    fun anUnregisteredSigningKey_isReportedAsNotSetUp() {
        val errors = listOf(
            GetCredentialUnknownException("[28444] Developer console is not set up correctly."),
            GetCredentialCancellationException("[16] Account reauth failed."),
            NoCredentialException(
                "During get sign-in intent, failure response from one tap: 10: Caller not whitelisted to call this API."
            )
        )
        errors.forEach { assertTrue(googleSignInError(it) is AppError.AuthError.OperationNotAllowed) }
    }

    @Test
    fun noAccount_tellsWhatToDo() {
        assertTrue(googleSignInError(NoCredentialException()).message.contains("Add one"))
    }
}
