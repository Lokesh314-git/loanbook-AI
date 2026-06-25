package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.example.ai.AiRepository
import com.example.ai.AiViewModel
import com.example.ai.AiViewModelFactory
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.*
import com.example.ai.assistant.ChatHistoryManager
import com.example.ai.assistant.FinancialAssistantService
import com.example.ai.assistant.FinancialAssistantViewModel
import com.example.ai.assistant.FinancialAssistantViewModelFactory
import com.example.ai.assistant.FinancialMemoryService
import kotlinx.coroutines.flow.MutableStateFlow

import androidx.fragment.app.FragmentActivity

class MainActivity : FragmentActivity() {

    private val pendingLoanId = MutableStateFlow<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        handleIntent(intent)
        
        // Setup edge-to-edge system drawing margins
        enableEdgeToEdge()

        val app = application as LoanBookApp
        val repo = app.repository

        setContent {
            val themeMode by com.example.ui.theme.ThemeHelper.themeMode.collectAsStateWithLifecycle()
            val isDarkTheme = when (themeMode) {
                1 -> false
                2 -> true
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }

            MyApplicationTheme(darkTheme = isDarkTheme) {
                // Initialize modern State ViewModels
                val authViewModel: AuthViewModel by viewModels { AuthViewModelFactory(repo) }
                val loanViewModel: LoanViewModel by viewModels { LoanViewModelFactory(repo) }
                val goalViewModel: GoalViewModel by viewModels { GoalViewModelFactory(repo) }
                val aiViewModel: AiViewModel by viewModels { AiViewModelFactory(repo, AiRepository(app.database.aiCacheDao())) }
                val assistantViewModel: FinancialAssistantViewModel by viewModels {
                    FinancialAssistantViewModelFactory(
                        ChatHistoryManager(FinancialMemoryService(app)),
                        FinancialAssistantService()
                    )
                }
                val calcViewModel: CalculatorViewModel by viewModels()

                val navController = rememberNavController()
                
                // Keep track of auth profile states
                val profile by authViewModel.currentProfile.collectAsStateWithLifecycle()

                // Intercept notification tap navigation
                val pendingId by pendingLoanId.collectAsState()
                LaunchedEffect(pendingId, navController) {
                    pendingId?.let { lid ->
                        loanViewModel.selectLoan(lid)
                        navController.navigate("loan_detail")
                        pendingLoanId.value = null
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = "splash",
                    modifier = Modifier.fillMaxSize()
                ) {
                    // 1. Animated Splash Entry
                    composable("splash") {
                        val isComplete = remember(profile) {
                            if (profile == null) null else profile?.isProfileCompleted
                        }
                        SplashScreen(
                            isCompleted = isComplete,
                            hasPinLock = profile?.pinLock != null || profile?.biometricEnabled == true,
                            onNavigateToLogin = {
                                navController.navigate("login") {
                                    popUpTo("splash") { inclusive = true }
                                }
                            },
                            onNavigateToAppLock = {
                                navController.navigate("app_lock") {
                                    popUpTo("splash") { inclusive = true }
                                }
                            },
                            onNavigateToDashboard = {
                                navController.navigate("dashboard") {
                                    popUpTo("splash") { inclusive = true }
                                }
                            },
                            onNavigateToCompleteProfile = {
                                navController.navigate("complete_profile") {
                                    popUpTo("splash") { inclusive = true }
                                }
                            }
                        )
                    }

                    // 1.5 App Lock Screen
                    composable("app_lock") {
                        val correctPin = profile?.pinLock ?: ""
                        val isBiometric = profile?.biometricEnabled == true
                        AppLockScreen(
                            correctPin = correctPin,
                            isBiometricEnabled = isBiometric,
                            onUnlockSuccess = {
                                navController.navigate("dashboard") {
                                    popUpTo("app_lock") { inclusive = true }
                                }
                            },
                            onSignOut = {
                                authViewModel.logout {
                                    navController.navigate("login") {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            }
                        )
                    }

                    // 2. Beautiful Login Interface
                    composable("login") {
                        LoginScreen(
                            onGoogleSignInSelected = { email, name, photoUrl ->
                                authViewModel.startGoogleSignIn(email, name, photoUrl) { completed ->
                                    if (completed) {
                                        navController.navigate("dashboard") {
                                            popUpTo("login") { inclusive = true }
                                        }
                                    } else {
                                        navController.navigate("complete_profile") {
                                            popUpTo("login") { inclusive = true }
                                        }
                                    }
                                }
                            },
                            onOfflineSignInSelected = {
                                authViewModel.startGuestSignIn {
                                    navController.navigate("dashboard") {
                                        popUpTo("login") { inclusive = true }
                                    }
                                }
                            }
                        )
                    }

                    // 3. User Personalization setup
                    composable("complete_profile") {
                        val currentEmail = profile?.email ?: "user@google.com"
                        val currentName = profile?.name ?: "Verified User"
                        CompleteProfileScreen(
                            googleEmail = currentEmail,
                            googleName = currentName,
                            googlePhotoUrl = profile?.photoUrl,
                            onSaveProfile = { newName ->
                                authViewModel.completeProfile(newName, currentEmail, profile?.photoUrl) {
                                    navController.navigate("dashboard") {
                                        popUpTo("complete_profile") { inclusive = true }
                                    }
                                }
                            }
                        )
                    }

                    // 4. Financial Dashboard Hub
                    composable("dashboard") {
                        val summary by loanViewModel.dashboardCalculations.collectAsStateWithLifecycle()
                        val listLoans by loanViewModel.loansList.collectAsStateWithLifecycle()
                        val syncState by loanViewModel.syncState.collectAsStateWithLifecycle()
                        val searchQ by loanViewModel.searchQuery.collectAsStateWithLifecycle()
                        val selectedSt by loanViewModel.selectedStatus.collectAsStateWithLifecycle()

                        val context = LocalContext.current
                        val permissionLauncher = rememberLauncherForActivityResult(
                            contract = ActivityResultContracts.RequestPermission()
                        ) { isGranted ->
                            com.example.notification.NotificationHelper.setNotificationsEnabled(context, isGranted)
                        }

                        LaunchedEffect(Unit) {
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                val hasPermission = androidx.core.content.ContextCompat.checkSelfPermission(
                                    context,
                                    "android.permission.POST_NOTIFICATIONS"
                                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                
                                if (!hasPermission) {
                                    permissionLauncher.launch("android.permission.POST_NOTIFICATIONS")
                                }
                            }
                        }

                        DashboardScreen(
                            userEmail = profile?.email ?: "",
                            userName = profile?.name ?: "Verified Ledger Profile",
                            summary = summary,
                            syncState = syncState,
                            loanList = listLoans,
                            selectedStatus = selectedSt,
                            searchQuery = searchQ,
                            onSearchChange = { loanViewModel.setSearchQuery(it) },
                            onStatusChange = { loanViewModel.setStatusFilter(it) },
                            onSelectLoan = { id ->
                                loanViewModel.selectLoan(id)
                                navController.navigate("loan_detail")
                            },
                            onAddLoanClick = {
                                loanViewModel.selectLoan(null)
                                navController.navigate("add_edit_loan")
                            },
                            onCalculatorsClick = { navController.navigate("calculators") },
                            onGoalsClick = { navController.navigate("goals") },
                            onAiClick = { navController.navigate("loanbook_ai") },
                            onSettingsClick = { navController.navigate("settings") },
                            onManualSyncClick = { loanViewModel.triggerCloudSync() }
                        )
                    }

                    // 4.5 LoanBook AI Assistant
                    composable(
                        route = "loanbook_ai",
                        enterTransition = {
                            slideInHorizontally(
                                animationSpec = tween(durationMillis = 320),
                                initialOffsetX = { fullWidth -> fullWidth }
                            ) + fadeIn(animationSpec = tween(durationMillis = 220))
                        },
                        exitTransition = {
                            slideOutHorizontally(
                                animationSpec = tween(durationMillis = 300),
                                targetOffsetX = { fullWidth -> -fullWidth }
                            ) + fadeOut(animationSpec = tween(durationMillis = 180))
                        },
                        popEnterTransition = {
                            slideInHorizontally(
                                animationSpec = tween(durationMillis = 320),
                                initialOffsetX = { fullWidth -> -fullWidth }
                            ) + fadeIn(animationSpec = tween(durationMillis = 220))
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                animationSpec = tween(durationMillis = 300),
                                targetOffsetX = { fullWidth -> fullWidth }
                            ) + fadeOut(animationSpec = tween(durationMillis = 180))
                        }
                    ) {
                        LoanBookAIPage(
                            viewModel = aiViewModel,
                            assistantViewModel = assistantViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    // 5. Loan Creation and Modifying Form
                    composable("add_edit_loan") {
                        val selectedId by loanViewModel.selectedLoanId.collectAsStateWithLifecycle()
                        val selectedL by loanViewModel.selectedLoan.collectAsStateWithLifecycle()

                        AddEditLoanScreen(
                            loanId = selectedId,
                            existingLoan = selectedL,
                            onBack = { navController.popBackStack() },
                            onSaveComplete = { name, type, lender, amount, rate, lDate, dDate, notes, loanSourceType, interestFrequency, interestType, compoundFrequency ->
                                if (selectedId == null) {
                                    loanViewModel.addLoan(name, type, lender, amount, rate, lDate, dDate, notes, loanSourceType, interestFrequency, interestType, compoundFrequency) {
                                        navController.popBackStack()
                                    }
                                } else {
                                    loanViewModel.updateLoan(selectedId!!, name, type, lender, amount, rate, lDate, dDate, notes, loanSourceType, interestFrequency, interestType, compoundFrequency, selectedL?.status ?: "ACTIVE") {
                                        navController.popBackStack()
                                    }
                                }
                            }
                        )
                    }

                    // 6. Dynamic Loan Detail Log Timeline
                    composable("loan_detail") {
                        val selectedL by loanViewModel.selectedLoan.collectAsStateWithLifecycle()
                        val payments by loanViewModel.paymentsForSelectedLoan.collectAsStateWithLifecycle()
                        val documents by loanViewModel.documentsForSelectedLoan.collectAsStateWithLifecycle()

                        LoanDetailScreen(
                            loan = selectedL,
                            payments = payments,
                            documents = documents,
                            onBack = { navController.popBackStack() },
                            onEditLoan = { id ->
                                loanViewModel.selectLoan(id)
                                navController.navigate("add_edit_loan")
                            },
                            onDeleteLoan = { loanItem ->
                                loanViewModel.deleteLoan(loanItem) {
                                    navController.popBackStack("dashboard", false)
                                }
                            },
                            onArchiveLoan = { id -> loanViewModel.archiveLoan(id) },
                            onRestoreLoan = { id -> loanViewModel.restoreLoan(id) },
                            onAddPayment = { amt, type, notes, date ->
                                selectedL?.id?.let { lid ->
                                    loanViewModel.addPayment(lid, amt, type, notes, date)
                                }
                            },
                            onDeletePayment = { payment -> loanViewModel.deletePayment(payment) },
                            onAddDocument = { name, path, type ->
                                selectedL?.id?.let { lid ->
                                    loanViewModel.addDocument(lid, path, name, type)
                                }
                            },
                            onDeleteDocument = { doc -> loanViewModel.deleteDocument(doc) }
                        )
                    }

                    // 7. Dynamic Wealth Calculators Tab Row
                    composable("calculators") {
                        val selectedTab by calcViewModel.selectedTab.collectAsStateWithLifecycle()
                        
                        val emiP by calcViewModel.emiPrincipal.collectAsStateWithLifecycle()
                        val emiR by calcViewModel.emiRate.collectAsStateWithLifecycle()
                        val emiT by calcViewModel.emiTenure.collectAsStateWithLifecycle()

                        val sipM by calcViewModel.sipMonthly.collectAsStateWithLifecycle()
                        val sipR by calcViewModel.sipRate.collectAsStateWithLifecycle()
                        val sipD by calcViewModel.sipDuration.collectAsStateWithLifecycle()

                        val swpI by calcViewModel.swpInitial.collectAsStateWithLifecycle()
                        val swpW by calcViewModel.swpWithdrawal.collectAsStateWithLifecycle()
                        val swpR by calcViewModel.swpRate.collectAsStateWithLifecycle()
                        val swpD by calcViewModel.swpDuration.collectAsStateWithLifecycle()

                        val lumpA by calcViewModel.lumpsumAmount.collectAsStateWithLifecycle()
                        val lumpR by calcViewModel.lumpsumRate.collectAsStateWithLifecycle()
                        val lumpD by calcViewModel.lumpsumDuration.collectAsStateWithLifecycle()

                        CalculatorsScreen(
                            selectedTab = selectedTab,
                            onTabSelect = { calcViewModel.selectTab(it) },
                            onBack = { navController.popBackStack() },
                            // EMI
                            emiPrincipal = emiP,
                            onEmiPrincipalChange = { calcViewModel.emiPrincipal.value = it },
                            emiRate = emiR,
                            onEmiRateChange = { calcViewModel.emiRate.value = it },
                            emiTenure = emiT,
                            onEmiTenureChange = { calcViewModel.emiTenure.value = it },
                            // SIP
                            sipMonthly = sipM,
                            onSipMonthlyChange = { calcViewModel.sipMonthly.value = it },
                            sipRate = sipR,
                            onSipRateChange = { calcViewModel.sipRate.value = it },
                            sipDuration = sipD,
                            onSipDurationChange = { calcViewModel.sipDuration.value = it },
                            // SWP
                            swpInitial = swpI,
                            onSwpInitialChange = { calcViewModel.swpInitial.value = it },
                            swpWithdrawal = swpW,
                            onSwpWithdrawalChange = { calcViewModel.swpWithdrawal.value = it },
                            swpRate = swpR,
                            onSwpRateChange = { calcViewModel.swpRate.value = it },
                            swpDuration = swpD,
                            onSwpDurationChange = { calcViewModel.swpDuration.value = it },
                            // Lumpsum
                            lumpsumAmount = lumpA,
                            onLumpsumAmountChange = { calcViewModel.lumpsumAmount.value = it },
                            lumpsumRate = lumpR,
                            onLumpsumRateChange = { calcViewModel.lumpsumRate.value = it },
                            lumpsumDuration = lumpD,
                            onLumpsumDurationChange = { calcViewModel.lumpsumDuration.value = it }
                        )
                    }

                    // 8. Savings Goals registries
                    composable("goals") {
                        val goalsDirect by goalViewModel.goalsList.collectAsStateWithLifecycle()

                        GoalPlannerScreen(
                            goals = emptyList(), // Wrapped list placeholder for safety
                            goalsDirect = goalsDirect,
                            onBack = { navController.popBackStack() },
                            onAddGoal = { name, cat, target, date, current ->
                                goalViewModel.addGoal(name, cat, target, date, current)
                            },
                            onUpdateSavings = { goal, newSaved ->
                                goalViewModel.updateGoalSavings(goal, newSaved)
                            },
                            onDeleteGoal = { goal -> goalViewModel.deleteGoal(goal) },
                            calculateSavingsNeeded = { goal -> goalViewModel.calculateMonthlySavingsNeeded(goal) },
                            calculateForecast = { goal -> goalViewModel.calculateForecastText(goal) }
                        )
                    }

                    // 9. Profile and Settings maintenance Panel
                    composable("settings") {
                        SettingsScreen(
                            profile = profile,
                            onBack = { navController.popBackStack() },
                            onSignOut = {
                                authViewModel.logout {
                                    navController.navigate("login") {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            },
                            onUpdateProfile = { updated ->
                                authViewModel.updateProfile(updated)
                            },
                            onSync = {
                                loanViewModel.triggerCloudSync()
                            },
                            onClearCache = {
                                this@MainActivity.cacheDir.deleteRecursively()
                            },
                            onDeleteAllData = {
                                authViewModel.deleteAllUserData {
                                    navController.navigate("login") {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            },
                            onOpenAiClick = { navController.navigate("loanbook_ai") }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val loanId = intent?.getLongExtra("loan_id", -1L) ?: -1L
        if (loanId != -1L) {
            pendingLoanId.value = loanId
        }
    }
}
