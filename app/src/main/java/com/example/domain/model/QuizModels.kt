package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AvatarCharacter(
    val id: String,
    val label: String,
    val primaryColorHex: Long,
    val secondaryColorHex: Long
) {
    ROBOT("robot", "Bot Spark", 0xFF4F46E5, 0xFFE0E7FF),
    WIZARD("wizard", "Arcane", 0xFF7C3AED, 0xFFEDE9FE),
    CYBER("cyber", "Cyber Fox", 0xFF0891B2, 0xFFCFFAFE),
    EXPLORER("explorer", "Explorer", 0xFF059669, 0xFFD1FAE5),
    PHOENIX("phoenix", "Blaze", 0xFFD97706, 0xFFFEF3C7),
    ASTRONAUT("astronaut", "Astro", 0xFFDB2777, 0xFFFCE7F3);

    companion object {
        fun fromId(raw: String): AvatarCharacter =
            entries.firstOrNull { it.id == raw } ?: ROBOT
    }
}

enum class RoomStatus(val value: String) {
    LOBBY("lobby"),
    PLAYING("playing"),
    SUDDEN_DEATH("sudden_death"),
    FINISHED("finished");

    companion object {
        fun fromValue(raw: String): RoomStatus =
            entries.firstOrNull { it.value == raw } ?: LOBBY
    }
}

enum class LifelineType(val value: String, val displayName: String) {
    OPTION_SHUFFLE("OPTION_SHUFFLE", "Option Shuffle"),
    CHANGE_QUESTION("CHANGE_QUESTION", "Change Question");

    companion object {
        fun fromValue(raw: String): LifelineType =
            entries.firstOrNull { it.value == raw } ?: OPTION_SHUFFLE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val username: String = "",
    val avatarId: String = AvatarCharacter.ROBOT.id,
    val totalScore: Long = 0L,
    val gamesPlayed: Long = 0L,
    val gamesWon: Long = 0L,
    val bestStreak: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = "system",
    val roomCode: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    val userId: String = "",
    val username: String = "",
    val avatarId: String = AvatarCharacter.ROBOT.id,
    val totalScore: Long = 0L,
    val gamesPlayed: Long = 0L,
    val gamesWon: Long = 0L,
    val lastTopic: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Question(
    val questionIndex: Long = 0L,
    val prompt: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Long = 0L,
    val explanation: String = "",
    val topic: String = "General"
) {
    fun toMap(): Map<String, Any> = mapOf(
        "questionIndex" to questionIndex,
        "prompt" to prompt,
        "options" to options,
        "correctIndex" to correctIndex,
        "explanation" to explanation,
        "topic" to topic
    )
}

@Keep
@IgnoreExtraProperties
data class PlayerState(
    val userId: String = "",
    val username: String = "",
    val avatarId: String = AvatarCharacter.ROBOT.id,
    val ready: Boolean = false,
    val score: Long = 0L,
    val correctCount: Long = 0L,
    val totalResponseTimeMs: Long = 0L,
    val lastAnsweredQuestionIndex: Long = -1L,
    val lastSelectedOption: Long = -1L,
    val usedShuffle: Boolean = false,
    val usedChangeQuestion: Boolean = false,
    val answers: List<Long> = emptyList(),
    val eliminated: Boolean = false
) {
    fun toMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "username" to username,
        "avatarId" to avatarId,
        "ready" to ready,
        "score" to score,
        "correctCount" to correctCount,
        "totalResponseTimeMs" to totalResponseTimeMs,
        "lastAnsweredQuestionIndex" to lastAnsweredQuestionIndex,
        "lastSelectedOption" to lastSelectedOption,
        "usedShuffle" to usedShuffle,
        "usedChangeQuestion" to usedChangeQuestion,
        "answers" to answers,
        "eliminated" to eliminated
    )
}

@Keep
@IgnoreExtraProperties
data class QuizRoom(
    val roomCode: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val status: String = RoomStatus.LOBBY.value,
    val topics: List<String> = emptyList(),
    val pdfFileName: String = "",
    val questionCount: Long = 10L,
    val currentQuestionIndex: Long = 0L,
    val suddenDeathMode: Boolean = false,
    val playerIds: List<String> = emptyList(),
    val players: Map<String, PlayerState> = emptyMap(),
    val questions: List<Question> = emptyList(),
    val backupQuestions: List<Question> = emptyList(),
    @ServerTimestamp val questionStartedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val roomStatus: RoomStatus
        get() = RoomStatus.fromValue(status)

    val orderedPlayers: List<PlayerState>
        get() = playerIds.mapNotNull { players[it] } +
            players.values.filter { it.userId !in playerIds }
}

@Keep
@IgnoreExtraProperties
data class LifelineEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val lifelineType: String = LifelineType.OPTION_SHUFFLE.value,
    val questionIndex: Long = 0L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)
