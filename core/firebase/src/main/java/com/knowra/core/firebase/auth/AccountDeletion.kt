package com.knowra.core.firebase.auth

import com.knowra.core.common.AppError
import com.knowra.core.common.Result

/** Firebase refuses to delete a login older than 5 minutes; leave a minute for deleting the data. */
private const val MAX_LOGIN_AGE_SECONDS = 4 * 60L

/**
 * Deletes a user's data and then their login. The login has to go last, because the data can only
 * be deleted while signed in. Its age is checked first, so that a login Firebase would refuse to
 * delete does not cost the user their data.
 *
 * Guests skip the age check, since they have no credentials to sign in again with.
 */
internal suspend fun deleteDataThenLogin(
    isAnonymous: Boolean,
    loginAgeSeconds: Long,
    deleteData: suspend () -> Result<Unit>,
    deleteLogin: suspend () -> Result<Unit>
): Result<Unit> {
    if (!isAnonymous && loginAgeSeconds > MAX_LOGIN_AGE_SECONDS) {
        return Result.failure(
            AppError.AuthError.RequiresRecentLogin(
                "For your security, sign out, sign in again, and then delete your account right away."
            )
        )
    }
    val dataResult = deleteData()
    if (dataResult !is Result.Success) return dataResult
    return deleteLogin()
}
