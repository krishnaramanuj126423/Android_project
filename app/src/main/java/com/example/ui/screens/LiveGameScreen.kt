package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.PlayerState
import com.example.domain.model.Question
import com.example.domain.model.QuizRoom
import com.example.ui.components.CountdownTimerRing
import com.example.ui.components.LifelineBroadcastBanner
import com.example.ui.components.PlayerAvatarBadge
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
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.VioletSoft
import com.example.viewmodel.LocalGameplayState

@Composable
fun LiveGameScreen(
    room: QuizRoom,
    currentUserId: String,
    localState: LocalGameplayState,
    onSelectOption: (Question, Int) -> Unit,
    onUseOptionShuffle: (PlayerState) -> Unit,
    onUseChangeQuestion: (PlayerState) -> Unit,
    onDismissBanner: () -> Unit,
    onLeaveMatch: () -> Unit
) {
    val qIdx = room.currentQuestionIndex.toInt().coerceIn(0, (room.questions.size - 1).coerceAtLeast(0))
    val baseQuestion = room.questions.getOrNull(qIdx)
    val activeQuestion = localState.swappedQuestionByIndex[qIdx] ?: baseQuestion
    val optionOrder = localState.shuffledOrderByQuestion[qIdx] ?: listOf(0, 1, 2, 3)

    val myPlayer = room.players[currentUserId]
    val players = room.orderedPlayers
    val alreadyAnswered = (myPlayer?.lastAnsweredQuestionIndex ?: -1L) >= qIdx.toLong() ||
        localState.selectedOriginalOption != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasBg)
            .safeDrawingPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
        ) {
            // Top Header: Q Index + 10s Countdown Ring + Exit
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    if (room.suddenDeathMode) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CrimsonDanger
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "SUDDEN DEATH",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Text(
                        text = "Q ${qIdx + 1}/${room.questions.size}",
                        fontFamily = SpaceGroteskFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = IndigoDeep
                    )
                }

                CountdownTimerRing(secondsRemaining = localState.secondsRemaining)

                IconButton(
                    onClick = onLeaveMatch,
                    modifier = Modifier.testTag("leave_live_game_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Exit match", tint = TextSecondary)
                }
            }

            // Top-Center Horizontal Player Bar (avatars + live scores, matching reference)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                items(players, key = { it.userId }) { player ->
                    val answeredCurrent = player.lastAnsweredQuestionIndex >= qIdx.toLong()
                    val isMe = player.userId == currentUserId
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            player.eliminated -> CrimsonSoft
                            isMe -> VioletSoft
                            else -> Color.White
                        },
                        border = BorderStroke(
                            1.5.dp,
                            when {
                                answeredCurrent -> EmeraldSuccess
                                isMe -> ElectricViolet
                                else -> BorderHairline
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            PlayerAvatarBadge(avatarId = player.avatarId, size = 34.dp)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = player.username,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (player.eliminated) "OUT" else "${player.score} pts",
                                fontFamily = SpaceGroteskFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (player.eliminated) CrimsonDanger else IndigoDeep
                            )
                        }
                    }
                }
            }

            // Question Progress Bar
            LinearProgressIndicator(
                progress = { ((qIdx + 1).toFloat() / room.questions.size.coerceAtLeast(1).toFloat()) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = ElectricViolet,
                trackColor = BorderHairline
            )

            // Main Question + Options Area
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (myPlayer?.eliminated == true) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = CrimsonSoft,
                        border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "You were eliminated in Sudden Death! Spectating remaining challengers...",
                            style = MaterialTheme.typography.titleMedium,
                            color = CrimsonDanger,
                            modifier = Modifier.padding(16.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                if (activeQuestion != null) {
                    // Question Card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, BorderHairline),
                        shadowElevation = 2.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = VioletSoft
                            ) {
                                Text(
                                    text = activeQuestion.topic,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricViolet,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = activeQuestion.prompt,
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // 4 Answer Options
                    val labels = listOf("A", "B", "C", "D")
                    optionOrder.forEachIndexed { visualSlot, originalIndex ->
                        val optionText = activeQuestion.options.getOrNull(originalIndex) ?: ""
                        val isSelected = localState.selectedOriginalOption == originalIndex
                        val isCorrectOption = originalIndex.toLong() == activeQuestion.correctIndex
                        val revealResult = alreadyAnswered || localState.secondsRemaining == 0

                        val cardBg = when {
                            revealResult && isCorrectOption -> EmeraldSoft
                            revealResult && isSelected && !isCorrectOption -> CrimsonSoft
                            isSelected -> VioletSoft
                            else -> Color.White
                        }
                        val cardBorder = when {
                            revealResult && isCorrectOption -> EmeraldSuccess
                            revealResult && isSelected && !isCorrectOption -> CrimsonDanger
                            isSelected -> ElectricViolet
                            else -> BorderHairline
                        }
                        val badgeBg = when {
                            revealResult && isCorrectOption -> EmeraldSuccess
                            revealResult && isSelected && !isCorrectOption -> CrimsonDanger
                            isSelected -> ElectricViolet
                            else -> IndigoDeep
                        }

                        // Players who picked this option on the current question (revealed after answer)
                        val pickers = if (revealResult) {
                            players.filter {
                                it.lastAnsweredQuestionIndex == qIdx.toLong() &&
                                    it.lastSelectedOption == originalIndex.toLong()
                            }
                        } else emptyList()

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    enabled = !alreadyAnswered &&
                                        localState.secondsRemaining > 0 &&
                                        myPlayer?.eliminated != true
                                ) {
                                    onSelectOption(activeQuestion, originalIndex)
                                }
                                .testTag("answer_option_$visualSlot"),
                            shape = RoundedCornerShape(16.dp),
                            color = cardBg,
                            border = BorderStroke(1.5.dp, cardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(badgeBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = labels.getOrElse(visualSlot) { "?" },
                                        fontFamily = SpaceGroteskFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = optionText,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (pickers.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                                        pickers.take(3).forEach { picker ->
                                            PlayerAvatarBadge(avatarId = picker.avatarId, size = 24.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom 2 Single-Use Independent Lifelines Bar
            Surface(
                color = Color.White,
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val shuffleUsed = myPlayer?.usedShuffle == true
                    val changeUsed = myPlayer?.usedChangeQuestion == true
                    val lifelinesDisabled = alreadyAnswered || myPlayer?.eliminated == true || localState.secondsRemaining == 0

                    LifelineActionButton(
                        title = "Option Shuffle",
                        subtitle = if (shuffleUsed) "Used" else "1x Left",
                        icon = Icons.Rounded.Shuffle,
                        used = shuffleUsed,
                        enabled = !shuffleUsed && !lifelinesDisabled && myPlayer != null,
                        onClick = { myPlayer?.let(onUseOptionShuffle) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lifeline_shuffle_button")
                    )

                    LifelineActionButton(
                        title = "Change Question",
                        subtitle = if (changeUsed) "Used" else "1x Left",
                        icon = Icons.Rounded.SwapHoriz,
                        used = changeUsed,
                        enabled = !changeUsed && !lifelinesDisabled && myPlayer != null,
                        onClick = { myPlayer?.let(onUseChangeQuestion) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lifeline_change_question_button")
                    )
                }
            }
        }

        // Non-intrusive Real-Time Lifeline Broadcast Banner
        LifelineBroadcastBanner(
            event = localState.activeLifelineBanner,
            onDismiss = onDismissBanner,
            modifier = Modifier
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .padding(top = 8.dp)
        )
    }
}

@Composable
private fun LifelineActionButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    used: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(58.dp)
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = when {
            used -> CanvasBg
            enabled -> IndigoDeep
            else -> CanvasBg
        },
        border = BorderStroke(1.dp, if (used || !enabled) BorderHairline else IndigoDeep)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (used || !enabled) TextTertiary else Color.White,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (used || !enabled) TextTertiary else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (used || !enabled) TextTertiary else Color.White.copy(alpha = 0.78f)
                )
            }
        }
    }
}
