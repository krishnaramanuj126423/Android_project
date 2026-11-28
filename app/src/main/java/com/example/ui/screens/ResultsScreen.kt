package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.PlayerState
import com.example.domain.model.QuizRoom
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CanvasBg
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletSoft
import com.example.viewmodel.LocalGameplayState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(
    room: QuizRoom,
    currentUserId: String,
    localState: LocalGameplayState,
    onRetryAiSummary: () -> Unit,
    onLaunchSuddenDeath: () -> Unit,
    onBackToLobby: () -> Unit,
    onExitHome: () -> Unit
) {
    val isHost = room.hostId == currentUserId
    val sortedPlayers = room.orderedPlayers.sortedWith(
        compareByDescending<PlayerState> { it.score }
            .thenBy { it.totalResponseTimeMs }
    )
    val myPlayer = room.players[currentUserId]
    val effectiveQuestions = room.questions.mapIndexed { idx, q ->
        localState.swappedQuestionByIndex[idx] ?: q
    }

    Scaffold(
        containerColor = CanvasBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Post-Match AI Debrief", style = MaterialTheme.typography.titleLarge) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Top-3 Podium (matching reference layout)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, BorderHairline)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Final Standings",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                val second = sortedPlayers.getOrNull(1)
                                val first = sortedPlayers.getOrNull(0)
                                val third = sortedPlayers.getOrNull(2)

                                if (second != null) {
                                    PodiumColumn(player = second, rank = 2, heightDp = 76)
                                }
                                if (first != null) {
                                    PodiumColumn(player = first, rank = 1, heightDp = 104)
                                }
                                if (third != null) {
                                    PodiumColumn(player = third, rank = 3, heightDp = 62)
                                }
                            }

                            if (sortedPlayers.size > 3) {
                                Spacer(Modifier.height(14.dp))
                                sortedPlayers.drop(3).forEachIndexed { extraIdx, p ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${extraIdx + 4}th",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = TextSecondary,
                                            modifier = Modifier.width(36.dp)
                                        )
                                        PlayerAvatarBadge(avatarId = p.avatarId, size = 30.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = p.username,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = TextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${p.score} pts • ${p.totalResponseTimeMs / 1000.0}s",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = IndigoDeep
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // AI Exam Summary Card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = VioletSoft,
                        border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.3f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = ElectricViolet
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "AI Exam Summary",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = IndigoDeep
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            when {
                                localState.isLoadingAnalysis -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = ElectricViolet,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Auto-generating your AI exam summary...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary
                                        )
                                    }
                                }
                                localState.aiAnalysisError != null -> {
                                    Text(
                                        text = localState.aiAnalysisError,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CrimsonDanger
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    OutlinedButton(
                                        onClick = onRetryAiSummary,
                                        modifier = Modifier.testTag("retry_ai_summary_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, ElectricViolet)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Replay,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = IndigoDeep
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Retry AI Summary",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = IndigoDeep
                                        )
                                    }
                                }
                                else -> {
                                    Text(
                                        text = localState.aiWeakSpotSummary
                                            ?: "Review each question and AI explanation below.",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // Post-Match Actions: Sudden Death & Back to Lobby
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (isHost) {
                            Button(
                                onClick = onLaunchSuddenDeath,
                                enabled = !localState.isActionBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("sudden_death_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = IndigoDeep)
                            ) {
                                if (localState.isActionBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = AmberGold)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Sudden Death Rematch",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = onBackToLobby,
                                enabled = !localState.isActionBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("back_to_lobby_button"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, BorderHairline),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = IndigoDeep)
                            ) {
                                Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Back to Lobby", style = MaterialTheme.typography.titleMedium)
                            }
                        } else {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = AmberSoft
                            ) {
                                Text(
                                    text = "Host ${room.hostName} can trigger Sudden Death or return everyone to the Lobby.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onExitHome,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("results_home_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, BorderHairline)
                        ) {
                            Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Exit to Home Hub", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                // Question-by-Question AI Review
                item {
                    Text(
                        text = "AI Question Review (${effectiveQuestions.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }

                itemsIndexed(effectiveQuestions) { idx, q ->
                    val pickedIndex = myPlayer?.answers?.getOrNull(idx)?.toInt() ?: -1
                    val isCorrect = pickedIndex.toLong() == q.correctIndex
                    val pickedLabel = if (pickedIndex in q.options.indices) {
                        q.options[pickedIndex]
                    } else {
                        "Timed out (0 pts)"
                    }
                    val correctLabel = q.options.getOrElse(q.correctIndex.toInt()) { "Unknown" }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, BorderHairline)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Q${idx + 1} • ${q.topic}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ElectricViolet
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isCorrect) EmeraldSoft else CrimsonSoft
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isCorrect) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = EmeraldSuccess,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = if (isCorrect) "Correct" else "Missed",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isCorrect) EmeraldSuccess else CrimsonDanger,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = q.prompt,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Your pick: $pickedLabel",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isCorrect) EmeraldSuccess else CrimsonDanger
                            )
                            Text(
                                text = "Correct answer: $correctLabel",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = EmeraldSuccess
                            )
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = CanvasBg
                            ) {
                                Text(
                                    text = "AI Explanation: ${q.explanation}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PodiumColumn(
    player: PlayerState,
    rank: Int,
    heightDp: Int
) {
    val podiumColor = when (rank) {
        1 -> IndigoDeep
        2 -> Color(0xFF334155)
        else -> Color(0xFF475569)
    }
    val rankLabel = when (rank) {
        1 -> "1st"
        2 -> "2nd"
        else -> "3rd"
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(96.dp)
    ) {
        if (rank == 1) {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = "Winner",
                tint = AmberGold,
                modifier = Modifier.size(26.dp)
            )
        }
        PlayerAvatarBadge(
            avatarId = player.avatarId,
            size = if (rank == 1) 56.dp else 46.dp,
            borderColor = if (rank == 1) AmberGold else Color.White
        )
        Spacer(Modifier.height(6.dp))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(heightDp.dp),
            shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
            color = podiumColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = rankLabel,
                    fontFamily = SpaceGroteskFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = if (rank == 1) AmberGold else Color.White
                )
                Text(
                    text = player.username,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${player.score} pts",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
}
