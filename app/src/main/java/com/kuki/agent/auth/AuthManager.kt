package com.kuki.agent.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

sealed class AuthState {
    object Loading : AuthState()
    object SignedOut : AuthState()
    data class SignedIn(val email: String?, val name: String?) : AuthState()
}

/** Thrown for problems the user should just read, never a crash. */
class AuthMessage(message: String) : Exception(message)

object AuthManager {
    private val _state = MutableStateFlow<AuthState>(AuthState.Loading)
    val state: StateFlow<AuthState> = _state.asStateFlow()

    /** False until google-services.json is added to app/. */
    var configured: Boolean = false
        private set

    private var started = false

    fun init(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        configured = try {
            FirebaseApp.getApps(app).isNotEmpty() || FirebaseApp.initializeApp(app) != null
        } catch (e: Exception) { false }
        if (!configured) {
            _state.value = AuthState.SignedOut
            return
        }
        FirebaseAuth.getInstance().addAuthStateListener { auth ->
            val u = auth.currentUser
            _state.value = if (u == null) AuthState.SignedOut
            else AuthState.SignedIn(u.email, u.displayName)
        }
    }

    private fun requireConfigured() {
        if (!configured) throw AuthMessage(
            "Sign-in isn't set up yet. Add google-services.json to the app/ folder and rebuild.")
    }

    suspend fun signInWithEmail(email: String, password: String): Result<Unit> = attempt {
        requireConfigured()
        FirebaseAuth.getInstance().signInWithEmailAndPassword(email.trim(), password).await()
    }

    suspend fun createAccount(email: String, password: String): Result<Unit> = attempt {
        requireConfigured()
        FirebaseAuth.getInstance().createUserWithEmailAndPassword(email.trim(), password).await()
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> = attempt {
        requireConfigured()
        FirebaseAuth.getInstance().sendPasswordResetEmail(email.trim()).await()
    }

    /** [context] must be the Activity context so the Google sheet can show. */
    suspend fun signInWithGoogle(context: Context): Result<Unit> = attempt {
        requireConfigured()
        val resId = context.resources.getIdentifier(
            "default_web_client_id", "string", context.packageName)
        if (resId == 0) throw AuthMessage(
            "Google sign-in isn't set up yet. Enable Google in Firebase Authentication, " +
            "re-download google-services.json, and rebuild.")
        val option = GetGoogleIdOption.Builder()
            .setServerClientId(context.getString(resId))
            .setFilterByAuthorizedAccounts(false)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = try {
            CredentialManager.create(context).getCredential(context, request).credential
        } catch (e: GetCredentialCancellationException) {
            throw AuthMessage("Google sign-in was cancelled.")
        }
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
            FirebaseAuth.getInstance()
                .signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        } else {
            throw AuthMessage("That Google account couldn't be used.")
        }
    }

    suspend fun signOut(context: Context) {
        if (configured) FirebaseAuth.getInstance().signOut()
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) { /* nothing to clear */ }
    }

    private suspend fun attempt(block: suspend () -> Unit): Result<Unit> = try {
        block(); Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(AuthMessage(friendly(e)))
    }

    private fun friendly(e: Exception): String = when (e) {
        is AuthMessage -> e.message ?: "Something went wrong."
        is FirebaseAuthInvalidUserException -> "No account found with that email."
        is FirebaseAuthInvalidCredentialsException -> "Wrong email or password."
        is FirebaseAuthUserCollisionException -> "That email already has an account. Sign in instead."
        is FirebaseAuthWeakPasswordException -> "Choose a stronger password (at least 6 characters)."
        is FirebaseNetworkException -> "No connection. Check your internet and try again."
        else -> "Couldn't sign in. Please try again."
    }
}
