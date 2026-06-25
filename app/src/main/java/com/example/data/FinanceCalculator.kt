package com.example.data

import kotlin.math.pow
import java.util.Calendar

object FinanceCalculator {
    private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L

    // --- 1. EMI Calculator ---
    data class EmiResult(
        val emi: Double,
        val totalInterest: Double,
        val totalRepayment: Double
    )

    fun calculateEmi(principal: Double, annualRate: Double, tenureMonths: Int): EmiResult {
        if (principal <= 0 || annualRate < 0 || tenureMonths <= 0) {
            return EmiResult(0.0, 0.0, 0.0)
        }
        val r = annualRate / 12 / 100
        val emi = if (r > 0) {
            principal * r / (1 - (1 + r).pow(-tenureMonths))
        } else {
            principal / tenureMonths
        }
        val totalRepayment = emi * tenureMonths
        val totalInterest = totalRepayment - principal
        return EmiResult(
            emi = if (emi.isNaN() || emi.isInfinite()) 0.0 else emi,
            totalInterest = if (totalInterest.isNaN() || totalInterest.isInfinite()) 0.0 else totalInterest,
            totalRepayment = if (totalRepayment.isNaN() || totalRepayment.isInfinite()) 0.0 else totalRepayment
        )
    }

    // --- 2. SIP Calculator ---
    data class SipResult(
        val futureValue: Double,
        val totalInvested: Double,
        val estimatedReturn: Double
    )

    fun calculateSip(monthlyInvestment: Double, expectedReturnAnnual: Double, durationYears: Int): SipResult {
        if (monthlyInvestment <= 0 || expectedReturnAnnual < 0 || durationYears <= 0) {
            return SipResult(0.0, 0.0, 0.0)
        }
        val r = expectedReturnAnnual / 12 / 100
        val months = durationYears * 12
        // SI Formula: FV = M * [((1 + r)^n - 1) / r] * (1 + r)
        val futureValue = if (r > 0) {
            val term = (1 + r).pow(months)
            monthlyInvestment * ((term - 1) / r) * (1 + r)
        } else {
            monthlyInvestment * months
        }
        val totalInvested = monthlyInvestment * months
        val estimatedReturn = futureValue - totalInvested
        return SipResult(
            futureValue = if (futureValue.isNaN() || futureValue.isInfinite()) 0.0 else futureValue,
            totalInvested = totalInvested,
            estimatedReturn = if (estimatedReturn.isNaN() || estimatedReturn.isInfinite()) 0.0 else estimatedReturn
        )
    }

    // --- 3. SWP Calculator ---
    data class SwpResult(
        val remainingCorpus: Double,
        val sustainabilityMonths: Int,
        val totalWithdrawn: Double,
        val isSustainableForever: Boolean
    )

    fun calculateSwp(
        initialInvestment: Double,
        monthlyWithdrawal: Double,
        expectedReturnAnnual: Double,
        durationYears: Int
    ): SwpResult {
        if (initialInvestment <= 0 || monthlyWithdrawal <= 0 || expectedReturnAnnual < 0 || durationYears <= 0) {
            return SwpResult(0.0, 0, 0.0, false)
        }
        val monthlyRate = expectedReturnAnnual / 12 / 100
        var balance = initialInvestment
        val targetMonths = durationYears * 12
        var monthsSustained = 0
        var totalWithdrawn = 0.0

        // If monthly interest generated is greater than withdrawal, it sustains forever
        val interestPerMonth = initialInvestment * monthlyRate
        val isSustainableForever = expectedReturnAnnual > 0 && interestPerMonth >= monthlyWithdrawal

        for (m in 1..targetMonths) {
            val interestEarned = balance * monthlyRate
            balance = balance + interestEarned - monthlyWithdrawal
            if (balance < 0) {
                break
            }
            monthsSustained++
            totalWithdrawn += monthlyWithdrawal
        }

        return SwpResult(
            remainingCorpus = if (balance < 0) 0.0 else balance,
            sustainabilityMonths = monthsSustained,
            totalWithdrawn = totalWithdrawn,
            isSustainableForever = isSustainableForever
        )
    }

    // --- 4. Lumpsum Calculator ---
    data class LumpsumResult(
        val futureValue: Double,
        val profit: Double,
        val totalInvested: Double
    )

    fun calculateLumpsum(investmentAmount: Double, expectedReturnAnnual: Double, durationYears: Int): LumpsumResult {
        if (investmentAmount <= 0 || expectedReturnAnnual < 0 || durationYears <= 0) {
            return LumpsumResult(0.0, 0.0, 0.0)
        }
        val r = expectedReturnAnnual / 100
        val futureValue = if (r > 0) {
            investmentAmount * (1 + r).pow(durationYears)
        } else {
            investmentAmount
        }
        val profit = futureValue - investmentAmount
        return LumpsumResult(
            futureValue = if (futureValue.isNaN() || futureValue.isInfinite()) 0.0 else futureValue,
            profit = if (profit.isNaN() || profit.isInfinite()) 0.0 else profit,
            totalInvested = investmentAmount
        )
    }

    // --- 5. Loan Interest Summary Calculator ---
    data class InterestSummary(
        val monthlyInterestAccrued: Double,
        val dailyInterestAccrued: Double,
        val totalInterestPaid: Double,
        val remainingInterest: Double,
        val outstandingPrincipal: Double,
        val totalPaid: Double
    )

    data class LoanInterestState(
        val monthlyInterest: Double,
        val dailyInterest: Double,
        val remainingPrincipal: Double,
        val lastPaidMonth: Long
    )

    fun isBankLoan(loanSourceType: String): Boolean =
        loanSourceType.trim().equals("bank", ignoreCase = true)

    fun isDailyInterestLoan(loanSourceType: String, interestFrequency: String): Boolean =
        !isBankLoan(loanSourceType) && interestFrequency.trim().equals("daily", ignoreCase = true)

    fun calculateInterestSummary(
        loan: LoanEntity,
        payments: List<PaymentEntity>,
        asOfMillis: Long = System.currentTimeMillis()
    ): InterestSummary {
        val asOfDay = startOfDay(asOfMillis)
        val eligiblePayments = payments
            .filter { startOfDay(it.paymentDate) <= asOfDay }
            .sortedBy { it.paymentDate }

        var totalInterestPaid = 0.0
        var totalPrincipalPaid = 0.0
        var settlementPaid = 0.0

        for (payment in eligiblePayments) {
            when (payment.paymentType) {
                "INTEREST" -> totalInterestPaid += payment.amount
                "PRINCIPAL" -> totalPrincipalPaid += payment.amount
                "SETTLEMENT" -> settlementPaid += payment.amount
            }
        }

        val totalPaid = totalInterestPaid + totalPrincipalPaid + settlementPaid
        val outstandingPrincipal = if (settlementPaid > 0) {
            0.0
        } else {
            (loan.amount - totalPrincipalPaid).coerceAtLeast(0.0)
        }

        val accrual = when {
            isBankLoan(loan.loanSourceType) -> calculateBankLoanAccrual(loan, eligiblePayments, asOfDay)
            isDailyInterestLoan(loan.loanSourceType, loan.interestFrequency) -> calculateDailyLoanAccrual(loan, eligiblePayments, asOfDay)
            else -> calculateMonthlyLoanAccrual(loan, eligiblePayments, asOfDay)
        }

        val remainingInterest = if (settlementPaid > 0) {
            0.0
        } else {
            accrual.totalAccruedInterest - totalInterestPaid
        }

        return InterestSummary(
            monthlyInterestAccrued = accrual.currentMonthlyInterest,
            dailyInterestAccrued = accrual.currentDailyInterest,
            totalInterestPaid = totalInterestPaid,
            remainingInterest = remainingInterest,
            outstandingPrincipal = outstandingPrincipal,
            totalPaid = totalPaid
        )
    }

    fun calculateLoanInterestState(
        loan: LoanEntity,
        payments: List<PaymentEntity>,
        asOfMillis: Long = System.currentTimeMillis()
    ): LoanInterestState {
        val asOfDay = startOfDay(asOfMillis)
        val eligiblePayments = payments.filter { startOfDay(it.paymentDate) <= asOfDay }
        val summary = calculateInterestSummary(loan, eligiblePayments, asOfMillis)
        val lastPaidMonth = eligiblePayments.maxByOrNull { startOfDay(it.paymentDate) }
            ?.let { startOfMonth(it.paymentDate) }
            ?: startOfMonth(loan.loanDate)

        return LoanInterestState(
            monthlyInterest = summary.monthlyInterestAccrued,
            dailyInterest = if (isDailyInterestLoan(loan.loanSourceType, loan.interestFrequency)) {
                summary.dailyInterestAccrued
            } else {
                0.0
            },
            remainingPrincipal = summary.outstandingPrincipal,
            lastPaidMonth = lastPaidMonth
        )
    }

    private data class AccrualResult(
        val totalAccruedInterest: Double,
        val currentMonthlyInterest: Double,
        val currentDailyInterest: Double
    )

    private fun calculateMonthlyLoanAccrual(
        loan: LoanEntity,
        payments: List<PaymentEntity>,
        asOfDay: Long
    ): AccrualResult {
        val loanStart = startOfDay(loan.loanDate)
        if (asOfDay < loanStart) {
            return AccrualResult(0.0, 0.0, 0.0)
        }

        val monthRate = loan.interestRate / 100.0
        val principalPaymentsByMonth = payments
            .filter { it.paymentType == "PRINCIPAL" }
            .groupBy { startOfMonth(it.paymentDate) }

        var currentPrincipal = loan.amount
        var totalAccruedInterest = 0.0
        var currentMonthInterest = 0.0
        var monthCursor = startOfMonth(loanStart)
        val asOfMonth = startOfMonth(asOfDay)

        while (monthCursor <= asOfMonth) {
            currentMonthInterest = currentPrincipal * monthRate
            totalAccruedInterest += currentMonthInterest

            val monthPayments = principalPaymentsByMonth[monthCursor].orEmpty()
            if (monthPayments.isNotEmpty()) {
                val monthReduction = monthPayments.sumOf { it.amount }.coerceAtMost(currentPrincipal)
                currentPrincipal = (currentPrincipal - monthReduction).coerceAtLeast(0.0)
            }

            monthCursor = nextMonthStart(monthCursor)
        }

        return AccrualResult(
            totalAccruedInterest = totalAccruedInterest,
            currentMonthlyInterest = currentMonthInterest,
            currentDailyInterest = 0.0
        )
    }

    private fun calculateDailyLoanAccrual(
        loan: LoanEntity,
        payments: List<PaymentEntity>,
        asOfDay: Long
    ): AccrualResult {
        val loanStart = startOfDay(loan.loanDate)
        if (asOfDay < loanStart) {
            return AccrualResult(0.0, 0.0, 0.0)
        }

        val monthRate = loan.interestRate / 100.0
        val principalPaymentsByDay = payments
            .filter { it.paymentType == "PRINCIPAL" }
            .groupBy { startOfDay(it.paymentDate) }

        var currentPrincipal = loan.amount
        var totalAccruedInterest = 0.0
        var currentMonthlyInterest = 0.0
        var currentDailyInterest = 0.0
        var dayCursor = loanStart

        while (dayCursor <= asOfDay) {
            currentMonthlyInterest = currentPrincipal * monthRate
            currentDailyInterest = if (currentMonthlyInterest > 0.0) {
                currentMonthlyInterest / daysInMonth(dayCursor)
            } else {
                0.0
            }
            totalAccruedInterest += currentDailyInterest

            val dayPayments = principalPaymentsByDay[dayCursor].orEmpty()
            if (dayPayments.isNotEmpty()) {
                val dayReduction = dayPayments.sumOf { it.amount }.coerceAtMost(currentPrincipal)
                currentPrincipal = (currentPrincipal - dayReduction).coerceAtLeast(0.0)
            }

            dayCursor = nextDay(dayCursor)
        }

        return AccrualResult(
            totalAccruedInterest = totalAccruedInterest,
            currentMonthlyInterest = currentMonthlyInterest,
            currentDailyInterest = currentDailyInterest
        )
    }

    private fun calculateBankLoanAccrual(
        loan: LoanEntity,
        payments: List<PaymentEntity>,
        asOfDay: Long
    ): AccrualResult {
        val loanStart = startOfDay(loan.loanDate)
        if (asOfDay < loanStart) {
            return AccrualResult(0.0, 0.0, 0.0)
        }

        val monthRate = loan.interestRate / 100.0
        val isCompound = loan.interestType.trim().equals("compound", ignoreCase = true)
        val compoundingPeriods = when (loan.compoundFrequency.trim().lowercase()) {
            "monthly" -> 12.0
            "quarterly" -> 4.0
            "half-yearly" -> 2.0
            "yearly" -> 1.0
            else -> 12.0
        }
        val annualRate = monthRate * 12.0

        var currentPrincipal = loan.amount
        var totalAccruedInterest = 0.0
        var lastDate = loanStart

        for (payment in payments.filter { it.paymentType == "PRINCIPAL" }.sortedBy { it.paymentDate }) {
            val paymentDate = startOfDay(payment.paymentDate).coerceAtLeast(lastDate)
            val accrualEnd = minOf(paymentDate, asOfDay)
            val timeDiffMs = accrualEnd - lastDate

            if (timeDiffMs > 0 && currentPrincipal > 0.0) {
                val daysElapsed = timeDiffMs.toDouble() / MILLIS_PER_DAY
                if (isCompound) {
                    val t = daysElapsed / 360.0
                    val amountWithCompoundInterest = currentPrincipal * (1.0 + annualRate / compoundingPeriods).pow(compoundingPeriods * t)
                    totalAccruedInterest += (amountWithCompoundInterest - currentPrincipal)
                } else {
                    totalAccruedInterest += currentPrincipal * monthRate * (daysElapsed / 30.0)
                }
            }

            currentPrincipal = (currentPrincipal - payment.amount).coerceAtLeast(0.0)
            lastDate = accrualEnd
        }

        val timeToNowMs = asOfDay - lastDate
        if (timeToNowMs > 0 && currentPrincipal > 0.0) {
            val daysElapsed = timeToNowMs.toDouble() / MILLIS_PER_DAY
            if (isCompound) {
                val t = daysElapsed / 360.0
                val amountWithCompoundInterest = currentPrincipal * (1.0 + annualRate / compoundingPeriods).pow(compoundingPeriods * t)
                totalAccruedInterest += (amountWithCompoundInterest - currentPrincipal)
            } else {
                totalAccruedInterest += currentPrincipal * monthRate * (daysElapsed / 30.0)
            }
        }

        return AccrualResult(
            totalAccruedInterest = totalAccruedInterest,
            currentMonthlyInterest = loan.amount * monthRate,
            currentDailyInterest = 0.0
        )
    }

    private fun startOfDay(timeMillis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = timeMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun startOfMonth(timeMillis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = timeMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun nextMonthStart(timeMillis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = startOfMonth(timeMillis)
            add(Calendar.MONTH, 1)
        }.timeInMillis
    }

    private fun nextDay(timeMillis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = startOfDay(timeMillis)
            add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
    }

    private fun daysInMonth(timeMillis: Long): Int {
        return Calendar.getInstance().apply {
            timeInMillis = timeMillis
        }.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
}
