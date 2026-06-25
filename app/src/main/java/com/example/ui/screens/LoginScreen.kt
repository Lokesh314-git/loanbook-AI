package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.ui.theme.*
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.CloudOff

@Composable
fun LoginScreen(
    onGoogleSignInSelected: (email: String, name: String, photoUrl: String?) -> Unit,
    onOfflineSignInSelected: () -> Unit
) {
    val context = LocalContext.current
    val isLight = !androidx.compose.foundation.isSystemInDarkTheme()

    val sharedPreferences = remember { context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
    var customWebClientId by remember { mutableStateOf(sharedPreferences.getString("custom_web_client_id", "") ?: "") }
    var showConfigDialog by remember { mutableStateOf(false) }

    val gso = remember(customWebClientId) {
        val webClientId = if (customWebClientId.isNotBlank()) {
            customWebClientId
        } else if (
            com.example.BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank() && 
            !com.example.BuildConfig.GOOGLE_WEB_CLIENT_ID.contains("placeholder")
        ) {
            com.example.BuildConfig.GOOGLE_WEB_CLIENT_ID
        } else {
            try {
                val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
                if (resId != 0) context.getString(resId) else "420079135092-k2qngvnfs780gsfkir3slm1u5vofm2q1.apps.googleusercontent.com"
            } catch (e: Exception) {
                "420079135092-k2qngvnfs780gsfkir3slm1u5vofm2q1.apps.googleusercontent.com"
            }
        }
        GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId)
            .requestEmail()
            .requestProfile()
            .build()
    }
    val googleSignInClient = remember(gso) {
        GoogleSignIn.getClient(context, gso)
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            if (account != null) {
                val email = account.email ?: ""
                val name = account.displayName ?: ""
                val photoUrl = account.photoUrl?.toString()
                
                // Real Google Sign-In is successful! Authenticate with Firebase if possible
                val auth = FirebaseAuth.getInstance()
                val idToken = account.idToken
                if (!idToken.isNullOrEmpty()) {
                    val credential = GoogleAuthProvider.getCredential(idToken, null)
                    auth.signInWithCredential(credential)
                        .addOnCompleteListener { authTask ->
                            val currentUser = auth.currentUser
                            Log.d("GoogleSignIn", "Firebase currentUser uid=${currentUser?.uid}")
                            if (authTask.isSuccessful && !currentUser?.uid.isNullOrBlank()) {
                                onGoogleSignInSelected(email, name, photoUrl)
                            } else {
                                Log.e(
                                    "GoogleSignIn",
                                    "Firebase sign-in failed or currentUser was null after Google sign-in",
                                    authTask.exception
                                )
                                Toast.makeText(
                                    context,
                                    "Firebase sign-in failed. Check Firebase Auth, SHA fingerprints, and the Google web client ID.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                } else {
                    Log.e("GoogleSignIn", "Google account returned no ID token; FirebaseAuth sign-in cannot continue")
                    Toast.makeText(
                        context,
                        "Google sign-in returned no ID token. Firebase authentication cannot continue.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } else {
                Toast.makeText(context, "Sign Up Failed - Google service returned no account.", Toast.LENGTH_SHORT).show()
            }
        } catch (e: ApiException) {
            e.printStackTrace()
            android.util.Log.e("GoogleSignIn", "Google Sign-In ApiException status code: ${e.statusCode}. Message: ${e.message}", e)
            if (e.statusCode == 12501) {
                Toast.makeText(context, "Sign-up cancelled by user.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(
                    context,
                    "Google Sign-In failed (Code ${e.statusCode}). Firebase sync requires a successful Firebase auth session.",
                    Toast.LENGTH_LONG
                ).show()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            android.util.Log.e("GoogleSignIn", "Failed to sign up with Google: ${e.message}", e)
            Toast.makeText(context, "Google sign-in could not complete.", Toast.LENGTH_SHORT).show()
        }
    }
    val bgGradient = remember(isLight) {
        if (isLight) {
            Brush.verticalGradient(
                colors = listOf(
                    LightBg,
                    ProfNavBg
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF0B0F19),
                    Color(0xFF020408)
                )
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgGradient),
        contentAlignment = Alignment.Center
    ) {


        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp)
                .safeDrawingPadding()
        ) {
            // Top Section - Header/Greetings
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 24.dp)
            ) {
                // Small beautiful Logo Badge matching the reference image's identity
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        )
                        .padding(9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.ic_launcher_foreground),
                        contentDescription = "LoanBook Logo",
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Welcome to",
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "LoanBook Ledger",
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Black,
                    color = ProfPrimary,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Your personal dynamic ledger to manage active interest-payments, calculate premium EMIs, SIPs, and track savings goals.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Middle Section - Interactive Feature Cards Grid
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
                FeatureIndicatorRow(title = "Auto Interest Calculations", desc = "Stay ahead of accurate monthly interests.")
                Spacer(modifier = Modifier.height(12.dp))
                FeatureIndicatorRow(title = "Local Encrypted Database", desc = "Your financial safety is our absolute priority.")
                Spacer(modifier = Modifier.height(12.dp))
                FeatureIndicatorRow(title = "Cloud Synchronization Sim", desc = "Important data is cached and synced.")
            }

            // Bottom Section - Sign In Button with warning and Offline mode fallback
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Continue with Google Button
                Button(
                    onClick = {
                        try {
                            googleSignInClient.signOut().addOnCompleteListener {
                                val signInIntent = googleSignInClient.signInIntent
                                launcher.launch(signInIntent)
                            }
                        } catch (e: Exception) {
                            val signInIntent = googleSignInClient.signInIntent
                            launcher.launch(signInIntent)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ProfPrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("google_sign_in_button"),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        // Google G Circular Representation
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "G",
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF4285F4),
                                fontSize = 15.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = "Sign up with Google",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))



                Text(
                    text = "By signing in, we authenticate directly with Google Identity Services.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f),
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp
                )
            }
        }

        // Developer / Info Dialog explaining developer setup & error code 10
        if (showConfigDialog) {
            var tempClientId by remember { mutableStateOf(customWebClientId) }
            AlertDialog(
                onDismissRequest = { showConfigDialog = false },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Config Help",
                            tint = ProfPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Google Sign-In Help",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Authentication Error Code 10 (DEVELOPER_ERROR) occurs when your app signature or Web Client ID is not registered inside the Google APIs or Firebase Console.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                        )
                        Text(
                            text = "To resolve Code 10 permanently:\n" +
                                   "1. Register package: com.aistudio.loanbook.pwkrfe\n" +
                                   "2. Register SHA-1 fingerprint:\n" +
                                   "   17:A9:01:5E:73:CC:6C:3F:69:FF:05:97:AB:B5:22:7C:AF:C5:A4:35\n" +
                                   "3. Override Web Client ID below to match your own console configuration:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        
                        OutlinedTextField(
                            value = tempClientId,
                            onValueChange = { tempClientId = it },
                            label = { Text("Web Client ID (.apps.googleusercontent.com)") },
                            placeholder = { Text("Enter Web Client ID") },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            customWebClientId = tempClientId
                            sharedPreferences.edit().putString("custom_web_client_id", tempClientId).apply()
                            showConfigDialog = false
                            Toast.makeText(context, "Sign-In settings updated!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ProfPrimary)
                    ) {
                        Text("Save & Apply")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showConfigDialog = false }) {
                        Text("Close")
                    }
                },
                shape = RoundedCornerShape(16.dp)
            )
        }
    }
}

@Composable
fun FeatureIndicatorRow(title: String, desc: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.4f))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(ProfPrimary)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = desc,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
            )
        }
    }
}

