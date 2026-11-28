package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.QuizRepository
import com.example.domain.model.UserProfile
import com.example.utils.QrCodeGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class JoinRoomUiState(
    val codeInput: String = "",
    val isJoining: Boolean = false,
    val isScannerOpen: Boolean = false,
    val errorMessage: String? = null,
    val joinedRoomCode: String? = null
)

class JoinRoomViewModel(
    private val repository: QuizRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(JoinRoomUiState())
    val uiState: StateFlow<JoinRoomUiState> = _uiState.asStateFlow()

    fun onCodeInputChanged(input: String) {
        val digitsOnly = input.filter { it.isDigit() }.take(6)
        _uiState.update { it.copy(codeInput = digitsOnly, errorMessage = null) }
    }

    fun setScannerOpen(open: Boolean) {
        _uiState.update { it.copy(isScannerOpen = open, errorMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun consumeJoinedRoom() {
        _uiState.update { it.copy(joinedRoomCode = null) }
    }

    fun onQrDetected(rawValue: String, userProfile: UserProfile) {
        if (_uiState.value.isJoining) return
        val extracted = QrCodeGenerator.extractRoomCode(rawValue)
        if (extracted != null) {
            _uiState.update { it.copy(codeInput = extracted, isScannerOpen = false) }
            joinByCode(extracted, userProfile)
        } else {
            _uiState.update {
                it.copy(errorMessage = "Scanned QR code does not contain a valid 6-digit Quiz AI room code.")
            }
        }
    }

    fun joinByCode(code: String = _uiState.value.codeInput, userProfile: UserProfile) {
        val clean = code.trim()
        if (!clean.matches(Regex("^\\d{6}$"))) {
            _uiState.update { it.copy(errorMessage = "Enter a valid 6-digit room code.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isJoining = true, errorMessage = null) }
            repository.joinRoom(clean, userProfile)
                .onSuccess {
                    _uiState.update { it.copy(isJoining = false, joinedRoomCode = clean) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isJoining = false,
                            errorMessage = err.localizedMessage ?: "Failed to join room $clean."
                        )
                    }
                }
        }
    }
}
