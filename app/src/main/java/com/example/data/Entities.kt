package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ForeignKey
import androidx.room.Index

// 1. User Session Entity
@Entity(tableName = "user_profiles")
data class UserProfile(
    @PrimaryKey val uid: String,
    val name: String,
    val email: String,
    val photoUrl: String?,
    val createdAt: Long = System.currentTimeMillis(),
    val lastLogin: Long = System.currentTimeMillis(),
    val isProfileCompleted: Boolean = false,
    val pinLock: String? = null,
    val biometricEnabled: Boolean = false
)

// 2. Loan Entity
@Entity(tableName = "loans")
data class LoanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userUid: String = "",
    val name: String,
    val type: String, // GOLD, PERSONAL, VEHICLE, EDUCATION, BUSINESS, OTHER
    val lenderName: String, // Bank Name or Shop Name
    val amount: Double,
    val interestRate: Double, // Monthly interest percentage e.g., 2.0 (for 2%)
    val loanDate: Long,
    val dueDate: Long,
    val notes: String = "",
    val status: String = "ACTIVE", // ACTIVE, ARCHIVED
    val createdDate: Long = System.currentTimeMillis(),
    val updatedDate: Long = System.currentTimeMillis(),
    val loanSourceType: String = "Other", // Bank, Jewellery Shop, Pawn Shop, Finance Company, Friend/Relative, Other
    val interestType: String = "simple", // simple, compound
    val compoundFrequency: String = "monthly", // monthly, quarterly, half-yearly, yearly
    val interestFrequency: String = "monthly", // daily, monthly
    val monthlyInterest: Double = 0.0,
    val dailyInterest: Double = 0.0,
    val remainingPrincipal: Double = 0.0,
    val lastPaidMonth: Long = 0L
)

// 3. Payment Entity
@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = LoanEntity::class,
            parentColumns = ["id"],
            childColumns = ["loanId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["loanId"])]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userUid: String = "",
    val loanId: Long,
    val amount: Double,
    val paymentDate: Long,
    val notes: String = "",
    val paymentType: String // INTEREST, PRINCIPAL, SETTLEMENT
)

// 4. Goal Entity
@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userUid: String = "",
    val name: String,
    val category: String, // EMERGENCY_FUND, BIKE_PURCHASE, CAR_PURCHASE, HOUSE_DOWN_PAYMENT, EDUCATION_FUND, OTHER
    val targetAmount: Double,
    val targetDate: Long,
    val currentSaved: Double = 0.0,
    val createdDate: Long = System.currentTimeMillis()
)

// 5. Document/Attachment Entity (Since user wants local only file storage)
@Entity(
    tableName = "documents",
    foreignKeys = [
        ForeignKey(
            entity = LoanEntity::class,
            parentColumns = ["id"],
            childColumns = ["loanId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["loanId"])]
)
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userUid: String = "",
    val loanId: Long,
    val filePath: String,
    val fileName: String,
    val fileType: String, // IMAGE, PDF, DOC
    val addedDate: Long = System.currentTimeMillis()
)

// 6. AI Response Cache Entity
@Entity(tableName = "ai_cache")
data class AiCacheEntity(
    @PrimaryKey val cacheKey: String,
    val userUid: String,
    val mode: String,
    val questionKey: String,
    val summaryFingerprint: String,
    val responseText: String,
    val modelName: String,
    val createdAt: Long = System.currentTimeMillis()
)
