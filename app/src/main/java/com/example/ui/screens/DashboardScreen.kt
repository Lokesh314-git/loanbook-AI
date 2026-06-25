package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LoanEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.DashboardSummary
import com.example.data.SyncState
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    userEmail: String,
    userName: String,
    summary: DashboardSummary,
    syncState: SyncState,
    loanList: List<LoanEntity>,
    selectedStatus: String,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onStatusChange: (String) -> Unit,
    onSelectLoan: (Long) -> Unit,
    onAddLoanClick: () -> Unit,
    onCalculatorsClick: () -> Unit,
    onGoalsClick: () -> Unit,
    onAiClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onManualSyncClick: () -> Unit
) {
    val indianCurrencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 0
    }

    var showCompanyDetails by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    if (showCompanyDetails) {
        AlertDialog(
            onDismissRequest = { showCompanyDetails = false },
            title = { Text("Meet the Developers", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(text = "Lokesh A & Aravindh V", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))

                    Text(text = "We are currently pursuing our third year of Bachelor of Science in Computer Science with a specialization in Artificial Intelligence and Machine Learning (B.Sc. CS - AI and ML) at Takshashila University under the FacePrep Campus in Ongur.")
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(text = "We are passionate about leveraging technology to solve real-world problems and creating innovative solutions through AI and Machine Learning. With a strong interest in continuous learning and technological advancement, we strive to enhance our skills and contribute to meaningful projects that make a positive impact.")
                }
            },
            confirmButton = {
                TextButton(onClick = { showCompanyDetails = false }) {
                    Text("Close")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            LargeTopAppBar(
                navigationIcon = {
                    IconButton(onClick = { showCompanyDetails = true }) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.background)
                                .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "AL",
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp,
                                    letterSpacing = 0.5.sp
                                )
                            }
                        }
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Welcome, $userName",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CloudQueue,
                                contentDescription = "Sync",
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = when (syncState) {
                                    is SyncState.Syncing -> "Syncing data..."
                                    is SyncState.Synced -> "Synced to Cloud Secure"
                                    is SyncState.Error -> "Offline Cache Active"
                                    else -> "Idle"
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onManualSyncClick) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Sync Cache",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    val initials = remember(userName) {
                        userName.trim().split("\\s+".toRegex())
                            .filter { it.isNotEmpty() }
                            .map { it[0].uppercaseChar() }
                            .take(2)
                            .joinToString("")
                            .ifEmpty { "AK" }
                    }
                    Box(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(ProfPillBg)
                            .clickable { onSettingsClick() }
                            .shadow(1.dp, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = ProfPillText
                        )
                    }
                },
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddLoanClick,
                containerColor = ProfBlueBg,
                contentColor = ProfBlueText,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .padding(8.dp)
                    .testTag("add_loan_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Loan")
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Metrics Panel (Cards Showcase)
            item {
                MetricsPanel(summary = summary, currencyFormat = indianCurrencyFormat)
            }

            // Quick Actions Horizontal Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionCard(
                        title = "Calculators",
                        icon = Icons.Default.Calculate,
                        themeColor = Gold40,
                        modifier = Modifier.weight(1f),
                        onClick = onCalculatorsClick
                    )
                    QuickActionCard(
                        title = "Savings Goals",
                        icon = Icons.Default.WorkspacePremium,
                        themeColor = BlueAccent,
                        modifier = Modifier.weight(1f),
                        onClick = onGoalsClick
                    )
                }
            }

            item {
                QuickActionCard(
                    title = "LoanBook AI",
                    icon = Icons.Default.SmartToy,
                    themeColor = ProfPrimary,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onAiClick
                )
            }

            // Loans Composition visual donut chart
            if (loanList.isNotEmpty() && selectedStatus == "ACTIVE") {
                item {
                    CompositionCard(loanList = loanList)
                }
            }

            // Loans Directory Header and Tabs Switcher
            item {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Loans Registry",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        // Status Toggles
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(2.dp)
                        ) {
                            StatusToggleButton(
                                text = "Active",
                                selected = selectedStatus == "ACTIVE",
                                onClick = { onStatusChange("ACTIVE") }
                            )
                            StatusToggleButton(
                                text = "Archived",
                                selected = selectedStatus == "ARCHIVED",
                                onClick = { onStatusChange("ARCHIVED") }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Text Field search search component
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search by name or lender...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("loan_search_bar"),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedBorderColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f)
                        )
                    )
                }
            }

            // Loans Dynamic Directory Builder
            if (loanList.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = if (selectedStatus == "ACTIVE") Icons.Default.HourglassEmpty else Icons.Default.Archive,
                                contentDescription = "No loans",
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.15f)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = if (selectedStatus == "ACTIVE") "No Active Loans Found" else "No Completed Loans Archived",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (selectedStatus == "ACTIVE") "Tap the '+' FAB below to initialize a loan ledger." else "Closed loans will show up here.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f)
                            )
                        }
                    }
                }
            } else {
                items(loanList, key = { it.id }) { loan ->
                    LoanRegistryRow(
                        loan = loan,
                        currencyFormat = indianCurrencyFormat,
                        onClick = { onSelectLoan(loan.id) }
                    )
                }
                item {
                    Spacer(modifier = Modifier.height(48.dp))
                }
            }
        }
    }
}

@Composable
fun MetricsPanel(summary: DashboardSummary, currencyFormat: NumberFormat) {
    val gradientBrush = Brush.linearGradient(
        colors = listOf(ProfPrimary, ProfGradientEnd),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent
        ),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, shape = RoundedCornerShape(24.dp))
            .background(gradientBrush, shape = RoundedCornerShape(24.dp)),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
    ) {
        Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))) {
            // Stylized background blur overlay
            Canvas(
                modifier = Modifier
                    .size(150.dp)
                    .align(Alignment.TopEnd)
                    .offset(x = 30.dp, y = (-30).dp)
            ) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = size.width / 2
                )
            }
            
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = "TOTAL ACTIVE BORROWED",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.8f),
                    letterSpacing = 1.2.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = currencyFormat.format(summary.totalBorrowedAmount),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp), color = Color.White.copy(alpha = 0.15f))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Total Interest",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = currencyFormat.format(summary.totalInterestPaid),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = GoldAccent
                        )
                    }

                    Column(modifier = Modifier.weight(1.3f)) {
                        Text(
                            text = "Outstanding Principal",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = currencyFormat.format(summary.outstandingPrincipal),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    Column(modifier = Modifier.width(IntrinsicSize.Min), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Loans",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .background(Color.White.copy(alpha = 0.2f), shape = CircleShape)
                                .padding(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = summary.totalActiveLoans.toString(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuickActionCard(
    title: String,
    icon: ImageVector,
    themeColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val iconBg = themeColor.copy(alpha = 0.12f)
    val iconTint = themeColor
    
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
        modifier = modifier.shadow(2.dp, shape = RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(iconBg)
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun StatusToggleButton(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) ProfPillBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) ProfPillText else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )
    }
}

@Composable
fun CompositionCard(loanList: List<LoanEntity>) {
    val compositionMap = loanList.groupBy { it.type }.mapValues { entry ->
        entry.value.sumOf { it.amount }
    }
    val totalAmount = compositionMap.values.sum()

    val colorsMap = mapOf(
        "GOLD" to Emerald40,
        "PERSONAL" to Gold40,
        "VEHICLE" to BlueAccent,
        "EDUCATION" to PurpleAccent,
        "BUSINESS" to RedAccent,
        "OTHER" to Slate40
    )

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Interactive Donut Chart Canvas
            Canvas(
                modifier = Modifier
                    .size(92.dp)
                    .padding(8.dp)
            ) {
                var startAngle = -90f
                compositionMap.forEach { (type, amount) ->
                    val sweepAngle = ((amount / totalAmount) * 360f).toFloat()
                    val color = colorsMap[type] ?: Slate40
                    drawArc(
                        color = color,
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        size = Size(size.width, size.height),
                        style = Stroke(width = 16f, cap = StrokeCap.Round)
                    )
                    startAngle += sweepAngle
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text("Distribution", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(4.dp))
                
                // Display up to 3 major types
                compositionMap.entries.sortedByDescending { it.value }.take(3).forEach { (type, amount) ->
                    val percent = ((amount / totalAmount) * 100).toInt()
                    val color = colorsMap[type] ?: Slate40
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${type.replace("_", " ")} ($percent%)",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LoanRegistryRow(
    loan: LoanEntity,
    currencyFormat: NumberFormat,
    onClick: () -> Unit
) {
    val dateText = remember(loan.loanDate) {
        val formatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        formatter.format(Date(loan.loanDate))
    }

    val typeColor = when (loan.type) {
        "GOLD" -> Emerald40
        "PERSONAL" -> Gold40
        "VEHICLE" -> BlueAccent
        "EDUCATION" -> PurpleAccent
        "BUSINESS" -> RedAccent
        else -> Slate40
    }
    val isBankLoan = loan.loanSourceType.trim().equals("bank", ignoreCase = true)
    val isDailyLoan = !isBankLoan && loan.interestFrequency.trim().equals("daily", ignoreCase = true)
    val interestLabel = when {
        isBankLoan && loan.interestType.trim().equals("compound", ignoreCase = true) -> "Compound (${loan.compoundFrequency})"
        isBankLoan -> "Simple"
        isDailyLoan -> "Daily"
        else -> "Monthly"
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, ProfCardBorder.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("loan_item_row")
            .shadow(1.dp, shape = RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Type color Accent Pillar
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(typeColor)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = loan.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .background(typeColor.copy(alpha = 0.1f), shape = RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = loan.type,
                            fontSize = 9.sp,
                            color = typeColor,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${loan.lenderName} • Issued on $dateText",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = currencyFormat.format(loan.amount),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${loan.interestRate}% $interestLabel",
                    fontSize = 11.sp,
                    color = Emerald45,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
val Emerald45 = Color(0xFF00AA44)
