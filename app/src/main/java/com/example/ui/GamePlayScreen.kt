package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameCatalog
import com.example.data.GameRole
import com.example.data.MatchPhase
import com.example.data.PlayerMatchState
import com.example.game.Camera3D
import com.example.game.Mansion3DViewport
import com.example.ui.theme.BanditCrimson
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.PoliceBlue
import com.example.ui.theme.RichGold
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SunnyGold
import com.example.ui.theme.ThiefAmber
import kotlinx.coroutines.delay

@Composable
fun GamePlayScreen(
    matchState: ActiveMatchUiState,
    camera: Camera3D,
    currentUid: String,
    onJoystickMove: (Float, Float) -> Unit,
    onCameraDrag: (Float, Float) -> Unit,
    onActionSteal: () -> Unit,
    onJump: () -> Unit,
    onSitOnChair: () -> Unit,
    onSubmitPoliceGuess: (String, String) -> Unit,
    onNextRound: () -> Unit,
    onExitToLobby: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onExitToLobby)

    var animTimeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(33L)
            animTimeSec += 0.033f
        }
    }

    val me = matchState.players.firstOrNull { it.playerUid == currentUid }
    val policePlayer = matchState.players.firstOrNull { it.playerUid == matchState.policeUid }
    val safePlayer = matchState.players.firstOrNull { it.playerUid == matchState.safeUid }

    // If local player is Police or Safe during ACTIVE_PLAY, keep stolen items invisible on map
    // so Police cannot see what Thief or Bandit collected!
    val visibleCollectedGlobalIds = remember(matchState.players, matchState.localRole, matchState.phase) {
        if (matchState.phase == MatchPhase.ACTIVE_PLAY &&
            (matchState.localRole == GameRole.POLICE || matchState.localRole == GameRole.SAFE)
        ) {
            emptySet()
        } else {
            matchState.players.flatMap { it.collectedItemIds }.toSet()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 3D Cartoon World Viewport
        Mansion3DViewport(
            camera = camera,
            players = matchState.players,
            policeUid = matchState.policeUid,
            safeUid = matchState.safeUid,
            localUid = currentUid,
            localRole = matchState.localRole,
            collectedGlobalIds = visibleCollectedGlobalIds,
            nearbyItemId = matchState.nearbyItem?.id,
            animTimeSec = animTimeSec,
            captureAnimProgress = matchState.captureAnimProgress,
            modifier = Modifier.fillMaxSize()
        )

        // Interactive Touch Controls during ACTIVE_PLAY
        if (matchState.phase == MatchPhase.ACTIVE_PLAY) {
            TouchControlsOverlay(
                localRole = matchState.localRole,
                isSeated = me?.seated ?: true,
                nearOwnChair = matchState.nearOwnChair,
                hasCollectedItems = (me?.collectedItemIds?.isNotEmpty() == true),
                canCollectNearby = matchState.canCollectNearby,
                nearbyItemName = matchState.nearbyItem?.bengaliName,
                onJoystickMove = onJoystickMove,
                onCameraDrag = onCameraDrag,
                onActionSteal = onActionSteal,
                onJump = onJump,
                onSitOnChair = onSitOnChair
            )
        }

        // Top HUD Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = RoundedCornerShape(14.dp), color = Color(0xCC0F1E36)) {
                        IconButton(onClick = onExitToLobby, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "লবিতে ফিরুন", tint = Color.White)
                        }
                    }

                    HudChip(
                        text = "রাউন্ড ${matchState.roundNumber}/${GameCatalog.TOTAL_ROUNDS}",
                        bg = Color(0xDD152744),
                        textCol = SunnyGold
                    )

                    val timerUrgent = matchState.phase == MatchPhase.ACTIVE_PLAY && matchState.remainingSeconds <= 7
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (timerUrgent) BanditCrimson else Color(0xDD152744)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "${matchState.remainingSeconds} সে.",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(shape = RoundedCornerShape(14.dp), color = Color(0xDD152744)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = SunnyGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = matchState.currentRoomId.bengaliName,
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (matchState.isBotPractice) {
                        HudChip("বট প্র্যাকটিস", Color(0xCC4A148C), Color.White)
                    }
                    // Public Revealed Police & Safe Cards
                    policePlayer?.let {
                        HudChip("👮 পুলিশ: ${it.displayName.take(9)}", PoliceBlue, Color.White)
                    }
                    safePlayer?.let {
                        HudChip("🛡️ সেফ: ${it.displayName.take(9)}", SafeEmerald, Color.White)
                    }

                    // Local player's secret or public role badge + bag count
                    val roleColor = when (matchState.localRole) {
                        GameRole.POLICE -> PoliceBlue
                        GameRole.THIEF -> ThiefAmber
                        GameRole.BANDIT -> BanditCrimson
                        GameRole.SAFE -> SafeEmerald
                    }
                    val bagSuffix = if (matchState.localRole == GameRole.THIEF || matchState.localRole == GameRole.BANDIT) {
                        " • সংগ্রহ: ${me?.collectedItemIds?.size ?: 0}"
                    } else ""
                    HudChip(
                        text = "${matchState.localRole.badgeEmoji} আপনি: ${matchState.localRole.bengaliName}$bagSuffix",
                        bg = roleColor,
                        textCol = Color.White
                    )
                }
            }

            // Toast notification banner
            matchState.toastMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xE6101E33),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = msg,
                        color = SunnyGold,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // --- PHASE OVERLAYS ---

        // 1. Role Reveal Overlay
        AnimatedVisibility(
            visible = matchState.phase == MatchPhase.ROLE_REVEAL,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            RoleRevealOverlay(
                roundNumber = matchState.roundNumber,
                localRole = matchState.localRole,
                policeName = policePlayer?.displayName ?: "",
                safeName = safePlayer?.displayName ?: ""
            )
        }

        // 2. Police Guess Overlay
        if (matchState.phase == MatchPhase.POLICE_GUESS) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xAA08101E)),
                contentAlignment = Alignment.Center
            ) {
                if (currentUid == matchState.policeUid) {
                    val hiddenCandidates = matchState.players.filter {
                        it.playerUid != matchState.policeUid && it.playerUid != matchState.safeUid
                    }
                    PoliceGuessModal(
                        candidates = hiddenCandidates,
                        onSubmitGuess = onSubmitPoliceGuess
                    )
                } else {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("👮 পুলিশ অনুমান করছেন...", style = MaterialTheme.typography.headlineSmall, color = PoliceBlue)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "${policePlayer?.displayName ?: "পুলিশ"} এখন ঠিক করছেন কে চোর আর কে ডাকাত!",
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
        }

        // 3. Round Result + Capture Animation Overlay
        if (matchState.phase == MatchPhase.ROUND_RESULT) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xB308101E)),
                contentAlignment = Alignment.Center
            ) {
                RoundResultOverlay(
                    matchState = matchState,
                    isHost = matchState.isBotPractice || matchState.hostUid == currentUid,
                    onNextRound = onNextRound
                )
            }
        }

        // 4. Final 5-Round Match Result + Level-Up Overlay
        if (matchState.phase == MatchPhase.MATCH_RESULT) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xCC070F1C)),
                contentAlignment = Alignment.Center
            ) {
                MatchFinalResultOverlay(
                    matchState = matchState,
                    currentUid = currentUid,
                    onBackToLobby = onExitToLobby
                )
            }
        }
    }
}

@Composable
private fun HudChip(text: String, bg: Color, textCol: Color) {
    Surface(shape = RoundedCornerShape(14.dp), color = bg) {
        Text(
            text = text,
            color = textCol,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun RoleRevealOverlay(
    roundNumber: Int,
    localRole: GameRole,
    policeName: String,
    safeName: String
) {
    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
        modifier = Modifier.widthIn(max = 540.dp)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "রাউন্ড $roundNumber — আপনার রোল কার্ড",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${localRole.badgeEmoji} ${localRole.bengaliName}",
                style = MaterialTheme.typography.displaySmall,
                color = when (localRole) {
                    GameRole.POLICE -> PoliceBlue
                    GameRole.THIEF -> ThiefAmber
                    GameRole.BANDIT -> BanditCrimson
                    GameRole.SAFE -> SafeEmerald
                }
            )
            Text(
                text = localRole.descriptionBn,
                style = MaterialTheme.typography.bodyLarge
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HudChip("প্রকাশিত পুলিশ: $policeName", PoliceBlue, Color.White)
                HudChip("প্রকাশিত সেফ: $safeName", SafeEmerald, Color.White)
            }
        }
    }
}

@Composable
private fun PoliceGuessModal(
    candidates: List<PlayerMatchState>,
    onSubmitGuess: (String, String) -> Unit
) {
    var selectedThief by remember(candidates) { mutableStateOf(candidates.firstOrNull()?.playerUid ?: "") }
    var selectedBandit by remember(candidates) { mutableStateOf(candidates.lastOrNull()?.playerUid ?: "") }

    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.widthIn(max = 560.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "👮 পুলিশের চূড়ান্ত অনুমান",
                style = MaterialTheme.typography.headlineSmall,
                color = PoliceBlue
            )
            Text(
                text = "বাকি দুইজন লুকানো খেলোয়াড়ের মধ্যে কে চোর আর কে ডাকাত সঠিকভাবে বেছে নিন (সঠিক হলে ৮০ পয়েন্ট):",
                style = MaterialTheme.typography.bodyMedium
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("🕵️ কে চোর?", style = MaterialTheme.typography.titleMedium, color = ThiefAmber)
                    candidates.forEach { c ->
                        val active = selectedThief == c.playerUid
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) ThiefAmber else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedThief = c.playerUid
                                    val other = candidates.firstOrNull { it.playerUid != c.playerUid }?.playerUid
                                    if (other != null) selectedBandit = other
                                }
                        ) {
                            Text(
                                text = c.displayName,
                                color = if (active) Color.White else DeepNavy,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("🦹 কে ডাকাত?", style = MaterialTheme.typography.titleMedium, color = BanditCrimson)
                    candidates.forEach { c ->
                        val active = selectedBandit == c.playerUid
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) BanditCrimson else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedBandit = c.playerUid
                                    val other = candidates.firstOrNull { it.playerUid != c.playerUid }?.playerUid
                                    if (other != null) selectedThief = other
                                }
                        ) {
                            Text(
                                text = c.displayName,
                                color = if (active) Color.White else DeepNavy,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }

            Button(
                onClick = { onSubmitGuess(selectedThief, selectedBandit) },
                enabled = selectedThief.isNotBlank() && selectedBandit.isNotBlank() && selectedThief != selectedBandit,
                colors = ButtonDefaults.buttonColors(containerColor = SafeEmerald),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("submit_guess_button")
            ) {
                Text("অনুমান জমা দিন", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun RoundResultOverlay(
    matchState: ActiveMatchUiState,
    isHost: Boolean,
    onNextRound: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "capturePulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
        label = "pulse"
    )

    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.widthIn(max = 580.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (matchState.policeWonRound) {
                    "🚨 দারুণ! পুলিশ চোর ও ডাকাতকে ধরে ফেলেছে!"
                } else {
                    "💨 পুলিশ ভুল করেছে! চোর ও ডাকাত পালিয়ে জিতেছে!"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = if (matchState.policeWonRound) PoliceBlue else BanditCrimson,
                modifier = Modifier.scale(pulse)
            )

            matchState.players.forEach { p ->
                val roleLabel = when (p.playerUid) {
                    matchState.policeUid -> "👮 পুলিশ"
                    matchState.revealedThiefUid -> "🕵️ চোর"
                    matchState.revealedBanditUid -> "🦹 ডাকাত"
                    matchState.safeUid -> "🛡️ সেফ"
                    else -> ""
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${p.displayName} ($roleLabel)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "+${p.roundScore} পয়েন্ট (মোট: ${p.totalScore})",
                            style = MaterialTheme.typography.titleMedium,
                            color = SafeEmerald
                        )
                    }
                }
            }

            if (isHost) {
                Button(
                    onClick = onNextRound,
                    colors = ButtonDefaults.buttonColors(containerColor = PoliceBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("next_round_button")
                ) {
                    Text("পরবর্তী রাউন্ড শুরু করুন (${matchState.roundNumber + 1}/${GameCatalog.TOTAL_ROUNDS})")
                }
            } else {
                Text("হোস্ট পরবর্তী রাউন্ড শুরু করবেন...", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun MatchFinalResultOverlay(
    matchState: ActiveMatchUiState,
    currentUid: String,
    onBackToLobby: () -> Unit
) {
    val sorted = matchState.players.sortedByDescending { it.totalScore }
    val winnerNames = sorted
        .filter { matchState.winnerUids.contains(it.playerUid) }
        .joinToString(", ") { it.displayName }

    val infiniteTransition = rememberInfiniteTransition(label = "levelUp")
    val levelScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "scale"
    )

    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.widthIn(max = 600.dp)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = RichGold, modifier = Modifier.size(32.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (matchState.isTie) {
                        "🤝 ৫ রাউন্ড শেষে ড্র হয়েছে! (সমান পয়েন্ট)"
                    } else {
                        "🏆 ৫ রাউন্ডের বিজয়ী: $winnerNames"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = PoliceBlue
                )
            }

            if (matchState.levelUpAwarded) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SunnyGold,
                    modifier = Modifier
                        .scale(levelScale)
                        .border(2.dp, RichGold, RoundedCornerShape(16.dp))
                ) {
                    Text(
                        text = "🌟 লেভেল আপ! আপনি +১ লেভেল পেয়েছেন (নতুন লেভেল: ${matchState.newLevelAfterMatch})",
                        color = DeepNavy,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            } else if (!matchState.isTie && matchState.winnerUids.isNotEmpty()) {
                Text(
                    text = "শুধুমাত্র ম্যাচ বিজয়ী ($winnerNames) +১ লেভেল পেয়েছেন। বাকি সবার লেভেল অপরিবর্তিত আছে।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            sorted.forEachIndexed { idx, p ->
                val isWinner = matchState.winnerUids.contains(p.playerUid)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isWinner) Color(0xFFFFF3CD) else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#${idx + 1} ${p.displayName}" + if (p.playerUid == currentUid) " (আপনি)" else "",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${p.totalScore} পয়েন্ট",
                            style = MaterialTheme.typography.titleMedium,
                            color = PoliceBlue,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Button(
                onClick = onBackToLobby,
                colors = ButtonDefaults.buttonColors(containerColor = SafeEmerald),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("back_to_lobby_button")
            ) {
                Text("লবিতে ফিরে যান", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
