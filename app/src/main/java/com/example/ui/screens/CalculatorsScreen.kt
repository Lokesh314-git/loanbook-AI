package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FinanceCalculator
import com.example.ui.theme.*
import java.text.NumberFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorsScreen(
    selectedTab: Int,
    onTabSelect: (Int) -> Unit,
    onBack: () -> Unit,
    // EMI states
    emiPrincipal: Double,
    onEmiPrincipalChange: (Double) -> Unit,
    emiRate: Double,
    onEmiRateChange: (Double) -> Unit,
    emiTenure: Int,
    onEmiTenureChange: (Int) -> Unit,
    // SIP states
    sipMonthly: Double,
    onSipMonthlyChange: (Double) -> Unit,
    sipRate: Double,
    onSipRateChange: (Double) -> Unit,
    sipDuration: Int,
    onSipDurationChange: (Int) -> Unit,
    // SWP states
    swpInitial: Double,
    onSwpInitialChange: (Double) -> Unit,
    swpWithdrawal: Double,
    onSwpWithdrawalChange: (Double) -> Unit,
    swpRate: Double,
    onSwpRateChange: (Double) -> Unit,
    swpDuration: Int,
    onSwpDurationChange: (Int) -> Unit,
    // Lumpsum states
    lumpsumAmount: Double,
    onLumpsumAmountChange: (Double) -> Unit,
    lumpsumRate: Double,
    onLumpsumRateChange: (Double) -> Unit,
    lumpsumDuration: Int,
    onLumpsumDurationChange: (Int) -> Unit
) {
    val indFormat = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply { maximumFractionDigits = 0 } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = "Wealth Calculators", fontWeight = FontWeight.Black, fontSize = 20.sp) },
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
        ) {
            // Horizontal tabs chooser
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = ProfPrimary
                    )
                }
            ) {
                Tab(selected = selectedTab == 0, onClick = { onTabSelect(0) }) {
                    Box(modifier = Modifier.padding(14.dp)) {
                        Text("EMI", fontWeight = if (selectedTab == 0) FontWeight.ExtraBold else FontWeight.Medium, fontSize = 13.sp, color = if (selectedTab == 0) ProfPrimary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                    }
                }
                Tab(selected = selectedTab == 1, onClick = { onTabSelect(1) }) {
                    Box(modifier = Modifier.padding(14.dp)) {
                        Text("SIP", fontWeight = if (selectedTab == 1) FontWeight.ExtraBold else FontWeight.Medium, fontSize = 13.sp, color = if (selectedTab == 1) ProfPrimary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                    }
                }
                Tab(selected = selectedTab == 2, onClick = { onTabSelect(2) }) {
                    Box(modifier = Modifier.padding(14.dp)) {
                        Text("SWP", fontWeight = if (selectedTab == 2) FontWeight.ExtraBold else FontWeight.Medium, fontSize = 13.sp, color = if (selectedTab == 2) ProfPrimary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                    }
                }
                Tab(selected = selectedTab == 3, onClick = { onTabSelect(3) }) {
                    Box(modifier = Modifier.padding(14.dp)) {
                        Text("Lumpsum", fontWeight = if (selectedTab == 3) FontWeight.ExtraBold else FontWeight.Medium, fontSize = 13.sp, color = if (selectedTab == 3) ProfPrimary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                when (selectedTab) {
                    0 -> EmiCalculatorTab(
                        principal = emiPrincipal,
                        onPrincipalChange = onEmiPrincipalChange,
                        rate = emiRate,
                        onRateChange = onEmiRateChange,
                        tenure = emiTenure,
                        onTenureChange = onEmiTenureChange,
                        currencyFormat = indFormat
                    )
                    1 -> SipCalculatorTab(
                        monthlyInvestment = sipMonthly,
                        onMonthlyChange = onSipMonthlyChange,
                        rate = sipRate,
                        onRateChange = onSipRateChange,
                        duration = sipDuration,
                        onDurationChange = onSipDurationChange,
                        currencyFormat = indFormat
                    )
                    2 -> SwpCalculatorTab(
                        initial = swpInitial,
                        onInitialChange = onSwpInitialChange,
                        withdrawal = swpWithdrawal,
                        onWithdrawalChange = onSwpWithdrawalChange,
                        rate = swpRate,
                        onRateChange = onSwpRateChange,
                        duration = swpDuration,
                        onDurationChange = onSwpDurationChange,
                        currencyFormat = indFormat
                    )
                    3 -> LumpsumCalculatorTab(
                        amount = lumpsumAmount,
                        onAmountChange = onLumpsumAmountChange,
                        rate = lumpsumRate,
                        onRateChange = onLumpsumRateChange,
                        duration = lumpsumDuration,
                        onDurationChange = onLumpsumDurationChange,
                        currencyFormat = indFormat
                    )
                }

                Spacer(modifier = Modifier.height(48.dp))
            }
        }
    }
}

// --- 1. EMI Tab UI ---
@Composable
fun EmiCalculatorTab(
    principal: Double,
    onPrincipalChange: (Double) -> Unit,
    rate: Double,
    onRateChange: (Double) -> Unit,
    tenure: Int,
    onTenureChange: (Int) -> Unit,
    currencyFormat: NumberFormat
) {
    val result = remember(principal, rate, tenure) {
        FinanceCalculator.calculateEmi(principal, rate, tenure)
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Output Summary Header Card
        CalculatorOutputCard(
            title = "Estimated Monthly EMI Payment",
            mainVal = currencyFormat.format(result.emi),
            detailsContent = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Borrowed Principal", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                        Text(currencyFormat.format(principal), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Total Interest Accrued", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                        Text(currencyFormat.format(result.totalInterest), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = GoldAccent)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Total Repayments", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                        Text(currencyFormat.format(result.totalRepayment), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Emerald80)
                    }
                }
            }
        )

        // SLIDER CONTROLS
        SliderInputGroup(
            label = "Loan Principal Amount",
            value = principal,
            range = 1000.0..5000000.0,
            onValueChange = onPrincipalChange,
            formattedText = currencyFormat.format(principal)
        )

        SliderInputGroup(
            label = "Annual Interest Rate %",
            value = rate,
            range = 1.0..36.0,
            onValueChange = onRateChange,
            formattedText = String.format(Locale.getDefault(), "%.1f %%", rate)
        )

        SliderInputGroup(
            label = "Tenure Duration",
            value = tenure.toDouble(),
            range = 3.0..120.0,
            onValueChange = { onTenureChange(it.toInt()) },
            formattedText = "$tenure Months"
        )
    }
}

// --- 2. SIP Tab UI ---
@Composable
fun SipCalculatorTab(
    monthlyInvestment: Double,
    onMonthlyChange: (Double) -> Unit,
    rate: Double,
    onRateChange: (Double) -> Unit,
    duration: Int,
    onDurationChange: (Int) -> Unit,
    currencyFormat: NumberFormat
) {
    val result = remember(monthlyInvestment, rate, duration) {
        FinanceCalculator.calculateSip(monthlyInvestment, rate, duration)
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        CalculatorOutputCard(
            title = "Estimated Future Value (SIP Accumulation)",
            mainVal = currencyFormat.format(result.futureValue),
            detailsContent = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Total Principal Saved", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                        Text(currencyFormat.format(result.totalInvested), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("SIP Profit Returns", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                        Text(currencyFormat.format(result.estimatedReturn), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Emerald80)
                    }
                }
            }
        )

        SliderInputGroup(
            label = "Monthly Savings Contribution",
            value = monthlyInvestment,
            range = 500.0..100000.0,
            onValueChange = onMonthlyChange,
            formattedText = currencyFormat.format(monthlyInvestment)
        )

        SliderInputGroup(
            label = "Expected Annual Return (PA %)",
            value = rate,
            range = 2.0..30.0,
            onValueChange = onRateChange,
            formattedText = String.format(Locale.getDefault(), "%.1f %%", rate)
        )

        SliderInputGroup(
            label = "Duration Timeframe",
            value = duration.toDouble(),
            range = 1.0..40.0,
            onValueChange = { onDurationChange(it.toInt()) },
            formattedText = "$duration Years"
        )
    }
}

// --- 3. SWP Tab UI ---
@Composable
fun SwpCalculatorTab(
    initial: Double,
    onInitialChange: (Double) -> Unit,
    withdrawal: Double,
    onWithdrawalChange: (Double) -> Unit,
    rate: Double,
    onRateChange: (Double) -> Unit,
    duration: Int,
    onDurationChange: (Int) -> Unit,
    currencyFormat: NumberFormat
) {
    val result = remember(initial, withdrawal, rate, duration) {
        FinanceCalculator.calculateSwp(initial, withdrawal, rate, duration)
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        CalculatorOutputCard(
            title = "Remaining Investment Balance Status",
            mainVal = currencyFormat.format(result.remainingCorpus),
            detailsContent = {
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Total Withdrawals Secured", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                            Text(currencyFormat.format(result.totalWithdrawn), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Sustainability Status", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                            Text(
                                text = if (result.isSustainableForever) "Sustainable Forever ∞" else "Sustains ${result.sustainabilityMonths} Months",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (result.isSustainableForever) Emerald80 else Gold80
                            )
                        }
                    }
                }
            }
        )

        SliderInputGroup(
            label = "Initial Lump Lump Sum Value",
            value = initial,
            range = 50000.0..10000000.0,
            onValueChange = onInitialChange,
            formattedText = currencyFormat.format(initial)
        )

        SliderInputGroup(
            label = "Monthly Pension Withdrawal Amount",
            value = withdrawal,
            range = 1000.0..100000.0,
            onValueChange = onWithdrawalChange,
            formattedText = currencyFormat.format(withdrawal)
        )

        SliderInputGroup(
            label = "Estimated Annual Growth %",
            value = rate,
            range = 2.0..25.0,
            onValueChange = onRateChange,
            formattedText = String.format(Locale.getDefault(), "%.1f %%", rate)
        )

        SliderInputGroup(
            label = "Duration (Simulation Terms)",
            value = duration.toDouble(),
            range = 1.0..30.0,
            onValueChange = { onDurationChange(it.toInt()) },
            formattedText = "$duration Years"
        )
    }
}

// --- 4. Lumpsum Tab UI ---
@Composable
fun LumpsumCalculatorTab(
    amount: Double,
    onAmountChange: (Double) -> Unit,
    rate: Double,
    onRateChange: (Double) -> Unit,
    duration: Int,
    onDurationChange: (Int) -> Unit,
    currencyFormat: NumberFormat
) {
    val result = remember(amount, rate, duration) {
        FinanceCalculator.calculateLumpsum(amount, rate, duration)
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        CalculatorOutputCard(
            title = "Total Value At Maturity Time",
            mainVal = currencyFormat.format(result.futureValue),
            detailsContent = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Capital Deposited", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                        Text(currencyFormat.format(amount), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Maturity Gains", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                        Text(currencyFormat.format(result.profit), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Emerald80)
                    }
                }
            }
        )

        SliderInputGroup(
            label = "Lump Sum Deposit Capital",
            value = amount,
            range = 5000.0..5000000.0,
            onValueChange = onAmountChange,
            formattedText = currencyFormat.format(amount)
        )

        SliderInputGroup(
            label = "Expected Returns P.A. %",
            value = rate,
            range = 2.0..30.0,
            onValueChange = onRateChange,
            formattedText = String.format(Locale.getDefault(), "%.1f %%", rate)
        )

        SliderInputGroup(
            label = "Compounding Years Range",
            value = duration.toDouble(),
            range = 1.0..40.0,
            onValueChange = { onDurationChange(it.toInt()) },
            formattedText = "$duration Years"
        )
    }
}

// --- Common UI Components for Calculators ---
@Composable
fun CalculatorOutputCard(
    title: String,
    mainVal: String,
    detailsContent: @Composable () -> Unit
) {
    val gradientBrush = androidx.compose.ui.graphics.Brush.linearGradient(
        colors = listOf(ProfPrimary, ProfGradientEnd)
    )
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, shape = RoundedCornerShape(24.dp))
            .background(gradientBrush, shape = RoundedCornerShape(24.dp)),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Text(
                text = title.uppercase(Locale.getDefault()),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.8f),
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = mainVal,
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                color = Color.White
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color.White.copy(alpha = 0.15f))
            detailsContent()
        }
    }
}

@Composable
fun SliderInputGroup(
    label: String,
    value: Double,
    range: ClosedRange<Double>,
    onValueChange: (Double) -> Unit,
    formattedText: String,
    stepSize: Double? = null
) {
    var showDialog by remember { mutableStateOf(false) }
    var tempText by remember { mutableStateOf("") }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Enter $label", fontSize = 18.sp, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = tempText,
                    onValueChange = { tempText = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    label = { Text("Value") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ProfPrimary,
                        cursorColor = ProfPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsed = tempText.toDoubleOrNull()
                    if (parsed != null) {
                        onValueChange(parsed.coerceIn(range.start, range.endInclusive))
                    }
                    showDialog = false
                }) {
                    Text("Confirm", color = ProfPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurface)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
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
                    .clickable { 
                        tempText = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
                        showDialog = true 
                    }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = ProfPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formattedText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Slider(
                value = value.toFloat(),
                onValueChange = { onValueChange(it.toDouble()) },
                valueRange = range.start.toFloat()..range.endInclusive.toFloat(),
                colors = SliderDefaults.colors(
                    activeTrackColor = ProfPrimary,
                    inactiveTrackColor = ProfPillBg,
                    thumbColor = ProfPrimary
                )
            )
        }
    }
}
