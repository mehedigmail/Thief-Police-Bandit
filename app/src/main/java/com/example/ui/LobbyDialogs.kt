package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.FriendEntry
import com.example.data.GameCatalog
import com.example.data.LeaderboardEntry
import com.example.data.ShopItem
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.theme.BanditCrimson
import com.example.ui.theme.DiamondCyan
import com.example.ui.theme.PoliceBlue
import com.example.ui.theme.RichGold
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SunnyGold

@Composable
fun LobbyModalFrame(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .heightIn(max = 360.dp)
                .padding(12.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন")
                    }
                }
                Spacer(Modifier.height(8.dp))
                content()
            }
        }
    }
}

@Composable
fun ProfileDialog(
    profile: UserProfile,
    onSave: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var selectedAvatar by remember(profile.avatarId) { mutableStateOf(profile.avatarId) }

    LobbyModalFrame(title = "খেলোয়াড় প্রোফাইল ও অ্যাভাটার", onDismiss = onDismiss) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 30) name = it },
                    label = { Text("খেলোয়াড়ের নাম") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "বন্ধু কোড: ${profile.friendCode}  •  লেভেল: ${profile.level}",
                    style = MaterialTheme.typography.titleMedium,
                    color = PoliceBlue
                )
                Text(
                    text = "মোট ম্যাচ: ${profile.totalMatches}  •  জয়: ${profile.totalWins}  •  মোট পয়েন্ট: ${profile.totalPoints}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(
                    onClick = {
                        onSave(name, selectedAvatar, profile.equippedFrameId)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("প্রোফাইল সংরক্ষণ করুন")
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("অ্যাভাটার নির্বাচন করুন:", style = MaterialTheme.typography.titleMedium)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GameCatalog.avatars) { av ->
                        val isSel = selectedAvatar == av.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedAvatar = av.id }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(av.emoji, fontSize = 22.sp)
                                Spacer(Modifier.width(10.dp))
                                Text(av.bengaliName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FriendsDialog(
    myFriendCode: String,
    friendsState: UiState<List<FriendEntry>>,
    onAddFriend: (String) -> Unit,
    onInviteFriendToRoom: () -> Unit,
    onDismiss: () -> Unit
) {
    var codeInput by remember { mutableStateOf("") }

    LobbyModalFrame(title = "বন্ধু তালিকা ও আমন্ত্রণ", onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        text = "আপনার কোড: $myFriendCode",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase().take(10) },
                    label = { Text("বন্ধুর কোড লিখুন (যেমন CP...)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = {
                    if (codeInput.isNotBlank()) {
                        onAddFriend(codeInput)
                        codeInput = ""
                    }
                }) {
                    Text("যোগ করুন")
                }
            }

            when (friendsState) {
                is UiState.Loading -> Text("বন্ধু তালিকা লোড হচ্ছে...")
                is UiState.Error -> Text(friendsState.message, color = BanditCrimson)
                is UiState.Success -> {
                    if (friendsState.data.isEmpty()) {
                        Text(
                            text = "এখনো কোনো বন্ধু যুক্ত করা হয়নি। উপরের বক্সে বন্ধুর কোড দিয়ে যোগ করুন।",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            items(friendsState.data, key = { it.friendUid }) { f ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(GameCatalog.avatarById(f.avatarId).emoji, fontSize = 22.sp)
                                            Spacer(Modifier.width(10.dp))
                                            Column {
                                                Text(f.displayName, style = MaterialTheme.typography.titleMedium)
                                                Text("লেভেল ${f.level} • কোড: ${f.friendCode}", style = MaterialTheme.typography.bodyMedium)
                                            }
                                        }
                                        Button(onClick = {
                                            onInviteFriendToRoom()
                                            onDismiss()
                                        }) {
                                            Text("রুম খুলুন")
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
}

@Composable
fun LeaderboardDialog(
    leaderboardState: UiState<List<LeaderboardEntry>>,
    currentUid: String,
    onDismiss: () -> Unit
) {
    LobbyModalFrame(title = "সেরা খেলোয়াড়দের লিডারবোর্ড", onDismiss = onDismiss) {
        when (leaderboardState) {
            is UiState.Loading -> Text("লিডারবোর্ড লোড হচ্ছে...")
            is UiState.Error -> Text(leaderboardState.message, color = BanditCrimson)
            is UiState.Success -> {
                if (leaderboardState.data.isEmpty()) {
                    Text("এখনো কোনো খেলোয়াড়ের স্কোর জমা হয়নি।")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(leaderboardState.data, key = { _, item -> item.userId }) { idx, entry ->
                            val isMe = entry.userId == currentUid
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isMe) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "#${idx + 1}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = if (idx == 0) RichGold else PoliceBlue,
                                            modifier = Modifier.width(36.dp)
                                        )
                                        Text(GameCatalog.avatarById(entry.avatarId).emoji, fontSize = 22.sp)
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = entry.displayName + if (isMe) " (আপনি)" else "",
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                text = "জয়: ${entry.totalWins} • মোট পয়েন্ট: ${entry.totalPoints}",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                    }
                                    Surface(shape = RoundedCornerShape(10.dp), color = SunnyGold) {
                                        Text(
                                            text = "লেভেল ${entry.level}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color(0xFF1C273A),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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
fun ShopDialog(
    profile: UserProfile,
    onBuyOrEquip: (ShopItem) -> Unit,
    onDismiss: () -> Unit
) {
    LobbyModalFrame(title = "দোকান (ফ্রেম ও সাজসজ্জা)", onDismiss = onDismiss) {
        Text(
            text = "মনে রাখবেন: ম্যাচের ভেতরে চোর, ডাকাত ও সেফ সবসময় একই নীল হুডি পরবে, এবং শুধু পুলিশ পুলিশের পোশাক পরবে। এখানে আপনার প্রোফাইল ফ্রেম সাজান!",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(GameCatalog.shopItems, key = { it.id }) { item ->
                val owned = profile.ownedShopItems.contains(item.id)
                val equipped = profile.equippedFrameId == item.id
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .border(4.dp, Color(item.frameColorHex), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(GameCatalog.avatarById(profile.avatarId).emoji, fontSize = 18.sp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(item.bengaliName, style = MaterialTheme.typography.titleMedium)
                                Text(item.descriptionBn, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Button(
                            onClick = { onBuyOrEquip(item) },
                            enabled = !equipped,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (owned) SafeEmerald else PoliceBlue
                            )
                        ) {
                            Text(
                                text = when {
                                    equipped -> "ব্যবহৃত"
                                    owned -> "ব্যবহার করুন"
                                    item.costCoins > 0 && item.costDiamonds > 0 -> "${item.costCoins}🪙 + ${item.costDiamonds}💎"
                                    item.costDiamonds > 0 -> "${item.costDiamonds} 💎"
                                    else -> "${item.costCoins} 🪙"
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsDialog(
    profile: UserProfile,
    onToggleAudio: (Boolean, Boolean) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    var sound by remember(profile.soundEnabled) { mutableStateOf(profile.soundEnabled) }
    var music by remember(profile.musicEnabled) { mutableStateOf(profile.musicEnabled) }

    LobbyModalFrame(title = "সেটিংস ও সার্ভার তথ্য", onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("সাউন্ড ইফেক্ট (SFX)", style = MaterialTheme.typography.titleMedium)
                Switch(checked = sound, onCheckedChange = {
                    sound = it
                    onToggleAudio(it, music)
                })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ব্যাকগ্রাউন্ড মিউজিক", style = MaterialTheme.typography.titleMedium)
                Switch(checked = music, onCheckedChange = {
                    music = it
                    onToggleAudio(sound, it)
                })
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "মাল্টিপ্লেয়ার ও ডেটাবেজ অবস্থা: Google Sign-In ও Firebase Firestore রিয়েল-টাইম সিঙ্ক সক্রিয় আছে। শতভাগ চিট-মুক্ত সার্ভার-সাইড রোল ও ৩০ সেকেন্ড টাইমারের জন্য পরবর্তীতে Firebase Cloud Functions যুক্ত করা যাবে।",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(10.dp)
                )
            }
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onSignOut()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sign_out_button")
            ) {
                Text("অ্যাকাউন্ট থেকে সাইন আউট করুন", color = BanditCrimson)
            }
        }
    }
}

@Composable
fun RulesDialog(onDismiss: () -> Unit) {
    LobbyModalFrame(title = "খেলার নিয়মাবলি (চোর পুলিশ ডাকাত বাবু)", onDismiss = onDismiss) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val lines = listOf(
                "১. প্রতি ম্যাচে ঠিক ৪ জন খেলোয়াড় এবং ৫টি রাউন্ড থাকবে।",
                "২. প্রতি রাউন্ডে পুলিশ, চোর, ডাকাত ও সেফ — এই ৪টি রোল এলোমেলোভাবে দেওয়া হয়।",
                "৩. শুরুতেই পুলিশ ও সেফ সবার সামনে প্রকাশ পায়। চোর ও ডাকাত গোপন থাকে।",
                "৪. শুধু পুলিশ পুলিশের পোশাক পরবে; চোর, ডাকাত ও সেফ একই নীল হুডি পরবে।",
                "৫. ৩০ সেকেন্ডের মধ্যে শুধু চোর ও ডাকাত চেয়ার ছেড়ে ৫ রুমের ম্যানশনে ঢুকবে। পুলিশ ও সেফ চেয়ারে বসে থাকবে।",
                "৬. চোর শুধু ইলেকট্রনিক্স (টিভি, ল্যাপটপ, কম্পিউটার, ক্যামেরা, ঘড়ি) চুরি করবে; টাকা বা সোনা-হীরা নয়।",
                "৭. ডাকাত শুধু টাকা, সোনার বার, সোনার গহনা ও হীরা-রত্ন লুট করবে; ইলেকট্রনিক্স নয়।",
                "৮. ৩০ সেকেন্ড পর পুলিশ অনুমান করবে কে চোর ও কে ডাকাত। দুটোই সঠিক হলে পুলিশ ৮০ পয়েন্ট পাবে (ভুল হলে ০)।",
                "৯. পুলিশ ভুল করলে চোর ৪০ ও ডাকাত ৬০ পয়েন্ট পাবে। সেফ সবসময় ৯০ পয়েন্ট পাবে।",
                "১০. ৫ রাউন্ড শেষে সর্বোচ্চ পয়েন্ট পাওয়া একজন বিজয়ীর লেভেল +১ বাড়বে। সমান পয়েন্ট হলে ড্র দেখানো হবে।"
            )
            items(lines) { line ->
                Text(line, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
