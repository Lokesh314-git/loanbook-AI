package com.example.notification

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.LoanBookApp
import com.example.data.GoalEntity
import com.example.data.LoanEntity
import java.util.Calendar

object NotificationHelper {

    private const val CHANNEL_LOAN_REMINDERS_ID = "loan_reminders_channel"
    private const val CHANNEL_GOAL_REMINDERS_ID = "goal_reminders_channel"

    // Preferences filename
    private const val PREFS_NAME = "loanbook_notification_prefs"

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            // 1. Channel for loan/payment reminders (high importance)
            val loanChannel = NotificationChannel(
                CHANNEL_LOAN_REMINDERS_ID,
                "Payment Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifies you about upcoming, today, and overdue loan interest payments."
                enableVibration(true)
                setShowBadge(true)
            }

            // 2. Channel for savings goal encouragements (default importance)
            val goalChannel = NotificationChannel(
                CHANNEL_GOAL_REMINDERS_ID,
                "Goal Planning Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Keeps you motivated to continue saving for your financial planner goals."
                setShowBadge(true)
            }

            notificationManager.createNotificationChannel(loanChannel)
            notificationManager.createNotificationChannel(goalChannel)
        }
    }

    // --- Helper to read preferences ---
    fun isNotificationsEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean("notifications_enabled", true)
    }

    fun setNotificationsEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean("notifications_enabled", enabled).apply()
        requestSettingsSync("notifications_enabled")
    }

    fun isLoanNotificationsEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean("loan_notifications_enabled", true)
    }

    fun setLoanNotificationsEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean("loan_notifications_enabled", enabled).apply()
        requestSettingsSync("loan_notifications_enabled")
    }

    fun isGoalNotificationsEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean("goal_notifications_enabled", true)
    }

    fun setGoalNotificationsEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean("goal_notifications_enabled", enabled).apply()
        requestSettingsSync("goal_notifications_enabled")
    }

    fun isOverdueNotificationsEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean("overdue_notifications_enabled", true)
    }

    fun setOverdueNotificationsEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean("overdue_notifications_enabled", enabled).apply()
        requestSettingsSync("overdue_notifications_enabled")
    }

    fun getReminderTime(context: Context): Pair<Int, Int> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hour = prefs.getInt("reminder_hour", 9)
        val minute = prefs.getInt("reminder_minute", 0)
        return Pair(hour, minute)
    }

    fun setReminderTime(context: Context, hour: Int, minute: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt("reminder_hour", hour)
            .putInt("reminder_minute", minute)
            .apply()

        // Re-schedule alarm with new configuration
        scheduleDailyAlarm(context)
        requestSettingsSync("reminder_time")
    }

    // --- Schedule system daily alarm ---
    fun scheduleDailyAlarm(context: Context) {
        val (hour, minute) = getReminderTime(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            action = "com.example.ACTION_DAILY_REMINDER"
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            9999,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        calendar.timeInMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.set(
                        AlarmManager.RTC_WAKEUP,
                        calendar.timeInMillis,
                        pendingIntent
                    )
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
            }
        } catch (e: Exception) {
            alarmManager.set(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                pendingIntent
            )
        }
    }

    fun cancelDailyAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            action = "com.example.ACTION_DAILY_REMINDER"
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            9999,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    // --- Fire Specific Notifications ---
    fun fireLoanNotification(
        context: Context,
        loan: LoanEntity,
        typeSuffix: Int, // 1: Today, 2: Upcoming, 3: Overdue
        title: String,
        body: String
    ) {
        if (!isNotificationsEnabled(context) || !isLoanNotificationsEnabled(context)) return

        // Overdue specific toggle check
        if (typeSuffix == 3 && !isOverdueNotificationsEnabled(context)) return

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Content intent to navigate directly to Loan detail log
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("loan_id", loan.id)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            (loan.id * 100 + typeSuffix).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_LOAN_REMINDERS_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info) // System standard information icon fallback
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify((loan.id * 100 + typeSuffix).toInt(), notification)
    }

    fun fireGoalNotification(
        context: Context,
        goal: GoalEntity,
        title: String,
        body: String
    ) {
        if (!isNotificationsEnabled(context) || !isGoalNotificationsEnabled(context)) return

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Navigate to Goals tab by launch
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            (goal.id * 100 + 4).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_GOAL_REMINDERS_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify((goal.id * 100 + 4).toInt(), notification)
    }

    // Cancel all notifications for a specific loan when archived or paid
    fun cancelLoanNotifications(context: Context, loanId: Long) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel((loanId * 100 + 1).toInt())
        notificationManager.cancel((loanId * 100 + 2).toInt())
        notificationManager.cancel((loanId * 100 + 3).toInt())
    }

    private fun requestSettingsSync(reason: String) {
        try {
            LoanBookApp.instance.repository.syncCurrentSettingsAsync(reason)
        } catch (e: Exception) {
            Log.w("NotificationHelper", "Cloud settings sync unavailable for $reason", e)
        }
    }
}
