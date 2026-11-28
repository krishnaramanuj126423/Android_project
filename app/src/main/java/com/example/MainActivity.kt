package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import android.widget.Toast
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.data.AiQuizRepository
import com.example.data.GuestQuizRepository
import com.example.data.QuizFirestoreRepository
import com.example.data.QuizRepository
import com.example.domain.model.RoomStatus
import com.example.domain.model.UiState
import com.example.domain.model.UserProfile
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreateRoomScreen
import com.example.ui.screens.HomeHubScreen
import com.example.ui.screens.JoinRoomScreen
import com.example.ui.screens.LiveGameScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.ResultsScreen
import com.example.ui.screens.UsernameSetupScreen
import com.example.ui.screens.onGoogleSignInClicked
import com.example.ui.screens.signOutUser
import com.example.ui.theme.CanvasBg
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.QuizAiTheme
import com.example.utils.configureAppCheck
import com.example.viewmodel.CreateRoomViewModel
import com.example.viewmodel.JoinRoomViewModel
import com.example.viewmodel.RoomMatchViewModel
import com.example.viewmodel.SessionViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.serialization.Serializable

@Serializable
data object RouteHome

@Serializable
data object RouteCreateRoom

@Serializable
data object RouteJoinRoom

@Serializable
data class RouteRoomMatch(val roomCode: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory Step 1: Configure Firebase App Check with launch intent before any UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            QuizAiTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    QuizAiRoot()
                }
            }
        }
    }
}

@Composable
fun QuizAiRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestSession by rememberSaveable { mutableStateOf(false) }
    var guestInitialName by rememberSaveable { mutableStateOf("") }
    var allowAutoSignIn by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                isGuestSession = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    when {
        user != null -> {
            key(user.uid) {
                QuizFlowContent(
                    isGuestMode = false,
                    currentUserId = user.uid,
                    suggestedDisplayName = user.displayName.orEmpty(),
                    onExitSession = {
                        allowAutoSignIn = false
                        isGuestSession = false
                    },
                    onGuestUpgradedToGoogle = {}
                )
            }
        }
        isGuestSession -> {
            key("guest_session") {
                QuizFlowContent(
                    isGuestMode = true,
                    currentUserId = GuestQuizRepository.GUEST_UID,
                    suggestedDisplayName = guestInitialName,
                    onExitSession = {
                        allowAutoSignIn = false
                        isGuestSession = false
                        guestInitialName = ""
                    },
                    onGuestUpgradedToGoogle = {
                        isGuestSession = false
                        guestInitialName = ""
                        currentUser = Firebase.auth.currentUser
                    }
                )
            }
        }
        else -> {
            AuthScreen(
                allowAutoSignIn = allowAutoSignIn,
                onAuthSuccess = {
                    isGuestSession = false
                    currentUser = Firebase.auth.currentUser
                },
                onPlayAsGuest = { chosenName ->
                    guestInitialName = chosenName
                    isGuestSession = true
                }
            )
        }
    }
}

@Composable
private fun QuizFlowContent(
    isGuestMode: Boolean,
    currentUserId: String,
    suggestedDisplayName: String,
    onExitSession: () -> Unit,
    onGuestUpgradedToGoogle: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val repository: QuizRepository = remember(isGuestMode, currentUserId) {
        if (isGuestMode) {
            GuestQuizRepository(initialDisplayName = suggestedDisplayName)
        } else {
            val dbId = context.applicationContext.getString(R.string.firestore_database_id)
            QuizFirestoreRepository(FirebaseFirestore.getInstance(dbId))
        }
    }

    val sessionViewModel: SessionViewModel = viewModel(
        key = if (isGuestMode) "guest_$currentUserId" else currentUserId,
        factory = viewModelFactory {
            initializer {
                SessionViewModel(repository, currentUserId)
            }
        }
    )

    val profileState by sessionViewModel.profileState.collectAsStateWithLifecycle()
    val notificationsState by sessionViewModel.notificationsState.collectAsStateWithLifecycle()
    val leaderboardState by sessionViewModel.leaderboardState.collectAsStateWithLifecycle()
    val recentRoomsState by sessionViewModel.recentRoomsState.collectAsStateWithLifecycle()
    val isSavingProfile by sessionViewModel.isSavingProfile.collectAsStateWithLifecycle()
    val profileError by sessionViewModel.profileActionError.collectAsStateWithLifecycle()

    val performSignOut: () -> Unit = {
        if (isGuestMode) {
            onExitSession()
        } else {
            onExitSession()
            signOutUser(credentialManager, scope)
        }
    }

    val performGoogleUpgrade: () -> Unit = {
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = onGuestUpgradedToGoogle,
            onAuthError = { msg ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            },
            onAuthCancelled = {}
        )
    }

    when (val state = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CanvasBg),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = IndigoDeep)
            }
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CanvasBg)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Button(onClick = performSignOut) {
                        Text("Sign Out")
                    }
                }
            }
        }
        is UiState.Success -> {
            val userProfile = state.data
            if (userProfile == null) {
                UsernameSetupScreen(
                    suggestedName = suggestedDisplayName,
                    isSaving = isSavingProfile,
                    errorMessage = profileError,
                    onSaveProfile = { name, avatar ->
                        sessionViewModel.createUsernameProfile(name, avatar)
                    },
                    onSignOut = performSignOut
                )
            } else {
                val navController = rememberNavController()

                NavHost(
                    navController = navController,
                    startDestination = RouteHome
                ) {
                    composable<RouteHome> {
                        HomeHubScreen(
                            userProfile = userProfile,
                            isGuestMode = isGuestMode,
                            notificationsState = notificationsState,
                            leaderboardState = leaderboardState,
                            recentRoomsState = recentRoomsState,
                            isSavingProfile = isSavingProfile,
                            profileError = profileError,
                            onCreateRoomClick = {
                                navController.navigate(RouteCreateRoom)
                            },
                            onJoinRoomClick = {
                                navController.navigate(RouteJoinRoom)
                            },
                            onOpenRoom = { roomCode ->
                                navController.navigate(RouteRoomMatch(roomCode))
                            },
                            onMarkNotificationRead = { id ->
                                sessionViewModel.markNotificationRead(id)
                            },
                            onUpdateProfile = { name, avatar ->
                                sessionViewModel.updateProfile(name, avatar)
                            },
                            onUpgradeToGoogle = performGoogleUpgrade,
                            onSignOut = performSignOut
                        )
                    }

                    composable<RouteCreateRoom> {
                        val createVm: CreateRoomViewModel = viewModel(
                            key = "create_${if (isGuestMode) "guest" else currentUserId}",
                            factory = viewModelFactory {
                                initializer {
                                    CreateRoomViewModel(
                                        aiRepository = AiQuizRepository(),
                                        firestoreRepository = repository
                                    )
                                }
                            }
                        )
                        val createState by createVm.uiState.collectAsStateWithLifecycle()

                        CreateRoomScreen(
                            userProfile = userProfile,
                            uiState = createState,
                            onToggleTopic = createVm::toggleTopic,
                            onCustomTopicChanged = createVm::onCustomTopicInputChanged,
                            onAddCustomTopic = createVm::addCustomTopic,
                            onQuestionCountChanged = createVm::setQuestionCount,
                            onPdfSelected = createVm::onPdfSelected,
                            onFileDropped = createVm::onFileDropped,
                            onTextDropped = createVm::onTextDropped,
                            onDropError = createVm::onDropError,
                            onClearPdf = createVm::clearPdf,
                            onGenerateWithAi = { profile ->
                                createVm.generateAndCreateRoom(profile, useBuiltInBankOnly = false)
                            },
                            onGenerateWithBuiltInBank = { profile ->
                                createVm.generateAndCreateRoom(profile, useBuiltInBankOnly = true)
                            },
                            onRoomCreated = { roomCode ->
                                createVm.consumeCreatedRoom()
                                navController.navigate(RouteRoomMatch(roomCode)) {
                                    popUpTo(RouteHome)
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteJoinRoom> {
                        val joinVm: JoinRoomViewModel = viewModel(
                            key = "join_${if (isGuestMode) "guest" else currentUserId}",
                            factory = viewModelFactory {
                                initializer {
                                    JoinRoomViewModel(repository)
                                }
                            }
                        )
                        val joinState by joinVm.uiState.collectAsStateWithLifecycle()

                        JoinRoomScreen(
                            userProfile = userProfile,
                            uiState = joinState,
                            onCodeInputChanged = joinVm::onCodeInputChanged,
                            onJoinByCode = { profile -> joinVm.joinByCode(userProfile = profile) },
                            onSetScannerOpen = joinVm::setScannerOpen,
                            onQrDetected = joinVm::onQrDetected,
                            onRoomJoined = { roomCode ->
                                joinVm.consumeJoinedRoom()
                                navController.navigate(RouteRoomMatch(roomCode)) {
                                    popUpTo(RouteHome)
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteRoomMatch> { backStackEntry ->
                        val route: RouteRoomMatch = backStackEntry.toRoute()
                        RoomMatchRouteScreen(
                            roomCode = route.roomCode,
                            currentUserId = currentUserId,
                            isGuestMode = isGuestMode,
                            repository = repository,
                            userProfile = userProfile,
                            onExitToHome = {
                                navController.popBackStack(RouteHome, inclusive = false)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomMatchRouteScreen(
    roomCode: String,
    currentUserId: String,
    isGuestMode: Boolean,
    repository: QuizRepository,
    userProfile: UserProfile,
    onExitToHome: () -> Unit
) {
    val matchVm: RoomMatchViewModel = viewModel(
        key = "${if (isGuestMode) "guest" else currentUserId}_$roomCode",
        factory = viewModelFactory {
            initializer {
                RoomMatchViewModel(
                    firestoreRepository = repository,
                    aiRepository = AiQuizRepository(),
                    roomCode = roomCode,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val roomState by matchVm.roomState.collectAsStateWithLifecycle()
    val localState by matchVm.localState.collectAsStateWithLifecycle()

    when (val state = roomState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CanvasBg),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = IndigoDeep)
            }
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CanvasBg)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(state.message, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = onExitToHome) {
                        Text("Back to Home")
                    }
                }
            }
        }
        is UiState.Success -> {
            val room = state.data
            if (room == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(CanvasBg)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Room $roomCode is no longer active.",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(onClick = onExitToHome) {
                            Text("Back to Home")
                        }
                    }
                }
            } else {
                LaunchedEffect(room.status) {
                    if (room.roomStatus == RoomStatus.FINISHED) {
                        matchVm.recordStatsIfFinished(room, userProfile)
                    }
                }

                when (room.roomStatus) {
                    RoomStatus.LOBBY -> {
                        LobbyScreen(
                            room = room,
                            currentUserId = currentUserId,
                            isGuestMode = isGuestMode,
                            isActionBusy = localState.isActionBusy,
                            actionError = localState.actionError,
                            onToggleReady = matchVm::toggleReady,
                            onStartQuiz = { matchVm.startQuiz(room) },
                            onLeaveRoom = {
                                matchVm.leaveRoom(onDone = onExitToHome)
                            }
                        )
                    }
                    RoomStatus.PLAYING, RoomStatus.SUDDEN_DEATH -> {
                        LiveGameScreen(
                            room = room,
                            currentUserId = currentUserId,
                            localState = localState,
                            onSelectOption = { question, originalOptionIndex ->
                                matchVm.submitAnswer(room, question, originalOptionIndex)
                            },
                            onUseOptionShuffle = { player ->
                                matchVm.useOptionShuffle(room, player)
                            },
                            onUseChangeQuestion = { player ->
                                matchVm.useChangeQuestion(room, player)
                            },
                            onDismissBanner = matchVm::dismissBanner,
                            onLeaveMatch = {
                                matchVm.leaveRoom(onDone = onExitToHome)
                            }
                        )
                    }
                    RoomStatus.FINISHED -> {
                        ResultsScreen(
                            room = room,
                            currentUserId = currentUserId,
                            localState = localState,
                            onRetryAiSummary = { matchVm.retryAiAnalysis(room) },
                            onLaunchSuddenDeath = { matchVm.launchSuddenDeath(room) },
                            onBackToLobby = { matchVm.backToLobby(room) },
                            onExitHome = onExitToHome
                        )
                    }
                }
            }
        }
    }
}
