package com.jackson4rocks.evexia.ui.screens

import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.jackson4rocks.evexia.ui.components.BrandMark
import com.jackson4rocks.evexia.ui.components.Icon
import com.jackson4rocks.evexia.ui.components.SecondaryButton
import com.jackson4rocks.evexia.ui.theme.DF

@Composable
fun PrivacyLockScreen(onUnlocked: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val colors = DF.colors
    val type = DF.type
    val latestOnUnlocked by rememberUpdatedState(onUnlocked)
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val promptInfo = remember {
        BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Evexia")
            .setSubtitle("Use your biometrics or device screen lock")
            .setDeviceCredentialAllowed(true)
            .build()
    }
    val prompt = remember(activity) {
        activity?.let {
            BiometricPrompt(
                it,
                ContextCompat.getMainExecutor(context),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        latestOnUnlocked()
                    }

                    override fun onAuthenticationFailed() {
                        errorMessage = "That didn't match. Try again."
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        if (
                            errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                            errorCode != BiometricPrompt.ERROR_CANCELED
                        ) {
                            errorMessage = errString.toString()
                        }
                    }
                },
            )
        }
    }

    fun authenticate() {
        errorMessage = null
        if (prompt == null) {
            errorMessage = "Evexia couldn't open the device authentication prompt."
        } else {
            runCatching { prompt.authenticate(promptInfo) }
                .onFailure { errorMessage = it.message ?: "Couldn't start device authentication." }
        }
    }

    LaunchedEffect(prompt) { authenticate() }

    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BrandMark(size = 64.dp)
        Spacer(Modifier.height(24.dp))
        Icon(
            Icons.Outlined.Lock,
            contentDescription = null,
            tint = colors.accentInk,
            modifier = Modifier.size(28.dp),
        )
        Spacer(Modifier.height(12.dp))
        BasicText(
            "Evexia is locked",
            style = type.sectionTitle.copy(color = colors.textPrimary),
        )
        Spacer(Modifier.height(7.dp))
        BasicText(
            errorMessage ?: "Unlock to view your student and study information.",
            style = type.bodySmall.copy(color = colors.textSecondary, textAlign = TextAlign.Center),
            modifier = Modifier.padding(horizontal = 12.dp),
            maxLines = 3,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(22.dp))
        SecondaryButton(
            label = "Unlock Evexia",
            onClick = ::authenticate,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
    }
}
