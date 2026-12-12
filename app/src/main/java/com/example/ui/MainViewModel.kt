package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.GameAudioManager
import com.example.data.FriendEntry
import com.example.data.GameCatalog
import com.example.data.GameRepository
import com.example.data.GameRole
import com.example.data.LeaderboardEntry
import com.example.data.MansionItem
import com.example.data.MansionLayout
import com.example.data.MansionRoomId
import com.example.data.MatchMode
import com.example.data.MatchPhase
import com.example.data.MatchRoom
import com.example.data.MatchStatus
import com.example.data.PlayerMatchState
import com.example.data.ShopItem
import com.example.data.StealableCategory
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.game.Camera3D
import com.example.game.GameRulesEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

enum class AppScreen {
    LOBBY,
    WAITING_ROOM,
    GAMEPLAY
}

data class ActiveMatchUiState(
    val isBotPractice: Boolean = false,
    val roomId: String = "",
    val roomCode: String = "",
    val mode: MatchMode = MatchMode.RANDOM,
    val hostUid: String = "",
    val status: MatchStatus = MatchStatus.WAITING,
    val roundNumber: Int = 1,
    val phase: MatchPhase = MatchPhase.LOBBY,
    val remainingSeconds: Int = 30,
    val players: List<PlayerMatchState> = emptyList(),
    val policeUid: String = "",
    val safeUid: String = "",
    val revealedThiefUid: String = "",
    val revealedBanditUid: String = "",
    val guessedThiefUid: String = "",
    val guessedBanditUid: String = "",
    val policeWonRound: Boolean = false,
    val winnerUids: List<String> = emptyList(),
    val isTie: Boolean = false,
    val localRole: GameRole = GameRole.SAFE,
    val currentRoomId: MansionRoomId = MansionRoomId.COURTYARD,
    val nearbyItem: MansionItem? = null,
    val canCollectNearby: Boolean = false,
    val nearOwnChair: Boolean = true,
    val toastMessage: String? = null,
    val captureAnimProgress: Float = 0f,
    val levelUpAwarded: Boolean = false,
    val newLevelAfterMatch: Long = 1L
)

class MainViewModel(
    private val repository: GameRepository,
    val currentUserId: String,
    val audioManager: GameAudioManager
) : ViewModel() {

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { profile ->
            if (profile != null) {
                audioManager.sfxEnabled = profile.soundEnabled
                audioManager.musicEnabled = profile.musicEnabled
            }
            UiState.Success(profile)
        }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Profile observe error", fsErr ?: error)
            emit(UiState.Error((fsErr ?: error).message ?: "প্রোফাইল লোড করা যায়নি"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val friendsState: StateFlow<UiState<List<FriendEntry>>> = repository.observeFriends(currentUserId)
        .map<List<FriendEntry>, UiState<List<FriendEntry>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).message ?: "বন্ধু তালিকা লোড হয়নি"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> = repository.observeLeaderboard()
        .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).message ?: "লিডারবোর্ড লোড হয়নি"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _screen = MutableStateFlow(AppScreen.LOBBY)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _matchState = MutableStateFlow(ActiveMatchUiState())
    val matchState: StateFlow<ActiveMatchUiState> = _matchState.asStateFlow()

    private val _cameraState = MutableStateFlow(
        Camera3D(x = 0f, y = 4.6f, z = 16.8f, yawDeg = 180f, pitchDeg = -18f)
    )
    val cameraState: StateFlow<Camera3D> = _cameraState.asStateFlow()

    // Camera orbit angles controlled by right-side drag
    private var camYawDeg = 180f
    private var camPitchDeg = -20f
    private var joyX = 0f
    private var joyY = 0f
    private var jumpVelocity = 0f
    private var localPosY = 0f
    private var animTimeSec = 0f
    private var lastSyncMs = 0L

    // Secret server-like local role map (only populated on host or bot practice)
    private var botAllRoles: Map<String, GameRole> = emptyMap()
    private var botTargetItems: Map<String, List<MansionItem>> = emptyMap()
    private var onlineRoomWatchJob: Job? = null
    private var gameLoopJob: Job? = null
    private var lastTickSoundSec = -1
    private var progressionRecordedForMatch = false

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun showBanner(msg: String) {
        _bannerMessage.value = msg
    }

    fun updateProfileIdentity(displayName: String, avatarId: String, frameId: String) {
        viewModelScope.launch {
            val res = repository.updateProfileIdentity(currentUserId, displayName, avatarId, frameId)
            if (res.isSuccess) {
                audioManager.playClick()
                _bannerMessage.value = "প্রোফাইল সফলভাবে সংরক্ষিত হয়েছে!"
            } else {
                _bannerMessage.value = res.exceptionOrNull()?.message ?: "প্রোফাইল আপডেট ব্যর্থ"
            }
        }
    }

    fun toggleAudioSettings(sound: Boolean, music: Boolean) {
        audioManager.sfxEnabled = sound
        audioManager.musicEnabled = music
        viewModelScope.launch {
            repository.updateAudioSettings(currentUserId, sound, music)
        }
    }

    fun claimDailyReward() {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val res = repository.claimDailyReward(currentUserId, profile)
            if (res.isSuccess) {
                audioManager.playLevelUpFanfare()
                _bannerMessage.value = "দৈনিক পুরস্কার: +১৫০ কয়েন এবং +১০ ডায়মন্ড পাওয়া গেছে!"
            } else {
                _bannerMessage.value = res.exceptionOrNull()?.message
            }
        }
    }

    fun buyOrEquipShopItem(item: ShopItem) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val res = repository.buyAndEquipShopItem(currentUserId, profile, item)
            if (res.isSuccess) {
                audioManager.playStealSuccess()
                _bannerMessage.value = "${item.bengaliName} সক্রিয় করা হয়েছে!"
            } else {
                audioManager.playStealBlocked()
                _bannerMessage.value = res.exceptionOrNull()?.message
            }
        }
    }

    fun addFriendByCode(code: String) {
        viewModelScope.launch {
            val res = repository.addFriendByCode(currentUserId, code)
            if (res.isSuccess) {
                audioManager.playStealSuccess()
                val added = res.getOrNull()
                _bannerMessage.value = "${added?.displayName ?: "বন্ধু"} আপনার বন্ধু তালিকায় যুক্ত হয়েছেন!"
            } else {
                _bannerMessage.value = res.exceptionOrNull()?.message ?: "বন্ধু খুঁজে পাওয়া যায়নি"
            }
        }
    }

    // --- ONLINE MATCHMAKING & ROOMS ---

    fun startOnlineRandomMatchmaking() {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        audioManager.playClick()
        viewModelScope.launch {
            val res = repository.findOrCreateRandomRoom(profile)
            if (res.isSuccess) {
                val roomId = res.getOrThrow()
                attachToOnlineRoom(roomId, MatchMode.RANDOM)
            } else {
                _bannerMessage.value = res.exceptionOrNull()?.message ?: "ম্যাচমেকিং ব্যর্থ হয়েছে"
            }
        }
    }

    fun createOnlineFriendRoom() {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        audioManager.playClick()
        viewModelScope.launch {
            val res = repository.createFriendRoom(profile)
            if (res.isSuccess) {
                attachToOnlineRoom(res.getOrThrow(), MatchMode.FRIEND)
            } else {
                _bannerMessage.value = res.exceptionOrNull()?.message ?: "রুম তৈরি ব্যর্থ"
            }
        }
    }

    fun joinOnlineFriendRoom(code: String) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        audioManager.playClick()
        viewModelScope.launch {
            val res = repository.joinRoomByCode(profile, code)
            if (res.isSuccess) {
                attachToOnlineRoom(res.getOrThrow(), MatchMode.FRIEND)
            } else {
                _bannerMessage.value = res.exceptionOrNull()?.message ?: "রুমে যোগ দেওয়া যায়নি"
            }
        }
    }

    private fun attachToOnlineRoom(roomId: String, mode: MatchMode) {
        stopActiveJobs()
        progressionRecordedForMatch = false
        _matchState.value = ActiveMatchUiState(
            isBotPractice = false,
            roomId = roomId,
            mode = mode,
            phase = MatchPhase.LOBBY
        )
        _screen.value = AppScreen.WAITING_ROOM

        onlineRoomWatchJob = viewModelScope.launch {
            launch {
                repository.observeRoom(roomId).collectLatest { room ->
                    if (room == null) return@collectLatest
                    val phase = MatchPhase.fromRaw(room.phase)
                    val status = MatchStatus.fromRaw(room.status)
                    val remSec = if (room.phaseEndsAtMs > 0L) {
                        ((room.phaseEndsAtMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
                    } else 0

                    val prevPhase = _matchState.value.phase
                    val currentPlayers = _matchState.value.players
                    val winners = room.winnerUids
                    val isTie = winners.size > 1

                    _matchState.value = _matchState.value.copy(
                        roomId = room.id,
                        roomCode = room.roomCode,
                        mode = MatchMode.fromRaw(room.mode),
                        hostUid = room.hostUid,
                        status = status,
                        roundNumber = room.roundNumber.toInt().coerceIn(1, GameCatalog.TOTAL_ROUNDS),
                        phase = phase,
                        remainingSeconds = remSec,
                        policeUid = room.policeUid,
                        safeUid = room.safeUid,
                        revealedThiefUid = room.revealedThiefUid,
                        revealedBanditUid = room.revealedBanditUid,
                        guessedThiefUid = room.guessedThiefUid,
                        guessedBanditUid = room.guessedBanditUid,
                        policeWonRound = room.policeWonRound,
                        winnerUids = winners,
                        isTie = isTie
                    )

                    if (status == MatchStatus.PLAYING || status == MatchStatus.FINISHED) {
                        if (_screen.value != AppScreen.GAMEPLAY) {
                            _screen.value = AppScreen.GAMEPLAY
                            startGameLoop()
                        }
                    }

                    if (phase == MatchPhase.ROUND_RESULT && prevPhase != MatchPhase.ROUND_RESULT && room.policeWonRound) {
                        audioManager.playCaptureFanfare()
                        _matchState.value = _matchState.value.copy(captureAnimProgress = 1f)
                    }

                    if (phase == MatchPhase.MATCH_RESULT && !progressionRecordedForMatch) {
                        progressionRecordedForMatch = true
                        recordHumanProgressionIfFinished(currentPlayers, winners, isTie)
                    }

                    // Host drives phase timers and finalization when Police submits guess
                    if (room.hostUid == currentUserId) {
                        handleHostOnlineTransitions(room)
                    }
                }
            }
            launch {
                repository.observePlayerStates(roomId).collectLatest { list ->
                    _matchState.value = _matchState.value.copy(players = list)
                    updateCameraForLocalPlayer()
                }
            }
            launch {
                repository.observeMyPrivateRole(roomId, currentUserId).collectLatest { priv ->
                    if (priv != null) {
                        _matchState.value = _matchState.value.copy(localRole = GameRole.fromRaw(priv.role))
                    }
                }
            }
        }
    }

    private fun handleHostOnlineTransitions(room: MatchRoom) {
        val phase = MatchPhase.fromRaw(room.phase)
        if (phase == MatchPhase.POLICE_GUESS &&
            room.guessedThiefUid.isNotBlank() &&
            room.guessedBanditUid.isNotBlank() &&
            room.revealedThiefUid.isBlank()
        ) {
            val roles = botAllRoles
            val thiefUid = roles.entries.firstOrNull { it.value == GameRole.THIEF }?.key ?: return
            val banditUid = roles.entries.firstOrNull { it.value == GameRole.BANDIT }?.key ?: return
            viewModelScope.launch {
                repository.finalizeRoundOnline(
                    roomId = room.id,
                    roundNumber = room.roundNumber.toInt(),
                    policeUid = room.policeUid,
                    thiefUid = thiefUid,
                    banditUid = banditUid,
                    safeUid = room.safeUid,
                    guessedThiefUid = room.guessedThiefUid,
                    guessedBanditUid = room.guessedBanditUid,
                    currentStates = _matchState.value.players
                )
            }
        }
    }

    fun startOnlineMatchAsHost() {
        val st = _matchState.value
        if (st.players.size < 4) {
            _bannerMessage.value = "ম্যাচ শুরু করতে ৪ জন অনলাইন খেলোয়াড় প্রয়োজন (বর্তমানে ${st.players.size}/৪)।"
            return
        }
        viewModelScope.launch {
            val uids = st.players.map { it.playerUid }
            val res = repository.dealRoundOnline(st.roomId, 1, uids)
            if (res.isSuccess) {
                botAllRoles = res.getOrThrow()
                delay(4500L)
                repository.startActivePlayOnline(st.roomId)
            } else {
                _bannerMessage.value = res.exceptionOrNull()?.message ?: "ম্যাচ শুরু করা যায়নি"
            }
        }
    }

    // --- PRACTICE BOT MATCH (Explicitly labeled 4-player match with 3 Bots) ---

    fun startBotPracticeMatch() {
        val profile = (profileState.value as? UiState.Success)?.data
        val humanName = profile?.displayName ?: "আপনি"
        val humanAvatar = profile?.avatarId ?: "avatar_1"
        stopActiveJobs()
        progressionRecordedForMatch = false
        audioManager.playClick()

        val players = listOf(
            createInitialSeatState("practice", currentUserId, humanName, humanAvatar, 0),
            createInitialSeatState("practice", "bot_1", "বট রাহুল", "avatar_2", 1),
            createInitialSeatState("practice", "bot_2", "বট মিতু", "avatar_3", 2),
            createInitialSeatState("practice", "bot_3", "বট জয়", "avatar_5", 3)
        )
        _matchState.value = ActiveMatchUiState(
            isBotPractice = true,
            roomId = "practice_local",
            roomCode = "BOT-TEST",
            mode = MatchMode.RANDOM,
            hostUid = currentUserId,
            status = MatchStatus.PLAYING,
            roundNumber = 1,
            phase = MatchPhase.ROLE_REVEAL,
            remainingSeconds = GameCatalog.ROUND_DURATION_SECONDS,
            players = players
        )
        _screen.value = AppScreen.GAMEPLAY
        dealBotRound(roundNumber = 1, existingPlayers = players)
        startGameLoop()
    }

    private fun createInitialSeatState(
        roomId: String,
        uid: String,
        name: String,
        avatar: String,
        seat: Int
    ): PlayerMatchState {
        val ch = MansionLayout.chairPosition(seat)
        return PlayerMatchState(
            id = uid,
            roomId = roomId,
            playerUid = uid,
            displayName = name,
            avatarId = avatar,
            seatIndex = seat.toLong(),
            memberUids = emptyList(),
            posX = ch.x.toDouble(),
            posY = 0.0,
            posZ = ch.z.toDouble(),
            yaw = ch.yaw.toDouble(),
            seated = true,
            collectedItemIds = emptyList(),
            roundScore = 0L,
            totalScore = 0L,
            connected = true
        )
    }

    private fun dealBotRound(roundNumber: Int, existingPlayers: List<PlayerMatchState>) {
        val uids = existingPlayers.map { it.playerUid }
        val roles = GameRulesEngine.assignRolesRandomly(uids)
        botAllRoles = roles
        val policeUid = roles.entries.first { it.value == GameRole.POLICE }.key
        val safeUid = roles.entries.first { it.value == GameRole.SAFE }.key
        val thiefUid = roles.entries.first { it.value == GameRole.THIEF }.key
        val banditUid = roles.entries.first { it.value == GameRole.BANDIT }.key

        val thiefTargets = MansionLayout.allStealableItems
            .filter { it.category == StealableCategory.ELECTRONICS_THIEF }
            .shuffled()
            .take(3)
        val banditTargets = MansionLayout.allStealableItems
            .filter { it.category == StealableCategory.VALUABLES_BANDIT }
            .shuffled()
            .take(3)
        botTargetItems = mapOf(thiefUid to thiefTargets, banditUid to banditTargets)

        val resetPlayers = existingPlayers.map { p ->
            val ch = MansionLayout.chairPosition(p.seatIndex.toInt())
            p.copy(
                posX = ch.x.toDouble(),
                posY = 0.0,
                posZ = ch.z.toDouble(),
                yaw = ch.yaw.toDouble(),
                seated = true,
                collectedItemIds = emptyList(),
                roundScore = 0L
            )
        }
        localPosY = 0f
        jumpVelocity = 0f
        lastTickSoundSec = -1

        _matchState.value = _matchState.value.copy(
            roundNumber = roundNumber,
            phase = MatchPhase.ROLE_REVEAL,
            remainingSeconds = GameCatalog.ROUND_DURATION_SECONDS,
            players = resetPlayers,
            policeUid = policeUid,
            safeUid = safeUid,
            revealedThiefUid = "",
            revealedBanditUid = "",
            guessedThiefUid = "",
            guessedBanditUid = "",
            policeWonRound = false,
            localRole = roles[currentUserId] ?: GameRole.SAFE,
            captureAnimProgress = 0f,
            toastMessage = null
        )

        viewModelScope.launch {
            delay(3600L)
            if (_matchState.value.isBotPractice && _matchState.value.phase == MatchPhase.ROLE_REVEAL) {
                beginBotActivePlay()
            }
        }
    }

    private fun beginBotActivePlay() {
        val st = _matchState.value
        val updatedPlayers = st.players.map { p ->
            val role = botAllRoles[p.playerUid]
            // Police and Safe MUST stay seated; Thief and Bandit can get up
            if (role == GameRole.THIEF || role == GameRole.BANDIT) {
                p.copy(seated = false)
            } else {
                p.copy(seated = true)
            }
        }
        _matchState.value = st.copy(
            phase = MatchPhase.ACTIVE_PLAY,
            remainingSeconds = GameCatalog.ROUND_DURATION_SECONDS,
            players = updatedPlayers,
            toastMessage = when (st.localRole) {
                GameRole.THIEF -> "বাড়ির ভেতর থেকে ইলেকট্রনিক্স চুরি করে চেয়ারে ফিরুন!"
                GameRole.BANDIT -> "বাড়ির ভেতর থেকে টাকা ও স্বর্ণ-রত্ন নিয়ে চেয়ারে ফিরুন!"
                GameRole.POLICE -> "চেয়ারে বসে নজর রাখুন! ৩০ সেকেন্ড পর চোর-ডাকাত ধরতে হবে।"
                GameRole.SAFE -> "আপনি সেফ! চেয়ারে শান্ত হয়ে বসে থাকুন।"
            }
        )
    }

    // --- CONTROLS & 3D GAME LOOP ---

    fun setJoystick(x: Float, y: Float) {
        joyX = x.coerceIn(-1f, 1f)
        joyY = y.coerceIn(-1f, 1f)
    }

    fun rotateCamera(deltaX: Float, deltaY: Float) {
        camYawDeg = (camYawDeg + deltaX * 0.25f) % 360f
        camPitchDeg = (camPitchDeg - deltaY * 0.18f).coerceIn(-45f, 8f)
    }

    fun jump() {
        val st = _matchState.value
        if (st.phase != MatchPhase.ACTIVE_PLAY) return
        if (st.localRole == GameRole.POLICE || st.localRole == GameRole.SAFE) return
        if (localPosY <= 0.01f) {
            jumpVelocity = 4.6f
            audioManager.playClick()
        }
    }

    fun collectNearbyItem() {
        val st = _matchState.value
        if (st.phase != MatchPhase.ACTIVE_PLAY) return
        val item = st.nearbyItem ?: return
        if (!GameRulesEngine.canRoleStealItem(st.localRole, item)) {
            audioManager.playStealBlocked()
            _matchState.value = st.copy(
                toastMessage = GameRulesEngine.ineligibleReasonBengali(st.localRole, item)
            )
            return
        }
        val me = st.players.firstOrNull { it.playerUid == currentUserId } ?: return
        if (me.collectedItemIds.contains(item.id)) return

        val updatedIds = me.collectedItemIds + item.id
        val updatedPlayers = st.players.map {
            if (it.playerUid == currentUserId) it.copy(collectedItemIds = updatedIds) else it
        }
        audioManager.playStealSuccess()
        _matchState.value = st.copy(
            players = updatedPlayers,
            toastMessage = "${item.iconLabel} ${item.bengaliName} সংগ্রহ করা হয়েছে!"
        )
        if (!st.isBotPractice) {
            viewModelScope.launch {
                repository.updateMyMovementOnline(
                    roomId = st.roomId,
                    posX = me.posX.toFloat(),
                    posY = localPosY,
                    posZ = me.posZ.toFloat(),
                    yaw = me.yaw.toFloat(),
                    seated = me.seated,
                    collectedItemIds = updatedIds
                )
            }
        }
    }

    fun sitBackOnMyChair() {
        val st = _matchState.value
        val me = st.players.firstOrNull { it.playerUid == currentUserId } ?: return
        val chair = MansionLayout.chairPosition(me.seatIndex.toInt())
        val updatedPlayers = st.players.map {
            if (it.playerUid == currentUserId) {
                it.copy(
                    posX = chair.x.toDouble(),
                    posY = 0.0,
                    posZ = chair.z.toDouble(),
                    yaw = chair.yaw.toDouble(),
                    seated = true
                )
            } else it
        }
        audioManager.playClick()
        _matchState.value = st.copy(
            players = updatedPlayers,
            toastMessage = "আপনি নিজের চেয়ারে ফিরে বসেছেন!"
        )
        if (!st.isBotPractice) {
            viewModelScope.launch {
                repository.updateMyMovementOnline(
                    roomId = st.roomId,
                    posX = chair.x,
                    posY = 0f,
                    posZ = chair.z,
                    yaw = chair.yaw,
                    seated = true,
                    collectedItemIds = me.collectedItemIds
                )
            }
        }
    }

    fun submitPoliceGuess(guessedThiefUid: String, guessedBanditUid: String) {
        val st = _matchState.value
        if (st.phase != MatchPhase.POLICE_GUESS) return
        if (guessedThiefUid == guessedBanditUid) {
            _matchState.value = st.copy(toastMessage = "চোর ও ডাকাত হিসেবে দুইজন আলাদা খেলোয়াড় নির্বাচন করুন!")
            return
        }
        audioManager.playClick()

        if (st.isBotPractice) {
            finalizeBotRound(guessedThiefUid, guessedBanditUid)
        } else {
            viewModelScope.launch {
                repository.submitPoliceGuessOnline(st.roomId, guessedThiefUid, guessedBanditUid)
            }
        }
    }

    fun proceedToNextRound() {
        val st = _matchState.value
        if (st.roundNumber >= GameCatalog.TOTAL_ROUNDS) return
        audioManager.playClick()
        val nextRound = st.roundNumber + 1
        if (st.isBotPractice) {
            dealBotRound(nextRound, st.players)
        } else if (st.hostUid == currentUserId) {
            viewModelScope.launch {
                val uids = st.players.map { it.playerUid }
                val res = repository.dealRoundOnline(st.roomId, nextRound, uids)
                if (res.isSuccess) {
                    botAllRoles = res.getOrThrow()
                    delay(4500L)
                    repository.startActivePlayOnline(st.roomId)
                }
            }
        }
    }

    private fun finalizeBotRound(guessedThiefUid: String, guessedBanditUid: String) {
        val st = _matchState.value
        val thiefUid = botAllRoles.entries.first { it.value == GameRole.THIEF }.key
        val banditUid = botAllRoles.entries.first { it.value == GameRole.BANDIT }.key
        val outcome = GameRulesEngine.evaluateRound(
            policeUid = st.policeUid,
            thiefUid = thiefUid,
            banditUid = banditUid,
            safeUid = st.safeUid,
            guessedThiefUid = guessedThiefUid,
            guessedBanditUid = guessedBanditUid
        )
        val updatedPlayers = st.players.map { p ->
            val pts = outcome.scoresByUid[p.playerUid] ?: 0
            p.copy(
                roundScore = pts.toLong(),
                totalScore = p.totalScore + pts.toLong(),
                seated = true
            )
        }
        if (outcome.policeWon) audioManager.playCaptureFanfare() else audioManager.playStealSuccess()

        if (st.roundNumber >= GameCatalog.TOTAL_ROUNDS) {
            val endOutcome = GameRulesEngine.evaluateMatchWinner(
                updatedPlayers.associate { it.playerUid to it.totalScore.toInt() }
            )
            _matchState.value = st.copy(
                players = updatedPlayers,
                revealedThiefUid = thiefUid,
                revealedBanditUid = banditUid,
                guessedThiefUid = guessedThiefUid,
                guessedBanditUid = guessedBanditUid,
                policeWonRound = outcome.policeWon,
                phase = MatchPhase.MATCH_RESULT,
                status = MatchStatus.FINISHED,
                winnerUids = endOutcome.winnerUids,
                isTie = endOutcome.isTie,
                captureAnimProgress = if (outcome.policeWon) 1f else 0f
            )
            if (!progressionRecordedForMatch) {
                progressionRecordedForMatch = true
                recordHumanProgressionIfFinished(updatedPlayers, endOutcome.winnerUids, endOutcome.isTie)
            }
        } else {
            _matchState.value = st.copy(
                players = updatedPlayers,
                revealedThiefUid = thiefUid,
                revealedBanditUid = banditUid,
                guessedThiefUid = guessedThiefUid,
                guessedBanditUid = guessedBanditUid,
                policeWonRound = outcome.policeWon,
                phase = MatchPhase.ROUND_RESULT,
                captureAnimProgress = if (outcome.policeWon) 1f else 0f
            )
        }
    }

    private fun recordHumanProgressionIfFinished(
        players: List<PlayerMatchState>,
        winnerUids: List<String>,
        isTie: Boolean
    ) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val humanScore = players.firstOrNull { it.playerUid == currentUserId }?.totalScore?.toInt() ?: 0
        // Level +1 ONLY for solo overall winner; other 3 players stay unchanged!
        val isSoloWinner = !isTie && winnerUids.size == 1 && winnerUids.first() == currentUserId
        if (isSoloWinner) {
            audioManager.playLevelUpFanfare()
        }
        _matchState.value = _matchState.value.copy(
            levelUpAwarded = isSoloWinner,
            newLevelAfterMatch = if (isSoloWinner) profile.level + 1L else profile.level
        )
        viewModelScope.launch {
            repository.recordMatchProgression(
                userId = currentUserId,
                profile = profile,
                earnedPoints = humanScore,
                isSoloMatchWinner = isSoloWinner
            )
        }
    }

    private fun startGameLoop() {
        gameLoopJob?.cancel()
        gameLoopJob = viewModelScope.launch {
            var lastTimeMs = System.currentTimeMillis()
            var timerAccumSec = 0f
            while (isActive) {
                val now = System.currentTimeMillis()
                val dt = ((now - lastTimeMs).coerceIn(8L, 60L)) / 1000f
                lastTimeMs = now
                animTimeSec += dt

                val st = _matchState.value
                if (st.phase == MatchPhase.ACTIVE_PLAY) {
                    if (st.isBotPractice) {
                        timerAccumSec += dt
                        if (timerAccumSec >= 1f) {
                            timerAccumSec -= 1f
                            val nextSec = (st.remainingSeconds - 1).coerceAtLeast(0)
                            if (nextSec in 1..5 && nextSec != lastTickSoundSec) {
                                lastTickSoundSec = nextSec
                                audioManager.playTimerTick()
                            }
                            if (nextSec <= 0) {
                                forceAllSeatedAndEnterGuess()
                            } else {
                                _matchState.value = _matchState.value.copy(remainingSeconds = nextSec)
                            }
                        }
                    } else if (st.hostUid == currentUserId && st.remainingSeconds <= 0) {
                        // Online host transitions after 30s
                        repository.moveToPoliceGuessOnline(st.roomId)
                    }
                    stepPhysicsAndBots(dt, now)
                } else {
                    timerAccumSec = 0f
                    updateCameraForLocalPlayer()
                }
                delay(24L)
            }
        }
    }

    private fun forceAllSeatedAndEnterGuess() {
        val st = _matchState.value
        val seatedPlayers = st.players.map { p ->
            val ch = MansionLayout.chairPosition(p.seatIndex.toInt())
            p.copy(
                posX = ch.x.toDouble(),
                posY = 0.0,
                posZ = ch.z.toDouble(),
                yaw = ch.yaw.toDouble(),
                seated = true
            )
        }
        _matchState.value = st.copy(
            players = seatedPlayers,
            phase = MatchPhase.POLICE_GUESS,
            remainingSeconds = 0,
            nearbyItem = null,
            canCollectNearby = false
        )

        // If Police is a bot in Practice mode, schedule bot's guess!
        if (st.isBotPractice && st.policeUid != currentUserId) {
            val hiddenUids = seatedPlayers.map { it.playerUid }
                .filter { it != st.policeUid && it != st.safeUid }
            viewModelScope.launch {
                delay(2200L)
                if (_matchState.value.phase == MatchPhase.POLICE_GUESS && hiddenUids.size == 2) {
                    val guessCorrectly = Random.nextFloat() < 0.45f
                    val actualThief = botAllRoles.entries.first { it.value == GameRole.THIEF }.key
                    val actualBandit = botAllRoles.entries.first { it.value == GameRole.BANDIT }.key
                    if (guessCorrectly) {
                        finalizeBotRound(actualThief, actualBandit)
                    } else {
                        finalizeBotRound(actualBandit, actualThief)
                    }
                }
            }
        }
    }

    private fun stepPhysicsAndBots(dt: Float, nowMs: Long) {
        val st = _matchState.value
        val players = st.players.toMutableList()
        val meIdx = players.indexOfFirst { it.playerUid == currentUserId }

        if (meIdx >= 0) {
            val me = players[meIdx]
            val canMove = st.localRole == GameRole.THIEF || st.localRole == GameRole.BANDIT
            if (canMove && (absJoy() > 0.05f || localPosY > 0f || jumpVelocity != 0f)) {
                val yawRad = Math.toRadians(camYawDeg.toDouble()).toFloat()
                // Camera forward & right vectors in XZ plane
                val fwdX = sin(yawRad)
                val fwdZ = cos(yawRad)
                val rightX = cos(yawRad)
                val rightZ = -sin(yawRad)

                val moveDirX = rightX * joyX + fwdX * (-joyY)
                val moveDirZ = rightZ * joyX + fwdZ * (-joyY)
                val speed = if (hypot(joyX, joyY) > 0.72f) 6.2f else 4.0f

                val rawX = me.posX.toFloat() + moveDirX * speed * dt
                val rawZ = me.posZ.toFloat() + moveDirZ * speed * dt
                val (nx, nz) = MansionLayout.resolveCollision(rawX, rawZ)

                // Jump physics
                if (localPosY > 0f || jumpVelocity != 0f) {
                    localPosY += jumpVelocity * dt
                    jumpVelocity -= 13.5f * dt
                    if (localPosY <= 0f) {
                        localPosY = 0f
                        jumpVelocity = 0f
                    }
                }

                val nyaw = if (hypot(moveDirX, moveDirZ) > 0.05f) {
                    Math.toDegrees(kotlin.math.atan2(moveDirX.toDouble(), moveDirZ.toDouble())).toFloat()
                } else me.yaw.toFloat()

                val chair = MansionLayout.chairPosition(me.seatIndex.toInt())
                val distChair = hypot(nx - chair.x, nz - chair.z)
                val isBackNearChair = distChair < 1.15f && me.collectedItemIds.isNotEmpty()

                players[meIdx] = me.copy(
                    posX = nx.toDouble(),
                    posY = localPosY.toDouble(),
                    posZ = nz.toDouble(),
                    yaw = nyaw.toDouble(),
                    seated = false
                )

                if (!st.isBotPractice && nowMs - lastSyncMs > 160L) {
                    lastSyncMs = nowMs
                    viewModelScope.launch {
                        repository.updateMyMovementOnline(
                            roomId = st.roomId,
                            posX = nx,
                            posY = localPosY,
                            posZ = nz,
                            yaw = nyaw,
                            seated = false,
                            collectedItemIds = me.collectedItemIds
                        )
                    }
                }
            }
        }

        // Step Bot Thief & Bot Bandit AI in Practice mode
        if (st.isBotPractice) {
            for (i in players.indices) {
                val p = players[i]
                if (p.playerUid == currentUserId) continue
                val role = botAllRoles[p.playerUid] ?: continue
                if (role != GameRole.THIEF && role != GameRole.BANDIT) continue
                if (p.seated) continue

                val targets = botTargetItems[p.playerUid].orEmpty()
                val nextTarget = targets.firstOrNull { !p.collectedItemIds.contains(it.id) }
                val chair = MansionLayout.chairPosition(p.seatIndex.toInt())

                val (goalX, goalZ) = if (nextTarget != null && st.remainingSeconds > 7) {
                    nextTarget.x to nextTarget.z
                } else {
                    chair.x to chair.z
                }
                val dx = goalX - p.posX.toFloat()
                val dz = goalZ - p.posZ.toFloat()
                val dist = hypot(dx, dz)

                if (dist < 0.9f) {
                    if (nextTarget != null && st.remainingSeconds > 7) {
                        players[i] = p.copy(collectedItemIds = p.collectedItemIds + nextTarget.id)
                    } else {
                        players[i] = p.copy(
                            posX = chair.x.toDouble(),
                            posZ = chair.z.toDouble(),
                            yaw = chair.yaw.toDouble(),
                            seated = true
                        )
                    }
                } else {
                    val step = 3.5f * dt
                    val rawX = p.posX.toFloat() + (dx / dist) * step
                    val rawZ = p.posZ.toFloat() + (dz / dist) * step
                    val (nx, nz) = MansionLayout.resolveCollision(rawX, rawZ, 0.35f)
                    val yaw = MansionLayout.yawTowards(p.posX.toFloat(), p.posZ.toFloat(), nx, nz)
                    players[i] = p.copy(
                        posX = nx.toDouble(),
                        posZ = nz.toDouble(),
                        yaw = yaw.toDouble()
                    )
                }
            }
        }

        // Evaluate local proximity to items & chair
        val localPlayer = players.firstOrNull { it.playerUid == currentUserId }
        val globalCollected = players.flatMap { it.collectedItemIds }.toSet()
        var nearest: MansionItem? = null
        var bestDist = 2.1f
        if (localPlayer != null) {
            for (item in MansionLayout.allStealableItems) {
                if (globalCollected.contains(item.id)) continue
                val d = hypot(localPlayer.posX.toFloat() - item.x, localPlayer.posZ.toFloat() - item.z)
                if (d < bestDist) {
                    bestDist = d
                    nearest = item
                }
            }
        }
        val canSteal = nearest != null && GameRulesEngine.canRoleStealItem(st.localRole, nearest)
        val roomNow = localPlayer?.let { MansionLayout.roomAt(it.posX.toFloat(), it.posZ.toFloat()) }
            ?: MansionRoomId.COURTYARD
        val nearChair = localPlayer?.let {
            val ch = MansionLayout.chairPosition(it.seatIndex.toInt())
            hypot(it.posX.toFloat() - ch.x, it.posZ.toFloat() - ch.z) < 1.3f
        } ?: true

        _matchState.value = st.copy(
            players = players,
            nearbyItem = nearest,
            canCollectNearby = canSteal,
            currentRoomId = roomNow,
            nearOwnChair = nearChair
        )
        updateCameraForLocalPlayer()
    }

    private fun absJoy(): Float = hypot(joyX, joyY)

    private fun updateCameraForLocalPlayer() {
        val st = _matchState.value
        val me = st.players.firstOrNull { it.playerUid == currentUserId }
        val targetX = me?.posX?.toFloat() ?: 0f
        val targetZ = me?.posZ?.toFloat() ?: MansionLayout.TABLE_Z
        val yawRad = Math.toRadians(camYawDeg.toDouble()).toFloat()
        val camDist = 6.2f
        val camX = targetX - sin(yawRad) * camDist
        val camZ = targetZ - cos(yawRad) * camDist
        val camY = (3.4f - camPitchDeg * 0.08f).coerceIn(2.0f, 7.0f)
        _cameraState.value = Camera3D(
            x = camX,
            y = camY,
            z = camZ,
            yawDeg = camYawDeg,
            pitchDeg = camPitchDeg
        )
    }

    fun exitMatchToLobby() {
        val st = _matchState.value
        stopActiveJobs()
        if (!st.isBotPractice && st.roomId.isNotBlank()) {
            viewModelScope.launch {
                val room = MatchRoom(id = st.roomId, hostUid = st.hostUid, status = st.status.name)
                repository.leaveRoom(st.roomId, room)
            }
        }
        _matchState.value = ActiveMatchUiState()
        _screen.value = AppScreen.LOBBY
    }

    private fun stopActiveJobs() {
        onlineRoomWatchJob?.cancel()
        onlineRoomWatchJob = null
        gameLoopJob?.cancel()
        gameLoopJob = null
    }

    override fun onCleared() {
        super.onCleared()
        stopActiveJobs()
    }

    companion object {
        private const val TAG = "MainViewModel"
    }
}
