package com.example

import android.app.Application
import android.util.Log
import com.example.data.AppDatabase
import com.example.data.LoanRepository
import com.google.firebase.FirebaseApp

class LoanBookApp : Application() {
    companion object {
        private const val TAG = "LoanBookApp"
        lateinit var instance: LoanBookApp
            private set
    }
    
    // Lazy initialization of database and repository
    val database by lazy { AppDatabase.getDatabase(this) }
    val repository by lazy { LoanRepository(database) }

    override fun onCreate() {
        super.onCreate()
        instance = this

        val firebaseApp = FirebaseApp.initializeApp(this)
        Log.d(TAG, "Firebase initialization status: ${firebaseApp?.name ?: "not-initialized"}")

        com.example.ui.theme.ThemeHelper.init(this)

        // Initialize Native Android Notification Channels and daily scheduler
        com.example.notification.NotificationHelper.createNotificationChannels(this)
        com.example.notification.NotificationHelper.scheduleDailyAlarm(this)
    }
}
