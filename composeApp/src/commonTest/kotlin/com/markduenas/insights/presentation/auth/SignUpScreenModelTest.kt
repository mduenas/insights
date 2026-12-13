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
class SignUpScreenModelTest {

    private val auth = FakeAuthRepository()
    private val model = SignUpScreenModel(auth)
    private var succeeded = false

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun fill(email: String, password: String, confirm: String = password) {
        model.onEmailChange(email)
        model.onPasswordChange(password)
        model.onConfirmPasswordChange(confirm)
    }

    private fun register() = model.register { succeeded = true }

    @Test
    fun missingEmailOrPasswordIsRejected() = runTest {
        fill(email = "", password = "secret1")
        register()
        assertEquals("Email and password are required.", model.state.value.error)

        fill(email = "me@example.com", password = " ")
        register()
        assertEquals("Email and password are required.", model.state.value.error)

        assertTrue(auth.registerCalls.isEmpty())
    }

    @Test
    fun mismatchedPasswordsAreRejected() = runTest {
        fill(email = "me@example.com", password = "secret1", confirm = "secret2")

        register()

        assertEquals("Passwords do not match.", model.state.value.error)
        assertTrue(auth.registerCalls.isEmpty())
    }

    @Test
    fun fiveCharacterPasswordIsTooShort() = runTest {
        fill(email = "me@example.com", password = "abcde")

        register()

        assertEquals("Password must be at least 6 characters.", model.state.value.error)
        assertTrue(auth.registerCalls.isEmpty())
    }

    @Test
    fun sixCharacterPasswordIsAccepted() = runTest {
        fill(email = "me@example.com", password = "abcdef")

        register()

        assertEquals(listOf("me@example.com" to "abcdef"), auth.registerCalls)
        assertTrue(succeeded)
        assertNull(model.state.value.error)
    }

    @Test
    fun registrationFailureShowsErrorAndStopsLoading() = runTest {
        auth.registerError = IllegalStateException("Email already in use")
        fill(email = "me@example.com", password = "abcdef")

        register()

        assertEquals("Email already in use", model.state.value.error)
        assertFalse(model.state.value.isLoading)
        assertFalse(succeeded)
    }

    @Test
    fun editingAnyFieldClearsTheError() = runTest {
        register()
        model.onEmailChange("m")
        assertNull(model.state.value.error)

        register()
        model.onPasswordChange("p")
        assertNull(model.state.value.error)

        register()
        model.onConfirmPasswordChange("p")
        assertNull(model.state.value.error)
    }
}
