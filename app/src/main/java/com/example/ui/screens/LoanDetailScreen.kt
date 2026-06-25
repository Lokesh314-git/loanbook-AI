package com.example.ui.screens

import android.app.DatePickerDialog
import android.widget.Toast
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.theme.*
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanDetailScreen(
    loan: LoanEntity?,
    payments: List<PaymentEntity>,
    documents: List<DocumentEntity>,
    onBack: () -> Unit,
    onEditLoan: (Long) -> Unit,
    onDeleteLoan: (LoanEntity) -> Unit,
    onArchiveLoan: (Long) -> Unit,
    onRestoreLoan: (Long) -> Unit,
    onAddPayment: (amount: Double, type: String, notes: String, date: Long) -> Unit,
    onDeletePayment: (PaymentEntity) -> Unit,
    onAddDocument: (fileName: String, filePath: String, type: String) -> Unit,
    onDeleteDocument: (DocumentEntity) -> Unit
) {
    val context = LocalContext.current
    val indFormat = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply { maximumFractionDigits = 0 } }
    val sdf = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    var showPaymentForm by remember { mutableStateOf(false) }
    var showDocForm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    // Forms Inputs States
    var payAmount by remember { mutableStateOf("") }
    var payType by remember { mutableStateOf("INTEREST") } // INTEREST, PRINCIPAL, SETTLEMENT
    var payNotes by remember { mutableStateOf("") }
    var payDate by remember { mutableStateOf(System.currentTimeMillis()) }
    var expandedPayType by remember { mutableStateOf(false) }

    var docName by remember { mutableStateOf("") }
    var docPath by remember { mutableStateOf("") }
    var docType by remember { mutableStateOf("IMAGE") } // IMAGE, PDF, DOC
    var expandedDocType by remember { mutableStateOf(false) }

    if (loan == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = ProfPrimary)
        }
        return
    }

    // Calculations based on actual formula
    val summary = remember(loan, payments) {
        FinanceCalculator.calculateInterestSummary(loan, payments)
    }

    val loanDatePickerDialog = DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val cal = Calendar.getInstance()
            cal.set(year, month, dayOfMonth)
            payDate = cal.timeInMillis
        },
        Calendar.getInstance().get(Calendar.YEAR),
        Calendar.getInstance().get(Calendar.MONTH),
        Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = loan.name, fontWeight = FontWeight.Black, fontSize = 20.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Go Back")
                    }
                },
                actions = {
                    IconButton(onClick = { onEditLoan(loan.id) }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Loan Details", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Loan Ledger", tint = RedAccent)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // General Info and Status Badge
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (loan.status == "ACTIVE") Emerald80 else Slate80)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (loan.status == "ACTIVE") "Active Account Ledger" else "Archived Historic Ledger",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                        )
                    }

                    // Archive / Restore Button Action
                    Button(
                        onClick = {
                            if (loan.status == "ACTIVE") {
                                onArchiveLoan(loan.id)
                                Toast.makeText(context, "Loan archived successfully", Toast.LENGTH_SHORT).show()
                            } else {
                                onRestoreLoan(loan.id)
                                Toast.makeText(context, "Loan restored to active ledger", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (loan.status == "ACTIVE") ProfPillBg else ProfPrimary,
                            contentColor = if (loan.status == "ACTIVE") ProfPrimary else Color.White
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text(
                            text = if (loan.status == "ACTIVE") "Archive" else "Restore",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Summary Financial Metrics Core Card
            item {
                DetailedMetricsPanel(
                    loan = loan,
                    summary = summary,
                    currencyFormat = indFormat,
                    sdf = sdf
                )
            }

            // Document Section Hub
            item {
                DocumentsCard(
                    documents = documents,
                    showForm = showDocForm,
                    onToggleForm = { showDocForm = !showDocForm },
                    docName = docName,
                    onDocNameChange = { docName = it },
                    docPath = docPath,
                    onDocPathChange = { docPath = it },
                    docType = docType,
                    expandedDocType = expandedDocType,
                    onExpandedDocTypeChange = { expandedDocType = it },
                    onDocTypeSelect = { docType = it },
                    onAddDocClick = {
                        if (docName.isNotBlank() && docPath.isNotBlank()) {
                            onAddDocument(docName.trim(), docPath.trim(), docType)
                            docName = ""
                            docPath = ""
                            showDocForm = false
                            Toast.makeText(context, "Document / receipt image saved securely.", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Please enter a label and select/capture an image.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDeleteDoc = onDeleteDocument
                )
            }

            // Record Payments Expandable Card
            item {
                PaymentExpandableForm(
                    showForm = showPaymentForm,
                    onToggleForm = { showPaymentForm = !showPaymentForm },
                    payAmount = payAmount,
                    onAmountChange = { payAmount = it },
                    payType = payType,
                    expandedPayType = expandedPayType,
                    onExpandedChange = { expandedPayType = it },
                    onTypeSelect = { payType = it },
                    payNotes = payNotes,
                    onNotesChange = { payNotes = it },
                    payDate = payDate,
                    onPickDate = { loanDatePickerDialog.show() },
                    sdf = sdf,
                    onAddPaymentClick = {
                        val amt = payAmount.toDoubleOrNull() ?: 0.0
                        if (amt > 0) {
                            onAddPayment(amt, payType, payNotes.trim(), payDate)
                            payAmount = ""
                            payNotes = ""
                            showPaymentForm = false
                            Toast.makeText(context, "Payment Logged!", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Please input a valid amount.", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }

            // Payments Timeline Header
            item {
                Text(
                    text = "Payments Timeline",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Timeline Items
            if (payments.isEmpty()) {
                item {
                    Text(
                        text = "No payments tracked yet. Tap 'Log Payment' above to balance outstanding principal or intérêts.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            } else {
                items(payments, key = { it.id }) { payment ->
                    PaymentTimelineRow(
                        payment = payment,
                        currencyFormat = indFormat,
                        sdf = sdf,
                        onDelete = { onDeletePayment(payment) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(48.dp))
            }
        }
    }

    // Double confirmation Dialog for delete action
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Loan Account?", fontWeight = FontWeight.Bold) },
            text = { Text("This will permanently erase all record logs, timeline history, and loaded attachments for '${loan.name}'. This action is irreversible.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteLoan(loan)
                        Toast.makeText(context, "Account deleted", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Delete Forever", color = RedAccent, fontWeight = FontWeight.Bold)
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
fun DetailedMetricsPanel(
    loan: LoanEntity,
    summary: FinanceCalculator.InterestSummary,
    currencyFormat: NumberFormat,
    sdf: SimpleDateFormat
) {
    val isBankLoan = FinanceCalculator.isBankLoan(loan.loanSourceType)
    val isDailyLoan = FinanceCalculator.isDailyInterestLoan(loan.loanSourceType, loan.interestFrequency)
    val interestModeText = when {
        isBankLoan && loan.interestType.lowercase() == "compound" -> "Compound (${loan.compoundFrequency})"
        isBankLoan -> "Simple"
        isDailyLoan -> "Daily Interest"
        else -> "Monthly Interest"
    }
    val currentInterestValue = if (isDailyLoan) summary.dailyInterestAccrued else summary.monthlyInterestAccrued
    val currentInterestSuffix = if (isDailyLoan) "/day" else "/month"
    val interestModeDisplay = "$interestModeText • ${currencyFormat.format(currentInterestValue)}$currentInterestSuffix"

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(2.dp, shape = RoundedCornerShape(24.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Big display: outstanding principal
            Column {
                Text(
                    text = "Outstanding Principal Remaining",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = ProfPrimary,
                    letterSpacing = 0.5.sp
                )
                Text(
                    text = currencyFormat.format(summary.outstandingPrincipal),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))

            // Grid of 4 major stats
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    DetailMetricItem("Original Principal", currencyFormat.format(loan.amount), MaterialTheme.colorScheme.onSurface)
                    Spacer(modifier = Modifier.height(12.dp))
                    DetailMetricItem("Interest Mode", interestModeDisplay, Emerald45)
                }

                Column(modifier = Modifier.weight(1f)) {
                    DetailMetricItem("Interest Settled", currencyFormat.format(summary.totalInterestPaid), Gold40)
                    Spacer(modifier = Modifier.height(12.dp))
                    if (summary.remainingInterest < 0) {
                        DetailMetricItem("Advance Interest Paid", currencyFormat.format(summary.remainingInterest * -1), Emerald45)
                    } else {
                        DetailMetricItem("Estimated Accrued Int.", currencyFormat.format(summary.remainingInterest), RedAccent)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))

            // Dates and General Details
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Start Date", fontSize = 10.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f))
                    Text(sdf.format(Date(loan.loanDate)), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Due Date", fontSize = 10.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f))
                    Text(sdf.format(Date(loan.dueDate)), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = RedAccent)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Source Type", fontSize = 10.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f))
                    Text(loan.loanSourceType, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (isBankLoan) "Interest Type" else "Interest Frequency",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                    )
                    val intTypeText = if (isBankLoan) {
                        if (loan.interestType.lowercase() == "compound") {
                            "Compound (${loan.compoundFrequency})"
                        } else {
                            "Simple"
                        }
                    } else if (isDailyLoan) {
                        "Daily Interest"
                    } else {
                        "Monthly Interest"
                    }
                    Text(intTypeText, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Emerald45)
                }
            }

            if (loan.notes.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ProfPillBg.copy(alpha = 0.3f))
                        .padding(12.dp)
                ) {
                    Text(loan.notes, fontSize = 11.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                }
            }
        }
    }
}

@Composable
fun DetailMetricItem(label: String, valText: String, valColor: Color) {
    Column {
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f))
        Text(valText, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = valColor)
    }
}

@Composable
fun PaymentExpandableForm(
    showForm: Boolean,
    onToggleForm: () -> Unit,
    payAmount: String,
    onAmountChange: (String) -> Unit,
    payType: String,
    expandedPayType: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onTypeSelect: (String) -> Unit,
    payNotes: String,
    onNotesChange: (String) -> Unit,
    payDate: Long,
    onPickDate: () -> Unit,
    sdf: SimpleDateFormat,
    onAddPaymentClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(2.dp, shape = RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleForm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AddCard, contentDescription = "Log Payment", tint = ProfPrimary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Log Payment", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }

                Icon(
                    imageVector = if (showForm) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = "Expand info",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                )
            }

            AnimatedVisibility(
                visible = showForm,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Amount Field
                        OutlinedTextField(
                            value = payAmount,
                            onValueChange = onAmountChange,
                            placeholder = { Text("Amount ₹") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(8.dp),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.background,
                                focusedContainerColor = MaterialTheme.colorScheme.background,
                                unfocusedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("payment_amount_input")
                        )

                        // Type dropdown Selection
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.background)
                                .clickable { onExpandedChange(true) }
                                .padding(horizontal = 12.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(payType, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Dropdown", modifier = Modifier.size(16.dp))
                            }

                            DropdownMenu(
                                expanded = expandedPayType,
                                onDismissRequest = { onExpandedChange(false) }
                            ) {
                                listOf("INTEREST", "PRINCIPAL", "SETTLEMENT").forEach { t ->
                                    DropdownMenuItem(
                                        text = { Text(t, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                        onClick = {
                                            onTypeSelect(t)
                                            onExpandedChange(false)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Payment Date picker choice
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(ProfPillBg.copy(alpha = 0.5f))
                            .clickable { onPickDate() }
                            .padding(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.DateRange, contentDescription = "Date", modifier = Modifier.size(16.dp), tint = ProfPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Payment Date: ${sdf.format(Date(payDate))}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Notes
                    OutlinedTextField(
                        value = payNotes,
                        onValueChange = onNotesChange,
                        placeholder = { Text("Payment references, account notes, receipt serials...") },
                        shape = RoundedCornerShape(8.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = ProfPillBg.copy(alpha = 0.5f),
                            focusedContainerColor = ProfPillBg.copy(alpha = 0.5f),
                            unfocusedBorderColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .testTag("payment_notes_input")
                    )

                    Button(
                        onClick = onAddPaymentClick,
                        colors = ButtonDefaults.buttonColors(containerColor = ProfPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("submit_payment_button")
                    ) {
                        Text("Record Payment Log", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun DocumentsCard(
    documents: List<DocumentEntity>,
    showForm: Boolean,
    onToggleForm: () -> Unit,
    docName: String,
    onDocNameChange: (String) -> Unit,
    docPath: String,
    onDocPathChange: (String) -> Unit,
    docType: String,
    expandedDocType: Boolean,
    onExpandedDocTypeChange: (Boolean) -> Unit,
    onDocTypeSelect: (String) -> Unit,
    onAddDocClick: () -> Unit,
    onDeleteDoc: (DocumentEntity) -> Unit
) {
    val context = LocalContext.current
    var previewUri by remember { mutableStateOf<String?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            onDocPathChange(it.toString())
            if (docName.isBlank()) {
                onDocNameChange("Receipt_${System.currentTimeMillis()}")
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        bitmap?.let {
            try {
                val file = java.io.File(context.cacheDir, "camera_receipt_${System.currentTimeMillis()}.jpg")
                val out = java.io.FileOutputStream(file)
                it.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
                out.flush()
                out.close()
                onDocPathChange(file.absolutePath)
                if (docName.isBlank()) {
                    onDocNameChange("Camera_Receipt_${System.currentTimeMillis()}")
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(2.dp, shape = RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleForm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AttachFile, contentDescription = "Documents", tint = ProfPrimary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Secure Attachments (${documents.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }

                Icon(
                    imageVector = if (showForm) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = "Expand info",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                )
            }

            AnimatedVisibility(
                visible = showForm,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Local only Warning
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFFFF9C4))
                            .padding(10.dp)
                    ) {
                        Text(
                            "⚠️ Documents & attachments are stored locally on this device only. Click any thumbnail to view fullscreen.",
                            color = Color(0xFFF57F17),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 16.sp
                        )
                    }

                    // Render existing files
                    if (documents.isNotEmpty()) {
                        documents.forEach { doc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ProfPillBg.copy(alpha = 0.3f))
                                    .clickable { previewUri = doc.filePath }
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    if (doc.filePath.startsWith("content://") || doc.filePath.endsWith(".jpg") || doc.filePath.contains("camera_receipt") || doc.fileType == "IMAGE") {
                                        AsyncImage(
                                            model = doc.filePath,
                                            contentDescription = "bill receipt",
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color.Gray.copy(alpha = 0.2f)),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                        )
                                    } else {
                                        Icon(Icons.Default.InsertDriveFile, contentDescription = "file", modifier = Modifier.size(24.dp), tint = ProfPrimary)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(doc.fileName, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("Tap to view full image", fontSize = 10.sp, color = ProfPrimary, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                IconButton(onClick = { onDeleteDoc(doc) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Clear, contentDescription = "Delete Attachment", modifier = Modifier.size(16.dp), tint = RedAccent)
                                }
                            }
                        }
                    }

                    // Add form
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = docName,
                            onValueChange = onDocNameChange,
                            placeholder = { Text("Display Label (eg. Bill)") },
                            shape = RoundedCornerShape(8.dp),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = ProfPillBg.copy(alpha = 0.5f),
                                focusedContainerColor = ProfPillBg.copy(alpha = 0.5f),
                                unfocusedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Horizontal pick options
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { galleryLauncher.launch("image/*") },
                            colors = ButtonDefaults.buttonColors(containerColor = ProfPillBg, contentColor = ProfPrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Gallery", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("From Gallery", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { cameraLauncher.launch(null) },
                            colors = ButtonDefaults.buttonColors(containerColor = ProfPillBg, contentColor = ProfPrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = "Camera", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Take Photo", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (docPath.isNotBlank()) {
                        Card(
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = ProfPillBg.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    AsyncImage(
                                        model = docPath,
                                        contentDescription = "selected preview",
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color.LightGray),
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text("Selected Image Attached!", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Emerald45)
                                        Text(docPath, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                IconButton(onClick = { onDocPathChange("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear selected image", tint = RedAccent)
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onAddDocClick,
                        colors = ButtonDefaults.buttonColors(containerColor = ProfPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Add Image Attachment", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }

    if (previewUri != null) {
        Dialog(onDismissRequest = { previewUri = null }) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                border = BorderStroke(1.dp, ProfCardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Bill / Receipt Preview", fontWeight = FontWeight.Black, fontSize = 16.sp)
                        IconButton(onClick = { previewUri = null }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = previewUri,
                            contentDescription = "Bill Detail Image",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = androidx.compose.ui.layout.ContentScale.Fit
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentTimelineRow(
    payment: PaymentEntity,
    currencyFormat: NumberFormat,
    sdf: SimpleDateFormat,
    onDelete: () -> Unit
) {
    val indicatorColor = when (payment.paymentType) {
        "INTEREST" -> Gold40
        "PRINCIPAL" -> ProfPrimary
        "SETTLEMENT" -> RedAccent
        else -> Slate40
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurfaceLight),
        border = BorderStroke(1.dp, ProfCardBorder.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(2.dp, shape = RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(indicatorColor)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = payment.paymentType,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = indicatorColor
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = sdf.format(Date(payment.paymentDate)),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                    )
                }

                if (payment.notes.isNotBlank()) {
                    Text(
                        text = payment.notes,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = currencyFormat.format(payment.amount),
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.width(4.dp))

            IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Default.Delete, contentDescription = "Remove payment", modifier = Modifier.size(14.dp), tint = RedAccent.copy(alpha = 0.5f))
            }
        }
    }
}
