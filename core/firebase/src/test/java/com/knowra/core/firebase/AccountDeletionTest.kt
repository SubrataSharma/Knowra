package com.knowra.core.firebase

import com.knowra.core.common.AppError
import com.knowra.core.common.Result
import com.knowra.core.firebase.auth.deleteDataThenLogin
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountDeletionTest {

    private val calls = mutableListOf<String>()

    private suspend fun delete(
        isAnonymous: Boolean = false,
        loginAgeSeconds: Long = 10,
        dataResult: Result<Unit> = Result.success(Unit)
    ) = deleteDataThenLogin(
        isAnonymous = isAnonymous,
        loginAgeSeconds = loginAgeSeconds,
        deleteData = { calls += "data"; dataResult },
        deleteLogin = { calls += "login"; Result.success(Unit) }
    )

    @Test
    fun recentLogin_deletesDataBeforeLogin() = runTest {
        assertTrue(delete() is Result.Success)
        assertEquals(listOf("data", "login"), calls)
    }

    @Test
    fun oldLogin_deletesNothing() = runTest {
        val result = delete(loginAgeSeconds = 3600)
        assertTrue((result as Result.Failure).error is AppError.AuthError.RequiresRecentLogin)
        assertTrue(calls.isEmpty())
    }

    @Test
    fun oldGuestLogin_isStillDeleted() = runTest {
        assertTrue(delete(isAnonymous = true, loginAgeSeconds = 3600) is Result.Success)
        assertEquals(listOf("data", "login"), calls)
    }

    @Test
    fun failedDataDeletion_keepsLoginSoItCanBeRetried() = runTest {
        val result = delete(dataResult = Result.failure(AppError.NetworkError.NoConnection()))
        assertTrue(result is Result.Failure)
        assertEquals(listOf("data"), calls)
    }
}
