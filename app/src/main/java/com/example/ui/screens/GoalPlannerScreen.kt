package com.example.ui.screens

import android.app.DatePickerDialog
import android.widget.Toast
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GoalEntity
import com.example.ui.theme.*
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalPlannerScreen(
    goals: List<List<GoalEntity>>, // Flat array wrapped for safety or direct List
    goalsDirect: List<GoalEntity>,
    onBack: () -> Unit,
    onAddGoal: (name: String, category: String, target: Double, date: Long, current: Double) -> Unit,
    onUpdateSavings: (GoalEntity, Double) -> Unit,
    onDeleteGoal: (GoalEntity) -> Unit,
    calculateSavingsNeeded: (GoalEntity) -> Double,
    calculateForecast: (GoalEntity) -> String
) {
    val context = LocalContext.current
    val indFormat = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply { maximumFractionDigits = 0 } }
    val sdf = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    var showAddForm by remember { mutableStateOf(false) }

    // Forms states
    var gName by remember { mutableStateOf("") }
    var gCategory by remember { mutableStateOf("EMERGENCY_FUND") }
    var gTarget by remember { mutableStateOf("") }
    var gCurrent by remember { mutableStateOf("") }
    var gTargetDate by remember { mutableStateOf(System.currentTimeMillis() + (365L * 24 * 60 * 60 * 1000)) } // Default +1 year
    var expandedCat by remember { mutableStateOf(false) }

    val categories = listOf(
        "EMERGENCY_FUND",
        "BIKE_PURCHASE",
        "CAR_PURCHASE",
        "HOUSE_DOWN_PAYMENT",
        "EDUCATION_FUND",
        "OTHER"
    )

    val categoryLabels = mapOf(
        "EMERGENCY_FUND" to "Emergency Fund",
        "BIKE_PURCHASE" to "Bike Purchase",
        "CAR_PURCHASE" to "Car Purchase",
        "HOUSE_DOWN_PAYMENT" to "House Down Payment",
        "EDUCATION_FUND" to "Education Fund",
        "OTHER" to "Custom Goal"
    )

    val datePickerDialog = DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val cal = Calendar.getInstance()
            cal.set(year, month, dayOfMonth)
            gTargetDate = cal.timeInMillis
        },
        Calendar.getInstance().get(Calendar.YEAR) + 1,
        Calendar.getInstance().get(Calendar.MONTH),
        Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = "Savings Goals Planner", fontWeight = FontWeight.Black, fontSize = 20.sp) },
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Expandable Add Savings Goal Header Card
            item {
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
                                .clickable { showAddForm = !showAddForm },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Savings, contentDescription = "Savings Goal", tint = ProfPrimary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("Add Savings Goal Target", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                            }
                            Icon(
                                imageVector = if (showAddForm) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Expand info",
                                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                            )
                        }

                        AnimatedVisibility(
                            visible = showAddForm,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Form Fields
                                OutlinedTextField(
                                    value = gName,
                                    onValueChange = { gName = it },
                                    placeholder = { Text("Goal Title (e.g. Dream House)") },
                                    shape = RoundedCornerShape(8.dp),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                                        focusedContainerColor = MaterialTheme.colorScheme.background,
                                        unfocusedBorderColor = Color.Transparent
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("goal_title_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedTextField(
                                        value = gTarget,
                                        onValueChange = { gTarget = it },
                                        placeholder = { Text("Target Amount ₹") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(8.dp),
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            unfocusedContainerColor = MaterialTheme.colorScheme.background,
                                            focusedContainerColor = MaterialTheme.colorScheme.background,
                                            unfocusedBorderColor = Color.Transparent
                                        ),
                                        modifier = Modifier
                                            .weight(1.0f)
                                            .testTag("goal_target_input")
                                    )

                                    OutlinedTextField(
                                        value = gCurrent,
                                        onValueChange = { gCurrent = it },
                                        placeholder = { Text("Initial Saved ₹") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(8.dp),
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            unfocusedContainerColor = MaterialTheme.colorScheme.background,
                                            focusedContainerColor = MaterialTheme.colorScheme.background,
                                            unfocusedBorderColor = Color.Transparent
                                        ),
                                        modifier = Modifier
                                            .weight(1.0f)
                                            .testTag("goal_saved_input")
                                    )
                                }

                                // Category selection Box and Dropdown
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.background)
                                        .clickable { expandedCat = true }
                                        .padding(horizontal = 12.dp, vertical = 14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            categoryLabels[gCategory] ?: gCategory,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = "Dropdown")
                                    }

                                    DropdownMenu(
                                        expanded = expandedCat,
                                        onDismissRequest = { expandedCat = false }
                                    ) {
                                        categories.forEach { cat ->
                                            DropdownMenuItem(
                                                text = { Text(categoryLabels[cat] ?: cat, fontWeight = FontWeight.Bold) },
                                                onClick = {
                                                    gCategory = cat
                                                    expandedCat = false
                                                }
                                            )
                                        }
                                    }
                                }

                                // Target Date DatePicker triggering Box
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.background)
                                        .clickable { datePickerDialog.show() }
                                        .padding(12.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.DateRange, contentDescription = "Date picker", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Target Date: ${sdf.format(Date(gTargetDate))}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                Button(
                                    onClick = {
                                        val tgt = gTarget.toDoubleOrNull() ?: 0.0
                                        val cur = gCurrent.toDoubleOrNull() ?: 0.0
                                        if (gName.isNotBlank() && tgt > 0) {
                                            onAddGoal(gName.trim(), gCategory, tgt, gTargetDate, cur)
                                            gName = ""
                                            gTarget = ""
                                            gCurrent = ""
                                            showAddForm = false
                                            Toast.makeText(context, "Savings Target Created!", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "Goal name and targets must be filled.", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ProfPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("submit_goal_button")
                                ) {
                                    Text("Establish Savings Goal", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Goals registries
            item {
                Text(
                    text = "Your Target Targets",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (goalsDirect.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Savings, contentDescription = "No goals", modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.15f))
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("No Savings Goals Configured", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Setup Emergency funds, down payments, or purchases.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f))
                        }
                    }
                }
            } else {
                items(goalsDirect, key = { it.id }) { goal ->
                    GoalPlanningItem(
                        goal = goal,
                        currencyFormat = indFormat,
                        sdf = sdf,
                        calculateSavingsNeeded = calculateSavingsNeeded,
                        calculateForecast = calculateForecast,
                        onUpdateSavings = { onUpdateSavings(goal, it) },
                        onDelete = { onDeleteGoal(goal) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(48.dp))
            }
        }
    }
}

@Composable
fun GoalPlanningItem(
    goal: GoalEntity,
    currencyFormat: NumberFormat,
    sdf: SimpleDateFormat,
    calculateSavingsNeeded: (GoalEntity) -> Double,
    calculateForecast: (GoalEntity) -> String,
    onUpdateSavings: (Double) -> Unit,
    onDelete: () -> Unit
) {
    val progress = remember(goal) {
        if (goal.targetAmount > 0) {
            (goal.currentSaved / goal.targetAmount).coerceIn(0.0, 1.0)
        } else 0.0
    }

    val progressPercent = (progress * 100).toInt()
    val monthlyNeeded = calculateSavingsNeeded(goal)
    val forecast = calculateForecast(goal)

    var showIncrementDialog by remember { mutableStateOf(false) }
    var savingsAddAmount by remember { mutableStateOf("") }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("savings_goal_item")
            .shadow(2.dp, shape = RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Header: title, category labels, delete action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(goal.name, fontWeight = FontWeight.Black, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        text = goal.category.replace("_", " "),
                        fontSize = 10.sp,
                        color = ProfPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showIncrementDialog = true }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Add, contentDescription = "Add savings", tint = ProfPrimary)
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete savings target", tint = RedAccent.copy(alpha = 0.7f))
                    }
                }
            }

            // Progress Metrics Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text("Saved Status", fontSize = 10.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f))
                    Text(
                        text = "${currencyFormat.format(goal.currentSaved)} / ${currencyFormat.format(goal.targetAmount)}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Text("$progressPercent%", fontWeight = FontWeight.Black, fontSize = 16.sp, color = Emerald45)
            }

            // Progress Bar representing saved target
            LinearProgressIndicator(
                progress = progress.toFloat(),
                color = ProfPrimary,
                trackColor = ProfPillBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )

            // Monthly calculation and forecasted completes
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(ProfPillBg.copy(alpha = 0.5f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Monthly Savings Needed:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                    Text(
                        text = if (monthlyNeeded > 0) "${currencyFormat.format(monthlyNeeded)} / mo" else "Completed! 🎉",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (monthlyNeeded > 0) ProfPrimary else Emerald45
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Completion Forecast:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                    Text(forecast, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onBackground)
                }
            }
        }
    }

    if (showIncrementDialog) {
        AlertDialog(
            onDismissRequest = { showIncrementDialog = false },
            title = { Text("Log Savings Deposit", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Add money to your savings goal: '${goal.name}'.")
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = savingsAddAmount,
                        onValueChange = { savingsAddAmount = it },
                        placeholder = { Text("Amount ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val ad = savingsAddAmount.toDoubleOrNull() ?: 0.0
                        if (ad > 0) {
                            onUpdateSavings(goal.currentSaved + ad)
                            showIncrementDialog = false
                            savingsAddAmount = ""
                        }
                    }
                ) {
                    Text("Confirm Deposit", fontWeight = FontWeight.Bold, color = ProfPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showIncrementDialog = false }) {
                    Text("Cancel")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp)
        )
    }
}
