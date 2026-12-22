package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class GameRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // ---- PROFILE ----
    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid).snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logAndRethrowIfNeeded(error, OperationType.GET, path, uid) }
        )
    }

    suspend fun ensureUserBootstrapped(displayName: String?): Result<UserProfile> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val snap = docRef.get().await()
            val profile = if (snap.exists()) {
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(userId = uid)
            } else {
                val safeName = (displayName?.trim()?.uppercase()?.filter { it.isLetterOrDigit() || it == '_' || it == ' ' }
                    ?.take(16)?.ifBlank { "OPERATOR" } ?: "OPERATOR")
                val fresh = UserProfile(userId = uid, callsign = safeName)
                docRef.set(fresh.toCreateMap(uid)).await()
                fresh
            }

            // Ensure default 5 loadouts exist
            val loadoutsCol = docRef.collection("loadouts")
            val existingLoadouts = loadoutsCol.get().await()
            if (existingLoadouts.isEmpty) {
                for (l in GameCatalog.defaultLoadouts()) {
                    loadoutsCol.document("slot_${l.slotIndex}").set(l.toCreateMap(uid)).await()
                }
            }

            // Ensure preferences doc exists
            val settingsRef = docRef.collection("settings").document("preferences")
            if (!settingsRef.get().await().exists()) {
                settingsRef.set(UserSettings(userId = uid).toCreateMap(uid)).await()
            }

            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSelectedOperator(operatorId: String): Result<Unit> = runProfileUpdate(
        mapOf("selectedOperatorId" to operatorId.take(40), "updatedAt" to FieldValue.serverTimestamp())
    )

    suspend fun updateActiveLoadoutSlot(slot: Int): Result<Unit> = runProfileUpdate(
        mapOf("activeLoadoutSlot" to slot.coerceIn(0, 4).toLong(), "updatedAt" to FieldValue.serverTimestamp())
    )

    suspend fun updateCallsign(callsign: String): Result<Unit> {
        val clean = callsign.trim().take(24)
        if (clean.length < 2) return Result.failure(IllegalArgumentException("Callsign must be at least 2 characters."))
        return runProfileUpdate(mapOf("callsign" to clean, "updatedAt" to FieldValue.serverTimestamp()))
    }

    suspend fun recordMatchResult(killsAdded: Int, deathsAdded: Int, won: Boolean): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val snap = ref.get().await()
            val current = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.success(Unit)
            val xpGain = killsAdded * 120L + if (won) 500L else 180L
            val newXp = current.xp + xpGain
            val newLevel = (1L + newXp / 1000L).coerceIn(1L, 200L)
            ref.update(
                mapOf(
                    "kills" to (current.kills + killsAdded.coerceAtLeast(0)),
                    "deaths" to (current.deaths + deathsAdded.coerceAtLeast(0)),
                    "wins" to (current.wins + if (won) 1L else 0L),
                    "matchesPlayed" to (current.matchesPlayed + 1L),
                    "xp" to newXp,
                    "level" to newLevel,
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

    private suspend fun runProfileUpdate(updates: Map<String, Any>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- LOADOUTS ----
    fun observeLoadouts(): Flow<List<LoadoutConfig>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/loadouts"
        emitAll(
            db.collection("users").document(uid).collection("loadouts").snapshots()
                .map { snap ->
                    snap.toObjects(LoadoutConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.slotIndex }
                }
                .catch { error -> logAndRethrowIfNeeded(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun saveLoadout(loadout: LoadoutConfig): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/loadouts/slot_${loadout.slotIndex}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("loadouts")
                .document("slot_${loadout.slotIndex.coerceIn(0L, 4L)}")
            path = docRef.path
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(loadout.toUpdateMap()).await()
            } else {
                docRef.set(loadout.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ---- SETTINGS ----
    fun observeSettings(): Flow<UserSettings?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/settings/preferences"
        emitAll(
            db.collection("users").document(uid).collection("settings").document("preferences").snapshots()
                .map { snap -> snap.toObject(UserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logAndRethrowIfNeeded(error, OperationType.GET, path, uid) }
        )
    }

    suspend fun saveSettings(settings: UserSettings): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/preferences"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("settings").document("preferences")
            path = ref.path
            val exists = ref.get().await().exists()
            if (exists) {
                ref.update(settings.toMutableMap()).await()
            } else {
                ref.set(settings.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ---- MULTIPLAYER MATCH ROOMS ----
    fun observeWaitingMatches(): Flow<List<MatchRoom>> = flow {
        val uid = requireUserId()
        val path = "matches"
        emitAll(
            db.collection("matches")
                .whereEqualTo("status", "waiting")
                .snapshots()
                .map { snap ->
                    snap.toObjects(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrowIfNeeded(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeMatch(matchId: String): Flow<MatchRoom?> = flow {
        val uid = requireUserId()
        val path = "matches/$matchId"
        emitAll(
            db.collection("matches").document(matchId).snapshots()
                .map { snap -> snap.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logAndRethrowIfNeeded(error, OperationType.GET, path, uid) }
        )
    }

    fun observeMatchPlayers(matchId: String): Flow<List<MatchPlayerState>> = flow {
        val uid = requireUserId()
        val path = "matches/$matchId/players"
        emitAll(
            db.collection("matches").document(matchId).collection("players")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MatchPlayerState::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logAndRethrowIfNeeded(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeMatchEvents(matchId: String): Flow<List<MatchEvent>> = flow {
        val uid = requireUserId()
        val path = "matches/$matchId/events"
        emitAll(
            db.collection("matches").document(matchId).collection("events")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MatchEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                        .take(25)
                }
                .catch { error -> logAndRethrowIfNeeded(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun createMatchRoom(
        mode: String,
        mapId: String,
        scoreLimit: Int,
        displayName: String,
        operatorId: String,
        weaponId: String,
        camoId: String
    ): Result<MatchRoom> {
        var path = "matches"
        return try {
            val uid = requireUserId()
            val ref = db.collection("matches").document()
            path = ref.path
            val roomCode = buildString {
                val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
                repeat(6) { append(chars[Random.nextInt(chars.length)]) }
            }
            val safeMode = if (mode == "FFA") "FFA" else "TDM"
            val safeMap = if (mapId == "crossfire") "crossfire" else "killhouse"
            val safeLimit = scoreLimit.coerceIn(5, 100).toLong()
            val members = listOf(uid)
            val payload = mapOf(
                "hostUid" to uid,
                "roomCode" to roomCode,
                "mode" to safeMode,
                "mapId" to safeMap,
                "status" to "waiting",
                "maxPlayers" to 8L,
                "memberUids" to members,
                "redScore" to 0L,
                "blueScore" to 0L,
                "scoreLimit" to safeLimit,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()

            // Register host player doc immediately
            val playerPayload = mapOf(
                "playerUid" to uid,
                "displayName" to displayName.take(24).ifBlank { "OPERATOR" },
                "team" to "blue",
                "operatorId" to operatorId,
                "weaponId" to weaponId,
                "camoId" to camoId,
                "x" to 0.0,
                "y" to 0.0,
                "z" to 16.0,
                "yaw" to 0.0,
                "pitch" to 0.0,
                "hp" to 100L,
                "alive" to true,
                "crouching" to false,
                "firing" to false,
                "kills" to 0L,
                "deaths" to 0L,
                "memberUids" to members,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.collection("players").document(uid).set(playerPayload).await()

            Result.success(
                MatchRoom(
                    id = ref.id,
                    hostUid = uid,
                    roomCode = roomCode,
                    mode = safeMode,
                    mapId = safeMap,
                    status = "waiting",
                    maxPlayers = 8L,
                    memberUids = members,
                    scoreLimit = safeLimit
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinMatchRoom(
        matchId: String,
        displayName: String,
        operatorId: String,
        weaponId: String,
        camoId: String
    ): Result<MatchRoom> {
        var path = "matches/$matchId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("matches").document(matchId)
            path = ref.path
            val snap = ref.get().await()
            val room = snap.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Room not found."))
            val updatedMembers = if (uid in room.memberUids) room.memberUids else room.memberUids + uid
            if (uid !in room.memberUids) {
                if (room.status != "waiting") return Result.failure(IllegalStateException("Match already in progress."))
                if (room.memberUids.size >= room.maxPlayers) return Result.failure(IllegalStateException("Room is full."))
                ref.update(mapOf("memberUids" to updatedMembers, "updatedAt" to FieldValue.serverTimestamp())).await()
            }
            val team = if (updatedMembers.indexOf(uid) % 2 == 0) "blue" else "red"
            val playerRef = ref.collection("players").document(uid)
            val playerPayload = mapOf(
                "playerUid" to uid,
                "displayName" to displayName.take(24).ifBlank { "OPERATOR" },
                "team" to team,
                "operatorId" to operatorId,
                "weaponId" to weaponId,
                "camoId" to camoId,
                "x" to 0.0,
                "y" to 0.0,
                "z" to if (team == "blue") 16.0 else -16.0,
                "yaw" to if (team == "blue") 0.0 else 180.0,
                "pitch" to 0.0,
                "hp" to 100L,
                "alive" to true,
                "crouching" to false,
                "firing" to false,
                "kills" to 0L,
                "deaths" to 0L,
                "memberUids" to updatedMembers,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            playerRef.set(playerPayload).await()
            Result.success(room.copy(memberUids = updatedMembers))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinByRoomCode(
        code: String,
        displayName: String,
        operatorId: String,
        weaponId: String,
        camoId: String
    ): Result<MatchRoom> {
        var path = "matches"
        return try {
            requireUserId()
            val normalized = code.trim().uppercase()
            val query = db.collection("matches")
                .whereEqualTo("status", "waiting")
                .whereEqualTo("roomCode", normalized)
                .limit(1)
                .get()
                .await()
            val doc = query.documents.firstOrNull()
                ?: return Result.failure(IllegalArgumentException("No open room with code $normalized"))
            joinMatchRoom(doc.id, displayName, operatorId, weaponId, camoId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun startMatch(matchId: String): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            requireUserId()
            db.collection("matches").document(matchId)
                .update(mapOf("status" to "active", "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncPlayerState(matchId: String, state: MatchPlayerState): Result<Unit> {
        var path = "matches/$matchId/players"
        return try {
            val uid = requireUserId()
            val ref = db.collection("matches").document(matchId).collection("players").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "displayName" to state.displayName.take(24).ifBlank { "OPERATOR" },
                    "team" to if (state.team == "red") "red" else "blue",
                    "operatorId" to state.operatorId,
                    "weaponId" to state.weaponId,
                    "camoId" to state.camoId,
                    "x" to state.x.coerceIn(-190.0, 190.0),
                    "y" to state.y.coerceIn(-15.0, 45.0),
                    "z" to state.z.coerceIn(-190.0, 190.0),
                    "yaw" to state.yaw,
                    "pitch" to state.pitch,
                    "hp" to state.hp.coerceIn(0L, 150L),
                    "alive" to state.alive,
                    "crouching" to state.crouching,
                    "firing" to state.firing,
                    "kills" to state.kills.coerceIn(0L, 200L),
                    "deaths" to state.deaths.coerceIn(0L, 200L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Silent ignore on rapid sync failures so gameplay never stutters
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMatchScore(matchId: String, blueScore: Int, redScore: Int, finish: Boolean): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            requireUserId()
            db.collection("matches").document(matchId).update(
                mapOf(
                    "blueScore" to blueScore.coerceIn(0, 200).toLong(),
                    "redScore" to redScore.coerceIn(0, 200).toLong(),
                    "status" to if (finish) "finished" else "active",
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

    suspend fun emitCombatEvent(matchId: String, memberUids: List<String>, event: MatchEvent): Result<Unit> {
        val path = "matches/$matchId/events"
        return try {
            val uid = requireUserId()
            val ref = db.collection("matches").document(matchId).collection("events").document()
            val safeMembers = if (uid in memberUids) memberUids.take(8) else listOf(uid)
            ref.set(
                mapOf(
                    "senderUid" to uid,
                    "targetUid" to event.targetUid.take(128).ifBlank { "env" },
                    "eventType" to if (event.eventType in listOf("hit", "kill", "grenade")) event.eventType else "hit",
                    "damage" to event.damage.coerceIn(0L, 300L),
                    "headshot" to event.headshot,
                    "weaponName" to event.weaponName.take(40).ifBlank { "M4" },
                    "x" to event.x,
                    "y" to event.y,
                    "z" to event.z,
                    "memberUids" to safeMembers,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun logAndRethrowIfNeeded(error: Throwable, op: OperationType, path: String, uid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }
}
