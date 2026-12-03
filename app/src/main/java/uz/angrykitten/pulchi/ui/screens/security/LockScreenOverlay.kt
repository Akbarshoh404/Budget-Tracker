package uz.angrykitten.pulchi.ui.screens.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import uz.angrykitten.pulchi.security.PinCrypto
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

@Composable
fun LockScreenOverlay(
    biometricEnabled: Boolean,
    pinHash: String?,
    pinSalt: String?,
    onUnlocked: () -> Unit
) {
    val colors = PulchiTheme.colors
    val context = LocalContext.current
    val haptics = LocalPulchiHaptics.current
    val hasPin = !pinHash.isNullOrBlank() && !pinSalt.isNullOrBlank()

    var enteredPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    fun launchBiometric() {
        val activity = context as? FragmentActivity ?: return
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    haptics.success()
                    onUnlocked()
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    errorText = errString.toString()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Pulchi")
            .setSubtitle("Verify your identity to access your ledger")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(info)
    }

    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled) {
            launchBiometric()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface0)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(colors.accentSubtle),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = colors.accentPrimary,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text("Pulchi Locked", style = MaterialTheme.typography.headlineMedium, color = colors.contentPrimary)

            if (hasPin) {
                val targetLen = if (enteredPin.length > 4) 6 else 4
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(targetLen) { idx ->
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    if (idx < enteredPin.length) colors.accentPrimary else colors.surface3
                                )
                        )
                    }
                }
                errorText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = colors.negative)
                }

                Spacer(Modifier.height(8.dp))
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf(if (biometricEnabled) "BIO" else "", "0", "DEL")
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            row.forEach { key ->
                                PinKeyButton(
                                    key = key,
                                    onClick = {
                                        haptics.tick()
                                        when (key) {
                                            "" -> Unit
                                            "BIO" -> launchBiometric()
                                            "DEL" -> if (enteredPin.isNotEmpty()) {
                                                enteredPin = enteredPin.dropLast(1)
                                                errorText = null
                                            }
                                            else -> if (enteredPin.length < 6) {
                                                val next = enteredPin + key
                                                enteredPin = next
                                                errorText = null
                                                if (next.length == 4 || next.length == 6) {
                                                    if (PinCrypto.verifyPin(next, pinHash!!, pinSalt!!)) {
                                                        haptics.success()
                                                        onUnlocked()
                                                    } else if (next.length == 6) {
                                                        enteredPin = ""
                                                        errorText = "Incorrect PIN"
                                                    }
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            } else if (biometricEnabled) {
                OutlinedButton(onClick = { launchBiometric() }) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Unlock with biometrics")
                }
            }
        }
    }
}

@Composable
private fun PinKeyButton(
    key: String,
    onClick: () -> Unit
) {
    val colors = PulchiTheme.colors
    if (key.isEmpty()) {
        Spacer(modifier = Modifier.size(68.dp))
        return
    }
    Box(
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .background(colors.surface2)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        when (key) {
            "DEL" -> Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Delete", tint = colors.contentPrimary)
            "BIO" -> Icon(Icons.Rounded.Fingerprint, contentDescription = "Biometric", tint = colors.accentPrimary)
            else -> Text(
                key,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.contentPrimary
            )
        }
    }
}
