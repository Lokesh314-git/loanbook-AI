package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.LoanRepository
import com.example.data.UserProfile
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import android.util.Log

sealed class AuthState {
    object Idle : AuthState()
    object Loading : AuthState()
    object Unauthenticated : AuthState()
    data class NeedsProfileCompletion(val email: String, val name: String, val photoUrl: String?) : AuthState()
    data class Authenticated(val profile: UserProfile) : AuthState()
}

class AuthViewModel(private val repository: LoanRepository) : ViewModel() {

    val currentProfile: StateFlow<UserProfile?> = repository.profileFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    fun startGoogleSignIn(selectedEmail: String, selectedName: String, selectedPhotoUrl: String?, onNavigate: (Boolean) -> Unit) {
        viewModelScope.launch {
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            Log.d("AuthViewModel", "Firebase currentUser uid=${uid ?: "null"}")
            if (uid.isNullOrBlank()) {
                Log.e("AuthViewModel", "Missing FirebaseAuth currentUser after Google sign-in")
                return@launch
            }

            val dbF = try { com.google.firebase.firestore.FirebaseFirestore.getInstance() } catch (e: Exception) { null }
            if (dbF != null) {
                try {
                    val snapshot = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val task = dbF.collection("users").document(uid).get()
                        com.google.android.gms.tasks.Tasks.await(task)
                    }
                    if (snapshot != null && snapshot.exists()) {
                        val localProfile = repository.getProfileDirect()
                        if (localProfile != null && localProfile.uid != uid) {
                            repository.migrateLocalUserData(localProfile.uid, uid)
                        }
                        val existsName = snapshot.getString("name") ?: selectedName
                        val existsPhoto = snapshot.getString("photoUrl") ?: selectedPhotoUrl
                        val profile = UserProfile(
                            uid = uid,
                            name = existsName,
                            email = selectedEmail,
                            photoUrl = existsPhoto,
                            isProfileCompleted = true,
                            createdAt = snapshot.getLong("createdAt") ?: System.currentTimeMillis(),
                            lastLogin = System.currentTimeMillis()
                        )
                        repository.saveProfile(profile)
                        repository.recordConnectionTest()
                        // Trigger manual sync to fetch all historical loans/data
                        repository.forceManualSync()
                        onNavigate(true) // Profile exists; go straight to Dashboard
                        return@launch
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    android.util.Log.e("AuthViewModel", "Error fetching user profile during restore", e)
                }
            }

            // Profile doesn't exist on Firestore: Save as incomplete profile and go to Profile Setup screen
            val localProfile = repository.getProfileDirect()
            if (localProfile != null && localProfile.uid != uid) {
                repository.migrateLocalUserData(localProfile.uid, uid)
            }
            val tempProfile = UserProfile(
                uid = uid,
                name = selectedName,
                email = selectedEmail,
                photoUrl = selectedPhotoUrl,
                isProfileCompleted = false,
                createdAt = System.currentTimeMillis(),
                lastLogin = System.currentTimeMillis()
            )
            repository.saveProfile(tempProfile)
            repository.recordConnectionTest()
            onNavigate(false) // Profile doesn't exist; navigate to complete profile setup screen
        }
    }

    fun startGuestSignIn(onComplete: () -> Unit) {
        viewModelScope.launch {
            val profile = UserProfile(
                uid = "guest_user_local",
                name = "Offline Guest",
                email = "offline_guest@local.com",
                photoUrl = null,
                isProfileCompleted = true,
                createdAt = System.currentTimeMillis(),
                lastLogin = System.currentTimeMillis()
            )
            repository.saveProfile(profile)
            onComplete()
        }
    }

    fun completeProfile(name: String, email: String, photoUrl: String?, onComplete: () -> Unit) {
        viewModelScope.launch {
            val existingProfile = currentProfile.value ?: repository.getProfileDirect()
            val firebaseUid = FirebaseAuth.getInstance().currentUser?.uid
            if (firebaseUid.isNullOrBlank()) {
                Log.e("AuthViewModel", "Missing FirebaseAuth currentUser while completing profile")
                return@launch
            }

            if (existingProfile != null && existingProfile.uid != firebaseUid) {
                repository.migrateLocalUserData(existingProfile.uid, firebaseUid)
            }
            
            val profile = existingProfile?.copy(
                name = name,
                isProfileCompleted = true,
                lastLogin = System.currentTimeMillis(),
                uid = firebaseUid
            ) ?: UserProfile(
                uid = firebaseUid,
                name = name,
                email = email,
                photoUrl = photoUrl,
                isProfileCompleted = true,
                createdAt = System.currentTimeMillis(),
                lastLogin = System.currentTimeMillis()
            )
            repository.saveProfile(profile)
            repository.recordConnectionTest()
            onComplete()
        }
    }

    fun updateProfile(profile: UserProfile) {
        viewModelScope.launch {
            repository.saveProfile(profile)
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            repository.clearProfile()
            FirebaseAuth.getInstance().signOut()
            onLoggedOut()
        }
    }

    fun deleteAllUserData(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAllUserData()
            FirebaseAuth.getInstance().signOut()
            onComplete()
        }
    }
}

class AuthViewModelFactory(private val repository: LoanRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AuthViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AuthViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
