package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class LoanViewModel(private val repository: LoanRepository) : ViewModel() {

    // --- Search & Filter Queries ---
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedStatus = MutableStateFlow("ACTIVE") // ACTIVE, ARCHIVED
    val selectedStatus = _selectedStatus.asStateFlow()

    // --- Sync State ---
    val syncState = repository.syncState

    // --- Load Loans Reactively ---
    @OptIn(ExperimentalCoroutinesApi::class)
    val loansList: StateFlow<List<LoanEntity>> = combine(_selectedStatus, _searchQuery) { status, query ->
        Pair(status, query)
    }.flatMapLatest { (status, query) ->
        if (query.isBlank()) {
            repository.getLoans(status)
        } else {
            // Filter by search query in the state or DAO
            repository.searchLoans(query).map { list ->
                list.filter { it.status == status }
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // All active loans for general calculation
    val activeLoansList: StateFlow<List<LoanEntity>> = repository.getLoans("ACTIVE")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val archivedLoansList: StateFlow<List<LoanEntity>> = repository.getLoans("ARCHIVED")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // All payments across all active loans (used to compute total interest paid so far)
    val allPayments: StateFlow<List<PaymentEntity>> = repository.getAllPayments()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // --- Selected Loan Details & Payments ---
    private val _selectedLoanId = MutableStateFlow<Long?>(null)
    val selectedLoanId = _selectedLoanId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedLoan: StateFlow<LoanEntity?> = _selectedLoanId.flatMapLatest { id ->
        if (id != null) repository.getLoanByIdFlow(id) else flowOf(null)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val paymentsForSelectedLoan: StateFlow<List<PaymentEntity>> = _selectedLoanId.flatMapLatest { id ->
        if (id != null) repository.getPayments(id) else flowOf(emptyList())
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val documentsForSelectedLoan: StateFlow<List<DocumentEntity>> = _selectedLoanId.flatMapLatest { id ->
        if (id != null) repository.getDocuments(id) else flowOf(emptyList())
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // --- Calculations summaries ---
    val dashboardCalculations = combine(activeLoansList, allPayments) { loans, payments ->
        var totalBorrowed = 0.0
        var totalInterestPaid = 0.0
        var totalPrincipalPaid = 0.0
        var outstandingPrincipal = 0.0

        for (loan in loans) {
            totalBorrowed += loan.amount
            // Calculate interest items for this loan
            val loanPayments = payments.filter { it.loanId == loan.id }
            val summary = FinanceCalculator.calculateInterestSummary(loan, loanPayments)
            totalInterestPaid += summary.totalInterestPaid
            outstandingPrincipal += summary.outstandingPrincipal
        }

        DashboardSummary(
            totalActiveLoans = loans.size,
            totalBorrowedAmount = totalBorrowed,
            totalInterestPaid = totalInterestPaid,
            outstandingPrincipal = outstandingPrincipal
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardSummary(0, 0.0, 0.0, 0.0)
    )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setStatusFilter(status: String) {
        _selectedStatus.value = status
    }

    fun selectLoan(id: Long?) {
        _selectedLoanId.value = id
    }

    // --- CRUD Actions ---
    fun addLoan(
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
        compoundFrequency: String,
        onSuccess: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val loan = LoanEntity(
                name = name,
                type = type,
                lenderName = lenderName,
                amount = amount,
                interestRate = interestRate,
                loanDate = loanDate,
                dueDate = dueDate,
                notes = notes,
                status = "ACTIVE",
                loanSourceType = loanSourceType,
                interestFrequency = interestFrequency,
                interestType = interestType,
                compoundFrequency = compoundFrequency
            )
            val newId = repository.createLoan(loan)
            onSuccess(newId)
        }
    }

    fun updateLoan(
        id: Long,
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
        compoundFrequency: String,
        status: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val existing = repository.getLoanById(id)
            if (existing != null) {
                val updated = existing.copy(
                    name = name,
                    type = type,
                    lenderName = lenderName,
                    amount = amount,
                    interestRate = interestRate,
                    loanDate = loanDate,
                    dueDate = dueDate,
                    notes = notes,
                    status = status,
                    updatedDate = System.currentTimeMillis(),
                    loanSourceType = loanSourceType,
                    interestFrequency = interestFrequency,
                    interestType = interestType,
                    compoundFrequency = compoundFrequency
                )
                repository.updateLoan(updated)
                onSuccess()
            }
        }
    }

    fun archiveLoan(id: Long) {
        viewModelScope.launch {
            repository.archiveLoan(id)
            // Immediately stop all active notifications upon archiving a loan
            com.example.notification.NotificationHelper.cancelLoanNotifications(
                com.example.LoanBookApp.instance,
                id
            )
        }
    }

    fun restoreLoan(id: Long) {
        viewModelScope.launch {
            repository.restoreLoan(id)
        }
    }

    fun deleteLoan(loan: LoanEntity, onDeleteComplete: () -> Unit) {
        viewModelScope.launch {
            repository.deleteLoanAndPayments(loan)
            onDeleteComplete()
        }
    }

    // --- Payments ---
    fun addPayment(loanId: Long, amount: Double, paymentType: String, notes: String, paymentDate: Long) {
        viewModelScope.launch {
            val payment = PaymentEntity(
                loanId = loanId,
                amount = amount,
                paymentDate = paymentDate,
                notes = notes,
                paymentType = paymentType
            )
            repository.addPayment(payment)
            // Immediately stop daily reminders when payment is recorded
            com.example.notification.NotificationHelper.cancelLoanNotifications(
                com.example.LoanBookApp.instance,
                loanId
            )
        }
    }

    fun deletePayment(payment: PaymentEntity) {
        viewModelScope.launch {
            repository.removePayment(payment)
        }
    }

    // --- Documents ---
    fun addDocument(loanId: Long, filePath: String, fileName: String, fileType: String) {
        viewModelScope.launch {
            val doc = DocumentEntity(
                loanId = loanId,
                filePath = filePath,
                fileName = fileName,
                fileType = fileType,
                addedDate = System.currentTimeMillis()
            )
            repository.saveDocument(doc)
        }
    }

    fun deleteDocument(document: DocumentEntity) {
        viewModelScope.launch {
            repository.deleteDocument(document)
        }
    }

    fun triggerCloudSync() {
        viewModelScope.launch {
            repository.forceManualSync()
        }
    }
}

data class DashboardSummary(
    val totalActiveLoans: Int,
    val totalBorrowedAmount: Double,
    val totalInterestPaid: Double,
    val outstandingPrincipal: Double
)

class LoanViewModelFactory(private val repository: LoanRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LoanViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return LoanViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
