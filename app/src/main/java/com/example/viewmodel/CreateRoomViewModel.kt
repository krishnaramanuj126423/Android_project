package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiQuizRepository
import com.example.data.FallbackQuestionBank
import com.example.data.QuizRepository
import com.example.domain.model.UserProfile
import com.example.utils.PdfTextExtractor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CreateRoomUiState(
    val selectedTopics: List<String> = emptyList(),
    val customTopicInput: String = "",
    val questionCount: Int = 10,
    val pdfFileName: String = "",
    val pdfPageCount: Int = 0,
    val pdfExtractedText: String = "",
    val fileMimeType: String = "",
    val fileRawBytes: ByteArray? = null,
    val isExtractingPdf: Boolean = false,
    val isGeneratingRoom: Boolean = false,
    val errorMessage: String? = null,
    val createdRoomCode: String? = null
)

class CreateRoomViewModel(
    private val aiRepository: AiQuizRepository,
    private val firestoreRepository: QuizRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreateRoomUiState())
    val uiState: StateFlow<CreateRoomUiState> = _uiState.asStateFlow()

    fun toggleTopic(topic: String) {
        _uiState.update { state ->
            val current = state.selectedTopics
            val updated = if (topic in current) {
                current - topic
            } else if (current.size < 10) {
                current + topic
            } else {
                current
            }
            state.copy(
                selectedTopics = updated,
                errorMessage = null
            )
        }
    }

    fun onCustomTopicInputChanged(value: String) {
        _uiState.update { it.copy(customTopicInput = value, errorMessage = null) }
    }

    fun addCustomTopic() {
        val clean = _uiState.value.customTopicInput.trim().take(30)
        if (clean.isBlank()) return
        _uiState.update { state ->
            val updated = if (clean !in state.selectedTopics && state.selectedTopics.size < 10) {
                state.selectedTopics + clean
            } else state.selectedTopics
            state.copy(
                selectedTopics = updated,
                customTopicInput = "",
                errorMessage = null
            )
        }
    }

    fun setQuestionCount(count: Int) {
        _uiState.update { it.copy(questionCount = count.coerceIn(MIN_QUESTIONS, MAX_QUESTIONS)) }
    }

    fun onPdfSelected(context: Context, uri: Uri) {
        onFileDropped(context, uri, releasePermission = null)
    }

    fun onFileDropped(context: Context, uri: Uri, releasePermission: (() -> Unit)? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExtractingPdf = true, errorMessage = null) }
            try {
                PdfTextExtractor.extractText(context, uri)
                    .onSuccess { extracted ->
                        _uiState.update { state ->
                            state.copy(
                                isExtractingPdf = false,
                                pdfFileName = extracted.fileName,
                                pdfPageCount = extracted.pageCount,
                                pdfExtractedText = extracted.extractedText,
                                fileMimeType = extracted.mimeType,
                                fileRawBytes = extracted.rawBytes
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isExtractingPdf = false,
                                errorMessage = err.localizedMessage ?: "Unable to read the selected local file."
                            )
                        }
                    }
            } finally {
                runCatching { releasePermission?.invoke() }
            }
        }
    }

    fun onTextDropped(rawText: String, label: String?) {
        val cleaned = rawText.replace(Regex("\\s+"), " ").trim()
        if (cleaned.length < 12) {
            _uiState.update {
                it.copy(errorMessage = "Dropped text is too short. Drop a PDF, document, or study notes.")
            }
            return
        }
        val fileName = label?.trim()?.takeIf { it.isNotBlank() }?.take(40) ?: "Dropped_Notes.txt"
        _uiState.update {
            it.copy(
                isExtractingPdf = false,
                pdfFileName = fileName,
                pdfPageCount = 1,
                pdfExtractedText = cleaned.take(12_000),
                fileMimeType = "text/plain",
                fileRawBytes = null,
                errorMessage = null
            )
        }
    }

    fun onDropError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun clearPdf() {
        _uiState.update { state ->
            state.copy(
                pdfFileName = "",
                pdfPageCount = 0,
                pdfExtractedText = "",
                fileMimeType = "",
                fileRawBytes = null,
                errorMessage = null
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun consumeCreatedRoom() {
        _uiState.update { it.copy(createdRoomCode = null) }
    }

    fun generateAndCreateRoom(hostProfile: UserProfile, useBuiltInBankOnly: Boolean = false) {
        val current = _uiState.value
        val hasLocalFile = current.pdfFileName.isNotBlank() &&
            (current.pdfExtractedText.isNotBlank() || current.fileRawBytes != null)

        val activeTopics = current.selectedTopics.ifEmpty {
            when {
                hasLocalFile -> listOf(current.pdfFileName.substringBeforeLast('.').take(28).ifBlank { "Local Study File" })
                useBuiltInBankOnly -> listOf("Built-In Dataset")
                else -> listOf("General Knowledge")
            }
        }
        val count = current.questionCount.coerceIn(MIN_QUESTIONS, MAX_QUESTIONS)

        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingRoom = true, errorMessage = null) }

            val generationResult = if (useBuiltInBankOnly) {
                val seeds = FallbackQuestionBank.sampleDatasetEntries(current.selectedTopics, count + 3)
                aiRepository.generateOptionsForDatasetEntries(seeds = seeds, mainCount = count)
            } else {
                aiRepository.generateQuizQuestions(
                    topics = current.selectedTopics,
                    pdfText = current.pdfExtractedText.takeIf { it.isNotBlank() },
                    questionCount = count,
                    fileBytes = current.fileRawBytes,
                    fileMimeType = current.fileMimeType.takeIf { it.isNotBlank() }
                )
            }

            generationResult.fold(
                onSuccess = { generated ->
                    firestoreRepository.createRoom(
                        hostProfile = hostProfile,
                        topics = activeTopics,
                        pdfFileName = current.pdfFileName,
                        questions = generated.questions,
                        backupQuestions = generated.backupQuestions
                    ).onSuccess { roomCode ->
                        _uiState.update {
                            it.copy(isGeneratingRoom = false, createdRoomCode = roomCode)
                        }
                    }.onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isGeneratingRoom = false,
                                errorMessage = err.localizedMessage ?: "Failed to open quiz room."
                            )
                        }
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isGeneratingRoom = false,
                            errorMessage = err.localizedMessage ?: "Gemini AI failed to generate questions."
                        )
                    }
                }
            )
        }
    }

    companion object {
        const val MIN_QUESTIONS = 10
        const val MAX_QUESTIONS = 20
    }
}
