package com.example.data

import com.example.domain.model.AppNotification
import com.example.domain.model.AvatarCharacter
import com.example.domain.model.LeaderboardEntry
import com.example.domain.model.LifelineEvent
import com.example.domain.model.LifelineType
import com.example.domain.model.PlayerState
import com.example.domain.model.Question
import com.example.domain.model.QuizRoom
import com.example.domain.model.RoomStatus
import com.example.domain.model.UserProfile
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * In-memory session store for Guest Mode.
 * Allows instant quiz creation, solo play (1 player), AI generation, lifelines,
 * and post-match review without requiring Google Sign-In or touching Firestore.
 */
class GuestQuizRepository(
    initialDisplayName: String = ""
) : QuizRepository {

    private val cleanInitialName = initialDisplayName.trim()
        .takeIf { it.length in 2..30 }
        ?: "Guest Player"

    private val profileFlow = MutableStateFlow(
        UserProfile(
            userId = GUEST_UID,
            username = cleanInitialName,
            avatarId = AvatarCharacter.ROBOT.id,
            totalScore = 0L,
            gamesPlayed = 0L,
            gamesWon = 0L,
            bestStreak = 0L,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
    )

    private val notificationsFlow = MutableStateFlow(
        listOf(
            AppNotification(
                id = "guest_welcome",
                userId = GUEST_UID,
                title = "Guest Mode Active",
                message = "Create a quiz from any PDF or topic and start playing right away—no login required!",
                type = "system",
                roomCode = "",
                read = false,
                createdAt = Timestamp.now()
            )
        )
    )

    private val roomsFlow = MutableStateFlow<Map<String, QuizRoom>>(emptyMap())
    private val lifelinesByRoomFlow = MutableStateFlow<Map<String, List<LifelineEvent>>>(emptyMap())

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = profileFlow

    override suspend fun getUserProfile(userId: String): Result<UserProfile?> =
        Result.success(profileFlow.value)

    override suspend fun saveNewUserProfile(
        username: String,
        avatar: AvatarCharacter
    ): Result<UserProfile> {
        val cleanName = username.trim().ifBlank { "Guest Player" }.take(30)
        val updated = profileFlow.value.copy(
            username = cleanName,
            avatarId = avatar.id,
            updatedAt = Timestamp.now()
        )
        profileFlow.value = updated
        return Result.success(updated)
    }

    override suspend fun updateProfile(username: String, avatar: AvatarCharacter): Result<Unit> {
        val cleanName = username.trim()
        if (cleanName.length !in 2..30) {
            return Result.failure(IllegalArgumentException("Username must be between 2 and 30 characters."))
        }
        profileFlow.update {
            it.copy(
                username = cleanName,
                avatarId = avatar.id,
                updatedAt = Timestamp.now()
            )
        }
        return Result.success(Unit)
    }

    override suspend fun recordMatchResult(
        userProfile: UserProfile,
        matchScore: Long,
        wonMatch: Boolean,
        streakInMatch: Long,
        topic: String
    ): Result<Unit> {
        val cleanTopic = topic.ifBlank { "Quiz Battle" }.take(80)
        profileFlow.update { current ->
            current.copy(
                totalScore = current.totalScore + matchScore.coerceAtLeast(0L),
                gamesPlayed = current.gamesPlayed + 1L,
                gamesWon = current.gamesWon + if (wonMatch) 1L else 0L,
                bestStreak = maxOf(current.bestStreak, streakInMatch),
                updatedAt = Timestamp.now()
            )
        }
        notificationsFlow.update { list ->
            val note = AppNotification(
                id = "guest_match_${System.currentTimeMillis()}",
                userId = GUEST_UID,
                title = "Guest Match Complete",
                message = "You scored $matchScore pts in $cleanTopic.",
                type = "match_result",
                roomCode = "",
                read = false,
                createdAt = Timestamp.now()
            )
            listOf(note) + list
        }
        return Result.success(Unit)
    }

    override fun observeNotifications(userId: String): Flow<List<AppNotification>> = notificationsFlow

    override suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        notificationsFlow.update { list ->
            list.map { if (it.id == notificationId) it.copy(read = true) else it }
        }
        return Result.success(Unit)
    }

    override fun observeLeaderboard(): Flow<List<LeaderboardEntry>> =
        profileFlow.map { p ->
            listOf(
                LeaderboardEntry(
                    userId = p.userId,
                    username = p.username,
                    avatarId = p.avatarId,
                    totalScore = p.totalScore,
                    gamesPlayed = p.gamesPlayed,
                    gamesWon = p.gamesWon,
                    lastTopic = if (p.gamesPlayed > 0) "Guest Session" else "Ready to Play",
                    updatedAt = p.updatedAt
                )
            )
        }

    override fun observeRecentRooms(userId: String): Flow<List<QuizRoom>> =
        roomsFlow.map { rooms ->
            rooms.values.sortedByDescending { it.updatedAt?.seconds ?: 0L }.take(10)
        }

    override fun observeRoom(roomCode: String): Flow<QuizRoom?> =
        roomsFlow.map { it[roomCode] }

    override suspend fun createRoom(
        hostProfile: UserProfile,
        topics: List<String>,
        pdfFileName: String,
        questions: List<Question>,
        backupQuestions: List<Question>
    ): Result<String> {
        val roomCode = (100_000..999_999).random().toString()
        val now = Timestamp.now()
        val hostPlayer = PlayerState(
            userId = GUEST_UID,
            username = hostProfile.username.ifBlank { "Guest Player" }.take(30),
            avatarId = hostProfile.avatarId,
            ready = true
        )
        val room = QuizRoom(
            roomCode = roomCode,
            hostId = GUEST_UID,
            hostName = hostPlayer.username,
            status = RoomStatus.LOBBY.value,
            topics = topics.ifEmpty { listOf("General Knowledge") }.take(10),
            pdfFileName = pdfFileName.take(120),
            questionCount = questions.size.toLong(),
            currentQuestionIndex = 0L,
            suddenDeathMode = false,
            playerIds = listOf(GUEST_UID),
            players = mapOf(GUEST_UID to hostPlayer),
            questions = questions,
            backupQuestions = backupQuestions.take(10),
            questionStartedAt = now,
            createdAt = now,
            updatedAt = now
        )
        roomsFlow.update { it + (roomCode to room) }
        return Result.success(roomCode)
    }

    override suspend fun joinRoom(roomCode: String, userProfile: UserProfile): Result<Unit> {
        return Result.failure(
            IllegalStateException("Joining friends' online rooms requires Google Sign-In.")
        )
    }

    override suspend fun toggleReady(roomCode: String, currentPlayer: PlayerState): Result<Unit> {
        roomsFlow.update { rooms ->
            val room = rooms[roomCode] ?: return@update rooms
            val updatedPlayer = currentPlayer.copy(ready = !currentPlayer.ready)
            rooms + (roomCode to room.copy(
                players = room.players + (GUEST_UID to updatedPlayer),
                updatedAt = Timestamp.now()
            ))
        }
        return Result.success(Unit)
    }

    override suspend fun startQuiz(roomCode: String, room: QuizRoom): Result<Unit> {
        if (room.playerIds.isEmpty()) {
            return Result.failure(IllegalStateException("At least 1 player is required to start."))
        }
        val resetPlayers = room.players.mapValues { (_, p) ->
            p.copy(
                score = 0L,
                correctCount = 0L,
                totalResponseTimeMs = 0L,
                lastAnsweredQuestionIndex = -1L,
                lastSelectedOption = -1L,
                usedShuffle = false,
                usedChangeQuestion = false,
                answers = emptyList(),
                eliminated = false
            )
        }
        roomsFlow.update { rooms ->
            val current = rooms[roomCode] ?: room
            rooms + (roomCode to current.copy(
                status = RoomStatus.PLAYING.value,
                currentQuestionIndex = 0L,
                suddenDeathMode = false,
                players = resetPlayers,
                questionStartedAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            ))
        }
        return Result.success(Unit)
    }

    override suspend fun submitPlayerAnswer(
        roomCode: String,
        questionIndex: Int,
        selectedOption: Int,
        pointsEarned: Long,
        responseTimeMs: Long,
        isCorrect: Boolean,
        eliminatedInSuddenDeath: Boolean
    ): Result<Unit> {
        roomsFlow.update { rooms ->
            val room = rooms[roomCode] ?: return@update rooms
            val existingPlayer = room.players[GUEST_UID] ?: return@update rooms
            if (existingPlayer.lastAnsweredQuestionIndex >= questionIndex.toLong()) {
                return@update rooms
            }
            val updatedAnswers = existingPlayer.answers.toMutableList()
            while (updatedAnswers.size < questionIndex) {
                updatedAnswers.add(-1L)
            }
            updatedAnswers.add(selectedOption.toLong())
            val updatedPlayer = existingPlayer.copy(
                score = existingPlayer.score + pointsEarned,
                correctCount = existingPlayer.correctCount + if (isCorrect) 1L else 0L,
                totalResponseTimeMs = existingPlayer.totalResponseTimeMs + responseTimeMs.coerceAtLeast(0L),
                lastAnsweredQuestionIndex = questionIndex.toLong(),
                lastSelectedOption = selectedOption.toLong(),
                answers = updatedAnswers,
                eliminated = existingPlayer.eliminated || eliminatedInSuddenDeath
            )
            rooms + (roomCode to room.copy(
                players = room.players + (GUEST_UID to updatedPlayer),
                updatedAt = Timestamp.now()
            ))
        }
        return Result.success(Unit)
    }

    override suspend fun advanceQuestion(roomCode: String, nextIndex: Int): Result<Unit> {
        roomsFlow.update { rooms ->
            val room = rooms[roomCode] ?: return@update rooms
            if (room.currentQuestionIndex >= nextIndex.toLong()) return@update rooms
            rooms + (roomCode to room.copy(
                currentQuestionIndex = nextIndex.toLong(),
                questionStartedAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            ))
        }
        return Result.success(Unit)
    }

    override suspend fun finishMatch(roomCode: String): Result<Unit> {
        roomsFlow.update { rooms ->
            val room = rooms[roomCode] ?: return@update rooms
            rooms + (roomCode to room.copy(
                status = RoomStatus.FINISHED.value,
                updatedAt = Timestamp.now()
            ))
        }
        return Result.success(Unit)
    }

    override suspend fun startSuddenDeath(
        roomCode: String,
        room: QuizRoom,
        suddenDeathQuestions: List<Question>,
        backupQuestions: List<Question>
    ): Result<Unit> {
        val resetPlayers = room.players.mapValues { (_, p) ->
            p.copy(
                score = 0L,
                correctCount = 0L,
                totalResponseTimeMs = 0L,
                lastAnsweredQuestionIndex = -1L,
                lastSelectedOption = -1L,
                usedShuffle = false,
                usedChangeQuestion = false,
                answers = emptyList(),
                eliminated = false
            )
        }
        roomsFlow.update { rooms ->
            val current = rooms[roomCode] ?: room
            rooms + (roomCode to current.copy(
                status = RoomStatus.SUDDEN_DEATH.value,
                suddenDeathMode = true,
                questionCount = suddenDeathQuestions.size.toLong(),
                currentQuestionIndex = 0L,
                questions = suddenDeathQuestions,
                backupQuestions = backupQuestions.take(5),
                players = resetPlayers,
                questionStartedAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            ))
        }
        return Result.success(Unit)
    }

    override suspend fun returnToLobby(roomCode: String, room: QuizRoom): Result<Unit> {
        val resetPlayers = room.players.mapValues { (_, p) ->
            p.copy(
                ready = true,
                score = 0L,
                correctCount = 0L,
                totalResponseTimeMs = 0L,
                lastAnsweredQuestionIndex = -1L,
                lastSelectedOption = -1L,
                usedShuffle = false,
                usedChangeQuestion = false,
                answers = emptyList(),
                eliminated = false
            )
        }
        roomsFlow.update { rooms ->
            val current = rooms[roomCode] ?: room
            rooms + (roomCode to current.copy(
                status = RoomStatus.LOBBY.value,
                suddenDeathMode = false,
                currentQuestionIndex = 0L,
                players = resetPlayers,
                updatedAt = Timestamp.now()
            ))
        }
        return Result.success(Unit)
    }

    override suspend fun leaveRoom(roomCode: String): Result<Unit> {
        return Result.success(Unit)
    }

    override fun observeLifelines(roomCode: String, userId: String): Flow<List<LifelineEvent>> =
        lifelinesByRoomFlow.map { it[roomCode].orEmpty() }

    override suspend fun activateLifeline(
        roomCode: String,
        room: QuizRoom,
        playerState: PlayerState,
        type: LifelineType,
        questionIndex: Int
    ): Result<Unit> {
        val updatedPlayer = when (type) {
            LifelineType.OPTION_SHUFFLE -> {
                if (playerState.usedShuffle) return Result.failure(IllegalStateException("Option Shuffle already used."))
                playerState.copy(usedShuffle = true)
            }
            LifelineType.CHANGE_QUESTION -> {
                if (playerState.usedChangeQuestion) return Result.failure(IllegalStateException("Change Question already used."))
                playerState.copy(usedChangeQuestion = true)
            }
        }
        roomsFlow.update { rooms ->
            val current = rooms[roomCode] ?: return@update rooms
            rooms + (roomCode to current.copy(
                players = current.players + (GUEST_UID to updatedPlayer),
                updatedAt = Timestamp.now()
            ))
        }
        val event = LifelineEvent(
            id = UUID.randomUUID().toString(),
            userId = GUEST_UID,
            username = playerState.username.ifBlank { "Guest Player" },
            lifelineType = type.value,
            questionIndex = questionIndex.toLong(),
            memberUids = listOf(GUEST_UID),
            createdAt = Timestamp.now()
        )
        lifelinesByRoomFlow.update { map ->
            val currentList = map[roomCode].orEmpty()
            map + (roomCode to (currentList + event))
        }
        return Result.success(Unit)
    }

    companion object {
        const val GUEST_UID = "guest_local_player"
    }
}
