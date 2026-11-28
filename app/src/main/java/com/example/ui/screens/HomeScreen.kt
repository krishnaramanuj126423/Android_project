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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AppNotification
import com.example.domain.model.AvatarCharacter
import com.example.domain.model.LeaderboardEntry
import com.example.domain.model.QuizRoom
import com.example.domain.model.RoomStatus
import com.example.domain.model.UiState
import com.example.domain.model.UserProfile
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CanvasBg
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.CyanSpark
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletSoft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeHubScreen(
    userProfile: UserProfile,
    isGuestMode: Boolean = false,
    notificationsState: UiState<List<AppNotification>>,
    leaderboardState: UiState<List<LeaderboardEntry>>,
    recentRoomsState: UiState<List<QuizRoom>>,
    isSavingProfile: Boolean,
    profileError: String?,
    onCreateRoomClick: () -> Unit,
    onJoinRoomClick: () -> Unit,
    onOpenRoom: (String) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    onUpdateProfile: (String, AvatarCharacter) -> Unit,
    onUpgradeToGoogle: () -> Unit = {},
    onSignOut: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showGuestMultiplayerDialog by remember { mutableStateOf(false) }

    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val unreadCount = notifications.count { !it.read }

    Scaffold(
        containerColor = CanvasBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            NavigationBar(
                containerColor = Color.White,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets.navigationBars
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.Home, contentDescription = "Home") },
                    label = { Text("Home") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = IndigoDeep,
                        selectedTextColor = IndigoDeep,
                        indicatorColor = VioletSoft
                    ),
                    modifier = Modifier.testTag("nav_home")
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Leaderboard, contentDescription = "Leaderboard") },
                    label = { Text("Leaderboard") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = IndigoDeep,
                        selectedTextColor = IndigoDeep,
                        indicatorColor = VioletSoft
                    ),
                    modifier = Modifier.testTag("nav_leaderboard")
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.Person, contentDescription = "Profile") },
                    label = { Text("Profile") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = IndigoDeep,
                        selectedTextColor = IndigoDeep,
                        indicatorColor = VioletSoft
                    ),
                    modifier = Modifier.testTag("nav_profile")
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            HomeTopBar(
                userProfile = userProfile,
                isGuestMode = isGuestMode,
                unreadNotifications = unreadCount,
                onProfileClick = { selectedTab = 2 },
                onNotificationsClick = { showNotificationsSheet = true },
                onLeaderboardClick = { selectedTab = 1 },
                onGuestLogoutClick = onSignOut
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                contentAlignment = Alignment.TopCenter
            ) {
                when (selectedTab) {
                    0 -> HomeDashboardContent(
                        isGuestMode = isGuestMode,
                        recentRoomsState = recentRoomsState,
                        onCreateRoomClick = onCreateRoomClick,
                        onJoinRoomClick = {
                            if (isGuestMode) {
                                showGuestMultiplayerDialog = true
                            } else {
                                onJoinRoomClick()
                            }
                        },
                        onOpenRoom = onOpenRoom,
                        onUpgradeToGoogle = onUpgradeToGoogle
                    )
                    1 -> LeaderboardTabContent(
                        leaderboardState = leaderboardState,
                        currentUserId = userProfile.userId,
                        isGuestMode = isGuestMode,
                        onUpgradeToGoogle = onUpgradeToGoogle
                    )
                    2 -> ProfileTabContent(
                        userProfile = userProfile,
                        isGuestMode = isGuestMode,
                        isSavingProfile = isSavingProfile,
                        profileError = profileError,
                        onUpdateProfile = onUpdateProfile,
                        onUpgradeToGoogle = onUpgradeToGoogle,
                        onSignOut = onSignOut
                    )
                }
            }
        }
    }

    if (showGuestMultiplayerDialog) {
        AlertDialog(
            onDismissRequest = { showGuestMultiplayerDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    text = "Google Sign-In Required",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = "Guest Mode lets you create and play solo AI quizzes with zero login. Sign in with Google to join online multiplayer rooms with friends!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showGuestMultiplayerDialog = false
                        onUpgradeToGoogle()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoDeep)
                ) {
                    Text("Continue with Google")
                }
            },
            dismissButton = {
                TextButton(onClick = { showGuestMultiplayerDialog = false }) {
                    Text("Stay in Guest Mode")
                }
            }
        )
    }

    if (showNotificationsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNotificationsSheet = false },
            containerColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Notifications",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Spacer(Modifier.height(12.dp))
                if (notifications.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = CanvasBg
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "You're all caught up!",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Quiz results and match invites appear here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.height(320.dp)
                    ) {
                        items(notifications, key = { it.id }) { notif ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (!notif.read && notif.id.isNotBlank()) {
                                            onMarkNotificationRead(notif.id)
                                        }
                                        if (notif.roomCode.matches(Regex("^\\d{6}$"))) {
                                            showNotificationsSheet = false
                                            onOpenRoom(notif.roomCode)
                                        }
                                    },
                                shape = RoundedCornerShape(14.dp),
                                color = if (notif.read) CanvasBg else VioletSoft,
                                border = BorderStroke(1.dp, BorderHairline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(if (notif.read) BorderHairline else ElectricViolet)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = notif.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = notif.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTopBar(
    userProfile: UserProfile,
    isGuestMode: Boolean,
    unreadNotifications: Int,
    onProfileClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onLeaderboardClick: () -> Unit,
    onGuestLogoutClick: () -> Unit
) {
    val level = (userProfile.totalScore / 500L) + 1L
    Surface(
        color = Color.White,
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 42.dp, bottom = 12.dp, start = 16.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Top-Left: Clickable Profile Avatar + Level / Guest Badge
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(CanvasBg)
                    .borderClickable(onProfileClick)
                    .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
                    .testTag("top_profile_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerAvatarBadge(avatarId = userProfile.avatarId, size = 36.dp)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = userProfile.username.ifBlank { "Player" },
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isGuestMode) ElectricViolet else IndigoDeep
                        ) {
                            Text(
                                text = if (isGuestMode) "GUEST" else "LVL $level",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = AmberGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${userProfile.gamesWon}W",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Top-Right: Notifications Bell, Leaderboard Icon, and Guest Log Out
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onNotificationsClick,
                    modifier = Modifier.testTag("notifications_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadNotifications > 0) {
                                Badge(containerColor = CrimsonDanger) {
                                    Text(unreadNotifications.coerceAtMost(9).toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = "Notifications",
                            tint = IndigoDeep
                        )
                    }
                }
                IconButton(
                    onClick = onLeaderboardClick,
                    modifier = Modifier.testTag("leaderboard_top_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = "Leaderboard",
                        tint = IndigoDeep
                    )
                }
                if (isGuestMode) {
                    IconButton(
                        onClick = onGuestLogoutClick,
                        modifier = Modifier.testTag("top_logout_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Log out of Guest Mode",
                            tint = CrimsonDanger
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.borderClickable(onClick: () -> Unit): Modifier =
    this.clickable(onClick = onClick)

@Composable
private fun HomeDashboardContent(
    isGuestMode: Boolean,
    recentRoomsState: UiState<List<QuizRoom>>,
    onCreateRoomClick: () -> Unit,
    onJoinRoomClick: () -> Unit,
    onOpenRoom: (String) -> Unit,
    onUpgradeToGoogle: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        if (isGuestMode) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = VioletSoft,
                    border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Guest Mode",
                                style = MaterialTheme.typography.titleMedium,
                                color = IndigoDeep
                            )
                            Text(
                                text = "Create & play quizzes immediately. Sign in anytime to save stats & join friends.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        TextButton(onClick = onUpgradeToGoogle) {
                            Text("Google Login", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Quiz Arena",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isGuestMode) {
                    "Create an AI-powered PDF or topic quiz and play right away."
                } else {
                    "Host an AI-powered PDF or topic quiz solo or with friends."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        // Hero Action Cards: Create Room & Join Room (matching reference layout)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(136.dp)
                        .clickable(onClick = onCreateRoomClick)
                        .testTag("create_room_card"),
                    shape = RoundedCornerShape(20.dp),
                    color = IndigoDeep,
                    shadowElevation = 4.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(IndigoDeep, ElectricViolet.copy(alpha = 0.85f))
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Create Room",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Create Room",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = "PDF or AI Topics",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(136.dp)
                        .clickable(onClick = onJoinRoomClick)
                        .testTag("join_room_card"),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, BorderHairline),
                    shadowElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(VioletSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = "Join Room",
                                tint = IndigoDeep,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Join Room",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = "6-Digit Code or QR",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Featured Modes Carousel (matching reference 3-card row)
        item {
            Text(
                text = "Battle Formats",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    ModeShowcaseCard(
                        title = "PDF Study Duel",
                        subtitle = "Upload notes -> AI MCQs",
                        icon = Icons.Rounded.PictureAsPdf,
                        accent = ElectricViolet,
                        bg = VioletSoft,
                        onClick = onCreateRoomClick
                    )
                }
                item {
                    ModeShowcaseCard(
                        title = "Squad Royale",
                        subtitle = "1–10 Players Live",
                        icon = Icons.Rounded.Groups,
                        accent = CyanSpark,
                        bg = CyanSoft,
                        onClick = onCreateRoomClick
                    )
                }
                item {
                    ModeShowcaseCard(
                        title = "Sudden Death",
                        subtitle = "10s Tie-Breaker",
                        icon = Icons.Rounded.Bolt,
                        accent = AmberGold,
                        bg = AmberSoft,
                        onClick = onJoinRoomClick
                    )
                }
            }
        }

        // Recent & Active Rooms
        item {
            Text(
                text = "Your Recent Rooms",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
        }

        when (recentRoomsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = IndigoDeep)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = CrimsonSoft
                    ) {
                        Text(
                            text = recentRoomsState.message,
                            color = CrimsonDanger,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            is UiState.Success -> {
                val rooms = recentRoomsState.data
                if (rooms.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, BorderHairline)
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = null,
                                    tint = ElectricViolet,
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "No quiz rooms yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Tap Create Room to generate AI questions or Join Room with a 6-digit code.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(rooms, key = { it.roomCode }) { room ->
                        RecentRoomRow(room = room, onOpenRoom = { onOpenRoom(room.roomCode) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeShowcaseCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    bg: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(156.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, BorderHairline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecentRoomRow(
    room: QuizRoom,
    onOpenRoom: () -> Unit
) {
    val statusLabel = when (room.roomStatus) {
        RoomStatus.LOBBY -> "Lobby"
        RoomStatus.PLAYING -> "Live"
        RoomStatus.SUDDEN_DEATH -> "Sudden Death"
        RoomStatus.FINISHED -> "Finished"
    }
    val statusColor = when (room.roomStatus) {
        RoomStatus.LOBBY -> ElectricViolet
        RoomStatus.PLAYING -> EmeraldSuccess
        RoomStatus.SUDDEN_DEATH -> CrimsonDanger
        RoomStatus.FINISHED -> TextSecondary
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenRoom),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, BorderHairline)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = VioletSoft
            ) {
                Text(
                    text = room.roomCode,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = IndigoDeep,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = room.topics.joinToString(" • ").ifBlank { "AI Quiz" },
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${room.playerIds.size}/10 players • ${room.questionCount} Qs • $statusLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = statusColor
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = IndigoDeep
            ) {
                Text(
                    text = if (room.roomStatus == RoomStatus.FINISHED) "Review" else "Open",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun LeaderboardTabContent(
    leaderboardState: UiState<List<LeaderboardEntry>>,
    currentUserId: String,
    isGuestMode: Boolean,
    onUpgradeToGoogle: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = if (isGuestMode) "Session Leaderboard" else "Global & Friends Leaderboard",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Text(
                text = if (isGuestMode) {
                    "Showing your current Guest Mode session score."
                } else {
                    "Live rankings across recent multiplayer matches."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(Modifier.height(6.dp))
        }

        if (isGuestMode) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = VioletSoft,
                    border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.25f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Sign in with Google to view global rankings and save your scores permanently.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = onUpgradeToGoogle,
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoDeep),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Continue with Google")
                        }
                    }
                }
            }
        }

        when (leaderboardState) {
            is UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = IndigoDeep)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(shape = RoundedCornerShape(14.dp), color = CrimsonSoft) {
                        Text(
                            text = leaderboardState.message,
                            color = CrimsonDanger,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            is UiState.Success -> {
                val entries = leaderboardState.data
                if (entries.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, BorderHairline)
                        ) {
                            Text(
                                text = "Complete a match to claim the #1 spot on the leaderboard!",
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextSecondary,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    itemsIndexed(entries, key = { _, e -> e.userId }) { idx, entry ->
                        val isMe = entry.userId == currentUserId
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = if (isMe) VioletSoft else Color.White,
                            border = BorderStroke(1.dp, if (isMe) ElectricViolet else BorderHairline)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#${idx + 1}",
                                    fontFamily = SpaceGroteskFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = when (idx) {
                                        0 -> AmberGold
                                        1 -> TextSecondary
                                        2 -> Color(0xFFB45309)
                                        else -> TextSecondary
                                    },
                                    modifier = Modifier.width(38.dp)
                                )
                                PlayerAvatarBadge(avatarId = entry.avatarId, size = 44.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isMe) "${entry.username} (You)" else entry.username,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "${entry.gamesWon} wins • ${entry.gamesPlayed} matches • ${entry.lastTopic}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${entry.totalScore} pts",
                                    fontFamily = SpaceGroteskFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = IndigoDeep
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
private fun ProfileTabContent(
    userProfile: UserProfile,
    isGuestMode: Boolean,
    isSavingProfile: Boolean,
    profileError: String?,
    onUpdateProfile: (String, AvatarCharacter) -> Unit,
    onUpgradeToGoogle: () -> Unit,
    onSignOut: () -> Unit
) {
    var editingName by remember(userProfile.username) { mutableStateOf(userProfile.username) }
    var editingAvatar by remember(userProfile.avatarId) {
        mutableStateOf(AvatarCharacter.fromId(userProfile.avatarId))
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                border = BorderStroke(1.dp, BorderHairline)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PlayerAvatarBadge(
                        avatarId = editingAvatar.id,
                        size = 80.dp,
                        borderColor = ElectricViolet
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = userProfile.username,
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatMiniTile("Total Score", userProfile.totalScore.toString())
                        StatMiniTile("Wins", userProfile.gamesWon.toString())
                        StatMiniTile("Matches", userProfile.gamesPlayed.toString())
                        StatMiniTile("Best Streak", userProfile.bestStreak.toString())
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                border = BorderStroke(1.dp, BorderHairline)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Edit Display Name & Avatar",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = editingName,
                        onValueChange = { if (it.length <= 30) editingName = it },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AvatarCharacter.entries.forEach { avatar ->
                            val isSelected = avatar == editingAvatar
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { editingAvatar = avatar }
                                    .padding(2.dp),
                                contentAlignment = Alignment.BottomEnd
                            ) {
                                PlayerAvatarBadge(
                                    avatarId = avatar.id,
                                    size = 46.dp,
                                    borderColor = if (isSelected) ElectricViolet else BorderHairline
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = ElectricViolet,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .background(Color.White, CircleShape)
                                    )
                                }
                            }
                        }
                    }
                    if (profileError != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = profileError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CrimsonDanger
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { onUpdateProfile(editingName, editingAvatar) },
                        enabled = !isSavingProfile && editingName.trim().length >= 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_profile_changes_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoDeep)
                    ) {
                        if (isSavingProfile) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Save Profile")
                        }
                    }
                }
            }
        }

        if (isGuestMode) {
            item {
                Button(
                    onClick = onUpgradeToGoogle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("guest_upgrade_google_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoDeep)
                ) {
                    Text("Continue with Google to Save Stats", style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.4f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonDanger)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isGuestMode) "Log Out" else "Sign Out",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun StatMiniTile(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontFamily = SpaceGroteskFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = IndigoDeep
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}
