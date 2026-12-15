package com.example.online

import android.content.Context
import com.example.R
import com.example.game.AvatarCatalog
import com.example.game.ConnectivityMode
import com.example.game.GamePhase
import com.example.game.GameState
import com.example.game.MatchConfig
import com.example.game.PlayerSeat
import com.example.game.PlayingCard
import com.example.game.RuleSet
import com.example.game.Suit
import com.example.game.TrickCard
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.google.firebase.firestore.toObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.random.Random

class OnlineRepository(
    val db: FirebaseFirestore,
    val auth: FirebaseAuth
) {
    companion object {
        fun create(context: Context): OnlineRepository {
            val databaseId = context.getString(R.string.firestore_database_id)
            return OnlineRepository(
                db = FirebaseFirestore.getInstance(databaseId),
                auth = FirebaseAuth.getInstance()
            )
        }

        private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        fun generateRoomCode(random: Random = Random.Default): String {
            return buildString(6) {
                repeat(6) {
                    append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)])
                }
            }
        }
    }

    private fun cleanDisplayName(user: FirebaseUser, fallbackName: String): String {
        val raw = user.displayName?.trim().takeIf { !it.isNullOrBlank() }
            ?: fallbackName.trim().takeIf { it.isNotBlank() && it != "You" }
            ?: "Player"
        return raw.take(40)
    }

    fun observeGlobalLeaderboard(): Flow<List<LeaderboardEntryDoc>> {
        val path = "leaderboard"
        return db.collection(path)
            .orderBy("rating", Query.Direction.DESCENDING)
            .limit(50)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject<LeaderboardEntryDoc>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.LIST, path, auth)
            }
    }

    fun observePublicWaitingRooms(): Flow<List<OnlineRoomDoc>> {
        val path = "online_rooms"
        return db.collection(path)
            .whereEqualTo("publicRoom", true)
            .whereEqualTo("status", "WAITING")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject<OnlineRoomDoc>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.LIST, path, auth)
            }
    }

    fun observeRoom(roomCode: String): Flow<OnlineRoomDoc?> {
        val path = "online_rooms/$roomCode"
        return db.collection("online_rooms").document(roomCode)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { doc ->
                if (doc.exists()) {
                    doc.toObject<OnlineRoomDoc>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.GET, path, auth)
            }
    }

    fun observeSeatHand(roomCode: String, uid: String): Flow<SeatHandDoc?> {
        val path = "online_rooms/$roomCode/seat_hands/$uid"
        return db.collection("online_rooms").document(roomCode)
            .collection("seat_hands").document(uid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { doc ->
                if (doc.exists()) {
                    doc.toObject<SeatHandDoc>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.GET, path, auth)
            }
    }

    fun observeRoomActions(roomCode: String, hostUid: String): Flow<List<RoomActionDoc>> {
        val path = "online_rooms/$roomCode/actions"
        return db.collection("online_rooms").document(roomCode)
            .collection("actions")
            .whereEqualTo("hostId", hostUid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject<RoomActionDoc>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.sortedBy { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.LIST, path, auth)
            }
    }

    suspend fun ensureLeaderboardProfile(
        user: FirebaseUser,
        fallbackName: String,
        avatarId: String = AvatarCatalog.DEFAULT_AVATAR_ID
    ): Result<Unit> {
        val path = "leaderboard/${user.uid}"
        val safeAvatar = AvatarCatalog.sanitizeId(avatarId)
        val safeName = cleanDisplayName(user, fallbackName)
        return try {
            val ref = db.collection("leaderboard").document(user.uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to user.uid,
                    "displayName" to safeName,
                    "avatarId" to safeAvatar,
                    "matchesPlayed" to 0L,
                    "matchesWon" to 0L,
                    "totalMatchPoints" to 0L,
                    "highestBidWon" to 0L,
                    "rating" to 1000L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else {
                val existingAvatar = snap.getString("avatarId")
                val existingName = snap.getString("displayName")
                if (existingAvatar != safeAvatar || existingName != safeName) {
                    ref.update(
                        mapOf(
                            "displayName" to safeName,
                            "avatarId" to safeAvatar,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.WRITE, path, auth) }
                .fold({ Result.success(Unit) }, { Result.failure(it) })
        }
    }

    suspend fun recordOnlineMatchResult(
        user: FirebaseUser,
        fallbackName: String,
        avatarId: String = AvatarCatalog.DEFAULT_AVATAR_ID,
        won: Boolean,
        matchPointsEarned: Int,
        highestBidWon: Int
    ): Result<Unit> {
        val path = "leaderboard/${user.uid}"
        val safeAvatar = AvatarCatalog.sanitizeId(avatarId)
        return try {
            val ref = db.collection("leaderboard").document(user.uid)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val safeName = cleanDisplayName(user, fallbackName)
                val boundedPoints = matchPointsEarned.coerceAtLeast(0).toLong()
                val boundedBid = highestBidWon.coerceIn(0, 32).toLong()
                if (!snap.exists()) {
                    val startRating = if (won) 1025L else 985L
                    tx.set(
                        ref,
                        mapOf(
                            "userId" to user.uid,
                            "displayName" to safeName,
                            "avatarId" to safeAvatar,
                            "matchesPlayed" to 1L,
                            "matchesWon" to if (won) 1L else 0L,
                            "totalMatchPoints" to boundedPoints,
                            "highestBidWon" to boundedBid,
                            "rating" to startRating,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val played = ((snap.get("matchesPlayed") as? Number)?.toLong() ?: 0L) + 1L
                    val wins = ((snap.get("matchesWon") as? Number)?.toLong() ?: 0L) + if (won) 1L else 0L
                    val totalPts = ((snap.get("totalMatchPoints") as? Number)?.toLong() ?: 0L) + boundedPoints
                    val bestBid = maxOf(((snap.get("highestBidWon") as? Number)?.toLong() ?: 0L), boundedBid)
                    val curRating = (snap.get("rating") as? Number)?.toLong() ?: 1000L
                    val nextRating = (curRating + if (won) 24L else -16L).coerceIn(100L, 9999L)
                    tx.update(
                        ref,
                        mapOf(
                            "displayName" to safeName,
                            "avatarId" to safeAvatar,
                            "matchesPlayed" to played,
                            "matchesWon" to wins,
                            "totalMatchPoints" to totalPts,
                            "highestBidWon" to bestBid,
                            "rating" to nextRating,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.WRITE, path, auth) }
                .fold({ Result.success(Unit) }, { Result.failure(it) })
        }
    }

    suspend fun createRoom(
        user: FirebaseUser,
        fallbackName: String,
        avatarId: String = AvatarCatalog.DEFAULT_AVATAR_ID,
        ruleSet: RuleSet,
        targetMatchPoints: Int,
        pairBonusEnabled: Boolean,
        publicRoom: Boolean
    ): Result<OnlineRoomDoc> {
        val hostName = cleanDisplayName(user, fallbackName)
        val hostAvatar = AvatarCatalog.sanitizeId(avatarId)
        var roomCode = generateRoomCode()
        var path = "online_rooms/$roomCode"
        return try {
            // Avoid accidental roomCode collision
            for (attempt in 0 until 4) {
                val existing = db.collection("online_rooms").document(roomCode).get().await()
                if (!existing.exists()) break
                roomCode = generateRoomCode()
                path = "online_rooms/$roomCode"
            }

            val payload = mapOf(
                "roomCode" to roomCode,
                "hostId" to user.uid,
                "hostName" to hostName,
                "ruleSetName" to ruleSet.name,
                "targetMatchPoints" to targetMatchPoints.coerceIn(2, 20).toLong(),
                "pairBonusEnabled" to pairBonusEnabled,
                "maxPlayers" to ruleSet.playerCount.toLong(),
                "status" to "WAITING",
                "publicRoom" to publicRoom,
                "memberUids" to listOf(user.uid),
                "seatUids" to listOf(user.uid),
                "seatNames" to listOf(hostName),
                "seatAvatars" to listOf(hostAvatar),
                "roundNumber" to 0L,
                "dealerSeat" to 0L,
                "phaseName" to GamePhase.BIDDING_PHASE_1.name,
                "currentTurnSeat" to 1L,
                "highestBid" to 0L,
                "highestBidderSeat" to -1L,
                "bidMultiplier" to 1L,
                "trumpRevealed" to false,
                "revealedTrumpCode" to "",
                "tricksCompleted" to 0L,
                "teamAPoints" to 0L,
                "teamBPoints" to 0L,
                "teamAMatchScore" to 0L,
                "teamBMatchScore" to 0L,
                "lastTrickWinnerSeat" to -1L,
                "trickPendingResolution" to false,
                "winningTeam" to -1L,
                "statusMessage" to "Waiting for players to join room $roomCode...",
                "seatLabels" to listOf("Host"),
                "seatCardCounts" to listOf(0L),
                "currentTrickEntries" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val docRef = db.collection("online_rooms").document(roomCode)
            docRef.set(payload).await()
            val created = docRef.get().await()
                .toObject<OnlineRoomDoc>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: OnlineRoomDoc(
                    id = roomCode,
                    roomCode = roomCode,
                    hostId = user.uid,
                    hostName = hostName,
                    ruleSetName = ruleSet.name,
                    targetMatchPoints = targetMatchPoints.toLong(),
                    pairBonusEnabled = pairBonusEnabled,
                    maxPlayers = ruleSet.playerCount.toLong(),
                    status = "WAITING",
                    publicRoom = publicRoom,
                    memberUids = listOf(user.uid),
                    seatUids = listOf(user.uid),
                    seatNames = listOf(hostName),
                    seatAvatars = listOf(hostAvatar),
                    seatLabels = listOf("Host")
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.CREATE, path, auth) }
                .fold({ Result.failure(IllegalStateException("Unexpected")) }, { Result.failure(it) })
        }
    }

    suspend fun quickMatchOrCreate(
        user: FirebaseUser,
        fallbackName: String,
        avatarId: String = AvatarCatalog.DEFAULT_AVATAR_ID,
        ruleSet: RuleSet,
        targetMatchPoints: Int,
        pairBonusEnabled: Boolean
    ): Result<OnlineRoomDoc> {
        val listPath = "online_rooms"
        return try {
            val candidates = db.collection(listPath)
                .whereEqualTo("publicRoom", true)
                .whereEqualTo("status", "WAITING")
                .limit(20)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject<OnlineRoomDoc>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .filter {
                    it.ruleSetName == ruleSet.name &&
                        it.memberUids.size < it.maxPlayers.toInt() &&
                        user.uid !in it.memberUids
                }

            for (candidate in candidates) {
                val joined = joinRoomByCode(user, fallbackName, avatarId, candidate.roomCode)
                if (joined.isSuccess) return joined
            }

            createRoom(
                user = user,
                fallbackName = fallbackName,
                avatarId = avatarId,
                ruleSet = ruleSet,
                targetMatchPoints = targetMatchPoints,
                pairBonusEnabled = pairBonusEnabled,
                publicRoom = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.LIST, listPath, auth) }
                .fold({ Result.failure(IllegalStateException("Unexpected")) }, { Result.failure(it) })
        }
    }

    suspend fun joinRoomByCode(
        user: FirebaseUser,
        fallbackName: String,
        avatarId: String = AvatarCatalog.DEFAULT_AVATAR_ID,
        rawCode: String
    ): Result<OnlineRoomDoc> {
        val code = rawCode.trim().uppercase()
        if (code.length < 4) {
            return Result.failure(IllegalArgumentException("Enter a valid room code."))
        }
        val path = "online_rooms/$code"
        val playerName = cleanDisplayName(user, fallbackName)
        val safeAvatar = AvatarCatalog.sanitizeId(avatarId)
        return try {
            val ref = db.collection("online_rooms").document(code)
            val updatedRoom = db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) {
                    throw IllegalStateException("Room $code was not found.")
                }
                val room = snap.toObject<OnlineRoomDoc>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Unable to read room $code.")
                if (user.uid in room.memberUids) {
                    return@runTransaction room
                }
                if (room.status != "WAITING") {
                    throw IllegalStateException("Match in room $code has already started.")
                }
                if (room.memberUids.size >= room.maxPlayers.toInt()) {
                    throw IllegalStateException("Room $code is already full.")
                }
                val nextMembers = room.memberUids + user.uid
                val nextSeatUids = room.seatUids + user.uid
                val nextSeatNames = room.seatNames + playerName
                val baseAvatars = if (room.seatAvatars.size == room.seatUids.size) {
                    room.seatAvatars
                } else {
                    room.seatUids.map { AvatarCatalog.DEFAULT_AVATAR_ID }
                }
                val nextSeatAvatars = baseAvatars + safeAvatar
                val nextSeatLabels = room.seatLabels + "Joined"
                tx.update(
                    ref,
                    mapOf(
                        "memberUids" to nextMembers,
                        "seatUids" to nextSeatUids,
                        "seatNames" to nextSeatNames,
                        "seatAvatars" to nextSeatAvatars,
                        "seatLabels" to nextSeatLabels,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                room.copy(
                    memberUids = nextMembers,
                    seatUids = nextSeatUids,
                    seatNames = nextSeatNames,
                    seatAvatars = nextSeatAvatars,
                    seatLabels = nextSeatLabels
                )
            }.await()
            Result.success(updatedRoom)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.UPDATE, path, auth) }
                .fold({ Result.failure(IllegalStateException("Unexpected")) }, { Result.failure(it) })
        }
    }

    suspend fun updateWaitingRoomMemberProfile(
        user: FirebaseUser,
        roomCode: String,
        fallbackName: String,
        avatarId: String
    ): Result<Unit> {
        val path = "online_rooms/$roomCode"
        val safeName = cleanDisplayName(user, fallbackName)
        val safeAvatar = AvatarCatalog.sanitizeId(avatarId)
        return try {
            val ref = db.collection("online_rooms").document(roomCode)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) return@runTransaction null
                val current = snap.toObject<OnlineRoomDoc>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: return@runTransaction null
                if (current.status != "WAITING") return@runTransaction null
                val seatIdx = current.seatUids.indexOf(user.uid)
                if (seatIdx < 0) return@runTransaction null
                val nextSeatNames = current.seatNames.toMutableList()
                while (nextSeatNames.size < current.seatUids.size) nextSeatNames.add("Player")
                nextSeatNames[seatIdx] = safeName
                val nextSeatAvatars = current.seatAvatars.toMutableList()
                while (nextSeatAvatars.size < current.seatUids.size) nextSeatAvatars.add(AvatarCatalog.DEFAULT_AVATAR_ID)
                nextSeatAvatars[seatIdx] = safeAvatar
                tx.update(
                    ref,
                    mapOf(
                        "seatNames" to nextSeatNames,
                        "seatAvatars" to nextSeatAvatars,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.UPDATE, path, auth) }
                .fold({ Result.success(Unit) }, { Result.failure(it) })
        }
    }

    suspend fun leaveWaitingRoom(user: FirebaseUser, room: OnlineRoomDoc): Result<Unit> {
        val path = "online_rooms/${room.roomCode}"
        return try {
            val ref = db.collection("online_rooms").document(room.roomCode)
            if (room.hostId == user.uid && room.status == "WAITING") {
                ref.delete().await()
            } else if (room.status == "WAITING" && user.uid in room.memberUids) {
                db.runTransaction { tx ->
                    val snap = tx.get(ref)
                    if (!snap.exists()) return@runTransaction null
                    val current = snap.toObject<OnlineRoomDoc>(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: return@runTransaction null
                    if (current.status != "WAITING") return@runTransaction null
                    val removeIdx = current.seatUids.indexOf(user.uid)
                    val nextMembers = current.memberUids.filter { it != user.uid }
                    val nextSeatUids = current.seatUids.filterIndexed { i, _ -> i != removeIdx }
                    val nextSeatNames = current.seatNames.filterIndexed { i, _ -> i != removeIdx }
                    val nextSeatAvatars = current.seatAvatars.filterIndexed { i, _ -> i != removeIdx }
                    val nextSeatLabels = current.seatLabels.filterIndexed { i, _ -> i != removeIdx }
                    tx.update(
                        ref,
                        mapOf(
                            "memberUids" to nextMembers,
                            "seatUids" to nextSeatUids,
                            "seatNames" to nextSeatNames,
                            "seatAvatars" to nextSeatAvatars,
                            "seatLabels" to nextSeatLabels,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    null
                }.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.UPDATE, path, auth) }
                .fold({ Result.success(Unit) }, { Result.failure(it) })
        }
    }

    suspend fun publishHostGameState(room: OnlineRoomDoc, state: GameState): Result<Unit> {
        val path = "online_rooms/${room.roomCode}"
        return try {
            val batch = db.batch()
            val roomRef = db.collection("online_rooms").document(room.roomCode)
            val isFinished = state.phase == GamePhase.MATCH_COMPLETE
            val revealedTrumpCode = if (state.isTrumpRevealed || isFinished || state.phase == GamePhase.ROUND_COMPLETE) {
                state.trumpSuit?.code ?: ""
            } else {
                ""
            }
            val roomUpdates = mapOf(
                "status" to if (isFinished) "FINISHED" else "PLAYING",
                "roundNumber" to state.roundNumber.toLong(),
                "dealerSeat" to state.dealerSeat.toLong(),
                "phaseName" to state.phase.name,
                "currentTurnSeat" to state.currentTurnSeat.toLong(),
                "highestBid" to state.highestBid.toLong(),
                "highestBidderSeat" to (state.highestBidderSeat ?: -1).toLong(),
                "bidMultiplier" to state.bidMultiplier.toLong(),
                "trumpRevealed" to state.isTrumpRevealed,
                "revealedTrumpCode" to revealedTrumpCode,
                "tricksCompleted" to state.tricksCompleted.toLong(),
                "teamAPoints" to state.teamAPoints.toLong(),
                "teamBPoints" to state.teamBPoints.toLong(),
                "teamAMatchScore" to state.teamAMatchScore.toLong(),
                "teamBMatchScore" to state.teamBMatchScore.toLong(),
                "lastTrickWinnerSeat" to (state.lastTrickWinnerSeat ?: -1).toLong(),
                "trickPendingResolution" to state.trickPendingResolution,
                "winningTeam" to (state.winningTeam ?: -1).toLong(),
                "statusMessage" to state.statusMessage.take(240),
                "seatNames" to state.seats.map { it.name.take(40) },
                "seatAvatars" to state.seats.map { AvatarCatalog.sanitizeId(it.avatarId) },
                "seatLabels" to state.seats.map { it.lastActionLabel.take(40) },
                "seatCardCounts" to state.seats.map { it.hand.size.toLong() },
                "currentTrickEntries" to state.currentTrick.map { tc ->
                    val flag = if (tc.playedWithTrumpRevealed) 1 else 0
                    "${tc.seatIndex}:${tc.card.id}:$flag"
                },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.update(roomRef, roomUpdates)

            // Write private hand & declarer-only hidden trump per human UID
            room.seatUids.forEachIndexed { seatIndex, seatUid ->
                if (seatUid.isNotBlank() && seatIndex < state.seats.size) {
                    val seat = state.seats[seatIndex]
                    val canSeeSecretTrump = state.isTrumpRevealed || state.highestBidderSeat == seatIndex
                    val hiddenTrump = if (canSeeSecretTrump) (state.trumpSuit?.code ?: "") else ""
                    val handRef = roomRef.collection("seat_hands").document(seatUid)
                    batch.set(
                        handRef,
                        mapOf(
                            "hostId" to room.hostId,
                            "seatUid" to seatUid,
                            "cardIds" to seat.hand.map { it.id },
                            "hiddenTrumpCode" to hiddenTrump,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.WRITE, path, auth) }
                .fold({ Result.success(Unit) }, { Result.failure(it) })
        }
    }

    suspend fun submitGuestAction(
        user: FirebaseUser,
        room: OnlineRoomDoc,
        seatIndex: Int,
        actionType: String,
        intValue: Int = -1,
        stringValue: String = ""
    ): Result<Unit> {
        val actionId = UUID.randomUUID().toString()
        val path = "online_rooms/${room.roomCode}/actions/$actionId"
        return try {
            db.collection("online_rooms")
                .document(room.roomCode)
                .collection("actions")
                .document(actionId)
                .set(
                    mapOf(
                        "senderUid" to user.uid,
                        "hostId" to room.hostId,
                        "memberUids" to room.memberUids,
                        "seatIndex" to seatIndex.toLong(),
                        "actionType" to actionType,
                        "intValue" to intValue.toLong(),
                        "stringValue" to stringValue.take(32),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.CREATE, path, auth) }
                .fold({ Result.success(Unit) }, { Result.failure(it) })
        }
    }

    suspend fun deleteProcessedAction(roomCode: String, actionId: String) {
        val path = "online_rooms/$roomCode/actions/$actionId"
        try {
            db.collection("online_rooms")
                .document(roomCode)
                .collection("actions")
                .document(actionId)
                .delete()
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.DELETE, path, auth) }
        }
    }

    fun toRemoteGameState(room: OnlineRoomDoc, seatHand: SeatHandDoc?, myUid: String): GameState {
        val ruleSet = RuleSet.entries.firstOrNull { it.name == room.ruleSetName } ?: RuleSet.STANDARD_29
        val phase = GamePhase.entries.firstOrNull { it.name == room.phaseName } ?: GamePhase.BIDDING_PHASE_1
        val mySeatIndex = room.seatUids.indexOf(myUid).coerceAtLeast(0)

        val seats = (0 until ruleSet.playerCount).map { idx ->
            val isLocal = idx == mySeatIndex
            val uid = room.seatUids.getOrNull(idx)
            val isHuman = !uid.isNullOrBlank()
            val name = room.seatNames.getOrNull(idx) ?: "Bot ${idx + 1} (AI)"
            val avatarId = room.seatAvatars.getOrNull(idx)?.let { AvatarCatalog.sanitizeId(it) }
                ?: if (isHuman) AvatarCatalog.DEFAULT_AVATAR_ID else AvatarCatalog.botAvatarFor(idx)
            val cardCount = room.seatCardCounts.getOrNull(idx)?.toInt() ?: 0
            val label = room.seatLabels.getOrNull(idx) ?: ""
            val hand = if (isLocal) {
                seatHand?.cardIds?.mapNotNull { PlayingCard.fromId(it) }.orEmpty()
            } else {
                emptyList()
            }
            PlayerSeat(
                index = idx,
                name = name,
                teamIndex = idx % 2,
                isHuman = isHuman,
                isLocalUser = isLocal,
                peerId = uid,
                hand = hand,
                lastActionLabel = label,
                remoteCardCount = if (isLocal) null else cardCount,
                avatarId = avatarId
            )
        }

        val visibleTrumpCode = room.revealedTrumpCode.takeIf { it.isNotBlank() }
            ?: seatHand?.hiddenTrumpCode?.takeIf { it.isNotBlank() }
        val trickCards = room.currentTrickEntries.mapNotNull { entry ->
            val parts = entry.split(":")
            if (parts.size < 2) return@mapNotNull null
            val seatIdx = parts[0].toIntOrNull() ?: return@mapNotNull null
            val card = PlayingCard.fromId(parts[1]) ?: return@mapNotNull null
            val revealed = parts.getOrNull(2) == "1"
            TrickCard(seatIdx, card, revealed)
        }

        return GameState(
            matchId = room.roomCode,
            config = MatchConfig(
                ruleSet = ruleSet,
                targetMatchPoints = room.targetMatchPoints.toInt(),
                pairBonusEnabled = room.pairBonusEnabled,
                connectivityMode = ConnectivityMode.ONLINE_CLOUD
            ),
            roundNumber = room.roundNumber.toInt().coerceAtLeast(1),
            dealerSeat = room.dealerSeat.toInt(),
            phase = phase,
            seats = seats,
            currentTurnSeat = room.currentTurnSeat.toInt(),
            highestBid = room.highestBid.toInt(),
            highestBidderSeat = room.highestBidderSeat.toInt().takeIf { it >= 0 },
            bidMultiplier = room.bidMultiplier.toInt().coerceAtLeast(1),
            trumpSuit = visibleTrumpCode?.let { Suit.fromCode(it) },
            isTrumpRevealed = room.trumpRevealed,
            hasHiddenTrump = (phase == GamePhase.PLAYING_TRICKS || phase == GamePhase.BIDDING_PHASE_2) && !room.trumpRevealed,
            currentTrick = trickCards,
            lastTrickWinnerSeat = room.lastTrickWinnerSeat.toInt().takeIf { it >= 0 },
            trickPendingResolution = room.trickPendingResolution,
            tricksCompleted = room.tricksCompleted.toInt(),
            teamAPoints = room.teamAPoints.toInt(),
            teamBPoints = room.teamBPoints.toInt(),
            teamAMatchScore = room.teamAMatchScore.toInt(),
            teamBMatchScore = room.teamBMatchScore.toInt(),
            statusMessage = room.statusMessage,
            winningTeam = room.winningTeam.toInt().takeIf { it in 0..1 }
        )
    }
}
