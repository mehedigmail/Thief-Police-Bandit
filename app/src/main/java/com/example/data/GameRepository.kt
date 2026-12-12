package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class GameRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("ব্যবহারকারী Google দিয়ে সাইন ইন করা নেই")
    }

    private fun generateFriendCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return "CP" + (1..4).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val userPath = "users/$uid"
        return try {
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            if (!snap.exists()) {
                val safeName = (user.displayName?.takeIf { it.isNotBlank() } ?: "নতুন খেলোয়াড়")
                    .take(36)
                val friendCode = generateFriendCode()
                val profileMap = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "avatarId" to "avatar_1",
                    "equippedFrameId" to "frame_default",
                    "level" to 1L,
                    "coins" to 500L,
                    "diamonds" to 20L,
                    "totalMatches" to 0L,
                    "totalWins" to 0L,
                    "totalPoints" to 0L,
                    "friendCode" to friendCode,
                    "ownedShopItems" to listOf("frame_default"),
                    "lastDailyRewardMs" to 0L,
                    "soundEnabled" to true,
                    "musicEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(profileMap).await()

                val lbMap = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "avatarId" to "avatar_1",
                    "equippedFrameId" to "frame_default",
                    "level" to 1L,
                    "totalWins" to 0L,
                    "totalPoints" to 0L,
                    "friendCode" to friendCode,
                    "isPublic" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("leaderboard").document(uid).set(lbMap).await()
            } else {
                val lbRef = db.collection("leaderboard").document(uid)
                if (!lbRef.get().await().exists()) {
                    val p = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: UserProfile(userId = uid)
                    db.collection("leaderboard").document(uid).set(
                        mapOf(
                            "userId" to uid,
                            "displayName" to p.displayName.ifBlank { "খেলোয়াড়" }.take(36),
                            "avatarId" to p.avatarId.ifBlank { "avatar_1" },
                            "equippedFrameId" to p.equippedFrameId.ifBlank { "frame_default" },
                            "level" to p.level.coerceAtLeast(1L),
                            "totalWins" to p.totalWins.coerceAtLeast(0L),
                            "totalPoints" to p.totalPoints.coerceAtLeast(0L),
                            "friendCode" to p.friendCode.ifBlank { generateFriendCode() },
                            "isPublic" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeFriends(userId: String): Flow<List<FriendEntry>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/friends"
        emitAll(
            db.collection("users").document(userId).collection("friends")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FriendEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .whereEqualTo("isPublic", true)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<LeaderboardEntry> { it.level }.thenByDescending { it.totalPoints })
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateProfileIdentity(
        userId: String,
        displayName: String,
        avatarId: String,
        equippedFrameId: String
    ): Result<Unit> {
        val cleanName = displayName.trim().take(36)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("নাম খালি রাখা যাবে না"))
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "অন্য ব্যবহারকারীর প্রোফাইল পরিবর্তন করা যাবে না" }
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "avatarId" to avatarId,
                    "equippedFrameId" to equippedFrameId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("leaderboard").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "avatarId" to avatarId,
                    "equippedFrameId" to equippedFrameId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAudioSettings(userId: String, soundEnabled: Boolean, musicEnabled: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "soundEnabled" to soundEnabled,
                    "musicEnabled" to musicEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun claimDailyReward(userId: String, currentProfile: UserProfile): Result<Unit> {
        val now = System.currentTimeMillis()
        if (now - currentProfile.lastDailyRewardMs < GameCatalog.DAILY_REWARD_COOLDOWN_MS) {
            return Result.failure(IllegalStateException("আজকের দৈনিক পুরস্কার ইতিমধ্যে নেওয়া হয়েছে!"))
        }
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "coins" to currentProfile.coins + GameCatalog.DAILY_REWARD_COINS,
                    "diamonds" to currentProfile.diamonds + GameCatalog.DAILY_REWARD_DIAMONDS,
                    "lastDailyRewardMs" to now,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun buyAndEquipShopItem(userId: String, profile: UserProfile, item: ShopItem): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val alreadyOwned = profile.ownedShopItems.contains(item.id)
            if (!alreadyOwned) {
                if (profile.coins < item.costCoins) {
                    return Result.failure(IllegalStateException("পর্যাপ্ত কয়েন নেই!"))
                }
                if (profile.diamonds < item.costDiamonds) {
                    return Result.failure(IllegalStateException("পর্যাপ্ত ডায়মন্ড নেই!"))
                }
            }
            val newOwned = if (alreadyOwned) profile.ownedShopItems else (profile.ownedShopItems + item.id).take(30)
            val newCoins = if (alreadyOwned) profile.coins else profile.coins - item.costCoins
            val newDiamonds = if (alreadyOwned) profile.diamonds else profile.diamonds - item.costDiamonds

            db.collection("users").document(uid).update(
                mapOf(
                    "coins" to newCoins,
                    "diamonds" to newDiamonds,
                    "ownedShopItems" to newOwned,
                    "equippedFrameId" to item.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("leaderboard").document(uid).update(
                mapOf(
                    "equippedFrameId" to item.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addFriendByCode(userId: String, rawCode: String): Result<FriendEntry> {
        val code = rawCode.trim().uppercase()
        if (code.length < 4) return Result.failure(IllegalArgumentException("সঠিক বন্ধু কোড লিখুন"))
        val path = "leaderboard"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val query = db.collection("leaderboard")
                .whereEqualTo("isPublic", true)
                .whereEqualTo("friendCode", code)
                .limit(1)
                .get()
                .await()
            val match = query.documents.firstOrNull()
                ?: return Result.failure(IllegalStateException("এই কোডের কোনো খেলোয়াড় পাওয়া যায়নি"))
            val entry = match.toObject(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("তথ্য পড়া যায়নি"))
            if (entry.userId == uid) {
                return Result.failure(IllegalStateException("নিজের কোড যোগ করা যাবে না"))
            }
            val friendRef = db.collection("users").document(uid).collection("friends").document(entry.userId)
            val payload = mapOf(
                "friendUid" to entry.userId,
                "displayName" to entry.displayName.take(36),
                "avatarId" to entry.avatarId,
                "level" to entry.level,
                "friendCode" to entry.friendCode,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            friendRef.set(payload).await()
            Result.success(
                FriendEntry(
                    id = entry.userId,
                    friendUid = entry.userId,
                    displayName = entry.displayName,
                    avatarId = entry.avatarId,
                    level = entry.level,
                    friendCode = entry.friendCode
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- MULTIPLAYER MATCH ROOMS ---

    suspend fun findOrCreateRandomRoom(profile: UserProfile): Result<String> {
        return try {
            val uid = requireUserId()
            val waitingSnap = db.collection("matchRooms")
                .whereEqualTo("mode", MatchMode.RANDOM.name)
                .whereEqualTo("status", MatchStatus.WAITING.name)
                .limit(10)
                .get()
                .await()

            val openRoom = waitingSnap.documents
                .mapNotNull { it.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .firstOrNull { it.memberCount < 4L && !it.memberUids.contains(uid) }

            if (openRoom != null) {
                val roomRef = db.collection("matchRooms").document(openRoom.id)
                val newMembers = (openRoom.memberUids + uid).distinct().take(4)
                roomRef.update(
                    mapOf(
                        "memberUids" to newMembers,
                        "memberCount" to newMembers.size.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                createOrUpdateMyPlayerState(openRoom.id, profile, newMembers, (newMembers.size - 1).toLong())
                Result.success(openRoom.id)
            } else {
                createRoomInternal(profile, MatchMode.RANDOM)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "matchRooms")
            Result.failure(e)
        }
    }

    suspend fun createFriendRoom(profile: UserProfile): Result<String> {
        return try {
            createRoomInternal(profile, MatchMode.FRIEND)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "matchRooms")
            Result.failure(e)
        }
    }

    private suspend fun createRoomInternal(profile: UserProfile, mode: MatchMode): Result<String> {
        val uid = requireUserId()
        val roomCode = generateRoomCode()
        val roomId = "room_${roomCode.lowercase()}"
        val roomRef = db.collection("matchRooms").document(roomId)
        val members = listOf(uid)
        val payload = mapOf(
            "hostUid" to uid,
            "mode" to mode.name,
            "roomCode" to roomCode,
            "status" to MatchStatus.WAITING.name,
            "memberUids" to members,
            "memberCount" to 1L,
            "roundNumber" to 1L,
            "phase" to MatchPhase.LOBBY.name,
            "phaseEndsAtMs" to 0L,
            "policeUid" to "",
            "safeUid" to "",
            "revealedThiefUid" to "",
            "revealedBanditUid" to "",
            "guessedThiefUid" to "",
            "guessedBanditUid" to "",
            "policeWonRound" to false,
            "winnerUids" to emptyList<String>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        roomRef.set(payload).await()
        createOrUpdateMyPlayerState(roomId, profile, members, 0L)
        return Result.success(roomId)
    }

    suspend fun joinRoomByCode(profile: UserProfile, rawCode: String): Result<String> {
        val code = rawCode.trim().uppercase()
        if (code.length < 4) return Result.failure(IllegalArgumentException("সঠিক রুম কোড দিন"))
        val roomId = "room_${code.lowercase()}"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("matchRooms").document(roomId)
            val snap = roomRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("এই কোডের কোনো রুম পাওয়া যায়নি"))
            }
            val room = snap.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("রুম লোড করা যায়নি"))
            if (room.status != MatchStatus.WAITING.name) {
                return Result.failure(IllegalStateException("এই ম্যাচটি ইতিমধ্যে শুরু হয়ে গেছে"))
            }
            if (room.memberUids.contains(uid)) {
                return Result.success(room.id)
            }
            if (room.memberCount >= 4L) {
                return Result.failure(IllegalStateException("রুমটি ইতিমধ্যে ৪ জনে পূর্ণ!"))
            }
            val newMembers = (room.memberUids + uid).distinct().take(4)
            roomRef.update(
                mapOf(
                    "memberUids" to newMembers,
                    "memberCount" to newMembers.size.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            createOrUpdateMyPlayerState(room.id, profile, newMembers, (newMembers.size - 1).toLong())
            Result.success(room.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "matchRooms/$roomId")
            Result.failure(e)
        }
    }

    private suspend fun createOrUpdateMyPlayerState(
        roomId: String,
        profile: UserProfile,
        memberUids: List<String>,
        seatIndex: Long
    ) {
        val uid = requireUserId()
        val chair = MansionLayout.chairPosition(seatIndex.toInt())
        val stateRef = db.collection("matchRooms").document(roomId)
            .collection("playerStates").document(uid)
        val payload = mapOf(
            "roomId" to roomId,
            "playerUid" to uid,
            "displayName" to profile.displayName.take(36),
            "avatarId" to profile.avatarId,
            "seatIndex" to seatIndex,
            "memberUids" to memberUids,
            "posX" to chair.x.toDouble(),
            "posY" to 0.0,
            "posZ" to chair.z.toDouble(),
            "yaw" to chair.yaw.toDouble(),
            "seated" to true,
            "collectedItemIds" to emptyList<String>(),
            "roundScore" to 0L,
            "totalScore" to 0L,
            "connected" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        stateRef.set(payload).await()
    }

    fun observeRoom(roomId: String): Flow<MatchRoom?> = flow {
        val uid = requireUserId()
        val path = "matchRooms/$roomId"
        emitAll(
            db.collection("matchRooms").document(roomId)
                .snapshots()
                .map { it.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePlayerStates(roomId: String): Flow<List<PlayerMatchState>> = flow {
        val uid = requireUserId()
        val path = "matchRooms/$roomId/playerStates"
        emitAll(
            db.collection("matchRooms").document(roomId)
                .collection("playerStates")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlayerMatchState::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.seatIndex }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyPrivateRole(roomId: String, playerUid: String): Flow<PrivateRole?> = flow {
        val uid = requireUserId()
        check(uid == playerUid)
        val path = "matchRooms/$roomId/privateRoles/$playerUid"
        emitAll(
            db.collection("matchRooms").document(roomId)
                .collection("privateRoles").document(playerUid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(PrivateRole::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun dealRoundOnline(
        roomId: String,
        roundNumber: Int,
        memberUids: List<String>
    ): Result<Map<String, GameRole>> {
        val path = "matchRooms/$roomId"
        return try {
            val uid = requireUserId()
            val roles = com.example.game.GameRulesEngine.assignRolesRandomly(memberUids)
            val policeUid = roles.entries.first { it.value == GameRole.POLICE }.key
            val safeUid = roles.entries.first { it.value == GameRole.SAFE }.key

            val roomRef = db.collection("matchRooms").document(roomId)
            roles.forEach { (pUid, role) ->
                val roleRef = roomRef.collection("privateRoles").document(pUid)
                val existing = roleRef.get().await()
                if (existing.exists()) {
                    roleRef.update(
                        mapOf(
                            "roundNumber" to roundNumber.toLong(),
                            "role" to role.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    roleRef.set(
                        mapOf(
                            "roomId" to roomId,
                            "playerUid" to pUid,
                            "hostUid" to uid,
                            "roundNumber" to roundNumber.toLong(),
                            "role" to role.name,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            memberUids.forEachIndexed { idx, pUid ->
                val chair = MansionLayout.chairPosition(idx)
                roomRef.collection("playerStates").document(pUid).update(
                    mapOf(
                        "memberUids" to memberUids,
                        "posX" to chair.x.toDouble(),
                        "posY" to 0.0,
                        "posZ" to chair.z.toDouble(),
                        "yaw" to chair.yaw.toDouble(),
                        "seated" to true,
                        "collectedItemIds" to emptyList<String>(),
                        "roundScore" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            roomRef.update(
                mapOf(
                    "status" to MatchStatus.PLAYING.name,
                    "roundNumber" to roundNumber.toLong(),
                    "phase" to MatchPhase.ROLE_REVEAL.name,
                    "phaseEndsAtMs" to (System.currentTimeMillis() + 5000L),
                    "policeUid" to policeUid,
                    "safeUid" to safeUid,
                    "revealedThiefUid" to "",
                    "revealedBanditUid" to "",
                    "guessedThiefUid" to "",
                    "guessedBanditUid" to "",
                    "policeWonRound" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(roles)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startActivePlayOnline(roomId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("matchRooms").document(roomId).update(
                mapOf(
                    "phase" to MatchPhase.ACTIVE_PLAY.name,
                    "phaseEndsAtMs" to (System.currentTimeMillis() + GameCatalog.ROUND_DURATION_SECONDS * 1000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "matchRooms/$roomId")
            Result.failure(e)
        }
    }

    suspend fun updateMyMovementOnline(
        roomId: String,
        posX: Float,
        posY: Float,
        posZ: Float,
        yaw: Float,
        seated: Boolean,
        collectedItemIds: List<String>
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("matchRooms").document(roomId)
                .collection("playerStates").document(uid)
                .update(
                    mapOf(
                        "posX" to posX.toDouble(),
                        "posY" to posY.toDouble(),
                        "posZ" to posZ.toDouble(),
                        "yaw" to yaw.toDouble(),
                        "seated" to seated,
                        "collectedItemIds" to collectedItemIds.take(20),
                        "connected" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("GameRepo", "Movement sync skipped: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun moveToPoliceGuessOnline(roomId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("matchRooms").document(roomId).update(
                mapOf(
                    "phase" to MatchPhase.POLICE_GUESS.name,
                    "phaseEndsAtMs" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "matchRooms/$roomId")
            Result.failure(e)
        }
    }

    suspend fun submitPoliceGuessOnline(
        roomId: String,
        guessedThiefUid: String,
        guessedBanditUid: String
    ): Result<Unit> {
        return try {
            requireUserId()
            db.collection("matchRooms").document(roomId).update(
                mapOf(
                    "guessedThiefUid" to guessedThiefUid,
                    "guessedBanditUid" to guessedBanditUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "matchRooms/$roomId")
            Result.failure(e)
        }
    }

    suspend fun finalizeRoundOnline(
        roomId: String,
        roundNumber: Int,
        policeUid: String,
        thiefUid: String,
        banditUid: String,
        safeUid: String,
        guessedThiefUid: String,
        guessedBanditUid: String,
        currentStates: List<PlayerMatchState>
    ): Result<Unit> {
        return try {
            requireUserId()
            val outcome = com.example.game.GameRulesEngine.evaluateRound(
                policeUid = policeUid,
                thiefUid = thiefUid,
                banditUid = banditUid,
                safeUid = safeUid,
                guessedThiefUid = guessedThiefUid,
                guessedBanditUid = guessedBanditUid
            )
            val roomRef = db.collection("matchRooms").document(roomId)
            val updatedTotals = mutableMapOf<String, Int>()
            currentStates.forEach { st ->
                val add = outcome.scoresByUid[st.playerUid] ?: 0
                val newTotal = st.totalScore.toInt() + add
                updatedTotals[st.playerUid] = newTotal
                roomRef.collection("playerStates").document(st.playerUid).update(
                    mapOf(
                        "roundScore" to add.toLong(),
                        "totalScore" to newTotal.toLong(),
                        "seated" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            if (roundNumber >= GameCatalog.TOTAL_ROUNDS) {
                val endOutcome = com.example.game.GameRulesEngine.evaluateMatchWinner(updatedTotals)
                roomRef.update(
                    mapOf(
                        "revealedThiefUid" to thiefUid,
                        "revealedBanditUid" to banditUid,
                        "policeWonRound" to outcome.policeWon,
                        "phase" to MatchPhase.MATCH_RESULT.name,
                        "status" to MatchStatus.FINISHED.name,
                        "winnerUids" to endOutcome.winnerUids,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                roomRef.update(
                    mapOf(
                        "revealedThiefUid" to thiefUid,
                        "revealedBanditUid" to banditUid,
                        "policeWonRound" to outcome.policeWon,
                        "phase" to MatchPhase.ROUND_RESULT.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "matchRooms/$roomId")
            Result.failure(e)
        }
    }

    suspend fun recordMatchProgression(
        userId: String,
        profile: UserProfile,
        earnedPoints: Int,
        isSoloMatchWinner: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val newLevel = if (isSoloMatchWinner) profile.level + 1L else profile.level
            val coinBonus = if (isSoloMatchWinner) 120L else 40L
            val diamondBonus = if (isSoloMatchWinner) 5L else 0L
            val newWins = if (isSoloMatchWinner) profile.totalWins + 1L else profile.totalWins
            val newPoints = profile.totalPoints + earnedPoints.toLong()

            db.collection("users").document(uid).update(
                mapOf(
                    "level" to newLevel,
                    "coins" to profile.coins + coinBonus,
                    "diamonds" to profile.diamonds + diamondBonus,
                    "totalMatches" to profile.totalMatches + 1L,
                    "totalWins" to newWins,
                    "totalPoints" to newPoints,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("leaderboard").document(uid).update(
                mapOf(
                    "level" to newLevel,
                    "totalWins" to newWins,
                    "totalPoints" to newPoints,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(roomId: String, room: MatchRoom): Result<Unit> {
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("matchRooms").document(roomId)
            if (room.hostUid == uid && room.status == MatchStatus.WAITING.name) {
                roomRef.delete().await()
            } else if (room.status == MatchStatus.WAITING.name) {
                val remaining = room.memberUids.filter { it != uid }
                roomRef.update(
                    mapOf(
                        "memberUids" to remaining,
                        "memberCount" to remaining.size.coerceAtLeast(1).toLong(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "matchRooms/$roomId")
            Result.failure(e)
        }
    }
}
