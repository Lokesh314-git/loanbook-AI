package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

@Composable
fun CompleteProfileScreen(
    googleEmail: String,
    googleName: String,
    googlePhotoUrl: String?,
    onSaveProfile: (name: String) -> Unit
) {
    var name by remember { mutableStateOf(googleName) }
    var nameError by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        LightBg,
                        ProfNavBg
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 16.dp)
                .safeDrawingPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            // Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 32.dp)
            ) {
                Text(
                    text = "Personalize",
                    fontSize = 16.sp,
                    color = ProfPrimary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Complete Profile",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    color = ProfTextDark
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Please complete your official setup. Full name is required to initialize your ledger notes.",
                    fontSize = 13.sp,
                    color = ProfTextDark.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
            }

            // Input Fields Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = CardSurfaceLight.copy(alpha = 0.95f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    // Email Field (Read-only as per instruction)
                    Text(
                        text = "Google Email Address",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ProfTextDark.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = googleEmail,
                        onValueChange = {},
                        readOnly = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = ProfTextDark.copy(alpha = 0.8f),
                            unfocusedTextColor = ProfTextDark.copy(alpha = 0.8f),
                            disabledTextColor = ProfTextDark.copy(alpha = 0.8f),
                            unfocusedContainerColor = LightBg,
                            focusedContainerColor = LightBg,
                            unfocusedBorderColor = ProfCardBorder.copy(alpha = 0.5f)
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    // Full Name (Editable & Required)
                    Text(
                        text = "Your Full Name *",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ProfPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            if (it.isNotBlank()) nameError = false
                        },
                        isError = nameError,
                        placeholder = { Text("Enter your full name") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = ProfTextDark,
                            unfocusedTextColor = ProfTextDark,
                            unfocusedBorderColor = ProfCardBorder.copy(alpha = 0.5f),
                            focusedContainerColor = LightBg,
                            unfocusedContainerColor = LightBg
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("full_name_input")
                    )
                    if (nameError) {
                        Text(
                            text = "Name cannot be empty or blank.",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Bottom CTA
            Button(
                onClick = {
                    if (name.trim().isBlank()) {
                        nameError = true
                    } else {
                        onSaveProfile(name.trim())
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("finish_profile_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ProfPrimary
                )
            ) {
                Text(
                    text = "Initialize My Ledger",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
