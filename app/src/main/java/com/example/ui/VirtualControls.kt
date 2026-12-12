package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.North
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.GameRole
import com.example.ui.theme.BanditCrimson
import com.example.ui.theme.PoliceBlue
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SunnyGold
import com.example.ui.theme.ThiefAmber
import kotlin.math.hypot

@Composable
fun TouchControlsOverlay(
    localRole: GameRole,
    isSeated: Boolean,
    nearOwnChair: Boolean,
    hasCollectedItems: Boolean,
    canCollectNearby: Boolean,
    nearbyItemName: String?,
    onJoystickMove: (Float, Float) -> Unit,
    onCameraDrag: (Float, Float) -> Unit,
    onActionSteal: () -> Unit,
    onJump: () -> Unit,
    onSitOnChair: () -> Unit,
    modifier: Modifier = Modifier
) {
    val canMove = localRole == GameRole.THIEF || localRole == GameRole.BANDIT

    Row(modifier = modifier.fillMaxSize()) {
        // Left Half: Virtual Joystick Zone
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(start = 24.dp, bottom = 20.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            if (canMove && !isSeated) {
                VirtualJoystick(
                    onMove = onJoystickMove,
                    modifier = Modifier.testTag("virtual_joystick")
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xCC152238),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "লক করা",
                            tint = SunnyGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (localRole == GameRole.POLICE || localRole == GameRole.SAFE) {
                                "${localRole.bengaliName} চেয়ারে বসে থাকবেন"
                            } else {
                                "আপনি নিজের চেয়ারে বসে আছেন"
                            },
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        // Right Half: Touch-and-drag camera + Action buttons
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onCameraDrag(dragAmount.x, dragAmount.y)
                    }
                }
                .padding(end = 24.dp, bottom = 20.dp),
            contentAlignment = Alignment.BottomEnd
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0x88000000)
                ) {
                    Text(
                        text = "ক্যামেরা ঘোরাতে ডানদিকে সোয়াইপ করুন",
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                if (canMove && !isSeated) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        if (nearOwnChair && hasCollectedItems) {
                            Button(
                                onClick = onSitOnChair,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = SafeEmerald),
                                modifier = Modifier
                                    .size(72.dp)
                                    .testTag("sit_chair_button")
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.Chair, contentDescription = "চেয়ারে বসুন", modifier = Modifier.size(22.dp))
                                    Text("বসুন", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        // Jump Button
                        Button(
                            onClick = onJump,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = PoliceBlue.copy(alpha = 0.9f)),
                            modifier = Modifier
                                .size(64.dp)
                                .testTag("jump_button")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.North, contentDescription = "লাফ", modifier = Modifier.size(20.dp))
                                Text("লাফ", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        // Primary Steal / Collect Button
                        val btnColor = when {
                            canCollectNearby && localRole == GameRole.THIEF -> ThiefAmber
                            canCollectNearby && localRole == GameRole.BANDIT -> BanditCrimson
                            nearbyItemName != null -> Color(0xFF546E7A)
                            else -> Color(0x8837474F)
                        }
                        Button(
                            onClick = onActionSteal,
                            enabled = nearbyItemName != null,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = btnColor,
                                disabledContainerColor = Color(0x6637474F),
                                disabledContentColor = Color.White.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier
                                .size(86.dp)
                                .border(
                                    width = if (canCollectNearby) 3.dp else 1.5.dp,
                                    color = if (canCollectNearby) SunnyGold else Color.White.copy(alpha = 0.4f),
                                    shape = CircleShape
                                )
                                .testTag("steal_action_button")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.PanTool,
                                    contentDescription = "চুরি বা সংগ্রহ",
                                    modifier = Modifier.size(26.dp)
                                )
                                Text(
                                    text = if (localRole == GameRole.BANDIT) "সংগ্রহ" else "চুরি",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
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
fun VirtualJoystick(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val maxRadiusPx = 110f

    Box(
        modifier = modifier
            .size(130.dp)
            .background(Color(0x55102038), CircleShape)
            .border(2.5.dp, Color.White.copy(alpha = 0.5f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    }
                ) { change, dragAmount ->
                    change.consume()
                    val candidate = knobOffset + dragAmount
                    val dist = hypot(candidate.x, candidate.y)
                    val clamped = if (dist > maxRadiusPx) {
                        Offset(candidate.x / dist * maxRadiusPx, candidate.y / dist * maxRadiusPx)
                    } else candidate
                    knobOffset = clamped
                    onMove(clamped.x / maxRadiusPx, clamped.y / maxRadiusPx)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = Color.White.copy(alpha = 0.2f),
                radius = size.minDimension * 0.35f,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = SunnyGold,
                radius = 24.dp.toPx(),
                center = center + knobOffset
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.65f),
                radius = 12.dp.toPx(),
                center = center + knobOffset
            )
        }
    }
}
