package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.GoalEntity
import com.example.data.LoanRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

class GoalViewModel(private val repository: LoanRepository) : ViewModel() {

    val goalsList: StateFlow<List<GoalEntity>> = repository.getGoals()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun addGoal(name: String, category: String, targetAmount: Double, targetDate: Long, currentSaved: Double) {
        viewModelScope.launch {
            val goal = GoalEntity(
                name = name,
                category = category,
                targetAmount = targetAmount,
                targetDate = targetDate,
                currentSaved = currentSaved
            )
            repository.createGoal(goal)
        }
    }

    fun updateGoalSavings(goal: GoalEntity, newSaved: Double) {
        viewModelScope.launch {
            val updated = goal.copy(currentSaved = newSaved.coerceIn(0.0, goal.targetAmount))
            repository.updateGoal(updated)
        }
    }

    fun deleteGoal(goal: GoalEntity) {
        viewModelScope.launch {
            repository.deleteGoal(goal)
        }
    }

    // Helper functions for forecast calculations
    fun calculateMonthlySavingsNeeded(goal: GoalEntity): Double {
        val remainingAmount = goal.targetAmount - goal.currentSaved
        if (remainingAmount <= 0) return 0.0

        val currentTime = System.currentTimeMillis()
        val timeDiffMs = goal.targetDate - currentTime
        if (timeDiffMs <= 0) {
            return remainingAmount // Under the target date, user must immediately save the remainder
        }

        // Convert ms directly to months
        val monthsRemaining = (timeDiffMs / (1000L * 60 * 60 * 24 * 30)).coerceAtLeast(1)
        return remainingAmount / monthsRemaining
    }

    fun calculateForecastText(goal: GoalEntity): String {
        val progress = (goal.currentSaved / goal.targetAmount) * 100
        return when {
            progress >= 100 -> "Goal Achieved! 🎉"
            goal.targetDate < System.currentTimeMillis() -> "Target past due. Adjust date or savings."
            else -> {
                val remainingAmount = goal.targetAmount - goal.currentSaved
                val monthlyNeeded = calculateMonthlySavingsNeeded(goal)
                if (monthlyNeeded > 0) {
                    val months = (remainingAmount / monthlyNeeded)
                    "Finish in ${months.toInt().coerceAtLeast(1)} months at current pace"
                } else {
                    "Just started tracking!"
                }
            }
        }
    }
}

class GoalViewModelFactory(private val repository: LoanRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(GoalViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return GoalViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
