package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.QuizRepository
import com.example.domain.model.AppNotification
import com.example.domain.model.AvatarCharacter
import com.example.domain.model.LeaderboardEntry
import com.example.domain.model.QuizRoom
import com.example.domain.model.UiState
import com.example.domain.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SessionViewModel(
    private val repository: QuizRepository,
    private val currentUserId: String
) : ViewModel() {

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Failed to load player profile."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId)
            .map<List<AppNotification>, UiState<List<AppNotification>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Error observing notifications", root)
                emit(UiState.Error(root.message ?: "Failed to load notifications."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        repository.observeLeaderboard()
            .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Error observing leaderboard", root)
                emit(UiState.Error(root.message ?: "Failed to load leaderboard."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val recentRoomsState: StateFlow<UiState<List<QuizRoom>>> =
        repository.observeRecentRooms(currentUserId)
            .map<List<QuizRoom>, UiState<List<QuizRoom>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Error observing recent rooms", root)
                emit(UiState.Error(root.message ?: "Failed to load recent matches."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private val _isSavingProfile = MutableStateFlow(false)
    val isSavingProfile: StateFlow<Boolean> = _isSavingProfile.asStateFlow()

    private val _profileActionError = MutableStateFlow<String?>(null)
    val profileActionError: StateFlow<String?> = _profileActionError.asStateFlow()

    fun clearProfileError() {
        _profileActionError.value = null
    }

    fun createUsernameProfile(username: String, avatar: AvatarCharacter) {
        val trimmed = username.trim()
        if (trimmed.length < 2 || trimmed.length > 30) {
            _profileActionError.value = "Username must be between 2 and 30 characters."
            return
        }
        viewModelScope.launch {
            _isSavingProfile.value = true
            _profileActionError.value = null
            repository.saveNewUserProfile(trimmed, avatar)
                .onFailure { err ->
                    _profileActionError.value = err.localizedMessage ?: "Failed to save profile."
                }
            _isSavingProfile.value = false
        }
    }

    fun updateProfile(username: String, avatar: AvatarCharacter, onSuccess: () -> Unit = {}) {
        val trimmed = username.trim()
        if (trimmed.length < 2 || trimmed.length > 30) {
            _profileActionError.value = "Username must be between 2 and 30 characters."
            return
        }
        viewModelScope.launch {
            _isSavingProfile.value = true
            _profileActionError.value = null
            repository.updateProfile(trimmed, avatar)
                .onSuccess { onSuccess() }
                .onFailure { err ->
                    _profileActionError.value = err.localizedMessage ?: "Failed to update profile."
                }
            _isSavingProfile.value = false
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    private companion object {
        const val TAG = "SessionVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
