package com.example

import com.example.data.FinanceCalculator
import com.example.data.LoanEntity
import com.example.data.PaymentEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ExampleUnitTest {

    @Test
    fun testEmiCalculations() {
        val principal = 100000.0
        val rate = 12.0 // 12% PA
        val tenure = 12 // 12 Months

        val result = FinanceCalculator.calculateEmi(principal, rate, tenure)

        // For 1L @ 12% for 12 months, EMI should be approximately 8884.88
        assertEquals(8884.88, result.emi, 1.0)
        assertEquals(6618.55, result.totalInterest, 50.0) // approx
        assertEquals(106618.55, result.totalRepayment, 50.0)
    }

    @Test
    fun testEmiEdgeCaseZero() {
        val result = FinanceCalculator.calculateEmi(0.0, 10.0, 12)
        assertEquals(0.0, result.emi, 0.0)
        assertEquals(0.0, result.totalInterest, 0.0)
        assertEquals(0.0, result.totalRepayment, 0.0)
    }

    @Test
    fun testSipCalculations() {
        val monthly = 5000.0
        val rate = 12.0
        val years = 10

        val result = FinanceCalculator.calculateSip(monthly, rate, years)

        // 5k monthly for 10 years at 12% accumulates to approx 11,61,695
        assertTrue(result.futureValue > 1160000.0)
        assertEquals(600000.0, result.totalInvested, 0.0) // 5000 * 12 * 10
        assertTrue(result.estimatedReturn > 560000.0)
    }

    @Test
    fun testSwpSustainability() {
        val initial = 500000.0
        val monthly = 4000.0
        val rate = 10.0 // 10% annual on 5L is 50,000 annually. 4k monthly is 48k annually.
        // Thus, 50k returned interest is greater than 48k withdrawal. It should be sustainable forever!

        val result = FinanceCalculator.calculateSwp(initial, monthly, rate, 10)

        assertTrue(result.isSustainableForever)
        assertTrue(result.remainingCorpus >= initial)
    }

    @Test
    fun testLumpsumCalculations() {
        val principal = 100000.0
        val rate = 12.0
        val years = 5

        val result = FinanceCalculator.calculateLumpsum(principal, rate, years)

        // 100,000 * (1.12)^5 = approx 176234.17
        assertEquals(176234.17, result.futureValue, 50.0)
        assertEquals(76234.17, result.profit, 50.0)
    }

    @Test
    fun testLoanInterestSummaryWithPayments() {
        val loan = LoanEntity(
            id = 1,
            name = "Test Vehicle Loan",
            type = "VEHICLE",
            lenderName = "SBI",
            amount = 100000.0,
            interestRate = 2.0, // 2% P.M.
            loanDate = System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000), // 30 days ago (~1 month)
            dueDate = System.currentTimeMillis() + (300L * 24 * 60 * 60 * 1000),
            loanSourceType = "Other",
            interestFrequency = "monthly",
            interestType = "simple"
        )

        val payments = listOf(
            PaymentEntity(id = 1, loanId = 1, amount = 1000.0, paymentDate = System.currentTimeMillis(), paymentType = "INTEREST"),
            PaymentEntity(id = 2, loanId = 1, amount = 10000.0, paymentDate = System.currentTimeMillis(), paymentType = "PRINCIPAL")
        )

        val summary = FinanceCalculator.calculateInterestSummary(loan, payments)

        // Monthly interest = 100000 * (2.0 / 100.0) = 2000.0
        assertEquals(2000.0, summary.monthlyInterestAccrued, 0.0)
        assertEquals(1000.0, summary.totalInterestPaid, 0.0)
        assertEquals(90000.0, summary.outstandingPrincipal, 0.0) // 100k - 10k principal paid
        assertEquals(11000.0, summary.totalPaid, 0.0) // 1k interest + 10k principal
    }

    @Test
    fun testCompoundInterestCalculation() {
        // Test compound interest compounding monthly for a Bank loan
        val bankLoan = LoanEntity(
            id = 2,
            name = "Compound Loan",
            type = "PERSONAL",
            lenderName = "SBI",
            amount = 10000.0,
            interestRate = 1.0, // 1% P.M. (12% per year)
            loanDate = System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000), // 30 days elapsed (~1 month)
            dueDate = System.currentTimeMillis() + (300L * 24 * 60 * 60 * 1000),
            loanSourceType = "Bank",
            interestFrequency = "monthly",
            interestType = "compound",
            compoundFrequency = "monthly"
        )

        val summary = FinanceCalculator.calculateInterestSummary(bankLoan, emptyList())

        // Under compound interest (monthly compounding, 30 days elapsed):
        // r_a = 0.01 * 12 = 0.12 per year
        // elapsed portion of year = 30 / 360 = 1 / 12
        // amountWithCompoundInterest = 10000 * (1 + 0.12 / 12)^(12 * 1/12) = 10000 * 1.01 = 10100
        // accrued interest = 100.0
        assertEquals(100.0, summary.remainingInterest, 1.0)
    }

    @Test
    fun testDecimalInterestPercentageAccuracy() {
        // 1.5% interest rate on 10,000 should give 150.0 monthly interest
        val loan = LoanEntity(
            id = 3,
            name = "Decimal Rate Loan",
            type = "PERSONAL",
            lenderName = "Friend",
            amount = 10000.0,
            interestRate = 1.5, // 1.5% P.M.
            loanDate = System.currentTimeMillis(),
            dueDate = System.currentTimeMillis(),
            loanSourceType = "Friend/Relative"
        )

        val summary = FinanceCalculator.calculateInterestSummary(loan, emptyList())
        assertEquals(150.0, summary.monthlyInterestAccrued, 0.0)
    }

    @Test
    fun testMonthlyInterestStaysFixedForCalendarMonth() {
        val loan = LoanEntity(
            id = 4,
            name = "Monthly Pawn Loan",
            type = "PERSONAL",
            lenderName = "Pawn Shop",
            amount = 10000.0,
            interestRate = 2.0,
            loanDate = date(2026, Calendar.JUNE, 25),
            dueDate = date(2026, Calendar.AUGUST, 25),
            loanSourceType = "Pawn Shop",
            interestFrequency = "monthly"
        )

        val juneSummary = FinanceCalculator.calculateInterestSummary(
            loan = loan,
            payments = emptyList(),
            asOfMillis = date(2026, Calendar.JUNE, 30)
        )
        assertEquals(200.0, juneSummary.monthlyInterestAccrued, 0.0)
        assertEquals(0.0, juneSummary.dailyInterestAccrued, 0.0)
        assertEquals(200.0, juneSummary.remainingInterest, 0.0)

        val julySummary = FinanceCalculator.calculateInterestSummary(
            loan = loan,
            payments = emptyList(),
            asOfMillis = date(2026, Calendar.JULY, 1)
        )
        assertEquals(200.0, julySummary.monthlyInterestAccrued, 0.0)
        assertEquals(400.0, julySummary.remainingInterest, 0.0)
    }

    @Test
    fun testDailyInterestUsesCurrentMonthDayCount() {
        val loan = LoanEntity(
            id = 5,
            name = "Daily Jewellery Loan",
            type = "GOLD",
            lenderName = "Jewellery Shop",
            amount = 10000.0,
            interestRate = 2.0,
            loanDate = date(2026, Calendar.JUNE, 1),
            dueDate = date(2026, Calendar.JUNE, 30),
            loanSourceType = "Jewellery Shop",
            interestFrequency = "daily"
        )

        val summary = FinanceCalculator.calculateInterestSummary(
            loan = loan,
            payments = emptyList(),
            asOfMillis = date(2026, Calendar.JUNE, 10)
        )

        assertEquals(200.0, summary.monthlyInterestAccrued, 0.0)
        assertEquals(200.0 / 30.0, summary.dailyInterestAccrued, 0.0001)
        assertEquals(200.0 / 30.0 * 10.0, summary.remainingInterest, 0.0001)
    }

    @Test
    fun testDailyInterestRecalculatesAcrossLeapYearAndMonthTransition() {
        val loan = LoanEntity(
            id = 6,
            name = "Leap Year Daily Loan",
            type = "PERSONAL",
            lenderName = "Finance Company",
            amount = 10000.0,
            interestRate = 2.0,
            loanDate = date(2024, Calendar.FEBRUARY, 27),
            dueDate = date(2024, Calendar.MARCH, 10),
            loanSourceType = "Finance Company",
            interestFrequency = "daily"
        )

        val summary = FinanceCalculator.calculateInterestSummary(
            loan = loan,
            payments = emptyList(),
            asOfMillis = date(2024, Calendar.MARCH, 2)
        )

        val febDaily = 200.0 / 29.0
        val marDaily = 200.0 / 31.0

        assertEquals(200.0, summary.monthlyInterestAccrued, 0.0)
        assertEquals(marDaily, summary.dailyInterestAccrued, 0.0001)
        assertEquals((febDaily * 3.0) + (marDaily * 2.0), summary.remainingInterest, 0.0001)
    }

    @Test
    fun testMonthlyPrincipalPaymentChangesFutureCycleOnly() {
        val loan = LoanEntity(
            id = 7,
            name = "Monthly Gold Loan",
            type = "GOLD",
            lenderName = "Local Shop",
            amount = 10000.0,
            interestRate = 2.0,
            loanDate = date(2026, Calendar.JUNE, 1),
            dueDate = date(2026, Calendar.AUGUST, 1),
            loanSourceType = "Jewellery Shop",
            interestFrequency = "monthly"
        )

        val payments = listOf(
            PaymentEntity(
                id = 1,
                loanId = 7,
                amount = 2000.0,
                paymentDate = date(2026, Calendar.JULY, 10),
                paymentType = "PRINCIPAL"
            )
        )

        val julySummary = FinanceCalculator.calculateInterestSummary(
            loan = loan,
            payments = payments,
            asOfMillis = date(2026, Calendar.JULY, 15)
        )
        assertEquals(8000.0, julySummary.outstandingPrincipal, 0.0)
        assertEquals(200.0, julySummary.monthlyInterestAccrued, 0.0)

        val augustSummary = FinanceCalculator.calculateInterestSummary(
            loan = loan,
            payments = payments,
            asOfMillis = date(2026, Calendar.AUGUST, 1)
        )
        assertEquals(160.0, augustSummary.monthlyInterestAccrued, 0.0)
        assertEquals(8000.0, augustSummary.outstandingPrincipal, 0.0)
    }

    @Test
    fun testDailyPrincipalPaymentChangesSubsequentDays() {
        val loan = LoanEntity(
            id = 8,
            name = "Daily Pawn Loan",
            type = "PERSONAL",
            lenderName = "Pawn Shop",
            amount = 10000.0,
            interestRate = 2.0,
            loanDate = date(2026, Calendar.JUNE, 1),
            dueDate = date(2026, Calendar.JUNE, 30),
            loanSourceType = "Pawn Shop",
            interestFrequency = "daily"
        )

        val payments = listOf(
            PaymentEntity(
                id = 1,
                loanId = 8,
                amount = 2000.0,
                paymentDate = date(2026, Calendar.JUNE, 15),
                paymentType = "PRINCIPAL"
            )
        )

        val summary = FinanceCalculator.calculateInterestSummary(
            loan = loan,
            payments = payments,
            asOfMillis = date(2026, Calendar.JUNE, 20)
        )

        assertEquals(8000.0, summary.outstandingPrincipal, 0.0)
        assertEquals(8000.0 * 0.02 / 30.0, summary.dailyInterestAccrued, 0.0001)
        assertEquals((200.0 / 30.0 * 15.0) + (160.0 / 30.0 * 5.0), summary.remainingInterest, 0.0001)
    }
}

private fun date(year: Int, month: Int, day: Int): Long {
    return Calendar.getInstance().apply {
        clear()
        set(year, month, day, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
