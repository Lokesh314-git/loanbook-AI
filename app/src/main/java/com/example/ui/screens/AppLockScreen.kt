package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import android.widget.Toast
import androidx.compose.material.icons.filled.Fingerprint
import com.example.ui.theme.ProfPrimary
import com.example.ui.theme.ProfSecondary
import com.example.ui.theme.ProfTextDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AppLockScreen(
    correctPin: String,
    isBiometricEnabled: Boolean,
    onUnlockSuccess: () -> Unit,
    onSignOut: () -> Unit
) {
    var enteredPin by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    var hasPromptedBiometric by remember { mutableStateOf(false) }

    fun showBiometricPrompt() {
        val fragmentActivity = context as? FragmentActivity ?: return
        val executor = ContextCompat.getMainExecutor(context)
        val biometricPrompt = BiometricPrompt(
            fragmentActivity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onUnlockSuccess()
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                }
                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    Toast.makeText(context, "Biometric authentication failed.", Toast.LENGTH_SHORT).show()
                }
            }
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock LoanBook")
            .setSubtitle("Confirm your identity to access your secure ledger.")
            .setNegativeButtonText("Use PIN")
            .build()

        biometricPrompt.authenticate(promptInfo)
    }

    LaunchedEffect(key1 = isBiometricEnabled) {
        if (isBiometricEnabled && !hasPromptedBiometric) {
            hasPromptedBiometric = true
            showBiometricPrompt()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(modifier = Modifier.weight(1f))

        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(ProfPrimary.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "App Locked",
                modifier = Modifier.size(40.dp),
                tint = ProfPrimary
            )
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Text(
            text = "App Locked",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = ProfTextDark
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Text(
            text = "Enter your 4-digit PIN to access LoanBook",
            fontSize = 14.sp,
            color = ProfTextDark.copy(alpha = 0.6f)
        )
        
        Spacer(modifier = Modifier.height(48.dp))

        OutlinedTextField(
            value = enteredPin,
            onValueChange = { newValue ->
                if (newValue.length <= 4 && newValue.all { it.isDigit() }) {
                    enteredPin = newValue
                    isError = false
                    
                    if (newValue.length == 4) {
                        if (newValue == correctPin) {
                            onUnlockSuccess()
                        } else {
                            isError = true
                            coroutineScope.launch {
                                delay(800)
                                enteredPin = ""
                            }
                        }
                    }
                }
            },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            isError = isError,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 24.sp, letterSpacing = 8.sp, textAlign = TextAlign.Center),
            modifier = Modifier.width(200.dp),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ProfPrimary,
                unfocusedBorderColor = ProfTextDark.copy(alpha = 0.3f),
                errorBorderColor = MaterialTheme.colorScheme.error
            )
        )
        
        if (isError) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Incorrect PIN",
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp
            )
        } else {
            Spacer(modifier = Modifier.height(26.dp))
        }

        if (isBiometricEnabled) {
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = { showBiometricPrompt() },
                colors = ButtonDefaults.buttonColors(containerColor = ProfPrimary.copy(alpha = 0.1f), contentColor = ProfPrimary),
                shape = CircleShape,
                modifier = Modifier.padding(bottom = 16.dp)
            ) {
                Icon(Icons.Default.Fingerprint, contentDescription = "Use Fingerprint")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Use Fingerprint")
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        TextButton(onClick = { showResetConfirm = true }) {
            Text("Forgot PIN? Secure Reset", color = MaterialTheme.colorScheme.error)
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Application PIN", fontWeight = FontWeight.Bold) },
            text = { Text("To securely reset your PIN, you must sign out and verify your identity by signing back in with Google. Your local cache will be cleared, but your cloud backups will remain safe.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        onSignOut()
                    }
                ) {
                    Text("Sign Out & Reset", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}
