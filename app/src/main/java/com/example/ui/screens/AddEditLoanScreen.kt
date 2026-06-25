package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LoanEntity
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditLoanScreen(
    loanId: Long?,
    existingLoan: LoanEntity?,
    onBack: () -> Unit,
    onSaveComplete: (
        name: String,
        type: String,
        lenderName: String,
        amount: Double,
        interestRate: Double,
        loanDate: Long,
        dueDate: Long,
        notes: String,
        loanSourceType: String,
        interestFrequency: String,
        interestType: String,
        compoundFrequency: String
    ) -> Unit
) {
    val context = LocalContext.current
    val sdf = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    // State Variables
    var name by remember { mutableStateOf("") }
    var lenderName by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var interestText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("PERSONAL") }
    var loanDate by remember { mutableStateOf(System.currentTimeMillis()) }
    var dueDate by remember { mutableStateOf(System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000)) } // default +30 days

    var loanSourceType by remember { mutableStateOf("Other") } // Bank, Jewellery Shop, Pawn Shop, Finance Company, Friend/Relative, Other
    var interestFrequency by remember { mutableStateOf("monthly") } // daily, monthly
    var interestType by remember { mutableStateOf("simple") } // simple, compound
    var compoundFrequency by remember { mutableStateOf("monthly") } // monthly, quarterly, half-yearly, yearly

    var dropDownExpanded by remember { mutableStateOf(false) }
    var sourceDropExpanded by remember { mutableStateOf(false) }
    var compoundFrequencyDropExpanded by remember { mutableStateOf(false) }
    var interestFrequencyDropExpanded by remember { mutableStateOf(false) }

    // Validation Errors
    var nameError by remember { mutableStateOf(false) }
    var lenderError by remember { mutableStateOf(false) }
    var amountError by remember { mutableStateOf(false) }
    var interestError by remember { mutableStateOf(false) }

    // Load existing values if we are editing
    LaunchedEffect(existingLoan) {
        if (existingLoan != null && loanId != null) {
            name = existingLoan.name
            lenderName = existingLoan.lenderName
            amountText = existingLoan.amount.toString()
            interestText = existingLoan.interestRate.toString()
            notes = existingLoan.notes
            selectedType = existingLoan.type
            loanDate = existingLoan.loanDate
            dueDate = existingLoan.dueDate
            loanSourceType = existingLoan.loanSourceType
            interestFrequency = existingLoan.interestFrequency
            interestType = existingLoan.interestType
            compoundFrequency = existingLoan.compoundFrequency
        }
    }

    val loanTypes = listOf("GOLD", "PERSONAL", "VEHICLE", "EDUCATION", "BUSINESS", "OTHER")

    // Android Native Date Pickers
    val calendar = Calendar.getInstance()
    
    val loanDatePickerDialog = DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val cal = Calendar.getInstance()
            cal.set(year, month, dayOfMonth)
            loanDate = cal.timeInMillis
        },
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH),
        calendar.get(Calendar.DAY_OF_MONTH)
    )

    val dueDatePickerDialog = DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val cal = Calendar.getInstance()
            cal.set(year, month, dayOfMonth)
            dueDate = cal.timeInMillis
        },
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH),
        calendar.get(Calendar.DAY_OF_MONTH)
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (loanId == null) "Setup New Loan" else "Modify Loan Details",
                        fontWeight = FontWeight.Black,
                        fontSize = 20.sp
                    )
                },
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
            Spacer(modifier = Modifier.height(4.dp))

            // 1. Loan Title
            StandardInputField(
                label = "Loan / Ledger Name *",
                value = name,
                onValueChange = {
                    name = it
                    if (it.isNotBlank()) nameError = false
                },
                placeholder = "e.g. Gold Loan, Home Deposit",
                isError = nameError,
                testTagName = "loan_name_input"
            )

            // 2. Loan Type Choice (Dropdown Selector)
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Loan Classification Type",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                        .clickable { dropDownExpanded = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedType,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Expand dropdown",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    DropdownMenu(
                        expanded = dropDownExpanded,
                        onDismissRequest = { dropDownExpanded = false },
                        modifier = Modifier.fillMaxWidth(0.85f)
                    ) {
                        loanTypes.forEach { type ->
                            DropdownMenuItem(
                                text = { Text(type, fontWeight = FontWeight.SemiBold) },
                                onClick = {
                                    selectedType = type
                                    dropDownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // 2b. Loan Source Type Dropdown Selector
            val sourceTypes = listOf("Bank", "Jewellery Shop", "Pawn Shop", "Finance Company", "Friend/Relative", "Other")
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Loan Source Type *",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                        .clickable { sourceDropExpanded = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = loanSourceType,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Expand dropdown",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    DropdownMenu(
                        expanded = sourceDropExpanded,
                        onDismissRequest = { sourceDropExpanded = false },
                        modifier = Modifier.fillMaxWidth(0.85f)
                    ) {
                        sourceTypes.forEach { src ->
                            DropdownMenuItem(
                                text = { Text(src, fontWeight = FontWeight.SemiBold) },
                                onClick = {
                                    loanSourceType = src
                                    sourceDropExpanded = false
                                    if (src != "Bank") {
                                        interestType = "simple"
                                        interestFrequency = "monthly"
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // 2c. Interest Frequency Choice (for non-bank loans only)
            if (loanSourceType != "Bank") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Interest Frequency",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                            .clickable { interestFrequencyDropExpanded = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = interestFrequencyLabel(interestFrequency),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Expand interest frequency",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        DropdownMenu(
                            expanded = interestFrequencyDropExpanded,
                            onDismissRequest = { interestFrequencyDropExpanded = false },
                            modifier = Modifier.fillMaxWidth(0.85f)
                        ) {
                            listOf("monthly", "daily").forEach { freq ->
                                DropdownMenuItem(
                                    text = { Text(interestFrequencyLabel(freq), fontWeight = FontWeight.SemiBold) },
                                    onClick = {
                                        interestFrequency = freq
                                        interestFrequencyDropExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 2c. Compound Interest Choice (Dynamic, shown only if loanSourceType is "Bank")
            if (loanSourceType == "Bank") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Does this loan use Compound Interest?",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        listOf("Yes", "No").forEach { option ->
                            val isSelected = (option == "Yes" && interestType == "compound") || (option == "No" && interestType == "simple")
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) ProfPrimary else MaterialTheme.colorScheme.surface)
                                    .border(1.dp, if (isSelected) ProfPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                    .clickable {
                                        interestType = if (option == "Yes") "compound" else "simple"
                                    }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = option,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }

                // Compounding Frequency selector (shown only if compound is selected)
                if (interestType == "compound") {
                    val frequencies = listOf("monthly", "quarterly", "half-yearly", "yearly")
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Compounding Frequency",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                                .clickable { compoundFrequencyDropExpanded = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = compoundingFrequencyLabel(compoundFrequency),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "Expand dropdown",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            DropdownMenu(
                                expanded = compoundFrequencyDropExpanded,
                                onDismissRequest = { compoundFrequencyDropExpanded = false },
                                modifier = Modifier.fillMaxWidth(0.85f)
                            ) {
                                frequencies.forEach { freq ->
                                    DropdownMenuItem(
                                        text = { Text(compoundingFrequencyLabel(freq), fontWeight = FontWeight.SemiBold) },
                                        onClick = {
                                            compoundFrequency = freq
                                            compoundFrequencyDropExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Lender Name
            StandardInputField(
                label = "Lender Name (Bank, Shop, Person) *",
                value = lenderName,
                onValueChange = {
                    lenderName = it
                    if (it.isNotBlank()) lenderError = false
                },
                placeholder = "e.g. SBI Bank, Muthoot Finance",
                isError = lenderError,
                testTagName = "lender_name_input"
            )

            // 4. Principal Amount and Annual Interest Rate (Row layout)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                StandardInputField(
                    label = "Amount (Principal ₹) *",
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        if (it.toDoubleOrNull() ?: 0.0 > 0) amountError = false
                    },
                    placeholder = "120000",
                    isError = amountError,
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                    testTagName = "loan_amount_input"
                )

                StandardInputField(
                    label = "Monthly Interest % *",
                    value = interestText,
                    onValueChange = {
                        interestText = it
                        if (it.toDoubleOrNull() ?: 0.0 >= 0) interestError = false
                    },
                    placeholder = "2.0",
                    isError = interestError,
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                    testTagName = "loan_interest_input"
                )
            }

            // 5. Date Selectors (Issued Date & Due Date)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Loan Date *",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                            .clickable { loanDatePickerDialog.show() }
                            .padding(16.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.DateRange, contentDescription = "Date", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(sdf.format(Date(loanDate)), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Payment Due Date *",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                            .clickable { dueDatePickerDialog.show() }
                            .padding(16.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.DateRange, contentDescription = "Due Date", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(sdf.format(Date(dueDate)), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 6. Notes (Optional description)
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Optional Reminders or Notes",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = { Text("Add payment details, security checks, or terms...") },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                        focusedBorderColor = ProfPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .testTag("loan_notes_input")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Save Action Button
            Button(
                onClick = {
                    val isNameValid = name.isNotBlank()
                    val isLenderValid = lenderName.isNotBlank()
                    val amountDouble = amountText.toDoubleOrNull() ?: 0.0
                    val interestDouble = interestText.toDoubleOrNull() ?: 0.0
                    val isAmountValid = amountDouble > 0
                    val isInterestValid = interestDouble >= 0

                    nameError = !isNameValid
                    lenderError = !isLenderValid
                    amountError = !isAmountValid
                    interestError = !isInterestValid

                    if (isNameValid && isLenderValid && isAmountValid && isInterestValid) {
                        onSaveComplete(
                            name.trim(),
                            selectedType,
                            lenderName.trim(),
                            amountDouble,
                            interestDouble,
                            loanDate,
                            dueDate,
                            notes.trim(),
                            loanSourceType,
                            interestFrequency,
                            interestType,
                            compoundFrequency
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("save_loan_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ProfPrimary
                )
            ) {
                Text(
                    text = if (loanId == null) "Create Loan Account" else "Update Loan Details",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(48.dp))
        }
    }
}

@Composable
fun StandardInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isError: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier,
    testTagName: String = ""
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 0.5.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            isError = isError,
            placeholder = { Text(placeholder) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                focusedBorderColor = ProfPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTagName)
        )
    }
}

private fun compoundingFrequencyLabel(frequency: String): String {
    return when (frequency.lowercase()) {
        "monthly" -> "Monthly compounding"
        "quarterly" -> "Quarterly compounding"
        "half-yearly" -> "Half-yearly compounding"
        "yearly" -> "Yearly compounding"
        else -> "Monthly compounding"
    }
}

private fun interestFrequencyLabel(frequency: String): String {
    return when (frequency.lowercase()) {
        "daily" -> "Daily Interest"
        "monthly" -> "Monthly Interest"
        else -> "Monthly Interest"
    }
}
