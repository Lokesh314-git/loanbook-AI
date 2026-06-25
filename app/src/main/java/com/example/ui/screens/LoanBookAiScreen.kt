@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.FlowRow
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiViewModel
import com.example.ai.ChatRole
import com.example.ai.ReceiptDraft
import com.example.ai.ReceiptOcrAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LoanBookAiDestination {
    HOME,
    CHAT_WITH_DATA,
    RECEIPT_LOAN,
    FINANCIAL_ASSISTANT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanBookAIPage(
    viewModel: AiViewModel,
    assistantViewModel: com.example.ai.assistant.FinancialAssistantViewModel,
    onBack: () -> Unit
) {
    val summaryState by viewModel.summaryState.collectAsStateWithLifecycle()
    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val receiptState by viewModel.receiptState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val receiptAnalyzer = remember { ReceiptOcrAnalyzer() }
    val currencyFormat = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = 0
        }
    }
    var currentPage by rememberSaveable { mutableStateOf(LoanBookAiDestination.HOME) }
    var pendingCameraCaptureFile by remember { mutableStateOf<File?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            receiptAnalyzer.close()
            pendingCameraCaptureFile?.delete()
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val captureFile = pendingCameraCaptureFile
        pendingCameraCaptureFile = null

        if (!success || captureFile == null) {
            captureFile?.delete()
            viewModel.setReceiptProcessing(false)
        } else {
            scope.launch {
                try {
                    val uri = captureFile.toReceiptCaptureUri(context)
                    val scan = withContext(Dispatchers.IO) {
                        receiptAnalyzer.analyze(context, uri)
                    }
                    viewModel.onReceiptScanResult(scan)
                } catch (e: Exception) {
                    Log.e("LoanBookAiScreen", "Camera OCR failed", e)
                    viewModel.setReceiptError("OCR failed for the camera image. Please try again.")
                } finally {
                    captureFile.delete()
                }
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) {
            viewModel.setReceiptProcessing(false)
        } else {
            scope.launch {
                try {
                    val scan = withContext(Dispatchers.IO) {
                        receiptAnalyzer.analyze(context, uri)
                    }
                    viewModel.onReceiptScanResult(scan)
                } catch (e: Exception) {
                    Log.e("LoanBookAiScreen", "Gallery OCR failed", e)
                    viewModel.setReceiptError("OCR failed for the selected image. Please try another file.")
                }
            }
        }
    }

    BackHandler {
        if (currentPage == LoanBookAiDestination.HOME) {
            onBack()
        } else {
            currentPage = LoanBookAiDestination.HOME
        }
    }

    AnimatedContent(
        targetState = currentPage,
        label = "loanbook_ai_pages",
        transitionSpec = {
            val forward = targetState.ordinal > initialState.ordinal
            (slideInHorizontally(
                animationSpec = tween(durationMillis = 320),
                initialOffsetX = { fullWidth -> if (forward) fullWidth else -fullWidth }
            ) + fadeIn(animationSpec = tween(durationMillis = 220))).togetherWith(
                slideOutHorizontally(
                    animationSpec = tween(durationMillis = 320),
                    targetOffsetX = { fullWidth -> if (forward) -fullWidth else fullWidth }
                ) + fadeOut(animationSpec = tween(durationMillis = 180))
            ).using(SizeTransform(clip = false))
        }
    ) { page ->
        when (page) {
            LoanBookAiDestination.HOME -> {
                LoanBookAiHomePage(
                    onBack = onBack,
                    onRefreshSummary = viewModel::refreshSummary,
                    onChatWithDataClick = { currentPage = LoanBookAiDestination.CHAT_WITH_DATA },
                    onCreateReceiptLoanClick = { currentPage = LoanBookAiDestination.RECEIPT_LOAN },
                    onFinancialAssistantClick = { currentPage = LoanBookAiDestination.FINANCIAL_ASSISTANT }
                )
            }

            LoanBookAiDestination.CHAT_WITH_DATA -> {
                ChatWithDataPage(
                    summaryState = summaryState,
                    chatState = chatState,
                    quickPrompts = viewModel.quickPrompts.map { it.prompt to it.label },
                    currencyFormat = currencyFormat,
                    onBack = { currentPage = LoanBookAiDestination.HOME },
                    onRefreshSummary = viewModel::refreshSummary,
                    onPromptClick = viewModel::submitQuickPrompt,
                    onInputChange = viewModel::updateChatInput,
                    onSend = { viewModel.sendChatQuestion() }
                )
            }

            LoanBookAiDestination.RECEIPT_LOAN -> {
                ReceiptLoanPage(
                    receiptState = receiptState,
                    currencyFormat = currencyFormat,
                    onBack = { currentPage = LoanBookAiDestination.HOME },
                    onRefreshSummary = viewModel::refreshSummary,
                    onCameraClick = {
                        try {
                            val captureFile = createReceiptCaptureFile(context)
                            val captureUri = captureFile.toReceiptCaptureUri(context)
                            pendingCameraCaptureFile = captureFile
                            viewModel.setReceiptProcessing(true)
                            cameraLauncher.launch(captureUri)
                        } catch (e: Exception) {
                            Log.e("LoanBookAiScreen", "Failed to start camera capture", e)
                            pendingCameraCaptureFile?.delete()
                            pendingCameraCaptureFile = null
                            viewModel.setReceiptError("Could not open the camera. Please try again.")
                        }
                    },
                    onGalleryClick = {
                        viewModel.setReceiptProcessing(true)
                        galleryLauncher.launch("image/*")
                    },
                    onDraftChange = viewModel::updateReceiptDraft,
                    onSave = viewModel::saveReceiptDraftAsLoan,
                    onClear = viewModel::clearReceiptDraft
                )
            }

            LoanBookAiDestination.FINANCIAL_ASSISTANT -> {
                com.example.ui.screens.FinancialAssistantPage(
                    viewModel = assistantViewModel,
                    onBack = { currentPage = LoanBookAiDestination.HOME }
                )
            }
        }
    }
}

private fun createReceiptCaptureFile(context: Context): File {
    return File.createTempFile("receipt_capture_", ".jpg", context.cacheDir)
}

private fun File.toReceiptCaptureUri(context: Context): Uri {
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", this)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatWithDataPage(
    summaryState: com.example.ai.SummaryUiState,
    chatState: com.example.ai.ChatUiState,
    quickPrompts: List<Pair<String, String>>,
    currencyFormat: NumberFormat,
    onBack: () -> Unit,
    onRefreshSummary: () -> Unit,
    onPromptClick: (String) -> Unit,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit
) {
    LoanBookAiConversationPage(
        pageTitle = "Chat With Your Data",
        pageSubtitle = "Ask LoanBook AI about your loans, balances, dues, and repayment priorities.",
        chatTitle = "Chat with your data",
        chatDescription = "Ask which loan costs the most, how much interest you paid this year, or which loan to close first.",
        summaryState = summaryState,
        chatState = chatState,
        quickPrompts = quickPrompts,
        currencyFormat = currencyFormat,
        onBack = onBack,
        onRefreshSummary = onRefreshSummary,
        onPromptClick = onPromptClick,
        onInputChange = onInputChange,
        onSend = onSend
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptLoanPage(
    receiptState: com.example.ai.ReceiptUiState,
    currencyFormat: NumberFormat,
    onBack: () -> Unit,
    onRefreshSummary: () -> Unit,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onDraftChange: ((ReceiptDraft) -> ReceiptDraft) -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit
) {
    Scaffold(
        topBar = {
            LoanBookAiTopBar(
                title = "Create Loan with Receipt",
                subtitle = "Scan a receipt, review the extracted fields, then save the loan.",
                onBack = onBack,
                actions = {
                    IconButton(onClick = onRefreshSummary) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh summary")
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            PrivacyBanner()

            receiptState.error?.let { error ->
                ErrorBanner(message = error)
            }

            receiptState.successMessage?.let { success ->
                SuccessBanner(message = success)
            }

            OcrSection(
                receiptState = receiptState,
                onCameraClick = onCameraClick,
                onGalleryClick = onGalleryClick,
                onDraftChange = onDraftChange,
                onSave = onSave,
                onClear = onClear,
                currencyFormat = currencyFormat
            )

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LoanBookAiConversationPage(
    pageTitle: String,
    pageSubtitle: String,
    chatTitle: String,
    chatDescription: String,
    summaryState: com.example.ai.SummaryUiState,
    chatState: com.example.ai.ChatUiState,
    quickPrompts: List<Pair<String, String>>,
    currencyFormat: NumberFormat,
    onBack: () -> Unit,
    onRefreshSummary: () -> Unit,
    onPromptClick: (String) -> Unit,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    extraContent: @Composable () -> Unit = {}
) {
    Scaffold(
        topBar = {
            LoanBookAiTopBar(
                title = pageTitle,
                subtitle = pageSubtitle,
                onBack = onBack,
                actions = {
                    IconButton(onClick = onRefreshSummary) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh summary")
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            ChatInputBar(
                input = chatState.input,
                isSending = chatState.isSending,
                onInputChange = onInputChange,
                onSend = onSend
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            PrivacyBanner()

            summaryState.error?.let { error ->
                ErrorBanner(message = error)
            }

            summaryState.summary?.let { summary ->
                SummaryCard(summary = summary, currencyFormat = currencyFormat)
            } ?: run {
                LoadingSummaryCard(isLoading = summaryState.isLoading)
            }

            extraContent()

            QuickPromptSection(
                prompts = quickPrompts,
                onPromptClick = onPromptClick
            )

            chatState.error?.let { error ->
                ErrorBanner(message = error)
            }

            ChatSection(
                title = chatTitle,
                description = chatDescription,
                messages = chatState.messages,
                isSending = chatState.isSending
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LoanBookAiHomePage(
    onBack: () -> Unit,
    onRefreshSummary: () -> Unit,
    onChatWithDataClick: () -> Unit,
    onCreateReceiptLoanClick: () -> Unit,
    onFinancialAssistantClick: () -> Unit
) {
    Scaffold(
        topBar = {
            LoanBookAiTopBar(
                title = "LoanBook AI",
                subtitle = "Choose a dedicated AI tool for your loans and receipts.",
                onBack = onBack,
                actions = {
                    IconButton(onClick = onRefreshSummary) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh summary")
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 240.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp,
                top = 16.dp,
                end = 16.dp,
                bottom = 20.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                LoanBookAiHeroCard()
            }

            item {
                LoanBookAiFeatureCard(
                    title = "Chat With Your Data",
                    description = "Ask about loan balances, dues, repayment priorities, and interest totals.",
                    icon = Icons.Default.Chat,
                    accent = MaterialTheme.colorScheme.primary,
                    onClick = onChatWithDataClick
                )
            }

            item {
                LoanBookAiFeatureCard(
                    title = "Create Loan with Receipt",
                    description = "Scan or upload a receipt, review the extracted fields, then save the loan.",
                    icon = Icons.Default.ReceiptLong,
                    accent = MaterialTheme.colorScheme.tertiary,
                    onClick = onCreateReceiptLoanClick
                )
            }

            item {
                LoanBookAiFeatureCard(
                    title = "AI Financial Assistant",
                    description = "Get repayment guidance, savings ideas, and next-step suggestions.",
                    icon = Icons.Default.SmartToy,
                    accent = MaterialTheme.colorScheme.secondary,
                    onClick = onFinancialAssistantClick
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                PrivacyBanner()
            }
        }
    }
}

@Composable
private fun LoanBookAiHeroCard() {
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SmartToy,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "LoanBook AI",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "Pick a dedicated AI experience for your records, receipts, and repayment planning.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LoanBookAiFeatureCard(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.18f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 168.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Open",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.ArrowForward,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LoanBookAiTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {}
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = title,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
        },
        actions = {
            actions()
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
        )
    )
}

@Composable
private fun FinancialGuidanceCard(
    summary: com.example.ai.UserFinancialSummary?,
    onPromptClick: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SmartToy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "AI suggestions",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (summary == null) {
                Text(
                    text = "Load your latest summary to unlock personalized repayment guidance.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            } else {
                Text(
                    text = "Close first: ${summary.recommendedLoanToCloseFirst.ifBlank { "No clear priority yet" }}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                )
                Text(
                    text = "Highest interest: ${summary.highestInterestLoanName.ifBlank { "Unknown" }}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                )
                Text(
                    text = "Due soon: ${summary.upcomingDueLoansCount}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = { onPromptClick("Which loan should I close first?") },
                    label = { Text("Close first") }
                )
                AssistChip(
                    onClick = { onPromptClick("How can I reduce my interest burden?") },
                    label = { Text("Reduce interest") }
                )
                AssistChip(
                    onClick = { onPromptClick("Which loans are overdue or due soon?") },
                    label = { Text("Due soon") }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanBookAiScreen(
    viewModel: AiViewModel,
    assistantViewModel: com.example.ai.assistant.FinancialAssistantViewModel,
    onBack: () -> Unit
) {
    LoanBookAIPage(
        viewModel = viewModel,
        assistantViewModel = assistantViewModel,
        onBack = onBack
    )
}

@Composable
private fun PrivacyBanner() {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SmartToy,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "LoanBook AI only analyzes your own financial records and never uploads documents automatically.",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun LoadingSummaryCard(isLoading: Boolean) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Text("Loading your current financial summary...")
            } else {
                Text("No summary available yet.")
            }
        }
    }
}

@Composable
private fun SummaryCard(
    summary: com.example.ai.UserFinancialSummary,
    currencyFormat: NumberFormat
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Current Snapshot",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryPill(label = "Active loans", value = summary.activeLoansCount.toString())
                SummaryPill(label = "Borrowed", value = currencyFormat.format(summary.totalBorrowedActive))
                SummaryPill(label = "Interest paid", value = currencyFormat.format(summary.totalInterestPaidThisYear))
                SummaryPill(label = "Overdue", value = summary.overdueLoansCount.toString())
                SummaryPill(label = "Due soon", value = summary.upcomingDueLoansCount.toString())
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            Text(
                text = "Close first: ${summary.recommendedLoanToCloseFirst.ifBlank { "No clear priority yet" }}",
                fontSize = 13.sp
            )
            Text(
                text = "Highest interest loan: ${summary.highestInterestLoanName.ifBlank { "Unknown" }}",
                fontSize = 13.sp
            )
            Text(
                text = "Highest principal loan: ${summary.highestPrincipalLoanName.ifBlank { "Unknown" }}",
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun SummaryPill(label: String, value: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)),
        modifier = Modifier.widthIn(min = 110.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(text = label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f))
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = value, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

@Composable
private fun QuickPromptSection(
    prompts: List<Pair<String, String>>,
    onPromptClick: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text = "Quick prompts", fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                prompts.forEach { (prompt, label) ->
                    SuggestionChip(
                        onClick = { onPromptClick(prompt) },
                        label = { Text(label) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatSection(
    title: String = "Chat with your data",
    description: String = "Ask which loan costs the most, how much interest you paid this year, or which loan to close first.",
    messages: List<com.example.ai.AiChatMessage>,
    isSending: Boolean
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(
                text = description,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                messages.forEach { message ->
                    ChatBubble(message = message)
                }
                AnimatedVisibility(visible = isSending) {
                    TypingBubble()
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(message: com.example.ai.AiChatMessage) {
    val isUser = message.role == ChatRole.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                )
                .padding(14.dp)
        ) {
            MarkdownText(
                text = message.content,
                color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface
            )
            if (message.cached) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Cached answer",
                    fontSize = 10.sp,
                    color = if (isUser) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
            }
        }
    }
}

@Composable
private fun TypingBubble() {
    val transition = rememberInfiniteTransition(label = "typing")
    val alpha1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(600), repeatMode = RepeatMode.Reverse),
        label = "dot1"
    )
    val alpha2 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(600, delayMillis = 120), repeatMode = RepeatMode.Reverse),
        label = "dot2"
    )
    val alpha3 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(600, delayMillis = 240), repeatMode = RepeatMode.Reverse),
        label = "dot3"
    )

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = alpha1))
        )
        Box(
            modifier = Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = alpha2))
        )
        Box(
            modifier = Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = alpha3))
        )
    }
}

@Composable
private fun OcrSection(
    receiptState: com.example.ai.ReceiptUiState,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onDraftChange: ((ReceiptDraft) -> ReceiptDraft) -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit,
    currencyFormat: NumberFormat
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = "Receipt OCR", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(
                text = "Scan a receipt, review the detected fields, then save only after you confirm the details.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onCameraClick,
                    enabled = !receiptState.isProcessing && !receiptState.isAnalyzing && !receiptState.isSaving
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Camera")
                }
                OutlinedButton(
                    onClick = onGalleryClick,
                    enabled = !receiptState.isProcessing && !receiptState.isAnalyzing && !receiptState.isSaving
                ) {
                    Icon(Icons.Default.Image, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Gallery")
                }
                if (receiptState.isProcessing || receiptState.isAnalyzing) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                }
            }

            if (
                receiptState.originalBitmap != null ||
                receiptState.enhancedBitmap != null ||
                receiptState.rawText.isNotBlank() ||
                receiptState.structuredText.isNotBlank() ||
                receiptState.draft.rawText.isNotBlank()
            ) {
                ReceiptPreviewCard(
                    receiptState = receiptState,
                    onDraftChange = onDraftChange,
                    onSave = onSave,
                    onClear = onClear,
                    currencyFormat = currencyFormat
                )
            }
        }
    }
}

@Composable
private fun ReceiptPreviewCard(
    receiptState: com.example.ai.ReceiptUiState,
    onDraftChange: ((ReceiptDraft) -> ReceiptDraft) -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit,
    currencyFormat: NumberFormat
) {
    val draft = receiptState.draft
    var dateInput by remember(draft.loanDateMillis) {
        mutableStateOf(formatDateText(draft.loanDateMillis))
    }

    LaunchedEffect(draft.loanDateMillis) {
        dateInput = formatDateText(draft.loanDateMillis)
    }

    val ocrText = receiptState.structuredText.ifBlank { receiptState.rawText }
    val confidenceText = String.format(Locale.getDefault(), "%.0f%%", receiptState.validation.confidenceScore * 100f)
    val validationMessage = receiptState.validation.message
    val parsedAmount = draft.amount.replace(",", "").toDoubleOrNull()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
        Text("Receipt review", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(
            text = "Review the scanned image, verify the parsed fields, and edit anything that looks wrong before creating the loan.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
        )

        ReceiptImagePreviewCard(receiptState = receiptState)

        when {
            receiptState.imageQuality.lowQuality -> {
                ErrorBanner(message = receiptState.imageQuality.message ?: "Image quality is too low. Please retake the photo.")
            }

            validationMessage != null -> {
                NoticeBanner(message = validationMessage)
            }

            receiptState.validation.confidenceScore < 0.55f -> {
                NoticeBanner(message = "OCR confidence is low. Please review and correct the fields manually.")
            }
        }

        ReceiptParsedFieldsCard(
            draft = draft,
            currencyFormat = currencyFormat,
            confidenceText = confidenceText,
            confidenceScore = receiptState.validation.confidenceScore
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
        Text("Editable form", fontWeight = FontWeight.Bold, fontSize = 15.sp)

        ReceiptTextField(
            value = draft.loanName,
            onValueChange = { value -> onDraftChange { it.copy(loanName = value) } },
            label = "Loan Name"
        )

        ReceiptTextField(
            value = draft.merchantName,
            onValueChange = { value ->
                onDraftChange { current ->
                    current.copy(
                        merchantName = value,
                        lenderName = value.ifBlank { current.lenderName }
                    )
                }
            },
            label = "Merchant Name"
        )

        ReceiptTextField(
            value = draft.lenderName,
            onValueChange = { value -> onDraftChange { it.copy(lenderName = value) } },
            label = "Loan Source"
        )

        ReceiptTextField(
            value = draft.personName,
            onValueChange = { value ->
                onDraftChange { current ->
                    current.copy(
                        personName = value,
                        customerName = value.ifBlank { current.customerName }
                    )
                }
            },
            label = "Person Name"
        )

        ReceiptTextField(
            value = draft.customerName,
            onValueChange = { value -> onDraftChange { it.copy(customerName = value) } },
            label = "Customer Name"
        )

        ReceiptTextField(
            value = draft.phoneNumber,
            onValueChange = { value -> onDraftChange { it.copy(phoneNumber = value) } },
            label = "Phone Number",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
        )

        ReceiptTextField(
            value = draft.amount,
            onValueChange = { value -> onDraftChange { it.copy(amount = value) } },
            label = "Loan Amount",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )

        ReceiptTextField(
            value = draft.currency,
            onValueChange = { value -> onDraftChange { it.copy(currency = value.uppercase(Locale.getDefault())) } },
            label = "Currency"
        )

        ReceiptTextField(
            value = draft.interestRate,
            onValueChange = { value -> onDraftChange { it.copy(interestRate = value) } },
            label = "Interest Rate %",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )

        ReceiptTextField(
            value = dateInput,
            onValueChange = { value ->
                dateInput = value
                parseDateText(value)?.let { millis ->
                    onDraftChange { it.copy(loanDateMillis = millis) }
                }
            },
            label = "Loan Date (dd/MM/yyyy)"
        )

        ReceiptTextField(
            value = draft.receiptTimeText,
            onValueChange = { value -> onDraftChange { it.copy(receiptTimeText = value) } },
            label = "Receipt Time"
        )

        ReceiptTextField(
            value = draft.loanNumber,
            onValueChange = { value -> onDraftChange { it.copy(loanNumber = value) } },
            label = "Loan Number"
        )

        ReceiptTextField(
            value = draft.loanType,
            onValueChange = { value -> onDraftChange { it.copy(loanType = value) } },
            label = "Loan Type"
        )

        ReceiptTextField(
            value = draft.loanSourceType,
            onValueChange = { value -> onDraftChange { it.copy(loanSourceType = value) } },
            label = "Suggested Category / Source"
        )

        ReceiptTextField(
            value = draft.paymentMethod,
            onValueChange = { value -> onDraftChange { it.copy(paymentMethod = value) } },
            label = "Payment Method"
        )

        ReceiptTextField(
            value = draft.description,
            onValueChange = { value -> onDraftChange { it.copy(description = value) } },
            label = "Description / Notes",
            singleLine = false,
            maxLines = 3
        )

        Text(
            text = "Parsed amount: ${parsedAmount?.let { currencyFormat.format(it) } ?: "Not found"}",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onSave,
                enabled = !receiptState.isSaving &&
                    !receiptState.isProcessing &&
                    !receiptState.isAnalyzing &&
                    !receiptState.imageQuality.lowQuality
            ) {
                if (receiptState.isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Create Loan")
            }
            TextButton(onClick = onClear) {
                Icon(Icons.Default.CleaningServices, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Clear")
            }
        }

        if (ocrText.isNotBlank()) {
            Text("OCR text", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = ocrText,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(12.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                )
            }
        }
    }
}

@Composable
private fun ReceiptImagePreviewCard(
    receiptState: com.example.ai.ReceiptUiState
) {
    val original = receiptState.originalBitmap
    val enhanced = receiptState.enhancedBitmap
    if (original == null && enhanced == null) return

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Receipt image", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        if (original != null && enhanced != null && original != enhanced) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                ReceiptBitmapCard(
                    title = "Original",
                    bitmap = original,
                    modifier = Modifier.weight(1f)
                )
                ReceiptBitmapCard(
                    title = "Enhanced",
                    bitmap = enhanced,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            val previewBitmap = original ?: requireNotNull(enhanced)
            ReceiptBitmapCard(
                title = if (original == null) "Enhanced" else "Original",
                bitmap = previewBitmap,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ReceiptBitmapCard(
    title: String,
    bitmap: Bitmap,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(10.dp)) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
        }
    }
}

@Composable
private fun ReceiptParsedFieldsCard(
    draft: ReceiptDraft,
    currencyFormat: NumberFormat,
    confidenceText: String,
    confidenceScore: Float
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        modifier = Modifier.fillMaxWidth()
    ) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
            Text("Parsed fields", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            LinearProgressIndicator(
                progress = confidenceScore.coerceIn(0f, 1f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = if (confidenceScore < 0.55f) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ReceiptValuePill(label = "Merchant", value = draft.merchantName)
                ReceiptValuePill(label = "Person", value = draft.personName)
                ReceiptValuePill(label = "Phone", value = draft.phoneNumber)
                ReceiptValuePill(
                    label = "Amount",
                    value = draft.amount.replace(",", "").toDoubleOrNull()?.let { currencyFormat.format(it) } ?: ""
                )
                ReceiptValuePill(label = "Currency", value = draft.currency)
                ReceiptValuePill(label = "Date", value = formatDateText(draft.loanDateMillis))
                ReceiptValuePill(label = "Time", value = draft.receiptTimeText)
                ReceiptValuePill(label = "Payment", value = draft.paymentMethod)
                ReceiptValuePill(label = "Confidence", value = confidenceText)
            }
        }
    }
}

@Composable
private fun ReceiptValuePill(
    label: String,
    value: String
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(text = label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f))
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value.ifBlank { "Not found" },
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReceiptTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 3,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions
    )
}

@Composable
private fun ErrorBanner(message: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
        border = BorderStroke(1.dp, Color(0xFFFFCDD2)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(14.dp),
            color = Color(0xFFC62828),
            fontSize = 12.sp
        )
    }
}

@Composable
private fun NoticeBanner(message: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1)),
        border = BorderStroke(1.dp, Color(0xFFFFE082)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(14.dp),
            color = Color(0xFF8A5B00),
            fontSize = 12.sp
        )
    }
}

@Composable
private fun SuccessBanner(message: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
        border = BorderStroke(1.dp, Color(0xFFC8E6C9)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(14.dp),
            color = Color(0xFF1B5E20),
            fontSize = 12.sp
        )
    }
}

@Composable
private fun ChatInputBar(
    input: String,
    isSending: Boolean,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            TextField(
                value = input,
                onValueChange = onInputChange,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp, max = 156.dp)
                    .border(
                        1.dp, 
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f), 
                        RoundedCornerShape(24.dp)
                    ),
                placeholder = { Text("Ask LoanBook AI about your loans...") },
                singleLine = false,
                minLines = 1,
                maxLines = 4,
                shape = RoundedCornerShape(24.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    disabledContainerColor = MaterialTheme.colorScheme.surface,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    cursorColor = MaterialTheme.colorScheme.primary,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                )
            )
            Spacer(modifier = Modifier.width(8.dp))
            FilledIconButton(
                onClick = onSend,
                enabled = input.isNotBlank() && !isSending,
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f)
                ),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.Send, contentDescription = "Send", modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun MarkdownText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = remember(text) { text.toMarkdownAnnotatedString(color) },
        modifier = modifier,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = color
    )
}

private fun String.toMarkdownAnnotatedString(color: Color): AnnotatedString {
    return buildAnnotatedString {
        val lines = lineSequence().toList()
        lines.forEachIndexed { index, rawLine ->
            val line = rawLine.trimEnd()
            when {
                line.startsWith("```") -> {
                    // Skip markdown fence markers but keep the code block content itself.
                }
                line.startsWith("- ") || line.startsWith("* ") -> {
                    append("- ")
                    appendInlineMarkdown(line.removePrefix("- ").removePrefix("* "), color)
                }
                else -> {
                    appendInlineMarkdown(line, color)
                }
            }
            if (index != lines.lastIndex) {
                append("\n")
            }
        }
    }
}

private fun AnnotatedString.Builder.appendInlineMarkdown(text: String, color: Color) {
    val regex = Regex("""(\*\*[^*]+\*\*|`[^`]+`)""")
    var cursor = 0
    for (match in regex.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        val token = match.value
        when {
            token.startsWith("**") -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = color)) {
                    append(token.removeSurrounding("**"))
                }
            }
            token.startsWith("`") -> {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = color)) {
                    append(token.removeSurrounding("`"))
                }
            }
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

private fun formatDateText(millis: Long): String {
    return SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(millis))
}

private fun parseDateText(input: String): Long? {
    val patterns = listOf("dd/MM/yyyy", "d/M/yyyy", "dd-MM-yyyy", "d-M-yyyy", "dd.MM.yyyy", "d.M.yyyy")
    for (pattern in patterns) {
        try {
            val format = SimpleDateFormat(pattern, Locale.getDefault()).apply {
                isLenient = false
            }
            return format.parse(input.trim())?.time
        } catch (_: Exception) {
        }
    }
    return null
}
