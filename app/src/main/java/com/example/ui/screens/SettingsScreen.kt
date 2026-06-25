package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.UserProfile
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    profile: UserProfile?,
    onBack: () -> Unit,
    onSignOut: () -> Unit,
    onUpdateProfile: (UserProfile) -> Unit,
    onSync: () -> Unit,
    onClearCache: () -> Unit,
    onDeleteAllData: () -> Unit,
    onOpenAiClick: () -> Unit
) {
    val context = LocalContext.current

    var pinLockEnabled by remember { mutableStateOf(profile?.pinLock != null) }
    var showPinDialog by remember { mutableStateOf(false) }
    var pinValue by remember { mutableStateOf("") }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    // --- Notification settings local states synced with NotificationHelper ---
    var overallNotificationsEnabled by remember {
        mutableStateOf(com.example.notification.NotificationHelper.isNotificationsEnabled(context))
    }
    var loanNotificationsEnabled by remember {
        mutableStateOf(com.example.notification.NotificationHelper.isLoanNotificationsEnabled(context))
    }
    var goalNotificationsEnabled by remember {
        mutableStateOf(com.example.notification.NotificationHelper.isGoalNotificationsEnabled(context))
    }
    var overdueNotificationsEnabled by remember {
        mutableStateOf(com.example.notification.NotificationHelper.isOverdueNotificationsEnabled(context))
    }
    
    val timePair = remember { com.example.notification.NotificationHelper.getReminderTime(context) }
    var reminderHour by remember { mutableStateOf(timePair.first) }
    var reminderMinute by remember { mutableStateOf(timePair.second) }

    var isPermissionGranted by remember {
        mutableStateOf(
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    "android.permission.POST_NOTIFICATIONS"
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    var showTimeDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        isPermissionGranted = isGranted
        overallNotificationsEnabled = isGranted
        com.example.notification.NotificationHelper.setNotificationsEnabled(context, isGranted)
        Toast.makeText(
            context,
            if (isGranted) "Notification permission granted!" else "Notification permission denied.",
            Toast.LENGTH_SHORT
        ).show()
    }

    fun openAppSettings(ctx: android.content.Context) {
        val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = android.net.Uri.fromParts("package", ctx.packageName, null)
        }
        ctx.startActivity(intent)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = "Security & Profile", fontWeight = FontWeight.Black, fontSize = 20.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Go Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // 1. Google Profile Synopsis Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(2.dp, shape = RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Profile Circle Letter representation
                    val nameLetter = profile?.name?.take(1)?.uppercase() ?: "U"
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(ProfPrimary, ProfSecondary)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = nameLetter,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            fontSize = 24.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column {
                        Text(
                            text = profile?.name ?: "Verified Ledger Profile",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = profile?.email ?: "connecting...",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    }
                }
            }

            Text(
                text = "AI features",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = ProfPrimary,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(top = 8.dp)
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(2.dp, shape = RoundedCornerShape(16.dp))
            ) {
                SettingsItemAction(
                    title = "LoanBook AI",
                    desc = "Chat with your own loans and scan receipts with OCR.",
                    icon = Icons.Default.SmartToy,
                    actionLabel = "Open",
                    themeColor = ProfPrimary,
                    onClick = onOpenAiClick
                )
            }

            // 2. Settings List Sections
            Text(
                text = "App security",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = ProfPrimary,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(top = 8.dp)
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(2.dp, shape = RoundedCornerShape(16.dp))
            ) {
                Column {
                    SettingsItemToggle(
                        title = "Biometrics / Fingerprint Unlock",
                        desc = "Grant secure fingerprint authentication.",
                        checked = profile?.biometricEnabled == true,
                        icon = Icons.Default.Fingerprint,
                        onCheckedChange = { checked ->
                            profile?.let {
                                onUpdateProfile(it.copy(biometricEnabled = checked))
                                Toast.makeText(context, if(checked) "Biometric enabled." else "Biometric disabled.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                    SettingsItemToggle(
                        title = "Authenticate on Startup (App Lock)",
                        desc = "Require custom unlock PIN on launcher entry.",
                        checked = profile?.pinLock != null,
                        icon = Icons.Default.Lock,
                        onCheckedChange = { checked ->
                            if (checked) {
                                showPinDialog = true
                            } else {
                                profile?.let {
                                    onUpdateProfile(it.copy(pinLock = null))
                                    Toast.makeText(context, "Lock screen PIN disabled.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                }
            }

            // Appearance Actions
            Text(
                text = "Appearance",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = ProfPrimary,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(top = 8.dp)
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(2.dp, shape = RoundedCornerShape(16.dp))
            ) {
                Column {
                    val currentThemeMode by com.example.ui.theme.ThemeHelper.themeMode.collectAsState()
                    val themeDesc = when (currentThemeMode) {
                        1 -> "Light Mode"
                        2 -> "Dark Mode"
                        else -> "System Default"
                    }
                    SettingsItemAction(
                        title = "App Theme",
                        desc = "Current: $themeDesc",
                        icon = Icons.Default.Palette,
                        actionLabel = "Change",
                        themeColor = ProfPrimary,
                        onClick = { showThemeDialog = true }
                    )
                }
            }

            // Database Actions
            Text(
                text = "Database maintenance & cache",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = ProfPrimary,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(top = 8.dp)
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(2.dp, shape = RoundedCornerShape(16.dp))
            ) {
                Column {
                    SettingsItemAction(
                        title = "Re-Sync Cloud Backups",
                        desc = "Initiate instant cloud manual synchronizations.",
                        icon = Icons.Default.CloudSync,
                        actionLabel = "Sync",
                        themeColor = ProfPrimary,
                        onClick = {
                            onSync()
                            Toast.makeText(context, "Synchronization initiated.", Toast.LENGTH_SHORT).show()
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                    SettingsItemAction(
                        title = "Clear offline cache",
                        desc = "Wipe cached charts and temporary storage.",
                        icon = Icons.Default.CleaningServices,
                        actionLabel = "Clear",
                        themeColor = Gold40,
                        onClick = {
                            onClearCache()
                            Toast.makeText(context, "Application cache cleaned successfully.", Toast.LENGTH_SHORT).show()
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                    SettingsItemAction(
                        title = "Erase All Data",
                        desc = "Permanently delete all data from local storage and cloud.",
                        icon = Icons.Default.DeleteForever,
                        actionLabel = "Delete",
                        themeColor = RedAccent,
                        onClick = {
                            showDeleteConfirm = true
                        }
                    )
                }
            }

            // 3. Notification Preferences Section
            Text(
                text = "Notification preferences",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = ProfPrimary,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(top = 8.dp)
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(2.dp, shape = RoundedCornerShape(16.dp))
            ) {
                Column {
                    // System Status Display Toggle
                    SettingsItemToggle(
                        title = "Push Notifications Status",
                        desc = if (isPermissionGranted) "Notifications are fully enabled." else "Status: Denied. Tap to grant or configure settings.",
                        checked = isPermissionGranted && overallNotificationsEnabled,
                        icon = Icons.Default.Notifications,
                        onCheckedChange = { checked ->
                            if (!isPermissionGranted) {
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                    permissionLauncher.launch("android.permission.POST_NOTIFICATIONS")
                                } else {
                                    Toast.makeText(context, "Permissions automatically active", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                overallNotificationsEnabled = checked
                                com.example.notification.NotificationHelper.setNotificationsEnabled(context, checked)
                            }
                        }
                    )

                    if (!isPermissionGranted) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                        SettingsItemAction(
                            title = "Force Grant Permissions",
                            desc = "Open app system configuration to force allow notifications.",
                            icon = Icons.Default.Settings,
                            actionLabel = "Open Settings",
                            themeColor = RedAccent,
                            onClick = {
                                openAppSettings(context)
                            }
                        )
                    }

                    if (isPermissionGranted && overallNotificationsEnabled) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                        SettingsItemToggle(
                            title = "Loan Reminders",
                            desc = "Alert on monthly due dates and upcoming statuses.",
                            checked = loanNotificationsEnabled,
                            icon = Icons.Default.Assessment,
                            onCheckedChange = { checked ->
                                loanNotificationsEnabled = checked
                                com.example.notification.NotificationHelper.setLoanNotificationsEnabled(context, checked)
                            }
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                        SettingsItemToggle(
                            title = "Overdue Daily Alerts",
                            desc = "Repeated everyday reminders for outstanding debts.",
                            checked = overdueNotificationsEnabled,
                            icon = Icons.Default.Warning,
                            onCheckedChange = { checked ->
                                overdueNotificationsEnabled = checked
                                com.example.notification.NotificationHelper.setOverdueNotificationsEnabled(context, checked)
                            }
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                        SettingsItemToggle(
                            title = "Goal Encouragements",
                            desc = "Daily motivation logs to update active planning goals.",
                            checked = goalNotificationsEnabled,
                            icon = Icons.Default.TrendingUp,
                            onCheckedChange = { checked ->
                                goalNotificationsEnabled = checked
                                com.example.notification.NotificationHelper.setGoalNotificationsEnabled(context, checked)
                            }
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                        
                        SettingsItemAction(
                            title = "Reminder Schedules Preferred Time",
                            desc = "Current: ${"%02d:%02d".format(reminderHour, reminderMinute)}",
                            icon = Icons.Default.Schedule,
                            actionLabel = "Modify Time",
                            themeColor = ProfSecondary,
                            onClick = {
                                showTimeDialog = true
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 3. Log out and Disconnect
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = RedAccent.copy(alpha = 0.1f), contentColor = RedAccent),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, RedAccent.copy(alpha = 0.2f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("sign_out_button")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.ExitToApp, contentDescription = "Log out")
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Disconnect Google Identity & Sign Out", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }

            Spacer(modifier = Modifier.height(48.dp))
        }
    }

    // Preferred reminder time dialog
    if (showTimeDialog) {
        var customHour by remember { mutableStateOf(reminderHour.toString()) }
        var customMinute by remember { mutableStateOf(reminderMinute.toString()) }
        var isCustomSelected by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showTimeDialog = false },
            title = { Text("Select Reminder Schedule Time", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Choose one of the preferred slots or configure a specific custom time.")
                    
                    Button(
                        onClick = {
                            reminderHour = 8
                            reminderMinute = 0
                            com.example.notification.NotificationHelper.setReminderTime(context, 8, 0)
                            showTimeDialog = false
                            Toast.makeText(context, "Schedules adjusted to 08:00 AM.", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (reminderHour == 8 && reminderMinute == 0 && !isCustomSelected) ProfPrimary else MaterialTheme.colorScheme.surface,
                            contentColor = if (reminderHour == 8 && reminderMinute == 0 && !isCustomSelected) Color.White else MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("08:00 AM (Early Slot)", fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            reminderHour = 9
                            reminderMinute = 0
                            com.example.notification.NotificationHelper.setReminderTime(context, 9, 0)
                            showTimeDialog = false
                            Toast.makeText(context, "Schedules adjusted to 09:00 AM (Default).", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (reminderHour == 9 && reminderMinute == 0 && !isCustomSelected) ProfPrimary else MaterialTheme.colorScheme.surface,
                            contentColor = if (reminderHour == 9 && reminderMinute == 0 && !isCustomSelected) Color.White else MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("09:00 AM (Standard Slot)", fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            reminderHour = 10
                            reminderMinute = 0
                            com.example.notification.NotificationHelper.setReminderTime(context, 10, 0)
                            showTimeDialog = false
                            Toast.makeText(context, "Schedules adjusted to 10:00 AM.", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (reminderHour == 10 && reminderMinute == 0 && !isCustomSelected) ProfPrimary else MaterialTheme.colorScheme.surface,
                            contentColor = if (reminderHour == 10 && reminderMinute == 0 && !isCustomSelected) Color.White else MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("10:00 AM (Late Slot)", fontWeight = FontWeight.SemiBold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Custom Time Configuration:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Switch(
                            checked = isCustomSelected,
                            onCheckedChange = { isCustomSelected = it }
                        )
                    }

                    if (isCustomSelected) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = customHour,
                                onValueChange = { if (it.isEmpty() || (it.toIntOrNull() ?: -1) in 0..23) customHour = it },
                                label = { Text("Hour (0-23)") },
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                            OutlinedTextField(
                                value = customMinute,
                                onValueChange = { if (it.isEmpty() || (it.toIntOrNull() ?: -1) in 0..59) customMinute = it },
                                label = { Text("Min (0-59)") },
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (isCustomSelected) {
                    TextButton(
                        onClick = {
                            val h = customHour.toIntOrNull() ?: 9
                            val m = customMinute.toIntOrNull() ?: 0
                            reminderHour = h
                            reminderMinute = m
                            com.example.notification.NotificationHelper.setReminderTime(context, h, m)
                            showTimeDialog = false
                            Toast.makeText(context, "Schedules custom modified to %02d:%02d.".format(h, m), Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text("Save Custom Time", fontWeight = FontWeight.Bold, color = ProfPrimary)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimeDialog = false }) {
                    Text("Close")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp)
        )
    }

    // Custom PIN entry modal popup dialog
    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Setup Secure Entry PIN", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Enter a 4-digit security PIN pattern to unlock your LoanBook ledger.")
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = pinValue,
                        onValueChange = { if (it.length <= 4) pinValue = it },
                        placeholder = { Text("Enter 4-digit code") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (pinValue.length == 4) {
                            profile?.let {
                                onUpdateProfile(it.copy(pinLock = pinValue))
                            }
                            showPinDialog = false
                            Toast.makeText(context, "Security PIN established.", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "PIN must be exactly 4-digits.", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Confirm Lock PIN", fontWeight = FontWeight.Bold, color = ProfPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showPinDialog = false
                    pinValue = ""
                }) {
                    Text("Cancel")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp)
        )
    }

    // Theme selection dialog
    if (showThemeDialog) {
        val currentThemeMode by com.example.ui.theme.ThemeHelper.themeMode.collectAsState()
        
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Select App Theme", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            com.example.ui.theme.ThemeHelper.setThemeMode(0)
                            showThemeDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (currentThemeMode == 0) ProfPrimary else MaterialTheme.colorScheme.surface,
                            contentColor = if (currentThemeMode == 0) Color.White else MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("System Default", fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            com.example.ui.theme.ThemeHelper.setThemeMode(1)
                            showThemeDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (currentThemeMode == 1) ProfPrimary else MaterialTheme.colorScheme.surface,
                            contentColor = if (currentThemeMode == 1) Color.White else MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Light Mode", fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            com.example.ui.theme.ThemeHelper.setThemeMode(2)
                            showThemeDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (currentThemeMode == 2) ProfPrimary else MaterialTheme.colorScheme.surface,
                            contentColor = if (currentThemeMode == 2) Color.White else MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Dark Mode", fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("Close")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp)
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Erase All Data?", fontWeight = FontWeight.Bold, color = RedAccent) },
            text = { Text("Are you absolutely sure you want to permanently delete all your data? This action will remove all your loans, goals, and payments from this device and the cloud. This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAllData()
                        Toast.makeText(context, "All data successfully erased.", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedAccent)
                ) {
                    Text("Permanently Delete", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp)
        )
    }
}

@Composable
fun SettingsItemToggle(
    title: String,
    desc: String,
    checked: Boolean,
    icon: ImageVector,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = title, modifier = Modifier.size(24.dp), tint = ProfPrimary)
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                Text(desc, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
            }
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = ProfPrimary
            )
        )
    }
}

@Composable
fun SettingsItemAction(
    title: String,
    desc: String,
    icon: ImageVector,
    actionLabel: String,
    themeColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = title, modifier = Modifier.size(24.dp), tint = themeColor)
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                Text(desc, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
            }
        }

        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = themeColor.copy(alpha = 0.1f), contentColor = themeColor),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.height(32.dp)
        ) {
            Text(actionLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}
