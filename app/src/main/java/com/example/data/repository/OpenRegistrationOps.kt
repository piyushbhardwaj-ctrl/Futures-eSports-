package com.example.data.repository

import com.example.data.model.MatchAssignment
import com.example.data.model.MatchRoom
import com.example.data.model.PlayerAllocation
import com.example.data.model.PlayerRegistration
import com.example.data.model.ScoringCalculator
import com.example.data.model.Tournament
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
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
import java.util.UUID

internal object OpenRegistrationOps {

    private fun requireUid(auth: FirebaseAuth): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.wrapFlow(auth: FirebaseAuth, op: OperationType, path: String, uid: String): Flow<T> =
        this.catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            val ex = fe ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(ex, op, path)
            }
            throw error
        }

    fun observeTournamentPlayerRegistrations(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        tournamentId: String
    ): Flow<List<PlayerRegistration>> = flow {
        val uid = requireUid(auth)
        emitAll(
            db.collection("playerRegistrations")
                .whereEqualTo("tournamentId", tournamentId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlayerRegistration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.slotNumber }
                }
                .wrapFlow(auth, OperationType.LIST, "playerRegistrations", uid)
        )
    }

    fun observeMyPlayerRegistrations(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        userId: String
    ): Flow<List<PlayerRegistration>> = flow {
        val uid = requireUid(auth)
        emitAll(
            db.collection("playerRegistrations")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlayerRegistration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapFlow(auth, OperationType.LIST, "playerRegistrations", uid)
        )
    }

    fun observeAllPlayerRegistrationsAdmin(
        db: FirebaseFirestore,
        auth: FirebaseAuth
    ): Flow<List<PlayerRegistration>> = flow {
        val uid = requireUid(auth)
        emitAll(
            db.collection("playerRegistrations")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlayerRegistration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.slotNumber }
                }
                .wrapFlow(auth, OperationType.LIST, "playerRegistrations", uid)
        )
    }

    fun observeAllocationsForTournament(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        tournamentId: String
    ): Flow<List<PlayerAllocation>> = flow {
        val uid = requireUid(auth)
        emitAll(
            db.collection("playerAllocations")
                .whereEqualTo("tournamentId", tournamentId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlayerAllocation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.teamNumber }
                }
                .wrapFlow(auth, OperationType.LIST, "playerAllocations", uid)
        )
    }

    fun observeAllAllocationsAdmin(
        db: FirebaseFirestore,
        auth: FirebaseAuth
    ): Flow<List<PlayerAllocation>> = flow {
        val uid = requireUid(auth)
        emitAll(
            db.collection("playerAllocations")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlayerAllocation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<PlayerAllocation> { it.tournamentId }.thenBy { it.teamNumber })
                }
                .wrapFlow(auth, OperationType.LIST, "playerAllocations", uid)
        )
    }

    fun observeMyMatchAssignments(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        userId: String
    ): Flow<List<MatchAssignment>> = flow {
        val uid = requireUid(auth)
        emitAll(
            db.collection("matchAssignments")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MatchAssignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.matchStartTimeMillis }
                }
                .wrapFlow(auth, OperationType.LIST, "matchAssignments", uid)
        )
    }

    suspend fun registerOpenPlayer(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        tournament: Tournament,
        playerUsername: String,
        inGameName: String,
        inGameId: String
    ): Result<PlayerRegistration> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val regId = "${tournament.id}_$uid"
        val openRef = db.collection("playerRegistrations").document(regId)
        val legacyRef = db.collection("registrations").document(regId)
        val tRef = db.collection("tournaments").document(tournament.id)
        val userRef = db.collection("users").document(uid)
        val notifRef = db.collection("notifications").document("notif_${UUID.randomUUID().toString().take(12)}")

        return try {
            val cleanIgn = inGameName.trim()
            val cleanGameId = inGameId.trim()
            require(cleanIgn.length in 2..50) { "In-game username must be 2-50 characters" }
            require(cleanGameId.length in 2..50) { "Character ID / UID must be 2-50 characters" }

            val nowMillis = System.currentTimeMillis()
            if (tournament.registrationDeadlineMillis > 0L && nowMillis > tournament.registrationDeadlineMillis) {
                return Result.failure(IllegalStateException("Registration deadline for ${tournament.title} has passed"))
            }

            val created = db.runTransaction { tx ->
                val tSnap = tx.get(tRef)
                val openSnap = tx.get(openRef)
                val legacySnap = tx.get(legacyRef)

                if (!tSnap.exists()) throw IllegalStateException("Tournament not found")
                if (openSnap.exists() || legacySnap.exists()) {
                    throw IllegalStateException("You are already registered for this tournament")
                }

                val currentStatus = tSnap.getString("status") ?: "CLOSED"
                if (currentStatus !in listOf("OPEN", "ALMOST_FULL")) {
                    throw IllegalStateException("Registration is currently $currentStatus")
                }

                val totalSlots = tSnap.getLong("totalSlots") ?: 0L
                val registeredCount = tSnap.getLong("registeredCount") ?: 0L
                if (registeredCount >= totalSlots) {
                    throw IllegalStateException("All tournament slots are filled")
                }

                val manualApproval = tSnap.getBoolean("manualApproval") ?: false
                val newCount = registeredCount + 1L
                val remainingAfter = totalSlots - newCount
                val nextStatus = when {
                    remainingAfter <= 0L -> "CLOSED"
                    remainingAfter <= (totalSlots / 5L).coerceAtLeast(5L) -> "ALMOST_FULL"
                    else -> "OPEN"
                }
                val regStatus = if (manualApproval) "PENDING" else "APPROVED"

                val payload = mapOf(
                    "tournamentId" to tournament.id,
                    "tournamentTitle" to tournament.title,
                    "gameName" to tournament.gameName,
                    "userId" to uid,
                    "playerUsername" to playerUsername.ifBlank { "Player" }.take(40),
                    "inGameName" to cleanIgn,
                    "inGameId" to cleanGameId,
                    "tournamentType" to tournament.tournamentType,
                    "slotNumber" to newCount,
                    "allocationId" to "",
                    "assignedTeamNumber" to 0L,
                    "assignedTeamName" to "",
                    "status" to regStatus,
                    "startTimeMillis" to tournament.startTimeMillis.coerceAtLeast(1L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )

                tx.set(openRef, payload)
                tx.update(
                    tRef,
                    mapOf(
                        "registeredCount" to newCount,
                        "status" to nextStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    userRef,
                    mapOf(
                        "tournamentsJoined" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    notifRef,
                    mapOf(
                        "userId" to uid,
                        "title" to if (manualApproval) "Entry Submitted" else "Slot #$newCount Confirmed!",
                        "message" to "Registered individually for ${tournament.title} (${tournament.tournamentType}). Team pairing will be assigned by admins.",
                        "type" to "REGISTRATION",
                        "relatedId" to tournament.id,
                        "readFlag" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                PlayerRegistration(
                    id = regId,
                    tournamentId = tournament.id,
                    tournamentTitle = tournament.title,
                    gameName = tournament.gameName,
                    userId = uid,
                    playerUsername = playerUsername.ifBlank { "Player" },
                    inGameName = cleanIgn,
                    inGameId = cleanGameId,
                    tournamentType = tournament.tournamentType,
                    slotNumber = newCount,
                    status = regStatus,
                    startTimeMillis = tournament.startTimeMillis
                )
            }.await()
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "playerRegistrations/$regId")
            Result.failure(e)
        }
    }

    suspend fun cancelOpenRegistration(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        registrationId: String
    ): Result<Unit> {
        requireUid(auth)
        return try {
            db.collection("playerRegistrations").document(registrationId)
                .update(
                    mapOf(
                        "status" to "CANCELLED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "playerRegistrations/$registrationId")
            Result.failure(e)
        }
    }

    suspend fun adminUpdatePlayerRegistrationStatus(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        reg: PlayerRegistration,
        newStatus: String
    ): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "admin@futuresesports.gg"
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("playerRegistrations").document(reg.id),
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("notifications").document("notif_${UUID.randomUUID().toString().take(12)}"),
                mapOf(
                    "userId" to reg.userId,
                    "title" to "Registration $newStatus",
                    "message" to "Your open entry for ${reg.tournamentTitle} is now $newStatus.",
                    "type" to if (newStatus == "APPROVED") "APPROVAL" else "REJECTION",
                    "relatedId" to reg.tournamentId,
                    "readFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("auditLogs").document("log_${UUID.randomUUID().toString().take(12)}"),
                mapOf(
                    "actorUid" to actorUid,
                    "actorEmail" to actorEmail,
                    "action" to "REVIEW_OPEN_REGISTRATION",
                    "targetCollection" to "playerRegistrations",
                    "targetId" to reg.id,
                    "summary" to "Set ${reg.inGameName} (@${reg.playerUsername}) registration to $newStatus",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "playerRegistrations/${reg.id}")
            Result.failure(e)
        }
    }

    suspend fun adminAssignDuoOrSquad(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        tournament: Tournament,
        existingAllocationId: String?,
        teamNumber: Long,
        teamName: String,
        selectedRegs: List<PlayerRegistration>,
        matchNumber: Long,
        existingMatchRoom: MatchRoom?
    ): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "admin@futuresesports.gg"
        val allocId = existingAllocationId?.takeIf { it.isNotBlank() }
            ?: "alloc_${tournament.id.take(24)}_t${teamNumber}_${UUID.randomUUID().toString().take(6)}"

        return try {
            require(ScoringCalculator.canManageAllocations(tournament)) {
                "Registration deadline has passed; team allocations are locked."
            }
            val type = tournament.tournamentType.uppercase()
            require(type in listOf("DUO", "SQUAD")) { "Player allocation applies to DUO or SQUAD tournaments" }
            val requiredSize = if (type == "DUO") 2 else 4
            require(selectedRegs.size == requiredSize) {
                "$type allocation requires exactly $requiredSize registered players (selected ${selectedRegs.size})"
            }
            require(selectedRegs.map { it.userId }.distinct().size == requiredSize) {
                "Duplicate player selected for team allocation"
            }
            selectedRegs.forEach { reg ->
                require(reg.status !in listOf("CANCELLED", "REJECTED")) {
                    "${reg.inGameName} has status ${reg.status} and cannot be allocated"
                }
                if (reg.allocationId.isNotBlank() && reg.allocationId != allocId) {
                    throw IllegalStateException("${reg.inGameName} is already assigned to ${reg.assignedTeamName}. Remove or edit that group first.")
                }
            }

            val cleanTeamName = teamName.trim().ifBlank {
                if (type == "DUO") "Duo Team #$teamNumber" else "Squad #$teamNumber"
            }.take(60)
            val safeTeamNumber = teamNumber.coerceIn(1L, 500L)
            val safeMatchNum = matchNumber.coerceIn(1L, 100L)
            val selectedUids = selectedRegs.map { it.userId }
            val summaries = selectedRegs.map { "${it.inGameName} (UID: ${it.inGameId})".take(135) }

            val allocRef = db.collection("playerAllocations").document(allocId)
            val existingAllocSnap = if (!existingAllocationId.isNullOrBlank()) allocRef.get().await() else null
            val previousUids = (existingAllocSnap?.get("playerUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
            val removedUids = previousUids.filter { it !in selectedUids }

            val batch = db.batch()

            // Clear removed players if reassigning
            for (removedUid in removedUids) {
                val removedRegRef = db.collection("playerRegistrations").document("${tournament.id}_$removedUid")
                val removedRegSnap = removedRegRef.get().await()
                if (removedRegSnap.exists()) {
                    batch.update(
                        removedRegRef,
                        mapOf(
                            "allocationId" to "",
                            "assignedTeamNumber" to 0L,
                            "assignedTeamName" to "",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                val oldAssignRef = db.collection("matchAssignments").document("${tournament.id}_m${safeMatchNum}_$removedUid")
                batch.delete(oldAssignRef)
            }

            if (existingAllocSnap == null || !existingAllocSnap.exists()) {
                batch.set(
                    allocRef,
                    mapOf(
                        "tournamentId" to tournament.id,
                        "tournamentTitle" to tournament.title,
                        "gameName" to tournament.gameName,
                        "tournamentType" to type,
                        "matchNumber" to safeMatchNum,
                        "teamNumber" to safeTeamNumber,
                        "teamName" to cleanTeamName,
                        "playerUids" to selectedUids,
                        "playerSummaries" to summaries,
                        "wins" to 0L,
                        "totalKills" to 0L,
                        "tournamentPoints" to 0L,
                        "matchesPlayed" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    allocRef,
                    mapOf(
                        "matchNumber" to safeMatchNum,
                        "teamNumber" to safeTeamNumber,
                        "teamName" to cleanTeamName,
                        "playerUids" to selectedUids,
                        "playerSummaries" to summaries,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val startMillis = (existingMatchRoom?.matchStartTimeMillis ?: tournament.startTimeMillis).coerceAtLeast(1L)
            val assignStatus = if (existingMatchRoom?.credentialsReleased == true) "ROOM_READY" else "ASSIGNED"

            selectedRegs.forEach { reg ->
                batch.update(
                    db.collection("playerRegistrations").document(reg.id),
                    mapOf(
                        "allocationId" to allocId,
                        "assignedTeamNumber" to safeTeamNumber,
                        "assignedTeamName" to cleanTeamName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val teammates = selectedRegs.filter { it.userId != reg.userId }
                val assignId = "${tournament.id}_m${safeMatchNum}_${reg.userId}"
                val assignRef = db.collection("matchAssignments").document(assignId)
                val existingAssign = assignRef.get().await()
                val assignPayload = mutableMapOf<String, Any>(
                    "tournamentId" to tournament.id,
                    "tournamentTitle" to tournament.title,
                    "gameName" to tournament.gameName,
                    "tournamentType" to type,
                    "matchId" to (existingMatchRoom?.id ?: ""),
                    "matchNumber" to safeMatchNum,
                    "mapName" to tournament.mapName,
                    "matchStartTimeMillis" to startMillis,
                    "userId" to reg.userId,
                    "playerUsername" to reg.playerUsername,
                    "inGameName" to reg.inGameName,
                    "inGameId" to reg.inGameId,
                    "allocationId" to allocId,
                    "teamNumber" to safeTeamNumber,
                    "teamName" to cleanTeamName,
                    "teammateUids" to teammates.map { it.userId },
                    "teammateLabels" to teammates.map { "${it.inGameName} (UID: ${it.inGameId})".take(135) },
                    "status" to assignStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!existingAssign.exists()) {
                    assignPayload["createdAt"] = FieldValue.serverTimestamp()
                    batch.set(assignRef, assignPayload)
                } else {
                    batch.update(assignRef, assignPayload)
                }

                batch.set(
                    db.collection("notifications").document("notif_${UUID.randomUUID().toString().take(12)}"),
                    mapOf(
                        "userId" to reg.userId,
                        "title" to "Team Assigned: $cleanTeamName",
                        "message" to "You have been allocated to $cleanTeamName (Team #$safeTeamNumber) for ${tournament.title} Match #$safeMatchNum.",
                        "type" to "APPROVAL",
                        "relatedId" to tournament.id,
                        "readFlag" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.set(
                db.collection("auditLogs").document("log_${UUID.randomUUID().toString().take(12)}"),
                mapOf(
                    "actorUid" to actorUid,
                    "actorEmail" to actorEmail,
                    "action" to if (existingAllocationId.isNullOrBlank()) "CREATE_PLAYER_ALLOCATION" else "UPDATE_PLAYER_ALLOCATION",
                    "targetCollection" to "playerAllocations",
                    "targetId" to allocId,
                    "summary" to "Allocated $type $cleanTeamName (#$safeTeamNumber): ${selectedRegs.joinToString { it.inGameName }}",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "playerAllocations/$allocId")
            Result.failure(e)
        }
    }

    suspend fun adminRemoveAllocation(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        allocation: PlayerAllocation
    ): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "admin@futuresesports.gg"
        return try {
            val batch = db.batch()
            for (uid in allocation.playerUids) {
                val regRef = db.collection("playerRegistrations").document("${allocation.tournamentId}_$uid")
                val regSnap = regRef.get().await()
                if (regSnap.exists()) {
                    batch.update(
                        regRef,
                        mapOf(
                            "allocationId" to "",
                            "assignedTeamNumber" to 0L,
                            "assignedTeamName" to "",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                val assignRef = db.collection("matchAssignments").document("${allocation.tournamentId}_m${allocation.matchNumber}_$uid")
                batch.delete(assignRef)
            }
            batch.delete(db.collection("playerAllocations").document(allocation.id))
            batch.set(
                db.collection("auditLogs").document("log_${UUID.randomUUID().toString().take(12)}"),
                mapOf(
                    "actorUid" to actorUid,
                    "actorEmail" to actorEmail,
                    "action" to "REMOVE_PLAYER_ALLOCATION",
                    "targetCollection" to "playerAllocations",
                    "targetId" to allocation.id,
                    "summary" to "Removed ${allocation.tournamentType} allocation ${allocation.teamName}",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "playerAllocations/${allocation.id}")
            Result.failure(e)
        }
    }
}
