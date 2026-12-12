package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.GameAudioManager
import com.example.auth.signOut
import com.example.data.GameRepository
import com.example.ui.AppScreen
import com.example.ui.AuthScreen
import com.example.ui.GamePlayScreen
import com.example.ui.LobbyScreen
import com.example.ui.MainViewModel
import com.example.ui.MatchmakingRoomScreen
import com.example.ui.theme.ChorPoliceTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ChorPoliceTheme {
                AppRootNavigation()
            }
        }
    }
}

@Composable
fun AppRootNavigation() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedGameHost(user = user)
        }
    }
}

@Composable
private fun AuthenticatedGameHost(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val audioManager = remember { GameAudioManager() }

    DisposableEffect(audioManager) {
        onDispose { audioManager.release() }
    }

    val viewModel: MainViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                val repo = GameRepository(db)
                MainViewModel(repo, user.uid, audioManager)
            }
        }
    )

    // Ensure user profile & leaderboard entry exist once authenticated
    LaunchedEffect(user.uid) {
        val dbId = context.applicationContext.getString(R.string.firestore_database_id)
        val repo = GameRepository(FirebaseFirestore.getInstance(dbId))
        repo.ensureUserProfile(user)
    }

    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val friendsState by viewModel.friendsState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val matchState by viewModel.matchState.collectAsStateWithLifecycle()
    val cameraState by viewModel.cameraState.collectAsStateWithLifecycle()

    when (screen) {
        AppScreen.LOBBY -> LobbyScreen(
            profileState = profileState,
            friendsState = friendsState,
            leaderboardState = leaderboardState,
            currentUid = user.uid,
            bannerMessage = bannerMessage,
            onClearBanner = viewModel::clearBanner,
            onSaveProfile = viewModel::updateProfileIdentity,
            onToggleAudio = viewModel::toggleAudioSettings,
            onClaimDailyReward = viewModel::claimDailyReward,
            onBuyOrEquipShopItem = viewModel::buyOrEquipShopItem,
            onAddFriendByCode = viewModel::addFriendByCode,
            onStartRandomMatch = viewModel::startOnlineRandomMatchmaking,
            onCreateFriendRoom = viewModel::createOnlineFriendRoom,
            onJoinFriendRoom = viewModel::joinOnlineFriendRoom,
            onStartBotPracticeMatch = viewModel::startBotPracticeMatch,
            onSignOut = {
                audioManager.stopMusic()
                signOut(credentialManager, scope)
            }
        )

        AppScreen.WAITING_ROOM -> MatchmakingRoomScreen(
            matchState = matchState,
            currentUid = user.uid,
            onStartOnlineMatch = viewModel::startOnlineMatchAsHost,
            onSwitchToBotPractice = viewModel::startBotPracticeMatch,
            onBackToLobby = viewModel::exitMatchToLobby
        )

        AppScreen.GAMEPLAY -> GamePlayScreen(
            matchState = matchState,
            camera = cameraState,
            currentUid = user.uid,
            onJoystickMove = viewModel::setJoystick,
            onCameraDrag = viewModel::rotateCamera,
            onActionSteal = viewModel::collectNearbyItem,
            onJump = viewModel::jump,
            onSitOnChair = viewModel::sitBackOnMyChair,
            onSubmitPoliceGuess = viewModel::submitPoliceGuess,
            onNextRound = viewModel::proceedToNextRound,
            onExitToLobby = viewModel::exitMatchToLobby
        )
    }
}
