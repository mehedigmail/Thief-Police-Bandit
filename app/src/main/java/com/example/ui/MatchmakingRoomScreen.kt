package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameCatalog
import com.example.data.MatchMode
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.PoliceBlue
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SunnyGold

@Composable
fun MatchmakingRoomScreen(
    matchState: ActiveMatchUiState,
    currentUid: String,
    onStartOnlineMatch: () -> Unit,
    onSwitchToBotPractice: () -> Unit,
    onBackToLobby: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToLobby)

    val isHost = matchState.hostUid == currentUid
    val playerCount = matchState.players.size

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(DeepNavy, Color(0xFF1A3460))))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBackToLobby) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "লবিতে ফিরুন", tint = Color.White)
                    }
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (matchState.mode == MatchMode.FRIEND) "বন্ধু রুম (অনলাইন)" else "র‍্যান্ডম ম্যাচমেকিং (অনলাইন)",
                            color = Color.White,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "রুম কোড: ${matchState.roomCode} • খেলোয়াড়: $playerCount/৪",
                            color = SunnyGold,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF213C6B)) {
                    Text(
                        text = if (playerCount < 4) "অন্য খেলোয়াড়দের জন্য অপেক্ষা করা হচ্ছে..." else "৪ জন প্রস্তুত!",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            // 4 Seat Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (seat in 0 until 4) {
                    val p = matchState.players.getOrNull(seat)
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (p != null) Color.White else Color(0x33FFFFFF)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(145.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (p != null) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE3F2FD))
                                        .border(2.dp, PoliceBlue, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(GameCatalog.avatarById(p.avatarId).emoji, fontSize = 26.sp)
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(p.displayName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (p.playerUid == matchState.hostUid) "হোস্ট" else "প্রস্তুত",
                                    color = SafeEmerald,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            } else {
                                Text("⏳", fontSize = 28.sp)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "খালি চেয়ার #${seat + 1}",
                                    color = Color.White.copy(alpha = 0.8f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isHost) {
                    Button(
                        onClick = onStartOnlineMatch,
                        enabled = playerCount == 4,
                        colors = ButtonDefaults.buttonColors(containerColor = SafeEmerald),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (playerCount == 4) "৪ জন নিয়ে খেলা শুরু করুন" else "৪ জন পূর্ণ হলে শুরু হবে ($playerCount/৪)",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF1D355E),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "রুমের হোস্ট খেলা শুরু করার জন্য অপেক্ষা করুন...",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                OutlinedButton(
                    onClick = onSwitchToBotPractice,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SunnyGold),
                    modifier = Modifier.height(50.dp)
                ) {
                    Icon(Icons.Default.SmartToy, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("একাই ৩ বট দিয়ে খেলুন (টেস্ট মোড)")
                }
            }
        }
    }
}
