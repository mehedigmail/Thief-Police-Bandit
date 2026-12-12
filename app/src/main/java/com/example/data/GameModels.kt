package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

enum class GameRole(
    val bengaliName: String,
    val badgeEmoji: String,
    val winPoints: Int,
    val losePoints: Int,
    val descriptionBn: String,
    val isPubliclyRevealed: Boolean
) {
    POLICE(
        bengaliName = "পুলিশ",
        badgeEmoji = "👮",
        winPoints = 80,
        losePoints = 0,
        descriptionBn = "চেয়ারে বসে থাকুন এবং ৩০ সেকেন্ড পর কে চোর ও কে ডাকাত তা সঠিকভাবে অনুমান করুন!",
        isPubliclyRevealed = true
    ),
    THIEF(
        bengaliName = "চোর",
        badgeEmoji = "🕵️",
        winPoints = 40,
        losePoints = 0,
        descriptionBn = "৩০ সেকেন্ডের মধ্যে বাড়ির ভেতর থেকে শুধু দামি ইলেকট্রনিক জিনিস চুরি করে চেয়ারে ফিরে আসুন!",
        isPubliclyRevealed = false
    ),
    BANDIT(
        bengaliName = "ডাকাত",
        badgeEmoji = "🦹",
        winPoints = 60,
        losePoints = 0,
        descriptionBn = "৩০ সেকেন্ডের মধ্যে বাড়ির ভেতর থেকে শুধু টাকা, সোনা, হীরা ও মূল্যবান রত্ন লুট করে চেয়ারে ফিরুন!",
        isPubliclyRevealed = false
    ),
    SAFE(
        bengaliName = "সেফ",
        badgeEmoji = "🛡️",
        winPoints = 90,
        losePoints = 90,
        descriptionBn = "আপনি নিরাপদ! চেয়ারে বসে থাকুন। প্রতিটি রাউন্ডে আপনি নিশ্চিত ৯০ পয়েন্ট পাবেন।",
        isPubliclyRevealed = true
    );

    companion object {
        fun fromRaw(raw: String?): GameRole =
            entries.firstOrNull { it.name == raw } ?: SAFE
    }
}

enum class MatchMode {
    RANDOM,
    FRIEND;

    companion object {
        fun fromRaw(raw: String?): MatchMode =
            entries.firstOrNull { it.name == raw } ?: RANDOM
    }
}

enum class MatchStatus {
    WAITING,
    PLAYING,
    FINISHED;

    companion object {
        fun fromRaw(raw: String?): MatchStatus =
            entries.firstOrNull { it.name == raw } ?: WAITING
    }
}

enum class MatchPhase {
    LOBBY,
    ROLE_REVEAL,
    ACTIVE_PLAY,
    POLICE_GUESS,
    ROUND_RESULT,
    MATCH_RESULT;

    companion object {
        fun fromRaw(raw: String?): MatchPhase =
            entries.firstOrNull { it.name == raw } ?: LOBBY
    }
}

enum class MansionRoomId(val bengaliName: String) {
    COURTYARD("বাগান ও উঠান"),
    DRAWING_ROOM("ড্রয়িং রুম"),
    KITCHEN("কিচেন"),
    BEDROOM("বেডরুম"),
    OFFICE_ROOM("অফিস রুম"),
    SAFE_ROOM("সেফ রুম")
}

enum class StealableCategory(val bengaliHint: String) {
    ELECTRONICS_THIEF("চোরের লক্ষ্য (ইলেকট্রনিক্স)"),
    VALUABLES_BANDIT("ডাকাতের লক্ষ্য (টাকা ও স্বর্ণ-রত্ন)")
}

data class MansionItem(
    val id: String,
    val bengaliName: String,
    val roomId: MansionRoomId,
    val category: StealableCategory,
    val x: Float,
    val y: Float,
    val z: Float,
    val iconLabel: String
)

data class AvatarOption(
    val id: String,
    val bengaliName: String,
    val emoji: String,
    val accentHex: Long
)

data class ShopItem(
    val id: String,
    val bengaliName: String,
    val descriptionBn: String,
    val costCoins: Long,
    val costDiamonds: Long,
    val frameColorHex: Long
)

object GameCatalog {
    const val TOTAL_ROUNDS = 5
    const val ROUND_DURATION_SECONDS = 30
    const val DAILY_REWARD_COINS = 150L
    const val DAILY_REWARD_DIAMONDS = 10L
    const val DAILY_REWARD_COOLDOWN_MS = 24L * 60L * 60L * 1000L

    val avatars = listOf(
        AvatarOption("avatar_1", "সাহসী রনি", "😎", 0xFF1E88E5),
        AvatarOption("avatar_2", "চতুর মিতু", "🦊", 0xFFEF6C00),
        AvatarOption("avatar_3", "বুদ্ধিমান তানভীর", "🦁", 0xFF2E7D32),
        AvatarOption("avatar_4", "দ্রুত পায়েল", "🐼", 0xFF8E24AA),
        AvatarOption("avatar_5", "রহস্যময় জয়", "🐯", 0xFFC62828),
        AvatarOption("avatar_6", "মাস্টার নীল", "🦅", 0xFF00838F)
    )

    val shopItems = listOf(
        ShopItem("frame_default", "সাধারণ ফ্রেম", "ক্লাসিক নীল প্রোফাইল বর্ডার", 0, 0, 0xFF1565C0),
        ShopItem("frame_gold", "সোনালী ফ্রেম", "চ্যাম্পিয়নদের উজ্জ্বল সোনালী বর্ডার", 300, 0, 0xFFFFB300),
        ShopItem("frame_diamond", "ডায়মন্ড ফ্রেম", "ঝলমলে নীলাভ হীরার বর্ডার", 0, 25, 0xFF00BCD4),
        ShopItem("frame_royal", "রাজকীয় বাবু ফ্রেম", "মansion মালিকদের রাজকীয় লাল-সোনালী ফ্রেম", 600, 15, 0xFFD84315),
        ShopItem("frame_emerald", "সবুজ পান্না ফ্রেম", "নিরাপদ সেফ স্টাইলের পান্না বর্ডার", 250, 5, 0xFF2E7D32)
    )

    fun avatarById(id: String): AvatarOption = avatars.firstOrNull { it.id == id } ?: avatars.first()
    fun shopItemById(id: String): ShopItem = shopItems.firstOrNull { it.id == id } ?: shopItems.first()
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "খেলোয়াড়",
    val avatarId: String = "avatar_1",
    val equippedFrameId: String = "frame_default",
    val level: Long = 1L,
    val coins: Long = 500L,
    val diamonds: Long = 20L,
    val totalMatches: Long = 0L,
    val totalWins: Long = 0L,
    val totalPoints: Long = 0L,
    val friendCode: String = "CP1000",
    val ownedShopItems: List<String> = listOf("frame_default"),
    val lastDailyRewardMs: Long = 0L,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendEntry(
    @DocumentId val id: String = "",
    val friendUid: String = "",
    val displayName: String = "",
    val avatarId: String = "avatar_1",
    val level: Long = 1L,
    val friendCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val avatarId: String = "avatar_1",
    val equippedFrameId: String = "frame_default",
    val level: Long = 1L,
    val totalWins: Long = 0L,
    val totalPoints: Long = 0L,
    val friendCode: String = "",
    @get:PropertyName("isPublic")
    @PropertyName("isPublic")
    val isPublic: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchRoom(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val mode: String = MatchMode.RANDOM.name,
    val roomCode: String = "",
    val status: String = MatchStatus.WAITING.name,
    val memberUids: List<String> = emptyList(),
    val memberCount: Long = 1L,
    val roundNumber: Long = 1L,
    val phase: String = MatchPhase.LOBBY.name,
    val phaseEndsAtMs: Long = 0L,
    val policeUid: String = "",
    val safeUid: String = "",
    val revealedThiefUid: String = "",
    val revealedBanditUid: String = "",
    val guessedThiefUid: String = "",
    val guessedBanditUid: String = "",
    val policeWonRound: Boolean = false,
    val winnerUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PrivateRole(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val playerUid: String = "",
    val hostUid: String = "",
    val roundNumber: Long = 1L,
    val role: String = GameRole.SAFE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlayerMatchState(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val playerUid: String = "",
    val displayName: String = "",
    val avatarId: String = "avatar_1",
    val seatIndex: Long = 0L,
    val memberUids: List<String> = emptyList(),
    val posX: Double = 0.0,
    val posY: Double = 0.0,
    val posZ: Double = 10.0,
    val yaw: Double = 0.0,
    val seated: Boolean = true,
    val collectedItemIds: List<String> = emptyList(),
    val roundScore: Long = 0L,
    val totalScore: Long = 0L,
    val connected: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
