package com.example.data

import android.content.Context
import com.example.R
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
import com.example.utils.OperationType
import com.example.utils.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class QuizFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : QuizRepository {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // --- User Profile ---

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Cross-user profile observation is not permitted." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    unwrapAndLogFlowError(error, OperationType.GET, path, uid)
                }
        )
    }

    override suspend fun getUserProfile(userId: String): Result<UserProfile?> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user profile read denied." }
            val snap = db.collection("users").document(uid).get().await()
            val profile = if (snap.exists()) {
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    override suspend fun saveNewUserProfile(username: String, avatar: AvatarCharacter): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid"
        return try {
            val cleanName = username.trim()
            require(cleanName.length in 2..30) { "Username must be between 2 and 30 characters." }

            val userPayload = mapOf(
                "userId" to uid,
                "username" to cleanName,
                "avatarId" to avatar.id,
                "totalScore" to 0L,
                "gamesPlayed" to 0L,
                "gamesWon" to 0L,
                "bestStreak" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).set(userPayload).await()

            val leaderboardPayload = mapOf(
                "userId" to uid,
                "username" to cleanName,
                "avatarId" to avatar.id,
                "totalScore" to 0L,
                "gamesPlayed" to 0L,
                "gamesWon" to 0L,
                "lastTopic" to "New Challenger",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("leaderboard").document(uid).set(leaderboardPayload).await()

            // Seed a welcome notification for the user
            val notifRef = db.collection("users").document(uid).collection("notifications").document()
            notifRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to "Welcome to Quiz AI",
                    "message" to "Create a room with a PDF or topic, or scan a friend's QR code to battle!",
                    "type" to "system",
                    "roomCode" to "",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(
                UserProfile(
                    userId = uid,
                    username = cleanName,
                    avatarId = avatar.id
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateProfile(username: String, avatar: AvatarCharacter): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid"
        return try {
            val cleanName = username.trim()
            require(cleanName.length in 2..30) { "Username must be between 2 and 30 characters." }

            db.collection("users").document(uid).update(
                mapOf(
                    "username" to cleanName,
                    "avatarId" to avatar.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val lbRef = db.collection("leaderboard").document(uid)
            val lbSnap = lbRef.get().await()
            if (lbSnap.exists()) {
                lbRef.update(
                    mapOf(
                        "username" to cleanName,
                        "avatarId" to avatar.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                lbRef.set(
                    mapOf(
                        "userId" to uid,
                        "username" to cleanName,
                        "avatarId" to avatar.id,
                        "totalScore" to 0L,
                        "gamesPlayed" to 0L,
                        "gamesWon" to 0L,
                        "lastTopic" to "Quiz AI",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun recordMatchResult(
        userProfile: UserProfile,
        matchScore: Long,
        wonMatch: Boolean,
        streakInMatch: Long,
        topic: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid"
        return try {
            val newTotalScore = userProfile.totalScore + matchScore.coerceAtLeast(0L)
            val newGamesPlayed = userProfile.gamesPlayed + 1L
            val newGamesWon = userProfile.gamesWon + if (wonMatch) 1L else 0L
            val newBestStreak = maxOf(userProfile.bestStreak, streakInMatch)

            db.collection("users").document(uid).update(
                mapOf(
                    "totalScore" to newTotalScore,
                    "gamesPlayed" to newGamesPlayed,
                    "gamesWon" to newGamesWon,
                    "bestStreak" to newBestStreak,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val cleanTopic = topic.ifBlank { "Quiz Battle" }.take(80)
            val lbRef = db.collection("leaderboard").document(uid)
            val lbSnap = lbRef.get().await()
            if (lbSnap.exists()) {
                lbRef.update(
                    mapOf(
                        "username" to userProfile.username,
                        "avatarId" to userProfile.avatarId,
                        "totalScore" to newTotalScore,
                        "gamesPlayed" to newGamesPlayed,
                        "gamesWon" to newGamesWon,
                        "lastTopic" to cleanTopic,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                lbRef.set(
                    mapOf(
                        "userId" to uid,
                        "username" to userProfile.username,
                        "avatarId" to userProfile.avatarId,
                        "totalScore" to newTotalScore,
                        "gamesPlayed" to newGamesPlayed,
                        "gamesWon" to newGamesWon,
                        "lastTopic" to cleanTopic,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val notifRef = db.collection("users").document(uid).collection("notifications").document()
            notifRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to if (wonMatch) "Victory!" else "Match Complete",
                    "message" to "You scored $matchScore pts in $cleanTopic.",
                    "type" to "match_result",
                    "roomCode" to "",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Notifications ---

    override fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Cross-user notification read denied." }
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    unwrapAndLogFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    override suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid/notifications/$notificationId"
        return try {
            require(notificationId.isNotBlank())
            db.collection("users").document(uid).collection("notifications")
                .document(notificationId)
                .update("read", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Public Leaderboard ---

    override fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .whereGreaterThanOrEqualTo("totalScore", 0L)
                .orderBy("totalScore", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    unwrapAndLogFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    // --- Rooms & Multiplayer ---

    override fun observeRecentRooms(userId: String): Flow<List<QuizRoom>> = flow {
        val uid = requireUserId()
        require(uid == userId)
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereArrayContains("playerIds", uid)
                .limit(10)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(QuizRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    unwrapAndLogFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    override fun observeRoom(roomCode: String): Flow<QuizRoom?> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomCode"
        emitAll(
            db.collection("rooms").document(roomCode)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(QuizRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    unwrapAndLogFlowError(error, OperationType.GET, path, uid)
                }
        )
    }

    override suspend fun createRoom(
        hostProfile: UserProfile,
        topics: List<String>,
        pdfFileName: String,
        questions: List<Question>,
        backupQuestions: List<Question>
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        var currentPath = "rooms"
        return try {
            val roomCode = generateUniqueRoomCode()
            currentPath = "rooms/$roomCode"
            val hostPlayer = PlayerState(
                userId = uid,
                username = hostProfile.username.ifBlank { "Host" }.take(30),
                avatarId = hostProfile.avatarId,
                ready = true
            )
            val safeTopics = topics.ifEmpty { listOf("General Knowledge") }.take(10)
            val payload = mapOf(
                "roomCode" to roomCode,
                "hostId" to uid,
                "hostName" to hostPlayer.username,
                "status" to RoomStatus.LOBBY.value,
                "topics" to safeTopics,
                "pdfFileName" to pdfFileName.take(120),
                "questionCount" to questions.size.toLong(),
                "currentQuestionIndex" to 0L,
                "suddenDeathMode" to false,
                "playerIds" to listOf(uid),
                "players" to mapOf(uid to hostPlayer.toMap()),
                "questions" to questions.map { it.toMap() },
                "backupQuestions" to backupQuestions.take(10).map { it.toMap() },
                "questionStartedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(roomCode).set(payload).await()
            Result.success(roomCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, currentPath)
            Result.failure(e)
        }
    }

    private suspend fun generateUniqueRoomCode(): String {
        repeat(5) {
            val candidate = (100_000..999_999).random().toString()
            val snap = db.collection("rooms").document(candidate).get().await()
            if (!snap.exists()) return candidate
        }
        return (100_000..999_999).random().toString()
    }

    override suspend fun joinRoom(roomCode: String, userProfile: UserProfile): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val cleanCode = roomCode.trim()
        val path = "rooms/$cleanCode"
        return try {
            require(cleanCode.matches(Regex("^\\d{6}$"))) { "Please enter a valid 6-digit room code." }
            val roomRef = db.collection("rooms").document(cleanCode)
            db.runTransaction { transaction ->
                val snapshot = transaction.get(roomRef)
                if (!snapshot.exists()) {
                    throw IllegalStateException("Room $cleanCode not found.")
                }
                val room = snapshot.toObject(QuizRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Invalid room data.")

                if (uid in room.playerIds) {
                    return@runTransaction null
                }
                if (room.roomStatus != RoomStatus.LOBBY) {
                    throw IllegalStateException("This match has already started.")
                }
                if (room.playerIds.size >= 10) {
                    throw IllegalStateException("Room is full (maximum 10 players).")
                }

                val newPlayer = PlayerState(
                    userId = uid,
                    username = userProfile.username.ifBlank { "Player" }.take(30),
                    avatarId = userProfile.avatarId,
                    ready = false
                )
                val updatedIds = room.playerIds + uid
                transaction.update(
                    roomRef,
                    mapOf(
                        "playerIds" to updatedIds,
                        "players.$uid" to newPlayer.toMap(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleReady(roomCode: String, currentPlayer: PlayerState): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "rooms/$roomCode"
        return try {
            val updated = currentPlayer.copy(ready = !currentPlayer.ready)
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "players.$uid" to updated.toMap(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun startQuiz(roomCode: String, room: QuizRoom): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "rooms/$roomCode"
        return try {
            check(room.hostId == uid) { "Only the host can start the quiz." }
            require(room.playerIds.isNotEmpty()) { "At least 1 player is required to start." }
            require(room.playerIds.size <= 10) { "Maximum 10 players allowed." }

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
                ).toMap()
            }

            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "status" to RoomStatus.PLAYING.value,
                    "currentQuestionIndex" to 0L,
                    "suddenDeathMode" to false,
                    "players" to resetPlayers,
                    "questionStartedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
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
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "rooms/$roomCode"
        return try {
            val roomRef = db.collection("rooms").document(roomCode)
            db.runTransaction { transaction ->
                val snapshot = transaction.get(roomRef)
                val room = snapshot.toObject(QuizRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Room not found.")
                val existingPlayer = room.players[uid] ?: throw IllegalStateException("Player not in room.")

                // Idempotent guard: do not double-record same question
                if (existingPlayer.lastAnsweredQuestionIndex >= questionIndex.toLong()) {
                    return@runTransaction null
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

                transaction.update(
                    roomRef,
                    mapOf(
                        "players.$uid" to updatedPlayer.toMap(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun advanceQuestion(roomCode: String, nextIndex: Int): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "rooms/$roomCode"
        return try {
            val roomRef = db.collection("rooms").document(roomCode)
            db.runTransaction { transaction ->
                val snapshot = transaction.get(roomRef)
                val room = snapshot.toObject(QuizRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: return@runTransaction null
                if (room.hostId != uid) return@runTransaction null
                if (room.currentQuestionIndex >= nextIndex.toLong()) return@runTransaction null
                transaction.update(
                    roomRef,
                    mapOf(
                        "currentQuestionIndex" to nextIndex.toLong(),
                        "questionStartedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun finishMatch(roomCode: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "rooms/$roomCode"
        return try {
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "status" to RoomStatus.FINISHED.value,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun startSuddenDeath(
        roomCode: String,
        room: QuizRoom,
        suddenDeathQuestions: List<Question>,
        backupQuestions: List<Question>
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "rooms/$roomCode"
        return try {
            check(room.hostId == uid) { "Only the host can launch Sudden Death." }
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
                ).toMap()
            }
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "status" to RoomStatus.SUDDEN_DEATH.value,
                    "suddenDeathMode" to true,
                    "questionCount" to suddenDeathQuestions.size.toLong(),
                    "currentQuestionIndex" to 0L,
                    "questions" to suddenDeathQuestions.map { it.toMap() },
                    "backupQuestions" to backupQuestions.take(5).map { it.toMap() },
                    "players" to resetPlayers,
                    "questionStartedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun returnToLobby(roomCode: String, room: QuizRoom): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "rooms/$roomCode"
        return try {
            check(room.hostId == uid) { "Only the host can return the room to lobby." }
            val resetPlayers = room.players.mapValues { (playerId, p) ->
                p.copy(
                    ready = playerId == room.hostId,
                    score = 0L,
                    correctCount = 0L,
                    totalResponseTimeMs = 0L,
                    lastAnsweredQuestionIndex = -1L,
                    lastSelectedOption = -1L,
                    usedShuffle = false,
                    usedChangeQuestion = false,
                    answers = emptyList(),
                    eliminated = false
                ).toMap()
            }
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "status" to RoomStatus.LOBBY.value,
                    "suddenDeathMode" to false,
                    "currentQuestionIndex" to 0L,
                    "players" to resetPlayers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun leaveRoom(roomCode: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "rooms/$roomCode"
        return try {
            val roomRef = db.collection("rooms").document(roomCode)
            db.runTransaction { transaction ->
                val snap = transaction.get(roomRef)
                val room = snap.toObject(QuizRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: return@runTransaction null
                if (uid == room.hostId) return@runTransaction null
                if (uid !in room.playerIds) return@runTransaction null
                val updatedIds = room.playerIds.filterNot { it == uid }
                transaction.update(
                    roomRef,
                    mapOf(
                        "playerIds" to updatedIds,
                        "players.$uid" to FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Real-Time Lifelines ---

    override fun observeLifelines(roomCode: String, userId: String): Flow<List<LifelineEvent>> = flow {
        val uid = requireUserId()
        require(uid == userId)
        val path = "rooms/$roomCode/lifelines"
        emitAll(
            db.collection("rooms").document(roomCode).collection("lifelines")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(LifelineEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    unwrapAndLogFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    override suspend fun activateLifeline(
        roomCode: String,
        room: QuizRoom,
        playerState: PlayerState,
        type: LifelineType,
        questionIndex: Int
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "rooms/$roomCode/lifelines"
        return try {
            val updatedPlayer = when (type) {
                LifelineType.OPTION_SHUFFLE -> {
                    check(!playerState.usedShuffle) { "Option Shuffle already used." }
                    playerState.copy(usedShuffle = true)
                }
                LifelineType.CHANGE_QUESTION -> {
                    check(!playerState.usedChangeQuestion) { "Change Question already used." }
                    playerState.copy(usedChangeQuestion = true)
                }
            }

            // 1. Mark lifeline consumed on player's own PlayerState
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "players.$uid" to updatedPlayer.toMap(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // 2. Broadcast LifelineEvent to all room members
            val memberUids = room.playerIds.ifEmpty { listOf(uid) }
            val eventRef = db.collection("rooms").document(roomCode).collection("lifelines").document()
            eventRef.set(
                mapOf(
                    "userId" to uid,
                    "username" to playerState.username.ifBlank { "Player" }.take(30),
                    "lifelineType" to type.value,
                    "questionIndex" to questionIndex.toLong(),
                    "memberUids" to memberUids,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun unwrapAndLogFlowError(
        error: Throwable,
        opType: OperationType,
        path: String,
        uid: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, opType, path)
        }
        throw error
    }
}
