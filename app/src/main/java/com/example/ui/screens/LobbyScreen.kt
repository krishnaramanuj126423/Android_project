package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.PlayerState
import com.example.domain.model.QuizRoom
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.components.QrCodeCard
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CanvasBg
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.VioletSoft

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LobbyScreen(
    room: QuizRoom,
    currentUserId: String,
    isGuestMode: Boolean = false,
    isActionBusy: Boolean,
    actionError: String?,
    onToggleReady: (PlayerState) -> Unit,
    onStartQuiz: () -> Unit,
    onLeaveRoom: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val isHost = room.hostId == currentUserId
    val players = room.orderedPlayers
    val myPlayer = room.players[currentUserId]
    val playerCount = players.size
    val canHostStart = isHost && playerCount in 1..10 && !isActionBusy

    val formattedCode = if (room.roomCode.length == 6) {
        "${room.roomCode.substring(0, 3)}-${room.roomCode.substring(3)}"
    } else room.roomCode

    Scaffold(
        containerColor = CanvasBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isGuestMode) "Solo Quiz Lobby" else "Quiz Lobby",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onLeaveRoom, modifier = Modifier.testTag("lobby_leave_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Leave room")
                    }
                },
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
                // Room Code & QR Code Header (matching reference layout)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, BorderHairline)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Room Code:",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextSecondary
                                    )
                                    Text(
                                        text = formattedCode,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 30.sp,
                                        color = IndigoDeep,
                                        modifier = Modifier.testTag("lobby_room_code")
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(room.roomCode))
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = CanvasBg
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Rounded.ContentCopy,
                                                    contentDescription = "Copy code",
                                                    modifier = Modifier.size(14.dp),
                                                    tint = IndigoDeep
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text("Copy", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        Surface(
                                            onClick = {
                                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                    putExtra(
                                                        Intent.EXTRA_TEXT,
                                                        "Join my Quiz AI room! Code: ${room.roomCode}"
                                                    )
                                                    type = "text/plain"
                                                }
                                                context.startActivity(
                                                    Intent.createChooser(sendIntent, "Share Room Code")
                                                )
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = VioletSoft
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Share,
                                                    contentDescription = "Share code",
                                                    modifier = Modifier.size(14.dp),
                                                    tint = ElectricViolet
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    "Share",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ElectricViolet
                                                )
                                            }
                                        }
                                    }
                                }

                                if (!isGuestMode) {
                                    QrCodeCard(roomCode = room.roomCode, size = 94.dp)
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = VioletSoft
                                    ) {
                                        Text(
                                            text = "GUEST\nSOLO",
                                            fontFamily = SpaceGroteskFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = ElectricViolet,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = CanvasBg
                            ) {
                                Text(
                                    text = if (isGuestMode) {
                                        "Solo Guest Mode  •  Qs: ${room.questionCount}  •  Timer: 10s"
                                    } else {
                                        "Players: $playerCount/10 (1+ to start)  •  Qs: ${room.questionCount}  •  Timer: 10s"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = IndigoDeep,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                // 3-Column Player Roster Grid (up to 10 slots, matching reference mockup)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val totalSlots = maxOf(6, minOf(10, if (playerCount > 6) 10 else 9))
                        val rows = (0 until totalSlots).chunked(3)
                        rows.forEach { rowIndices ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowIndices.forEach { slotIndex ->
                                    val player = players.getOrNull(slotIndex)
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (player != null) {
                                            LobbyPlayerSlotCard(
                                                player = player,
                                                isHost = player.userId == room.hostId,
                                                isMe = player.userId == currentUserId
                                            )
                                        } else {
                                            LobbyWaitingSlotCard()
                                        }
                                    }
                                }
                                repeat(3 - rowIndices.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // Topic Mixer & PDF Source Card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, BorderHairline)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = ElectricViolet,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Quiz Topics",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                room.topics.forEach { topic ->
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = VioletSoft
                                    ) {
                                        Text(
                                            text = topic,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = IndigoDeep,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                            if (room.pdfFileName.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = EmeraldSoft
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PictureAsPdf,
                                            contentDescription = null,
                                            tint = EmeraldSuccess,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Source File: ${room.pdfFileName}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (actionError != null) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = CrimsonSoft
                        ) {
                            Text(
                                text = actionError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CrimsonDanger,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                // Ready / Host Start Controls
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (myPlayer != null && !isHost) {
                            OutlinedButton(
                                onClick = { onToggleReady(myPlayer) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("toggle_ready_button"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.5.dp,
                                    if (myPlayer.ready) EmeraldSuccess else ElectricViolet
                                )
                            ) {
                                Text(
                                    text = if (myPlayer.ready) "✓ Ready (Tap to Cancel)" else "Mark Ready",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (myPlayer.ready) EmeraldSuccess else IndigoDeep
                                )
                            }
                        }

                        if (isHost) {
                            Button(
                                onClick = onStartQuiz,
                                enabled = canHostStart,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("start_quiz_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = IndigoDeep,
                                    disabledContainerColor = BorderHairline
                                )
                            ) {
                                if (isActionBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (playerCount == 1) {
                                            "Start Quiz (1 Player)"
                                        } else {
                                            "Start Quiz ($playerCount/10)"
                                        },
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                            }
                        } else {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = AmberSoft
                            ) {
                                Text(
                                    text = "Waiting for host ${room.hostName} to start ($playerCount/10 players)...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(14.dp)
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
private fun LobbyPlayerSlotCard(
    player: PlayerState,
    isHost: Boolean,
    isMe: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(
            1.5.dp,
            if (player.ready || isHost) EmeraldSuccess.copy(alpha = 0.55f) else BorderHairline
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isHost) "HOST" else if (isMe) "YOU" else "PLAYER",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isHost) ElectricViolet else TextSecondary,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = if (player.ready || isHost) EmeraldSuccess else BorderHairline,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            PlayerAvatarBadge(avatarId = player.avatarId, size = 46.dp)
            Spacer(Modifier.height(6.dp))
            Text(
                text = player.username,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (player.ready || isHost) "✓ Ready" else "Joined",
                style = MaterialTheme.typography.labelSmall,
                color = if (player.ready || isHost) EmeraldSuccess else TextSecondary
            )
        }
    }
}

@Composable
private fun LobbyWaitingSlotCard() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(118.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.65f))
            .border(1.dp, BorderHairline, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(CanvasBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.HourglassEmpty,
                    contentDescription = null,
                    tint = TextTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Waiting...",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
        }
    }
}
