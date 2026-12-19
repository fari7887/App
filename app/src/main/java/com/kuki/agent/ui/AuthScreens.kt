package com.kuki.agent.ui

import android.util.Patterns
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kuki.agent.auth.AuthManager
import kotlinx.coroutines.launch

private enum class AuthMode { SIGN_IN, CREATE }

/** Shown on every launch until the user is signed in. */
@Composable
fun AuthScreen(assistantName: String, onContinueWithoutAccount: (() -> Unit)? = null) {
    val c = LocalAikoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf(AuthMode.SIGN_IN) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(true) }

    val emailOk = Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val passwordOk = password.length >= 6
    val creating = mode == AuthMode.CREATE

    fun finish(result: Result<Unit>, success: String? = null) {
        busy = false
        val err = result.exceptionOrNull()
        if (err != null) { message = err.message; isError = true }
        else if (success != null) { message = success; isError = false }
        // On sign-in success the auth listener flips the app to the signed-in state.
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(48.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Orb(120) }
        Spacer(Modifier.height(28.dp))
        Text2(if (creating) "Create your account" else "Welcome back",
            c.textPrimary, 32, FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text2(if (creating) "Sign up to start using $assistantName."
              else "Sign in to continue with $assistantName.",
            c.textSecondary, 17, FontWeight.Normal)
        Spacer(Modifier.height(26.dp))

        PrimaryPill("Continue with Google", enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            busy = true; message = null
            scope.launch { finish(AuthManager.signInWithGoogle(context)) }
        }
        Spacer(Modifier.height(20.dp))
        Text2("or use email", c.textTertiary, 14, FontWeight.Medium)
        Spacer(Modifier.height(14.dp))

        OutlinedTextField(
            value = email, onValueChange = { email = it; message = null },
            placeholder = { Text2("Email", c.textTertiary, 16, FontWeight.Normal) },
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
            colors = fieldColors(), singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = password, onValueChange = { password = it; message = null },
            placeholder = { Text2("Password (6+ characters)", c.textTertiary, 16, FontWeight.Normal) },
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
            colors = fieldColors(), singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None
                                   else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
        )
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextLink(if (showPassword) "Hide password" else "Show password") {
                showPassword = !showPassword
            }
            if (!creating) TextLink("Forgot password") {
                if (!emailOk) { message = "Enter your email first."; isError = true }
                else {
                    busy = true; message = null
                    scope.launch {
                        finish(AuthManager.sendPasswordReset(email),
                            "Password reset email sent. Check your inbox.")
                    }
                }
            }
        }

        message?.let {
            Spacer(Modifier.height(8.dp))
            Text2(it, if (isError) c.destructive else c.success, 15, FontWeight.Medium)
        }
        Spacer(Modifier.height(18.dp))

        PrimaryPill(if (creating) "Create account" else "Sign in",
            enabled = !busy && emailOk && passwordOk, modifier = Modifier.fillMaxWidth()) {
            busy = true; message = null
            scope.launch {
                finish(if (creating) AuthManager.createAccount(email, password)
                       else AuthManager.signInWithEmail(email, password))
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextLink(if (creating) "I already have an account" else "Create an account") {
                mode = if (creating) AuthMode.SIGN_IN else AuthMode.CREATE
                message = null
            }
        }
        if (!AuthManager.configured) {
            Spacer(Modifier.height(16.dp))
            Text2("Setup needed: add google-services.json (Firebase) to the app/ folder " +
                "and rebuild before sign-in will work.",
                c.textSecondary, 13, FontWeight.Normal)
            if (onContinueWithoutAccount != null) {
                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextLink("Continue without account") { onContinueWithoutAccount() }
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun Text2(text: String, color: androidx.compose.ui.graphics.Color, size: Int,
                  weight: FontWeight) {
    androidx.compose.material3.Text(text, color = color, fontFamily = Inter,
        fontSize = size.sp, fontWeight = weight,
        lineHeight = (size + 6).sp,
        modifier = Modifier.fillMaxWidth(),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
}
