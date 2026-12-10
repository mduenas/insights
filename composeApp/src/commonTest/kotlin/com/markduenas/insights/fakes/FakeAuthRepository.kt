package com.markduenas.insights.fakes

import com.markduenas.insights.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** In-memory [AuthRepository]. Set an `...Error` to make the matching call throw. */
class FakeAuthRepository(
    userId: String? = null,
    email: String? = null,
    /** Call log; pass the same flow to another fake to check ordering across fakes. */
    val events: MutableStateFlow<List<String>> = MutableStateFlow(emptyList()),
) : AuthRepository {
    override val isSignedIn = MutableStateFlow(userId != null)
    override val isAdmin = MutableStateFlow(false)
    override var currentUserId: String? = userId
    override var currentUserEmail: String? = email

    var signInError: Throwable? = null
    var registerError: Throwable? = null
    var signOutError: Throwable? = null
    var deleteAccountError: Throwable? = null

    val signInCalls = mutableListOf<Pair<String, String>>()
    val registerCalls = mutableListOf<Pair<String, String>>()
    var signOutCalls = 0
        private set

    override suspend fun signInWithEmail(email: String, password: String) {
        signInCalls += email to password
        signInError?.let { throw it }
    }

    override suspend fun registerWithEmail(email: String, password: String) {
        registerCalls += email to password
        registerError?.let { throw it }
    }

    override suspend fun signInWithGoogle() = Unit

    override suspend fun signOut() {
        signOutCalls++
        signOutError?.let { throw it }
    }

    override suspend fun deleteAccount(password: String) {
        events.update { it + "deleteAccount" }
        deleteAccountError?.let { throw it }
    }
}
