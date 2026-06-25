package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profiles ORDER BY lastLogin DESC LIMIT 1")
    fun getProfileFlow(): Flow<UserProfile?>

    @Query("SELECT * FROM user_profiles ORDER BY lastLogin DESC LIMIT 1")
    suspend fun getProfileDirect(): UserProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: UserProfile)

    @Update
    suspend fun updateProfile(profile: UserProfile)

    @Query("DELETE FROM user_profiles")
    suspend fun clearProfiles()
}

@Dao
interface LoanDao {
    @Query("SELECT * FROM loans WHERE userUid = :uid ORDER BY createdDate DESC")
    fun getAllLoans(uid: String): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans WHERE userUid = :uid ORDER BY createdDate DESC")
    suspend fun getAllLoansDirect(uid: String): List<LoanEntity>

    @Query("SELECT * FROM loans WHERE status = :status AND userUid = :uid ORDER BY createdDate DESC")
    fun getLoansByStatus(status: String, uid: String): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans WHERE id = :id AND userUid = :uid")
    suspend fun getLoanById(id: Long, uid: String): LoanEntity?

    @Query("SELECT * FROM loans WHERE id = :id AND userUid = :uid")
    fun getLoanByIdFlow(id: Long, uid: String): Flow<LoanEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoan(loan: LoanEntity): Long

    @Update
    suspend fun updateLoan(loan: LoanEntity)

    @Delete
    suspend fun deleteLoan(loan: LoanEntity)

    @Query("UPDATE loans SET userUid = :newUid WHERE userUid = :oldUid")
    suspend fun reassignUserUid(oldUid: String, newUid: String)

    @Query("UPDATE loans SET status = 'ARCHIVED', updatedDate = :updatedAt WHERE id = :id AND userUid = :uid")
    suspend fun archiveLoan(id: Long, uid: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE loans SET status = 'ACTIVE', updatedDate = :updatedAt WHERE id = :id AND userUid = :uid")
    suspend fun restoreLoan(id: Long, uid: String, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM loans WHERE userUid = :uid AND (name LIKE '%' || :query || '%' OR lenderName LIKE '%' || :query || '%') ORDER BY createdDate DESC")
    fun searchLoans(query: String, uid: String): Flow<List<LoanEntity>>
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments WHERE loanId = :loanId AND userUid = :uid ORDER BY paymentDate DESC")
    fun getPaymentsForLoan(loanId: Long, uid: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE loanId = :loanId AND userUid = :uid ORDER BY paymentDate DESC")
    suspend fun getPaymentsForLoanDirect(loanId: Long, uid: String): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE userUid = :uid ORDER BY paymentDate DESC")
    fun getAllPayments(uid: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE userUid = :uid ORDER BY paymentDate DESC")
    suspend fun getAllPaymentsDirect(uid: String): List<PaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: PaymentEntity): Long

    @Delete
    suspend fun deletePayment(payment: PaymentEntity)

    @Query("UPDATE payments SET userUid = :newUid WHERE userUid = :oldUid")
    suspend fun reassignUserUid(oldUid: String, newUid: String)

    @Query("DELETE FROM payments WHERE loanId = :loanId AND userUid = :uid")
    suspend fun deletePaymentsForLoan(loanId: Long, uid: String)
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals WHERE userUid = :uid ORDER BY createdDate DESC")
    fun getAllGoals(uid: String): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE userUid = :uid ORDER BY createdDate DESC")
    suspend fun getAllGoalsDirect(uid: String): List<GoalEntity>

    @Query("SELECT * FROM goals WHERE id = :id AND userUid = :uid")
    suspend fun getGoalById(id: Long, uid: String): GoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: GoalEntity): Long

    @Update
    suspend fun updateGoal(goal: GoalEntity)

    @Delete
    suspend fun deleteGoal(goal: GoalEntity)

    @Query("UPDATE goals SET userUid = :newUid WHERE userUid = :oldUid")
    suspend fun reassignUserUid(oldUid: String, newUid: String)
}

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents WHERE loanId = :loanId AND userUid = :uid ORDER BY addedDate DESC")
    fun getDocumentsForLoan(loanId: Long, uid: String): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE userUid = :uid ORDER BY addedDate DESC")
    suspend fun getAllDocumentsDirect(uid: String): List<DocumentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: DocumentEntity): Long

    @Delete
    suspend fun deleteDocument(document: DocumentEntity)

    @Query("UPDATE documents SET userUid = :newUid WHERE userUid = :oldUid")
    suspend fun reassignUserUid(oldUid: String, newUid: String)
}

@Dao
interface AiCacheDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: AiCacheEntity)

    @Query("SELECT * FROM ai_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getByKey(cacheKey: String): AiCacheEntity?

    @Query(
        """
        SELECT * FROM ai_cache
        WHERE userUid = :uid AND mode = :mode AND questionKey = :questionKey
        ORDER BY createdAt DESC
        LIMIT 1
        """
    )
    suspend fun getLatestByQuestion(uid: String, mode: String, questionKey: String): AiCacheEntity?

    @Query("DELETE FROM ai_cache WHERE userUid = :uid")
    suspend fun clearAllForUser(uid: String)
}
