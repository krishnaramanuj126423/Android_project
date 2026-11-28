package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiQuizRepository
import com.example.data.FallbackQuestionBank
import com.example.data.QuizRepository
import com.example.domain.model.LifelineEvent
import com.example.domain.model.LifelineType
import com.example.domain.model.PlayerState
import com.example.domain.model.Question
import com.example.domain.model.QuizRoom
import com.example.domain.model.RoomStatus
import com.example.domain.model.UiState
import com.example.domain.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LocalGameplayState(
    val secondsRemaining: Int = 10,
    val selectedOriginalOption: Int? = null,
    val shuffledOrderByQuestion: Map<Int, List<Int>> = emptyMap(),
    val swappedQuestionByIndex: Map<Int, Question> = emptyMap(),
    val activeLifelineBanner: LifelineEvent? = null,
    val aiWeakSpotSummary: String? = null,
    val aiAnalysisError: String? = null,
    val isLoadingAnalysis: Boolean = false,
    val isActionBusy: Boolean = false,
    val actionError: String? = null
)

class RoomMatchViewModel(
    private val firestoreRepository: QuizRepository,
    private val aiRepository: AiQuizRepository,
    private val roomCode: String,
    private val currentUserId: String
) : ViewModel() {

    val roomState: StateFlow<UiState<QuizRoom?>> = firestoreRepository.observeRoom(roomCode)
        .map<QuizRoom?, UiState<QuizRoom?>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Error observing room $roomCode", root)
            emit(UiState.Error(root.message ?: "Failed to sync room."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val lifelinesState: StateFlow<List<LifelineEvent>> =
        firestoreRepository.observeLifelines(roomCode, currentUserId)
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing lifelines", fsError ?: error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = emptyList()
            )

    private val _localState = MutableStateFlow(LocalGameplayState())
    val localState: StateFlow<LocalGameplayState> = _localState.asStateFlow()

    private var timerJob: Job? = null
    private var bannerJob: Job? = null
    private var hostAdvanceJob: Job? = null
    private var analysisJob: Job? = null
    private var activeQuestionKey: String? = null
    private var lastShownLifelineId: String? = null
    private var recordedStatsForSession: Boolean = false
    private var lastAnalyzedKey: String? = null

    init {
        viewModelScope.launch {
            roomState.collect { state ->
                if (state is UiState.Success) {
                    val room = state.data ?: return@collect
                    handleRoomSnapshot(room)
                }
            }
        }
        viewModelScope.launch {
            lifelinesState.collect { events ->
                val latest = events.lastOrNull() ?: return@collect
                if (latest.id.isNotBlank() && latest.id != lastShownLifelineId) {
                    lastShownLifelineId = latest.id
                    showLifelineBanner(latest)
                }
            }
        }
    }

    private fun handleRoomSnapshot(room: QuizRoom) {
        when (room.roomStatus) {
            RoomStatus.LOBBY -> {
                stopTimers()
                analysisJob?.cancel()
                analysisJob = null
                activeQuestionKey = null
                recordedStatsForSession = false
                lastAnalyzedKey = null
                _localState.update {
                    LocalGameplayState()
                }
            }
            RoomStatus.PLAYING, RoomStatus.SUDDEN_DEATH -> {
                recordedStatsForSession = false
                analysisJob?.cancel()
                analysisJob = null
                lastAnalyzedKey = null
                val qIdx = room.currentQuestionIndex.toInt()
                val key = "${room.status}_$qIdx"
                if (key != activeQuestionKey) {
                    activeQuestionKey = key
                    startQuestionTimer(room, qIdx)
                }

                // Check if host can auto-advance early once every active player answered this question
                if (room.hostId == currentUserId && hostAdvanceJob == null) {
                    val activePlayers = room.orderedPlayers.filter { !it.eliminated }
                    val allAnswered = activePlayers.isNotEmpty() &&
                        activePlayers.all { it.lastAnsweredQuestionIndex >= qIdx.toLong() }
                    if (allAnswered) {
                        scheduleHostAdvance(room, qIdx, delayMs = 1100L)
                    }
                }
            }
            RoomStatus.FINISHED -> {
                stopTimers()
                activeQuestionKey = null
                val myPlayer = room.players[currentUserId]
                if (myPlayer != null) {
                    val analysisKey = "${room.roomCode}_${myPlayer.answers.size}_${myPlayer.score}_${myPlayer.totalResponseTimeMs}"
                    if (analysisKey != lastAnalyzedKey) {
                        lastAnalyzedKey = analysisKey
                        loadAiPostMatchAnalysis(room)
                    }
                }
            }
        }
    }

    private fun startQuestionTimer(room: QuizRoom, questionIndex: Int) {
        timerJob?.cancel()
        hostAdvanceJob?.cancel()
        hostAdvanceJob = null

        val myPlayer = room.players[currentUserId]
        val alreadyAnswered = (myPlayer?.lastAnsweredQuestionIndex ?: -1L) >= questionIndex.toLong()
        _localState.update {
            it.copy(
                secondsRemaining = QUESTION_DURATION_SEC,
                selectedOriginalOption = if (alreadyAnswered) myPlayer?.lastSelectedOption?.toInt() else null,
                actionError = null
            )
        }

        timerJob = viewModelScope.launch {
            val startedAtMs = System.currentTimeMillis()
            for (sec in QUESTION_DURATION_SEC downTo 0) {
                _localState.update { it.copy(secondsRemaining = sec) }
                if (sec == 0) break
                delay(1000L)
            }

            // Timer hit 0: auto-submit 0 points if player hasn't answered
            val currentRoom = (roomState.value as? UiState.Success)?.data
            val latestPlayer = currentRoom?.players?.get(currentUserId)
            if (currentRoom != null &&
                latestPlayer != null &&
                !latestPlayer.eliminated &&
                latestPlayer.lastAnsweredQuestionIndex < questionIndex.toLong()
            ) {
                val elapsed = System.currentTimeMillis() - startedAtMs
                firestoreRepository.submitPlayerAnswer(
                    roomCode = roomCode,
                    questionIndex = questionIndex,
                    selectedOption = -1,
                    pointsEarned = 0L,
                    responseTimeMs = elapsed,
                    isCorrect = false,
                    eliminatedInSuddenDeath = currentRoom.suddenDeathMode
                )
            }

            if (currentRoom != null && currentRoom.hostId == currentUserId && hostAdvanceJob == null) {
                scheduleHostAdvance(currentRoom, questionIndex, delayMs = 900L)
            }
        }
    }

    private fun scheduleHostAdvance(room: QuizRoom, completedQuestionIndex: Int, delayMs: Long) {
        hostAdvanceJob?.cancel()
        hostAdvanceJob = viewModelScope.launch {
            delay(delayMs)
            val latestRoom = (roomState.value as? UiState.Success)?.data ?: return@launch
            if (latestRoom.currentQuestionIndex.toInt() != completedQuestionIndex) return@launch
            if (latestRoom.roomStatus != RoomStatus.PLAYING && latestRoom.roomStatus != RoomStatus.SUDDEN_DEATH) return@launch

            val nextIdx = completedQuestionIndex + 1
            val activeSurvivors = latestRoom.orderedPlayers.count { !it.eliminated }
            val suddenDeathDone = latestRoom.suddenDeathMode && (
                activeSurvivors == 0 || (latestRoom.playerIds.size > 1 && activeSurvivors <= 1)
            )

            if (nextIdx >= latestRoom.questions.size || suddenDeathDone) {
                firestoreRepository.finishMatch(roomCode)
            } else {
                firestoreRepository.advanceQuestion(roomCode, nextIdx)
            }
            hostAdvanceJob = null
        }
    }

    private fun showLifelineBanner(event: LifelineEvent) {
        bannerJob?.cancel()
        _localState.update { it.copy(activeLifelineBanner = event) }
        bannerJob = viewModelScope.launch {
            delay(3600L)
            _localState.update { it.copy(activeLifelineBanner = null) }
        }
    }

    fun dismissBanner() {
        bannerJob?.cancel()
        _localState.update { it.copy(activeLifelineBanner = null) }
    }

    fun clearActionError() {
        _localState.update { it.copy(actionError = null) }
    }

    fun toggleReady(player: PlayerState) {
        viewModelScope.launch {
            firestoreRepository.toggleReady(roomCode, player)
                .onFailure { err ->
                    _localState.update { it.copy(actionError = err.localizedMessage) }
                }
        }
    }

    fun startQuiz(room: QuizRoom) {
        viewModelScope.launch {
            _localState.update { it.copy(isActionBusy = true, actionError = null) }
            firestoreRepository.startQuiz(roomCode, room)
                .onFailure { err ->
                    _localState.update {
                        it.copy(actionError = err.localizedMessage ?: "Cannot start quiz.")
                    }
                }
            _localState.update { it.copy(isActionBusy = false) }
        }
    }

    fun submitAnswer(room: QuizRoom, displayedQuestion: Question, originalOptionIndex: Int) {
        val qIdx = room.currentQuestionIndex.toInt()
        val player = room.players[currentUserId] ?: return
        if (player.eliminated || player.lastAnsweredQuestionIndex >= qIdx.toLong()) return
        if (_localState.value.selectedOriginalOption != null) return

        val remainingSec = _localState.value.secondsRemaining.coerceIn(0, QUESTION_DURATION_SEC)
        val elapsedMs = ((QUESTION_DURATION_SEC - remainingSec) * 1000L).coerceAtLeast(350L)
        val isCorrect = originalOptionIndex.toLong() == displayedQuestion.correctIndex
        val points = if (isCorrect) 100L + (remainingSec * 10L) else 0L

        _localState.update { it.copy(selectedOriginalOption = originalOptionIndex) }

        viewModelScope.launch {
            firestoreRepository.submitPlayerAnswer(
                roomCode = roomCode,
                questionIndex = qIdx,
                selectedOption = originalOptionIndex,
                pointsEarned = points,
                responseTimeMs = elapsedMs,
                isCorrect = isCorrect,
                eliminatedInSuddenDeath = room.suddenDeathMode && !isCorrect
            ).onFailure { err ->
                _localState.update { it.copy(actionError = err.localizedMessage) }
            }
        }
    }

    fun useOptionShuffle(room: QuizRoom, player: PlayerState) {
        val qIdx = room.currentQuestionIndex.toInt()
        if (player.usedShuffle || _localState.value.selectedOriginalOption != null) return

        val shuffled = listOf(0, 1, 2, 3).shuffled()
        _localState.update { state ->
            state.copy(shuffledOrderByQuestion = state.shuffledOrderByQuestion + (qIdx to shuffled))
        }

        viewModelScope.launch {
            firestoreRepository.activateLifeline(
                roomCode = roomCode,
                room = room,
                playerState = player,
                type = LifelineType.OPTION_SHUFFLE,
                questionIndex = qIdx
            ).onFailure { err ->
                _localState.update { it.copy(actionError = err.localizedMessage) }
            }
        }
    }

    fun useChangeQuestion(room: QuizRoom, player: PlayerState) {
        val qIdx = room.currentQuestionIndex.toInt()
        if (player.usedChangeQuestion || _localState.value.selectedOriginalOption != null) return

        val backupPool = room.backupQuestions.ifEmpty {
            FallbackQuestionBank.generateQuiz(room.topics, 5).second
        }
        val replacement = backupPool[qIdx % backupPool.size].copy(questionIndex = qIdx.toLong())

        _localState.update { state ->
            state.copy(swappedQuestionByIndex = state.swappedQuestionByIndex + (qIdx to replacement))
        }

        viewModelScope.launch {
            firestoreRepository.activateLifeline(
                roomCode = roomCode,
                room = room,
                playerState = player,
                type = LifelineType.CHANGE_QUESTION,
                questionIndex = qIdx
            ).onFailure { err ->
                _localState.update { it.copy(actionError = err.localizedMessage) }
            }
        }
    }

    fun recordStatsIfFinished(room: QuizRoom, userProfile: UserProfile) {
        if (room.roomStatus != RoomStatus.FINISHED || recordedStatsForSession) return
        recordedStatsForSession = true
        val sorted = room.orderedPlayers.sortedWith(
            compareByDescending<PlayerState> { it.score }
                .thenBy { it.totalResponseTimeMs }
        )
        val myPlayer = room.players[currentUserId] ?: return
        val isWinner = sorted.firstOrNull()?.userId == currentUserId
        viewModelScope.launch {
            firestoreRepository.recordMatchResult(
                userProfile = userProfile,
                matchScore = myPlayer.score,
                wonMatch = isWinner,
                streakInMatch = myPlayer.correctCount,
                topic = room.topics.firstOrNull() ?: "Quiz Battle"
            )
        }
    }

    private fun loadAiPostMatchAnalysis(room: QuizRoom) {
        val myPlayer = room.players[currentUserId] ?: return
        val effectiveQuestions = room.questions.mapIndexed { idx, q ->
            _localState.value.swappedQuestionByIndex[idx] ?: q
        }
        val answers = myPlayer.answers.map { it.toInt() }
        analysisJob?.cancel()
        analysisJob = viewModelScope.launch {
            _localState.update {
                it.copy(
                    isLoadingAnalysis = true,
                    aiAnalysisError = null
                )
            }
            aiRepository.generatePostMatchAnalysis(
                questions = effectiveQuestions,
                playerAnswers = answers,
                score = myPlayer.score,
                totalResponseTimeMs = myPlayer.totalResponseTimeMs
            )
                .onSuccess { summary ->
                    _localState.update {
                        it.copy(
                            isLoadingAnalysis = false,
                            aiWeakSpotSummary = summary,
                            aiAnalysisError = null
                        )
                    }
                }
                .onFailure { err ->
                    _localState.update {
                        it.copy(
                            isLoadingAnalysis = false,
                            aiWeakSpotSummary = null,
                            aiAnalysisError = err.localizedMessage ?: "Failed to generate AI exam summary."
                        )
                    }
                }
        }
    }

    fun retryAiAnalysis(room: QuizRoom) {
        lastAnalyzedKey = null
        loadAiPostMatchAnalysis(room)
    }

    fun launchSuddenDeath(room: QuizRoom) {
        viewModelScope.launch {
            _localState.update { it.copy(isActionBusy = true, actionError = null) }
            val aiResult = aiRepository.generateQuizQuestions(
                topics = room.topics,
                pdfText = null,
                questionCount = 5,
                backupCount = 3
            )
            val (sdQuestions, sdBackups) = aiResult.fold(
                onSuccess = { it.questions to it.backupQuestions },
                onFailure = { FallbackQuestionBank.generateSuddenDeathQuestions(room.topics) }
            )
            firestoreRepository.startSuddenDeath(roomCode, room, sdQuestions, sdBackups)
                .onFailure { err ->
                    _localState.update { it.copy(actionError = err.localizedMessage) }
                }
            _localState.update { it.copy(isActionBusy = false) }
        }
    }

    fun backToLobby(room: QuizRoom) {
        viewModelScope.launch {
            _localState.update { it.copy(isActionBusy = true, actionError = null) }
            firestoreRepository.returnToLobby(roomCode, room)
                .onFailure { err ->
                    _localState.update { it.copy(actionError = err.localizedMessage) }
                }
            _localState.update { it.copy(isActionBusy = false) }
        }
    }

    fun leaveRoom(onDone: () -> Unit) {
        viewModelScope.launch {
            firestoreRepository.leaveRoom(roomCode)
            onDone()
        }
    }

    private fun stopTimers() {
        timerJob?.cancel()
        timerJob = null
        hostAdvanceJob?.cancel()
        hostAdvanceJob = null
    }

    override fun onCleared() {
        super.onCleared()
        stopTimers()
        bannerJob?.cancel()
        analysisJob?.cancel()
    }

    private companion object {
        const val TAG = "RoomMatchVM"
        const val STOP_TIMEOUT_MS = 5000L
        const val QUESTION_DURATION_SEC = 10
    }
}
