package com.example.data

import com.example.domain.model.AppNotification
import com.example.domain.model.AvatarCharacter
import com.example.domain.model.LeaderboardEntry
import com.example.domain.model.LifelineEvent
import com.example.domain.model.LifelineType
import com.example.domain.model.PlayerState
import com.example.domain.model.Question
import com.example.domain.model.QuizRoom
import com.example.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface QuizRepository {
    fun observeUserProfile(userId: String): Flow<UserProfile?>
    suspend fun getUserProfile(userId: String): Result<UserProfile?>
    suspend fun saveNewUserProfile(username: String, avatar: AvatarCharacter): Result<UserProfile>
    suspend fun updateProfile(username: String, avatar: AvatarCharacter): Result<Unit>
    suspend fun recordMatchResult(
        userProfile: UserProfile,
        matchScore: Long,
        wonMatch: Boolean,
        streakInMatch: Long,
        topic: String
    ): Result<Unit>

    fun observeNotifications(userId: String): Flow<List<AppNotification>>
    suspend fun markNotificationRead(notificationId: String): Result<Unit>

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>>

    fun observeRecentRooms(userId: String): Flow<List<QuizRoom>>
    fun observeRoom(roomCode: String): Flow<QuizRoom?>

    suspend fun createRoom(
        hostProfile: UserProfile,
        topics: List<String>,
        pdfFileName: String,
        questions: List<Question>,
        backupQuestions: List<Question>
    ): Result<String>

    suspend fun joinRoom(roomCode: String, userProfile: UserProfile): Result<Unit>
    suspend fun toggleReady(roomCode: String, currentPlayer: PlayerState): Result<Unit>
    suspend fun startQuiz(roomCode: String, room: QuizRoom): Result<Unit>

    suspend fun submitPlayerAnswer(
        roomCode: String,
        questionIndex: Int,
        selectedOption: Int,
        pointsEarned: Long,
        responseTimeMs: Long,
        isCorrect: Boolean,
        eliminatedInSuddenDeath: Boolean
    ): Result<Unit>

    suspend fun advanceQuestion(roomCode: String, nextIndex: Int): Result<Unit>
    suspend fun finishMatch(roomCode: String): Result<Unit>

    suspend fun startSuddenDeath(
        roomCode: String,
        room: QuizRoom,
        suddenDeathQuestions: List<Question>,
        backupQuestions: List<Question>
    ): Result<Unit>

    suspend fun returnToLobby(roomCode: String, room: QuizRoom): Result<Unit>
    suspend fun leaveRoom(roomCode: String): Result<Unit>

    fun observeLifelines(roomCode: String, userId: String): Flow<List<LifelineEvent>>
    suspend fun activateLifeline(
        roomCode: String,
        room: QuizRoom,
        playerState: PlayerState,
        type: LifelineType,
        questionIndex: Int
    ): Result<Unit>
}
