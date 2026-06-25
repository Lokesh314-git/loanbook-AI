package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.example.data.FinanceCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class CalculatorViewModel : ViewModel() {

    // --- Tab Selection ---
    private val _selectedTab = MutableStateFlow(0) // 0: EMI, 1: SIP, 2: SWP, 3: Lumpsum
    val selectedTab = _selectedTab.asStateFlow()

    fun selectTab(index: Int) {
        _selectedTab.value = index
    }

    // --- EMI Calculator State ---
    val emiPrincipal = MutableStateFlow(1000.0)
    val emiRate = MutableStateFlow(12.0)
    val emiTenure = MutableStateFlow(12) // Months

    // --- SIP Calculator State ---
    val sipMonthly = MutableStateFlow(5000.0)
    val sipRate = MutableStateFlow(12.0)
    val sipDuration = MutableStateFlow(10) // Years

    // --- SWP Calculator State ---
    val swpInitial = MutableStateFlow(500000.0)
    val swpWithdrawal = MutableStateFlow(4000.0)
    val swpRate = MutableStateFlow(8.0)
    val swpDuration = MutableStateFlow(15) // Years

    // --- Lumpsum Calculator State ---
    val lumpsumAmount = MutableStateFlow(50000.0)
    val lumpsumRate = MutableStateFlow(12.0)
    val lumpsumDuration = MutableStateFlow(10) // Years
}
