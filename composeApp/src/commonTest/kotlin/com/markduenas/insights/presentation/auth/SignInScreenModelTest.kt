package com.markduenas.insights.presentation.auth

import com.markduenas.insights.fakes.FakeAuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SignInScreenModelTest {

    private val auth = FakeAuthRepository()
    private val model = SignInScreenModel(auth)
    private var succeeded = false

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun signIn() = model.signIn { succeeded = true }

    @Test
    fun blankEmailIsRejectedWithoutCallingAuth() = runTest {
        model.onEmailChange("   ")
        model.onPasswordChange("secret1")

        signIn()

        assertEquals("Email and password are required.", model.state.value.error)
        assertTrue(auth.signInCalls.isEmpty())
        assertFalse(succeeded)
    }

    @Test
    fun blankPasswordIsRejectedWithoutCallingAuth() = runTest {
        model.onEmailChange("me@example.com")

        signIn()

        assertEquals("Email and password are required.", model.state.value.error)
        assertTrue(auth.signInCalls.isEmpty())
    }

    @Test
    fun successfulSignInPassesCredentialsAndCallsOnSuccess() = runTest {
        model.onEmailChange("me@example.com")
        model.onPasswordChange("secret1")

        signIn()

        assertEquals(listOf("me@example.com" to "secret1"), auth.signInCalls)
        assertTrue(succeeded)
        assertNull(model.state.value.error)
    }

    @Test
    fun failedSignInShowsErrorAndStopsLoading() = runTest {
        auth.signInError = IllegalStateException("Wrong password")
        model.onEmailChange("me@example.com")
        model.onPasswordChange("secret1")

        signIn()

        assertEquals("Wrong password", model.state.value.error)
        assertFalse(model.state.value.isLoading)
        assertFalse(succeeded)
    }

    @Test
    fun retryClearsThePreviousError() = runTest {
        signIn()
        model.onEmailChange("me@example.com")
        model.onPasswordChange("secret1")

        signIn()

        assertNull(model.state.value.error)
    }
}
