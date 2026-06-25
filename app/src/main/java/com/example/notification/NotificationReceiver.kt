package com.example.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.AppDatabase
import com.example.data.FinanceCalculator
import com.example.data.LoanEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

class NotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return

        if (action == Intent.ACTION_BOOT_COMPLETED || action == "android.intent.action.QUICKBOOT_POWERON") {
            // Automatically reschedule daily alarms upon device restart
            NotificationHelper.scheduleDailyAlarm(context)
        } else if (action == "com.example.ACTION_DAILY_REMINDER") {
            // Trigger everyday reminders checkout
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = AppDatabase.getDatabase(context)
                    val userProfileDao = db.userProfileDao()
                    val profile = userProfileDao.getProfileDirect()
                    if (profile == null) {
                        NotificationHelper.scheduleDailyAlarm(context)
                        pendingResult.finish()
                        return@launch
                    }
                    val uid = profile.uid

                    val loanDao = db.loanDao()
                    val paymentDao = db.paymentDao()
                    val goalDao = db.goalDao()

                    // Process Loan Reminders
                    if (NotificationHelper.isLoanNotificationsEnabled(context)) {
                        val activeLoans = loanDao.getLoansByStatus("ACTIVE", uid).first()
                        val today = Calendar.getInstance().apply {
                            set(Calendar.HOUR_OF_DAY, 0)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }

                        val currMonth = today.get(Calendar.MONTH)
                        val currYear = today.get(Calendar.YEAR)

                        for (loan in activeLoans) {
                            val dueDay = getDueDayOfLoan(loan)

                            // Today's due date this month
                            val dueDateThisMonth = getDueDateForMonth(dueDay, currYear, currMonth)

                            // Previous cycle due date
                            var prevMonth = currMonth - 1
                            var prevYear = currYear
                            if (prevMonth < 0) {
                                prevMonth = 11
                                prevYear = currYear - 1
                            }
                            val dueDatePrevMonth = getDueDateForMonth(dueDay, prevYear, prevMonth)

                            // Align start interval to never check before loan initiation
                            val cycleStartTime = maxOf(dueDatePrevMonth.timeInMillis, loan.loanDate)
                            
                            // Fetch loan payments to determine if settled for current cycle
                            val payments = paymentDao.getPaymentsForLoanDirect(loan.id, uid)
                            val isPaidInCycle = payments.any { payment ->
                                payment.paymentDate in (cycleStartTime + 1)..System.currentTimeMillis()
                            }

                            // 1. Check Monthly Loan Reminder (Today is due day)
                            val isTodayDue = today.get(Calendar.YEAR) == dueDateThisMonth.get(Calendar.YEAR) &&
                                    today.get(Calendar.DAY_OF_YEAR) == dueDateThisMonth.get(Calendar.DAY_OF_YEAR)

                            if (isTodayDue) {
                                if (!isPaidInCycle) {
                                    val summary = FinanceCalculator.calculateInterestSummary(loan, payments, today.timeInMillis)
                                    val isDailyInterest = FinanceCalculator.isDailyInterestLoan(loan.loanSourceType, loan.interestFrequency)
                                    val interestField = if (isDailyInterest) summary.dailyInterestAccrued else summary.monthlyInterestAccrued
                                    val interestLabel = if (isDailyInterest) "Daily Interest" else "Interest Amount"
                                    val bodyText = "${loan.name} payment is due today.\nLender: ${loan.lenderName}\n$interestLabel: ₹${"%.0f".format(interestField)}\nTap to view details."
                                    NotificationHelper.fireLoanNotification(
                                        context = context,
                                        loan = loan,
                                        typeSuffix = 1,
                                        title = "Loan Payment Reminder",
                                        body = bodyText
                                    )
                                }
                            }

                            // 2. Check Upcoming Loan Reminder (Due tomorrow)
                            val tomorrowObj = Calendar.getInstance().apply {
                                timeInMillis = today.timeInMillis
                                add(Calendar.DAY_OF_YEAR, 1)
                            }
                            val isTomorrowDue = tomorrowObj.get(Calendar.YEAR) == dueDateThisMonth.get(Calendar.YEAR) &&
                                    tomorrowObj.get(Calendar.DAY_OF_YEAR) == dueDateThisMonth.get(Calendar.DAY_OF_YEAR)

                            if (isTomorrowDue) {
                                if (!isPaidInCycle) {
                                    NotificationHelper.fireLoanNotification(
                                        context = context,
                                        loan = loan,
                                        typeSuffix = 2,
                                        title = "Upcoming Loan Reminder",
                                        body = "${loan.name} payment is due tomorrow."
                                    )
                                }
                            }

                            // 3. Check Overdue Reminder (Past due date)
                            val isPastDue = today.timeInMillis > dueDateThisMonth.timeInMillis
                            if (isPastDue) {
                                if (!isPaidInCycle) {
                                    NotificationHelper.fireLoanNotification(
                                        context = context,
                                        loan = loan,
                                        typeSuffix = 3,
                                        title = "Loan Payment Pending",
                                        body = "${loan.name} payment is overdue. Please record payment."
                                    )
                                }
                            }
                        }
                    }

                    // Process Goal Reminders
                    if (NotificationHelper.isGoalNotificationsEnabled(context)) {
                        val goals = goalDao.getAllGoals(uid).first()
                        val activeIncompleteGoals = goals.filter { it.currentSaved < it.targetAmount && it.targetDate > System.currentTimeMillis() }
                        if (activeIncompleteGoals.isNotEmpty()) {
                            // Pick one goal randomly or in rotation to motivate
                            val selectedGoal = activeIncompleteGoals.shuffled().first()
                            NotificationHelper.fireGoalNotification(
                                context = context,
                                goal = selectedGoal,
                                title = "Goal Reminder",
                                body = "Continue saving for ${selectedGoal.name}."
                            )
                        }
                    }

                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    // Reschedule alarm for next day automatically
                    NotificationHelper.scheduleDailyAlarm(context)
                    pendingResult.finish()
                }
            }
        }
    }

    private fun getDueDayOfLoan(loan: LoanEntity): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = loan.dueDate }
        return cal.get(Calendar.DAY_OF_MONTH)
    }

    private fun getDueDateForMonth(dueDay: Int, year: Int, month: Int): Calendar {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            val day = if (dueDay > maxDay) maxDay else dueDay
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal
    }
}
