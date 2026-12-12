package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FriendEntry
import com.example.data.GameCatalog
import com.example.data.LeaderboardEntry
import com.example.data.MatchMode
import com.example.data.ShopItem
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.theme.BanditCrimson
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.DiamondCyan
import com.example.ui.theme.PoliceBlue
import com.example.ui.theme.RichGold
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SunnyGold
import com.example.ui.theme.ThiefAmber

private enum class LobbyDialogType {
    NONE, PROFILE, FRIENDS, LEADERBOARD, SHOP, SETTINGS, RULES
}

@Composable
fun LobbyScreen(
    profileState: UiState<UserProfile?>,
    friendsState: UiState<List<FriendEntry>>,
    leaderboardState: UiState<List<LeaderboardEntry>>,
    currentUid: String,
    bannerMessage: String?,
    onClearBanner: () -> Unit,
    onSaveProfile: (String, String, String) -> Unit,
    onToggleAudio: (Boolean, Boolean) -> Unit,
    onClaimDailyReward: () -> Unit,
    onBuyOrEquipShopItem: (ShopItem) -> Unit,
    onAddFriendByCode: (String) -> Unit,
    onStartRandomMatch: () -> Unit,
    onCreateFriendRoom: () -> Unit,
    onJoinFriendRoom: (String) -> Unit,
    onStartBotPracticeMatch: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeDialog by remember { mutableStateOf(LobbyDialogType.NONE) }
    var selectedMode by remember { mutableStateOf(MatchMode.RANDOM) }
    var joinCodeInput by remember { mutableStateOf("") }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(bannerMessage) {
        if (!bannerMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(bannerMessage)
            onClearBanner()
        }
    }

    val profile = (profileState as? UiState.Success)?.data ?: UserProfile(
        userId = currentUid,
        displayName = "লোড হচ্ছে..."
    )
    val avatar = GameCatalog.avatarById(profile.avatarId)
    val frame = GameCatalog.shopItemById(profile.equippedFrameId)

    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_mansion_lobby_1797048842716),
            contentDescription = "লবি ম্যানশন",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xBB0D1D36), Color(0x88122442), Color(0xCC0D1B32))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // TOP BAR: Profile, Level, Coins, Diamonds, Daily Reward, Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xDD142847),
                    modifier = Modifier
                        .clickable { activeDialog = LobbyDialogType.PROFILE }
                        .testTag("profile_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .border(3.dp, Color(frame.frameColorHex), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(avatar.emoji, fontSize = 20.sp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = profile.displayName,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "লেভেল ${profile.level} • কোড: ${profile.friendCode}",
                                color = SunnyGold,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CurrencyPill(icon = "🪙", value = "${profile.coins}", bg = Color(0xDD2C2310), textCol = SunnyGold)
                    CurrencyPill(icon = "💎", value = "${profile.diamonds}", bg = Color(0xDD0B2E38), textCol = Color(0xFF80DEEA))

                    Button(
                        onClick = onClaimDailyReward,
                        colors = ButtonDefaults.buttonColors(containerColor = RichGold, contentColor = DeepNavy),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("daily_reward_button")
                    ) {
                        Icon(Icons.Default.CardGiftcard, contentDescription = "দৈনিক পুরস্কার", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("দৈনিক পুরস্কার", style = MaterialTheme.typography.labelLarge)
                    }

                    Surface(shape = CircleShape, color = Color(0xDD142847)) {
                        IconButton(
                            onClick = { activeDialog = LobbyDialogType.SETTINGS },
                            modifier = Modifier.testTag("settings_button")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "সেটিংস", tint = Color.White)
                        }
                    }
                }
            }

            // CENTER CONTENT: Game Title + Mode Cards + Start Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: Title & Mode Selector
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "চোর পুলিশ ডাকাত বাবু",
                        color = SunnyGold,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "মansion ও বাগানে ৪ জনের রোমাঞ্চকর লুকোচুরি ও অনুমান খেলা",
                        color = Color(0xFFE3ECFA),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ModeSelectCard(
                            title = "র‍্যান্ডম মোড",
                            subtitle = "অনলাইন ম্যাচমেকিং (৪ জন)",
                            selected = selectedMode == MatchMode.RANDOM,
                            accent = PoliceBlue,
                            onClick = { selectedMode = MatchMode.RANDOM },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("random_mode_card")
                        )
                        ModeSelectCard(
                            title = "বন্ধু মোড",
                            subtitle = "রুম কোড দিয়ে ৩ বন্ধু আমন্ত্রণ",
                            selected = selectedMode == MatchMode.FRIEND,
                            accent = ThiefAmber,
                            onClick = { selectedMode = MatchMode.FRIEND },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("friend_mode_card")
                        )
                    }
                }

                // Right: Start Match Card
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)),
                    modifier = Modifier.weight(0.95f)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (selectedMode == MatchMode.RANDOM) {
                            Text(
                                text = "অনলাইন র‍্যান্ডম ম্যাচ",
                                style = MaterialTheme.typography.titleLarge,
                                color = PoliceBlue
                            )
                            Text(
                                text = "Firebase Firestore রিয়েল-টাইম রুমে আরও ৩ জন অনলাইন খেলোয়াড়ের সাথে ম্যাচমেকিং করুন।",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Button(
                                onClick = onStartRandomMatch,
                                colors = ButtonDefaults.buttonColors(containerColor = SafeEmerald),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("start_game_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("খেলা শুরু করুন (অনলাইন)", style = MaterialTheme.typography.titleMedium)
                            }
                        } else {
                            Text(
                                text = "বন্ধু মোড (অনলাইন রুম)",
                                style = MaterialTheme.typography.titleLarge,
                                color = ThiefAmber
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = joinCodeInput,
                                    onValueChange = { joinCodeInput = it.uppercase().take(8) },
                                    label = { Text("রুম কোড") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { onJoinFriendRoom(joinCodeInput) },
                                    enabled = joinCodeInput.length >= 4
                                ) {
                                    Text("যোগ দিন")
                                }
                            }
                            Button(
                                onClick = onCreateFriendRoom,
                                colors = ButtonDefaults.buttonColors(containerColor = PoliceBlue),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("create_friend_room_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("নতুন বন্ধু রুম তৈরি করুন", style = MaterialTheme.typography.titleMedium)
                            }
                        }

                        // Transparent solo practice option so user can immediately test all 5 rounds on 1 phone
                        OutlinedButton(
                            onClick = onStartBotPracticeMatch,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("bot_practice_button")
                        ) {
                            Icon(Icons.Default.SmartToy, contentDescription = null, tint = PoliceBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("একাই টেস্ট করুন (৩টি বট প্র্যাকটিস)", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // BOTTOM BAR: Friends, Leaderboard, Shop, Rules
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LobbyDockButton("বন্ধু", Icons.Default.Group, PoliceBlue, Modifier.weight(1f).testTag("friends_button")) {
                    activeDialog = LobbyDialogType.FRIENDS
                }
                LobbyDockButton("লিডারবোর্ড", Icons.Default.EmojiEvents, RichGold, Modifier.weight(1f).testTag("leaderboard_button")) {
                    activeDialog = LobbyDialogType.LEADERBOARD
                }
                LobbyDockButton("দোকান", Icons.Default.ShoppingBag, ThiefAmber, Modifier.weight(1f).testTag("shop_button")) {
                    activeDialog = LobbyDialogType.SHOP
                }
                LobbyDockButton("নিয়মাবলি", Icons.AutoMirrored.Filled.HelpOutline, SafeEmerald, Modifier.weight(1f).testTag("rules_button")) {
                    activeDialog = LobbyDialogType.RULES
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }

    when (activeDialog) {
        LobbyDialogType.PROFILE -> ProfileDialog(
            profile = profile,
            onSave = onSaveProfile,
            onDismiss = { activeDialog = LobbyDialogType.NONE }
        )
        LobbyDialogType.FRIENDS -> FriendsDialog(
            myFriendCode = profile.friendCode,
            friendsState = friendsState,
            onAddFriend = onAddFriendByCode,
            onInviteFriendToRoom = {
                selectedMode = MatchMode.FRIEND
                onCreateFriendRoom()
            },
            onDismiss = { activeDialog = LobbyDialogType.NONE }
        )
        LobbyDialogType.LEADERBOARD -> LeaderboardDialog(
            leaderboardState = leaderboardState,
            currentUid = currentUid,
            onDismiss = { activeDialog = LobbyDialogType.NONE }
        )
        LobbyDialogType.SHOP -> ShopDialog(
            profile = profile,
            onBuyOrEquip = onBuyOrEquipShopItem,
            onDismiss = { activeDialog = LobbyDialogType.NONE }
        )
        LobbyDialogType.SETTINGS -> SettingsDialog(
            profile = profile,
            onToggleAudio = onToggleAudio,
            onSignOut = onSignOut,
            onDismiss = { activeDialog = LobbyDialogType.NONE }
        )
        LobbyDialogType.RULES -> RulesDialog(
            onDismiss = { activeDialog = LobbyDialogType.NONE }
        )
        LobbyDialogType.NONE -> Unit
    }
}

@Composable
private fun CurrencyPill(icon: String, value: String, bg: Color, textCol: Color) {
    Surface(shape = RoundedCornerShape(50), color = bg) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(icon, fontSize = 16.sp)
            Spacer(Modifier.width(5.dp))
            Text(value, color = textCol, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ModeSelectCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) accent else Color(0xCC152744),
        modifier = modifier
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) SunnyGold else Color.White.copy(alpha = 0.25f),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun LobbyDockButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xDD142847),
        modifier = modifier
            .height(48.dp)
            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
    }
}
