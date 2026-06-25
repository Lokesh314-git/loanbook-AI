package com.example.data

import android.util.Log
import com.example.LoanBookApp
import com.example.notification.NotificationHelper
import com.example.ui.theme.ThemeHelper
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

sealed class SyncState {
    object Idle : SyncState()
    object Syncing : SyncState()
    object Synced : SyncState()
    data class Error(val message: String) : SyncState()
}

class LoanRepository(private val db: AppDatabase) {
    companion object {
        private const val TAG = "LoanRepository"
        private const val USERS_COLLECTION = "users"
        private const val SETTINGS_COLLECTION = "settings"
        private const val SETTINGS_DOC_ID = "main"
        private const val TEST_COLLECTION = "test"
        private const val TEST_DOC_ID = "connection_test"
        private const val ARCHIVED_LOANS_COLLECTION = "archived_loans"
    }

    val userProfileDao = db.userProfileDao()
    val loanDao = db.loanDao()
    val paymentDao = db.paymentDao()
    val goalDao = db.goalDao()
    val documentDao = db.documentDao()

    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _syncState = MutableStateFlow<SyncState>(SyncState.Synced)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private fun getFirestore(): FirebaseFirestore? {
        return try {
            FirebaseFirestore.getInstance()
        } catch (e: Exception) {
            Log.e(TAG, "Firestore instance unavailable", e)
            null
        }
    }

    private fun currentFirebaseUid(): String? {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        Log.d(TAG, "Firebase currentUser uid=${uid ?: "null"}")
        return uid
    }

    private suspend fun requireAuthenticatedUid(): String {
        return currentFirebaseUid()
            ?: throw IllegalStateException("FirebaseAuth currentUser is null; Firestore write cannot continue")
    }

    private suspend fun <T> awaitFirestoreTask(
        label: String,
        taskProvider: () -> com.google.android.gms.tasks.Task<T>
    ): T {
        return try {
            com.google.android.gms.tasks.Tasks.await(taskProvider())
        } catch (e: Exception) {
            Log.e(TAG, label, e)
            throw e
        }
    }

    private fun profileMap(profile: UserProfile): Map<String, Any?> {
        return mapOf(
            "uid" to profile.uid,
            "name" to profile.name,
            "email" to profile.email,
            "photoUrl" to profile.photoUrl,
            "isProfileCompleted" to profile.isProfileCompleted,
            "createdAt" to profile.createdAt,
            "lastLogin" to profile.lastLogin,
            "pinLock" to profile.pinLock,
            "biometricEnabled" to profile.biometricEnabled
        )
    }

    private fun settingsMap(profile: UserProfile): Map<String, Any?> {
        return try {
            val context = LoanBookApp.instance
            val reminderTime = NotificationHelper.getReminderTime(context)
            mapOf(
                "uid" to profile.uid,
                "pinLock" to profile.pinLock,
                "biometricEnabled" to profile.biometricEnabled,
                "themeMode" to ThemeHelper.getThemeMode(),
                "notificationsEnabled" to NotificationHelper.isNotificationsEnabled(context),
                "loanNotificationsEnabled" to NotificationHelper.isLoanNotificationsEnabled(context),
                "goalNotificationsEnabled" to NotificationHelper.isGoalNotificationsEnabled(context),
                "overdueNotificationsEnabled" to NotificationHelper.isOverdueNotificationsEnabled(context),
                "reminderHour" to reminderTime.first,
                "reminderMinute" to reminderTime.second,
                "updatedAt" to System.currentTimeMillis()
            )
        } catch (e: Exception) {
            Log.w(TAG, "Falling back to minimal settings snapshot", e)
            mapOf(
                "uid" to profile.uid,
                "pinLock" to profile.pinLock,
                "biometricEnabled" to profile.biometricEnabled,
                "updatedAt" to System.currentTimeMillis()
            )
        }
    }

    private fun loanMap(loan: LoanEntity): Map<String, Any?> {
        return mapOf(
            "id" to loan.id,
            "userUid" to loan.userUid,
            "name" to loan.name,
            "type" to loan.type,
            "lenderName" to loan.lenderName,
            "amount" to loan.amount,
            "interestRate" to loan.interestRate,
            "loanDate" to loan.loanDate,
            "dueDate" to loan.dueDate,
            "notes" to loan.notes,
            "status" to loan.status,
            "createdDate" to loan.createdDate,
            "updatedDate" to loan.updatedDate,
            "loanSourceType" to loan.loanSourceType,
            "interestType" to loan.interestType,
            "compoundFrequency" to loan.compoundFrequency,
            "interestFrequency" to loan.interestFrequency,
            "monthlyInterest" to loan.monthlyInterest,
            "dailyInterest" to loan.dailyInterest,
            "remainingPrincipal" to loan.remainingPrincipal,
            "lastPaidMonth" to loan.lastPaidMonth
        )
    }

    private fun paymentMap(payment: PaymentEntity): Map<String, Any?> {
        return mapOf(
            "id" to payment.id,
            "userUid" to payment.userUid,
            "loanId" to payment.loanId,
            "amount" to payment.amount,
            "paymentDate" to payment.paymentDate,
            "notes" to payment.notes,
            "paymentType" to payment.paymentType
        )
    }

    private fun goalMap(goal: GoalEntity): Map<String, Any?> {
        return mapOf(
            "id" to goal.id,
            "userUid" to goal.userUid,
            "name" to goal.name,
            "category" to goal.category,
            "targetAmount" to goal.targetAmount,
            "targetDate" to goal.targetDate,
            "currentSaved" to goal.currentSaved,
            "createdDate" to goal.createdDate
        )
    }

    private fun documentMap(document: DocumentEntity): Map<String, Any?> {
        return mapOf(
            "id" to document.id,
            "userUid" to document.userUid,
            "loanId" to document.loanId,
            "filePath" to document.filePath,
            "fileName" to document.fileName,
            "fileType" to document.fileType,
            "addedDate" to document.addedDate
        )
    }

    private suspend fun syncProfileToFirestore(profile: UserProfile, uid: String) {
        val dbF = getFirestore() ?: return
        val userDoc = dbF.collection(USERS_COLLECTION).document(uid)
        awaitFirestoreTask("Firestore profile write failed for uid=$uid") {
            userDoc.set(profileMap(profile), SetOptions.merge())
        }
        awaitFirestoreTask("Firestore settings write failed for uid=$uid") {
            userDoc.collection(SETTINGS_COLLECTION).document(SETTINGS_DOC_ID)
                .set(settingsMap(profile), SetOptions.merge())
        }
    }

    private suspend fun syncLoanToFirestore(loan: LoanEntity, uid: String) {
        val dbF = getFirestore() ?: return
        val loanDoc = dbF.collection(USERS_COLLECTION).document(uid)
            .collection("loans").document(loan.id.toString())
        awaitFirestoreTask("Firestore loan write failed for loanId=${loan.id}") {
            loanDoc.set(loanMap(loan), SetOptions.merge())
        }

        val archivedDoc = dbF.collection(USERS_COLLECTION).document(uid)
            .collection(ARCHIVED_LOANS_COLLECTION).document(loan.id.toString())
        if (loan.status == "ARCHIVED") {
            awaitFirestoreTask("Firestore archived loan write failed for loanId=${loan.id}") {
                archivedDoc.set(loanMap(loan), SetOptions.merge())
            }
        } else {
            awaitFirestoreTask("Firestore archived loan delete failed for loanId=${loan.id}") {
                archivedDoc.delete()
            }
        }
    }

    private suspend fun deleteLoanFromFirestore(loanId: Long, uid: String) {
        val dbF = getFirestore() ?: return
        val userDoc = dbF.collection(USERS_COLLECTION).document(uid)
        awaitFirestoreTask("Firestore loan delete failed for loanId=$loanId") {
            userDoc.collection("loans").document(loanId.toString()).delete()
        }
        awaitFirestoreTask("Firestore archived loan delete failed for loanId=$loanId") {
            userDoc.collection(ARCHIVED_LOANS_COLLECTION).document(loanId.toString()).delete()
        }
        val paySnap = awaitFirestoreTask("Firestore payment query failed for loanId=$loanId") {
            userDoc.collection("payments").whereEqualTo("loanId", loanId).get()
        }
        for (doc in paySnap.documents) {
            awaitFirestoreTask("Firestore payment delete failed for paymentId=${doc.id}") {
                doc.reference.delete()
            }
        }
        val docSnap = awaitFirestoreTask("Firestore document query failed for loanId=$loanId") {
            userDoc.collection("documents").whereEqualTo("loanId", loanId).get()
        }
        for (doc in docSnap.documents) {
            awaitFirestoreTask("Firestore document delete failed for documentId=${doc.id}") {
                doc.reference.delete()
            }
        }
    }

    private suspend fun syncPaymentToFirestore(payment: PaymentEntity, uid: String) {
        val dbF = getFirestore() ?: return
        val paymentDoc = dbF.collection(USERS_COLLECTION).document(uid)
            .collection("payments").document(payment.id.toString())
        awaitFirestoreTask("Firestore payment write failed for paymentId=${payment.id}") {
            paymentDoc.set(paymentMap(payment), SetOptions.merge())
        }
    }

    private suspend fun deletePaymentFromFirestore(payment: PaymentEntity, uid: String) {
        val dbF = getFirestore() ?: return
        awaitFirestoreTask("Firestore payment delete failed for paymentId=${payment.id}") {
            dbF.collection(USERS_COLLECTION).document(uid)
                .collection("payments").document(payment.id.toString()).delete()
        }
    }

    private suspend fun syncGoalToFirestore(goal: GoalEntity, uid: String) {
        val dbF = getFirestore() ?: return
        val goalDoc = dbF.collection(USERS_COLLECTION).document(uid)
            .collection("goals").document(goal.id.toString())
        awaitFirestoreTask("Firestore goal write failed for goalId=${goal.id}") {
            goalDoc.set(goalMap(goal), SetOptions.merge())
        }
    }

    private suspend fun deleteGoalFromFirestore(goalId: Long, uid: String) {
        val dbF = getFirestore() ?: return
        awaitFirestoreTask("Firestore goal delete failed for goalId=$goalId") {
            dbF.collection(USERS_COLLECTION).document(uid)
                .collection("goals").document(goalId.toString()).delete()
        }
    }

    private suspend fun syncDocumentToFirestore(document: DocumentEntity, uid: String) {
        val dbF = getFirestore() ?: return
        val docRef = dbF.collection(USERS_COLLECTION).document(uid)
            .collection("documents").document(document.id.toString())
        awaitFirestoreTask("Firestore document write failed for documentId=${document.id}") {
            docRef.set(documentMap(document), SetOptions.merge())
        }
    }

    private suspend fun deleteDocumentFromFirestore(documentId: Long, uid: String) {
        val dbF = getFirestore() ?: return
        awaitFirestoreTask("Firestore document delete failed for documentId=$documentId") {
            dbF.collection(USERS_COLLECTION).document(uid)
                .collection("documents").document(documentId.toString()).delete()
        }
    }

    private suspend fun syncConnectionTestToFirestore(uid: String) {
        val dbF = getFirestore() ?: return
        awaitFirestoreTask("Firestore connection test failed for uid=$uid") {
            dbF.collection(TEST_COLLECTION).document(TEST_DOC_ID).set(
                mapOf(
                    "uid" to uid,
                    "status" to "connected",
                    "timestamp" to FieldValue.serverTimestamp()
                )
            )
        }
    }

    suspend fun recordConnectionTest() {
        withContext(Dispatchers.IO) {
            val uid = currentFirebaseUid() ?: return@withContext
            try {
                syncConnectionTestToFirestore(uid)
            } catch (e: Exception) {
                Log.e(TAG, "Connection test write failed", e)
            }
        }
    }

    fun syncCurrentSettingsAsync(reason: String = "manual") {
        syncScope.launch {
            try {
                syncCurrentSettings()
            } catch (e: Exception) {
                Log.e(TAG, "Settings sync failed during $reason", e)
            }
        }
    }

    private suspend fun syncCurrentSettings() {
        val uid = currentFirebaseUid() ?: return
        val profile = getProfileDirect() ?: return
        syncProfileToFirestore(profile, uid)
    }

    suspend fun migrateLocalUserData(oldUid: String, newUid: String) {
        if (oldUid == newUid) return
        withContext(Dispatchers.IO) {
            Log.d(TAG, "Migrating local data from $oldUid to $newUid")
            loanDao.reassignUserUid(oldUid, newUid)
            paymentDao.reassignUserUid(oldUid, newUid)
            goalDao.reassignUserUid(oldUid, newUid)
            documentDao.reassignUserUid(oldUid, newUid)
        }
    }

    // --- Profile Operations ---
    val profileFlow: Flow<UserProfile?> = userProfileDao.getProfileFlow()
    
    suspend fun getProfileDirect(): UserProfile? = userProfileDao.getProfileDirect()
    
    suspend fun saveProfile(profile: UserProfile) {
        val currentProfile = getProfileDirect()
        val authUid = currentFirebaseUid()
        val targetUid = authUid ?: profile.uid

        if (currentProfile != null && currentProfile.uid != targetUid) {
            migrateLocalUserData(currentProfile.uid, targetUid)
        }

        userProfileDao.clearProfiles()
        userProfileDao.insertProfile(profile.copy(uid = targetUid))

        if (authUid != null) {
            try {
                syncProfileToFirestore(profile.copy(uid = targetUid), targetUid)
            } catch (e: Exception) {
                _syncState.value = SyncState.Error("Profile sync failed: ${e.localizedMessage}")
            }
        } else {
            Log.w(TAG, "Skipping profile sync because no FirebaseAuth user is available")
        }

        triggerAutoSync()
    }

    suspend fun clearProfile() {
        userProfileDao.clearProfiles()
    }

    suspend fun deleteAllUserData() {
        withContext(Dispatchers.IO) {
            val authUid = currentFirebaseUid()
            if (authUid == null) {
                Log.w(TAG, "Deleting local-only data because FirebaseAuth currentUser is null")
                db.clearAllTables()
                _syncState.value = SyncState.Idle
                return@withContext
            }

            _syncState.value = SyncState.Syncing
            try {
                val dbF = getFirestore()
                if (dbF != null) {
                    val userDoc = dbF.collection(USERS_COLLECTION).document(authUid)
                    awaitFirestoreTask("Firestore user settings delete failed") {
                        userDoc.collection(SETTINGS_COLLECTION).document(SETTINGS_DOC_ID).delete()
                    }
                    val loansSnap = awaitFirestoreTask("Firestore loans query failed for uid=$authUid") {
                        userDoc.collection("loans").get()
                    }
                    for (doc in loansSnap.documents) {
                        awaitFirestoreTask("Firestore loan delete failed for loanId=${doc.id}") {
                            doc.reference.delete()
                        }
                    }
                    val archivedSnap = awaitFirestoreTask("Firestore archived loans query failed for uid=$authUid") {
                        userDoc.collection(ARCHIVED_LOANS_COLLECTION).get()
                    }
                    for (doc in archivedSnap.documents) {
                        awaitFirestoreTask("Firestore archived loan delete failed for archivedLoanId=${doc.id}") {
                            doc.reference.delete()
                        }
                    }
                    val paySnap = awaitFirestoreTask("Firestore payments query failed for uid=$authUid") {
                        userDoc.collection("payments").get()
                    }
                    for (doc in paySnap.documents) {
                        awaitFirestoreTask("Firestore payment delete failed for paymentId=${doc.id}") {
                            doc.reference.delete()
                        }
                    }
                    val goalSnap = awaitFirestoreTask("Firestore goals query failed for uid=$authUid") {
                        userDoc.collection("goals").get()
                    }
                    for (doc in goalSnap.documents) {
                        awaitFirestoreTask("Firestore goal delete failed for goalId=${doc.id}") {
                            doc.reference.delete()
                        }
                    }
                    val docSnap = awaitFirestoreTask("Firestore documents query failed for uid=$authUid") {
                        userDoc.collection("documents").get()
                    }
                    for (doc in docSnap.documents) {
                        awaitFirestoreTask("Firestore document delete failed for documentId=${doc.id}") {
                            doc.reference.delete()
                        }
                    }
                    awaitFirestoreTask("Firestore user profile delete failed for uid=$authUid") {
                        userDoc.delete()
                    }
                }
                db.clearAllTables()
                _syncState.value = SyncState.Idle
            } catch (e: Exception) {
                Log.e(TAG, "deleteAllUserData failed", e)
                db.clearAllTables()
                _syncState.value = SyncState.Error("Cloud delete failed: ${e.localizedMessage}")
            }
        }
    }

    private suspend fun requireUid(): String {
        return getProfileDirect()?.uid ?: currentFirebaseUid() ?: "guest"
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun getLoans(status: String): Flow<List<LoanEntity>> {
        return profileFlow.flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else loanDao.getLoansByStatus(status, profile.uid)
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun getAllLoans(): Flow<List<LoanEntity>> {
        return profileFlow.flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else loanDao.getAllLoans(profile.uid)
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun getLoanByIdFlow(id: Long): Flow<LoanEntity?> {
        return profileFlow.flatMapLatest { profile ->
            if (profile == null) flowOf(null)
            else loanDao.getLoanByIdFlow(id, profile.uid)
        }
    }

    suspend fun getLoanById(id: Long): LoanEntity? {
        return loanDao.getLoanById(id, requireUid())
    }

    private suspend fun refreshLoanInterestCache(
        loanId: Long,
        uid: String,
        asOfMillis: Long = System.currentTimeMillis()
    ) {
        val loan = loanDao.getLoanById(loanId, uid) ?: return
        val payments = paymentDao.getPaymentsForLoanDirect(loanId, uid)
        val state = FinanceCalculator.calculateLoanInterestState(loan, payments, asOfMillis)

        loanDao.updateLoan(
            loan.copy(
                monthlyInterest = state.monthlyInterest,
                dailyInterest = state.dailyInterest,
                remainingPrincipal = state.remainingPrincipal,
                lastPaidMonth = state.lastPaidMonth,
                updatedDate = asOfMillis
            )
        )
    }

    private suspend fun refreshAllLoanInterestCaches(
        uid: String,
        asOfMillis: Long = System.currentTimeMillis()
    ) {
        val loans = loanDao.getAllLoansDirect(uid)
        for (loan in loans) {
            val payments = paymentDao.getPaymentsForLoanDirect(loan.id, uid)
            val state = FinanceCalculator.calculateLoanInterestState(loan, payments, asOfMillis)
            loanDao.updateLoan(
                loan.copy(
                    monthlyInterest = state.monthlyInterest,
                    dailyInterest = state.dailyInterest,
                    remainingPrincipal = state.remainingPrincipal,
                    lastPaidMonth = state.lastPaidMonth,
                    updatedDate = asOfMillis
                )
            )
        }
    }

    suspend fun createLoan(loan: LoanEntity): Long {
        val uid = requireUid()
        val now = System.currentTimeMillis()
        val id = loanDao.insertLoan(loan.copy(userUid = uid))
        refreshLoanInterestCache(id, uid, now)
        val savedLoan = loanDao.getLoanById(id, uid)
        val authUid = currentFirebaseUid()
        if (authUid != null && savedLoan != null) {
            withContext(Dispatchers.IO) {
                syncLoanToFirestore(savedLoan.copy(userUid = authUid), authUid)
            }
        } else {
            Log.w(TAG, "Skipping Firestore loan create sync because no FirebaseAuth user was available")
        }
        triggerAutoSync()
        return id
    }

    suspend fun updateLoan(loan: LoanEntity) {
        loanDao.updateLoan(loan)
        val uid = requireUid()
        refreshLoanInterestCache(loan.id, uid)
        val savedLoan = loanDao.getLoanById(loan.id, uid)
        val authUid = currentFirebaseUid()
        if (authUid != null && savedLoan != null) {
            withContext(Dispatchers.IO) {
                syncLoanToFirestore(savedLoan.copy(userUid = authUid), authUid)
            }
        } else {
            Log.w(TAG, "Skipping Firestore loan update sync because no FirebaseAuth user was available")
        }
        triggerAutoSync()
    }

    suspend fun deleteLoanAndPayments(loan: LoanEntity) {
        // Cascade delete is supported via ForeignKey constraints
        loanDao.deleteLoan(loan)
        val authUid = currentFirebaseUid()
        if (authUid != null) {
            withContext(Dispatchers.IO) {
                deleteLoanFromFirestore(loan.id, authUid)
            }
        } else {
            Log.w(TAG, "Skipping Firestore loan delete sync because no FirebaseAuth user was available")
        }
        triggerAutoSync()
    }

    suspend fun archiveLoan(id: Long) {
        val uid = requireUid()
        loanDao.archiveLoan(id, uid)
        val loan = loanDao.getLoanById(id, uid)
        val authUid = currentFirebaseUid()
        if (authUid != null && loan != null) {
            withContext(Dispatchers.IO) {
                syncLoanToFirestore(loan.copy(userUid = authUid), authUid)
            }
        } else {
            Log.w(TAG, "Skipping Firestore loan archive sync because no FirebaseAuth user was available")
        }
        triggerAutoSync()
    }

    suspend fun restoreLoan(id: Long) {
        val uid = requireUid()
        loanDao.restoreLoan(id, uid)
        val loan = loanDao.getLoanById(id, uid)
        val authUid = currentFirebaseUid()
        if (authUid != null && loan != null) {
            withContext(Dispatchers.IO) {
                syncLoanToFirestore(loan.copy(userUid = authUid), authUid)
            }
        } else {
            Log.w(TAG, "Skipping Firestore loan restore sync because no FirebaseAuth user was available")
        }
        triggerAutoSync()
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun searchLoans(query: String): Flow<List<LoanEntity>> {
        return profileFlow.flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else loanDao.searchLoans(query, profile.uid)
        }
    }

    // --- Payment Operations ---
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun getPayments(loanId: Long): Flow<List<PaymentEntity>> {
        return profileFlow.flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else paymentDao.getPaymentsForLoan(loanId, profile.uid)
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun getAllPayments(): Flow<List<PaymentEntity>> {
        return profileFlow.flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else paymentDao.getAllPayments(profile.uid)
        }
    }

    suspend fun addPayment(payment: PaymentEntity): Long {
        val uid = requireUid()
        val id = paymentDao.insertPayment(payment.copy(userUid = uid))
        refreshLoanInterestCache(payment.loanId, uid)
        val authUid = currentFirebaseUid()
        if (authUid != null) {
            withContext(Dispatchers.IO) {
                syncPaymentToFirestore(payment.copy(id = id, userUid = authUid), authUid)
            }
        } else {
            Log.w(TAG, "Skipping Firestore payment create sync because no FirebaseAuth user was available")
        }
        triggerAutoSync()
        return id
    }

    suspend fun removePayment(payment: PaymentEntity) {
        val uid = requireUid()
        paymentDao.deletePayment(payment)
        val authUid = currentFirebaseUid()
        if (authUid != null) {
            withContext(Dispatchers.IO) {
                deletePaymentFromFirestore(payment, authUid)
            }
        } else {
            Log.w(TAG, "Skipping Firestore payment delete sync because no FirebaseAuth user was available")
        }
        refreshLoanInterestCache(payment.loanId, uid)
        triggerAutoSync()
    }

    // --- Goal Operations ---
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun getGoals(): Flow<List<GoalEntity>> {
        return profileFlow.flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else goalDao.getAllGoals(profile.uid)
        }
    }

    suspend fun createGoal(goal: GoalEntity): Long {
        val uid = requireUid()
        val id = goalDao.insertGoal(goal.copy(userUid = uid))
        val authUid = currentFirebaseUid()
        if (authUid != null) {
            withContext(Dispatchers.IO) {
                syncGoalToFirestore(goal.copy(id = id, userUid = authUid), authUid)
            }
        } else {
            Log.w(TAG, "Skipping Firestore goal create sync because no FirebaseAuth user was available")
        }
        triggerAutoSync()
        return id
    }

    suspend fun updateGoal(goal: GoalEntity) {
        goalDao.updateGoal(goal)
        val authUid = currentFirebaseUid()
        if (authUid != null) {
            withContext(Dispatchers.IO) {
                syncGoalToFirestore(goal.copy(userUid = authUid), authUid)
            }
        } else {
            Log.w(TAG, "Skipping Firestore goal update sync because no FirebaseAuth user was available")
        }
        triggerAutoSync()
    }

    suspend fun deleteGoal(goal: GoalEntity) {
        goalDao.deleteGoal(goal)
        val authUid = currentFirebaseUid()
        if (authUid != null) {
            withContext(Dispatchers.IO) {
                deleteGoalFromFirestore(goal.id, authUid)
            }
        } else {
            Log.w(TAG, "Skipping Firestore goal delete sync because no FirebaseAuth user was available")
        }
        triggerAutoSync()
    }

    // --- Documents Operations (Stored locally only as per requirements) ---
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun getDocuments(loanId: Long): Flow<List<DocumentEntity>> {
        return profileFlow.flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else documentDao.getDocumentsForLoan(loanId, profile.uid)
        }
    }

    suspend fun saveDocument(document: DocumentEntity): Long {
        val uid = requireUid()
        val id = documentDao.insertDocument(document.copy(userUid = uid))
        val authUid = currentFirebaseUid()
        if (authUid != null) {
            withContext(Dispatchers.IO) {
                syncDocumentToFirestore(document.copy(id = id, userUid = authUid), authUid)
            }
        } else {
            Log.w(TAG, "Skipping Firestore document create sync because no FirebaseAuth user was available")
        }
        return id
    }

    suspend fun deleteDocument(document: DocumentEntity) {
        documentDao.deleteDocument(document)
        val authUid = currentFirebaseUid()
        if (authUid != null) {
            withContext(Dispatchers.IO) {
                deleteDocumentFromFirestore(document.id, authUid)
            }
        } else {
            Log.w(TAG, "Skipping Firestore document delete sync because no FirebaseAuth user was available")
        }
    }

    // --- Active Sync Engine (Syncs directly with Firebase Firestore) ---
    suspend fun triggerAutoSync() {
        withContext(Dispatchers.IO) {
            _syncState.value = SyncState.Syncing
            val dbF = getFirestore()
            val profile = getProfileDirect()
            val authUid = currentFirebaseUid()
            if (dbF == null || profile == null || authUid.isNullOrBlank()) {
                if (authUid.isNullOrBlank()) {
                    Log.w(TAG, "Skipping Firestore auto sync because FirebaseAuth currentUser is null")
                }
                delay(500)
                _syncState.value = SyncState.Idle
                return@withContext
            }
            try {
                val uid = authUid
                if (profile.uid != uid) {
                    migrateLocalUserData(profile.uid, uid)
                }

                refreshAllLoanInterestCaches(uid)

                // 1. Upload UserProfile
                syncProfileToFirestore(profile.copy(uid = uid), uid)

                // 2. Upload Loans to Firestore
                val loans = loanDao.getAllLoansDirect(uid)
                for (loan in loans) {
                    syncLoanToFirestore(loan.copy(userUid = uid), uid)
                }

                // 3. Upload Payments
                val payments = paymentDao.getAllPaymentsDirect(uid)
                for (pay in payments) {
                    syncPaymentToFirestore(pay.copy(userUid = uid), uid)
                }

                // 4. Upload Goals
                val goals = goalDao.getAllGoalsDirect(uid)
                for (goal in goals) {
                    syncGoalToFirestore(goal.copy(userUid = uid), uid)
                }

                // 5. Upload Documents metadata
                val documents = documentDao.getAllDocumentsDirect(uid)
                for (doc in documents) {
                    syncDocumentToFirestore(doc.copy(userUid = uid), uid)
                }

                delay(250)
                _syncState.value = SyncState.Synced
            } catch (e: Exception) {
                Log.e(TAG, "Auto sync failed", e)
                _syncState.value = SyncState.Error("Sync delayed due to connection: ${e.localizedMessage}")
            }
        }
    }

    suspend fun forceManualSync() {
        _syncState.value = SyncState.Syncing
        val dbF = getFirestore()
        val profile = getProfileDirect()
        val authUid = currentFirebaseUid()
        val uid = authUid ?: profile?.uid
        if (dbF == null || profile == null || uid.isNullOrBlank()) {
            if (authUid.isNullOrBlank()) {
                Log.w(TAG, "Skipping manual sync because FirebaseAuth currentUser is null")
            }
            delay(800)
            _syncState.value = SyncState.Idle
            return
        }
        try {
            if (profile.uid != uid) {
                migrateLocalUserData(profile.uid, uid)
            }

            withContext(Dispatchers.IO) {
                val userDoc = dbF.collection(USERS_COLLECTION).document(uid)

                val remoteProfileSnap = awaitFirestoreTask("Firestore profile fetch failed for uid=$uid") {
                    userDoc.get()
                }
                if (remoteProfileSnap.exists()) {
                    val remoteProfile = UserProfile(
                        uid = uid,
                        name = remoteProfileSnap.getString("name") ?: profile.name,
                        email = remoteProfileSnap.getString("email") ?: profile.email,
                        photoUrl = remoteProfileSnap.getString("photoUrl") ?: profile.photoUrl,
                        createdAt = remoteProfileSnap.getLong("createdAt") ?: profile.createdAt,
                        lastLogin = remoteProfileSnap.getLong("lastLogin") ?: System.currentTimeMillis(),
                        isProfileCompleted = remoteProfileSnap.getBoolean("isProfileCompleted") ?: profile.isProfileCompleted,
                        pinLock = remoteProfileSnap.getString("pinLock") ?: profile.pinLock,
                        biometricEnabled = remoteProfileSnap.getBoolean("biometricEnabled") ?: profile.biometricEnabled
                    )
                    userProfileDao.clearProfiles()
                    userProfileDao.insertProfile(remoteProfile)
                }

                val loanSnap = awaitFirestoreTask("Firestore loan fetch failed for uid=$uid") {
                    userDoc.collection("loans").get()
                }
                for (doc in loanSnap.documents) {
                    try {
                        val id = doc.getLong("id") ?: continue
                        val amount = doc.getDouble("amount") ?: 0.0
                        val loanDate = doc.getLong("loanDate") ?: 0L
                        val loan = LoanEntity(
                            id = id,
                            userUid = uid,
                            name = doc.getString("name") ?: "",
                            type = doc.getString("type") ?: "PERSONAL",
                            lenderName = doc.getString("lenderName") ?: "",
                            amount = amount,
                            interestRate = doc.getDouble("interestRate") ?: 0.0,
                            loanDate = loanDate,
                            dueDate = doc.getLong("dueDate") ?: 0L,
                            notes = doc.getString("notes") ?: "",
                            status = doc.getString("status") ?: "ACTIVE",
                            createdDate = doc.getLong("createdDate") ?: 0L,
                            updatedDate = doc.getLong("updatedDate") ?: 0L,
                            loanSourceType = doc.getString("loanSourceType") ?: "Other",
                            interestType = doc.getString("interestType") ?: "simple",
                            compoundFrequency = doc.getString("compoundFrequency") ?: "monthly",
                            interestFrequency = doc.getString("interestFrequency") ?: "monthly",
                            monthlyInterest = doc.getDouble("monthlyInterest") ?: 0.0,
                            dailyInterest = doc.getDouble("dailyInterest") ?: 0.0,
                            remainingPrincipal = doc.getDouble("remainingPrincipal") ?: amount,
                            lastPaidMonth = doc.getLong("lastPaidMonth") ?: loanDate
                        )
                        loanDao.insertLoan(loan)
                    } catch (le: Exception) {
                        Log.e(TAG, "Failed to import remote loan ${doc.id}", le)
                    }
                }

                val paySnap = awaitFirestoreTask("Firestore payment fetch failed for uid=$uid") {
                    userDoc.collection("payments").get()
                }
                for (doc in paySnap.documents) {
                    try {
                        val id = doc.getLong("id") ?: continue
                        val loanId = doc.getLong("loanId") ?: continue
                        val payment = PaymentEntity(
                            id = id,
                            userUid = uid,
                            loanId = loanId,
                            amount = doc.getDouble("amount") ?: 0.0,
                            paymentDate = doc.getLong("paymentDate") ?: 0L,
                            notes = doc.getString("notes") ?: "",
                            paymentType = doc.getString("paymentType") ?: "INTEREST"
                        )
                        paymentDao.insertPayment(payment)
                    } catch (pe: Exception) {
                        Log.e(TAG, "Failed to import remote payment ${doc.id}", pe)
                    }
                }

                val goalSnap = awaitFirestoreTask("Firestore goal fetch failed for uid=$uid") {
                    userDoc.collection("goals").get()
                }
                for (doc in goalSnap.documents) {
                    try {
                        val id = doc.getLong("id") ?: continue
                        val goal = GoalEntity(
                            id = id,
                            userUid = uid,
                            name = doc.getString("name") ?: "",
                            category = doc.getString("category") ?: "OTHER",
                            targetAmount = doc.getDouble("targetAmount") ?: 0.0,
                            targetDate = doc.getLong("targetDate") ?: 0L,
                            currentSaved = doc.getDouble("currentSaved") ?: 0.0,
                            createdDate = doc.getLong("createdDate") ?: 0L
                        )
                        goalDao.insertGoal(goal)
                    } catch (ge: Exception) {
                        Log.e(TAG, "Failed to import remote goal ${doc.id}", ge)
                    }
                }

                val docSnap = awaitFirestoreTask("Firestore document fetch failed for uid=$uid") {
                    userDoc.collection("documents").get()
                }
                for (doc in docSnap.documents) {
                    try {
                        val id = doc.getLong("id") ?: continue
                        val loanId = doc.getLong("loanId") ?: continue
                        val document = DocumentEntity(
                            id = id,
                            userUid = uid,
                            loanId = loanId,
                            filePath = doc.getString("filePath") ?: "",
                            fileName = doc.getString("fileName") ?: "",
                            fileType = doc.getString("fileType") ?: "IMAGE",
                            addedDate = doc.getLong("addedDate") ?: 0L
                        )
                        documentDao.insertDocument(document)
                    } catch (de: Exception) {
                        Log.e(TAG, "Failed to import remote document ${doc.id}", de)
                    }
                }
            }

            triggerAutoSync()
            _syncState.value = SyncState.Synced
        } catch (e: Exception) {
            Log.e(TAG, "Manual sync failed", e)
            _syncState.value = SyncState.Error("Sync completed with issues: ${e.localizedMessage}")
        }
    }
}
