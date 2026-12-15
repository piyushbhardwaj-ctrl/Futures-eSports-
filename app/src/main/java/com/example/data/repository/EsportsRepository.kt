package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.Announcement
import com.example.data.model.AppNotification
import com.example.data.model.AuditLog
import com.example.data.model.Game
import com.example.data.model.LeaderboardEntry
import com.example.data.model.MatchAssignment
import com.example.data.model.MatchCredentials
import com.example.data.model.MatchResult
import com.example.data.model.MatchRoom
import com.example.data.model.PlayerAllocation
import com.example.data.model.PlayerRegistration
import com.example.data.model.PublishedResult
import com.example.data.model.Registration
import com.example.data.model.ResultAuditLog
import com.example.data.model.Team
import com.example.data.model.Tournament
import com.example.data.model.TournamentResultEntry
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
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
import java.util.UUID

class EsportsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.wrapFirestoreFlow(op: OperationType, path: String, uid: String): Flow<T> =
        this.catch { error ->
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

    // --- USER PROFILE & ADMIN CHECK ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        if (uid != userId) throw IllegalStateException("Profile mismatch")
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .wrapFirestoreFlow(OperationType.GET, docRef.path, uid)
        )
    }

    suspend fun checkIsAdmin(userId: String): Boolean {
        return try {
            val user = auth.currentUser ?: return false
            if (user.isEmailVerified && user.email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)) {
                return true
            }
            val adminDoc = db.collection("admins").document(userId).get().await()
            adminDoc.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/$userId")
            false
        }
    }

    suspend fun createUserProfile(
        fullName: String,
        username: String,
        mobileNumber: String,
        dateOfBirth: String,
        avatarKey: String,
        avatarData: String,
        gamingIds: Map<String, String>,
        rememberQuickLogin: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val email = auth.currentUser?.email ?: "player@futuresesports.gg"
        val docPath = "users/$uid"
        return try {
            val cleanName = fullName.trim()
            val cleanUsername = username.trim().replace(" ", "_")
            require(cleanName.length in 2..80) { "Full name must be 2 to 80 characters" }
            require(cleanUsername.length in 3..30) { "Username must be 3 to 30 characters" }

            val batch = db.batch()
            val userRef = db.collection("users").document(uid)
            val userPayload = mapOf(
                "userId" to uid,
                "fullName" to cleanName,
                "username" to cleanUsername,
                "email" to email,
                "mobileNumber" to mobileNumber.trim().take(25),
                "dateOfBirth" to dateOfBirth.trim().take(25),
                "avatarKey" to avatarKey.ifBlank { "avatar_cyber" },
                "avatarData" to avatarData,
                "gamingIds" to gamingIds.filterValues { it.isNotBlank() },
                "tournamentsJoined" to 0L,
                "matchesPlayed" to 0L,
                "wins" to 0L,
                "totalKills" to 0L,
                "rankingPoints" to 0L,
                "achievements" to listOf("Arena Recruit"),
                "rememberQuickLogin" to rememberQuickLogin,
                "status" to "active",
                "role" to "player",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(userRef, userPayload)

            val primaryGame = gamingIds.keys.firstOrNull() ?: "BGMI"
            val lbRef = db.collection("leaderboards").document(uid)
            val lbPayload = mapOf(
                "userId" to uid,
                "username" to cleanUsername,
                "fullName" to cleanName,
                "avatarKey" to avatarKey.ifBlank { "avatar_cyber" },
                "primaryGame" to primaryGame,
                "wins" to 0L,
                "totalKills" to 0L,
                "matchPoints" to 0L,
                "tournamentPoints" to 0L,
                "matchesPlayed" to 0L,
                "recentForm" to "New Challenger",
                "publicVisible" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(lbRef, lbPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        fullName: String,
        username: String,
        mobileNumber: String,
        dateOfBirth: String,
        avatarKey: String,
        avatarData: String,
        gamingIds: Map<String, String>,
        rememberQuickLogin: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docPath = "users/$uid"
        return try {
            val cleanName = fullName.trim()
            val cleanUsername = username.trim().replace(" ", "_")
            require(cleanName.length in 2..80) { "Full name must be 2 to 80 characters" }
            require(cleanUsername.length in 3..30) { "Username must be 3 to 30 characters" }

            val batch = db.batch()
            val userRef = db.collection("users").document(uid)
            batch.update(
                userRef,
                mapOf(
                    "fullName" to cleanName,
                    "username" to cleanUsername,
                    "mobileNumber" to mobileNumber.trim().take(25),
                    "dateOfBirth" to dateOfBirth.trim().take(25),
                    "avatarKey" to avatarKey.ifBlank { "avatar_cyber" },
                    "avatarData" to avatarData,
                    "gamingIds" to gamingIds.filterValues { it.isNotBlank() },
                    "rememberQuickLogin" to rememberQuickLogin,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val lbRef = db.collection("leaderboards").document(uid)
            val primaryGame = gamingIds.keys.firstOrNull() ?: "BGMI"
            batch.update(
                lbRef,
                mapOf(
                    "username" to cleanUsername,
                    "fullName" to cleanName,
                    "avatarKey" to avatarKey.ifBlank { "avatar_cyber" },
                    "primaryGame" to primaryGame,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- GAMES, TOURNAMENTS, ANNOUNCEMENTS ---

    fun observeGames(): Flow<List<Game>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("games")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Game::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.popularityOrder }
                }
                .wrapFirestoreFlow(OperationType.LIST, "games", uid)
        )
    }

    fun observeTournaments(): Flow<List<Tournament>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("tournaments")
                .whereEqualTo("published", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.startTimeMillis }
                }
                .wrapFirestoreFlow(OperationType.LIST, "tournaments", uid)
        )
    }

    fun observeAnnouncements(): Flow<List<Announcement>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("announcements")
                .whereEqualTo("published", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<Announcement> { it.pinned }
                                .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .wrapFirestoreFlow(OperationType.LIST, "announcements", uid)
        )
    }

    // --- REGISTRATIONS ---

    fun observeMyRegistrations(userId: String): Flow<List<Registration>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("registrations")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Registration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapFirestoreFlow(OperationType.LIST, "registrations", uid)
        )
    }

    suspend fun registerForTournament(
        tournament: Tournament,
        playerUsername: String,
        inGameName: String,
        inGameId: String,
        team: Team?,
        squadMembers: List<String>,
        memberUids: List<String>
    ): Result<Registration> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val regId = "${tournament.id}_$uid"
        val regRef = db.collection("registrations").document(regId)
        val tRef = db.collection("tournaments").document(tournament.id)
        val userRef = db.collection("users").document(uid)
        val notifId = "notif_${UUID.randomUUID().toString().take(12)}"
        val notifRef = db.collection("notifications").document(notifId)

        return try {
            require(inGameName.trim().length in 2..50) { "In-game username must be 2-50 characters" }
            require(inGameId.trim().length in 2..50) { "In-game ID must be 2-50 characters" }

            val distinctUids = (listOf(uid) + memberUids).distinct().take(5)
            val createdReg = db.runTransaction { tx ->
                val tSnap = tx.get(tRef)
                val existingReg = tx.get(regRef)
                if (!tSnap.exists()) throw IllegalStateException("Tournament not found")
                if (existingReg.exists()) throw IllegalStateException("You are already registered for this tournament")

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

                val regPayload = mutableMapOf<String, Any>(
                    "tournamentId" to tournament.id,
                    "tournamentTitle" to tournament.title,
                    "gameName" to tournament.gameName,
                    "userId" to uid,
                    "playerUsername" to playerUsername.ifBlank { "Player" },
                    "inGameName" to inGameName.trim(),
                    "inGameId" to inGameId.trim(),
                    "tournamentType" to tournament.tournamentType,
                    "squadMembers" to squadMembers.take(5),
                    "memberUids" to distinctUids,
                    "slotNumber" to newCount,
                    "status" to regStatus,
                    "startTimeMillis" to tournament.startTimeMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (team != null) {
                    regPayload["teamId"] = team.id
                    regPayload["teamName"] = team.name
                }

                tx.set(regRef, regPayload)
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

                val notifPayload = mapOf(
                    "userId" to uid,
                    "title" to if (manualApproval) "Registration Submitted" else "Slot #$newCount Confirmed!",
                    "message" to "Registered for ${tournament.title} (${tournament.gameName}). Status: $regStatus.",
                    "type" to "REGISTRATION",
                    "relatedId" to tournament.id,
                    "readFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                tx.set(notifRef, notifPayload)

                Registration(
                    id = regId,
                    tournamentId = tournament.id,
                    tournamentTitle = tournament.title,
                    gameName = tournament.gameName,
                    userId = uid,
                    playerUsername = playerUsername,
                    inGameName = inGameName.trim(),
                    inGameId = inGameId.trim(),
                    tournamentType = tournament.tournamentType,
                    teamId = team?.id ?: "",
                    teamName = team?.name ?: "",
                    squadMembers = squadMembers.take(5),
                    memberUids = distinctUids,
                    slotNumber = newCount,
                    status = regStatus,
                    startTimeMillis = tournament.startTimeMillis
                )
            }.await()
            Result.success(createdReg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "registrations/$regId")
            Result.failure(e)
        }
    }

    suspend fun cancelRegistration(registrationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("registrations").document(registrationId)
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
            handleFirestoreError(e, OperationType.UPDATE, "registrations/$registrationId")
            Result.failure(e)
        }
    }

    // --- TEAMS & INVITATIONS ---

    fun observePublicTeams(): Flow<List<Team>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("teams")
                .whereEqualTo("publicVisible", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Team::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.tournamentPoints }
                }
                .wrapFirestoreFlow(OperationType.LIST, "teams", uid)
        )
    }

    fun observeMyTeams(userId: String): Flow<List<Team>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("teams")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Team::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapFirestoreFlow(OperationType.LIST, "teams", uid)
        )
    }

    fun observeTeamInvites(userId: String): Flow<List<Team>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("teams")
                .whereArrayContains("invitedUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Team::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .wrapFirestoreFlow(OperationType.LIST, "teams", uid)
        )
    }

    suspend fun createTeam(
        name: String,
        tag: String,
        description: String,
        captainName: String,
        logoKey: String,
        logoData: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val teamId = "team_${UUID.randomUUID().toString().take(10)}"
        return try {
            require(name.trim().length in 2..50) { "Team name must be 2 to 50 characters" }
            require(tag.trim().length in 2..8) { "Team tag must be 2 to 8 characters" }
            val payload = mapOf(
                "name" to name.trim(),
                "tag" to tag.trim().uppercase(),
                "description" to description.trim().take(400),
                "logoKey" to logoKey.ifBlank { "avatar_cyber" },
                "logoData" to logoData,
                "captainUid" to uid,
                "captainName" to captainName.ifBlank { "Captain" },
                "memberUids" to listOf(uid),
                "memberNames" to listOf(captainName.ifBlank { "Captain" }),
                "invitedUids" to emptyList<String>(),
                "wins" to 0L,
                "totalKills" to 0L,
                "tournamentPoints" to 0L,
                "matchesPlayed" to 0L,
                "publicVisible" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("teams").document(teamId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "teams/$teamId")
            Result.failure(e)
        }
    }

    suspend fun invitePlayerToTeam(team: Team, targetUid: String, targetUsername: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            require(team.captainUid == uid) { "Only the team captain can invite members" }
            require(targetUid !in team.memberUids) { "$targetUsername is already on the roster" }
            require(team.memberUids.size < 6) { "Team roster limit reached (6 players)" }
            val updatedInvites = (team.invitedUids + targetUid).distinct().take(10)

            val batch = db.batch()
            batch.update(
                db.collection("teams").document(team.id),
                mapOf(
                    "invitedUids" to updatedInvites,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val notifRef = db.collection("notifications").document("notif_${UUID.randomUUID().toString().take(12)}")
            batch.set(
                notifRef,
                mapOf(
                    "userId" to targetUid,
                    "title" to "Squad Invitation: ${team.name}",
                    "message" to "${team.captainName} invited you to join [${team.tag}] ${team.name}.",
                    "type" to "TEAM_INVITE",
                    "relatedId" to team.id,
                    "readFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "teams/${team.id}")
            Result.failure(e)
        }
    }

    suspend fun respondToTeamInvite(team: Team, playerName: String, accept: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val newInvited = team.invitedUids.filterNot { it == uid }
            val newMembers = if (accept) (team.memberUids + uid).distinct().take(6) else team.memberUids
            val newNames = if (accept) (team.memberNames + playerName).distinct().take(6) else team.memberNames
            db.collection("teams").document(team.id).update(
                mapOf(
                    "invitedUids" to newInvited,
                    "memberUids" to newMembers,
                    "memberNames" to newNames,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "teams/${team.id}")
            Result.failure(e)
        }
    }

    suspend fun removeTeamMember(team: Team, targetUid: String, targetName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            require(uid == team.captainUid || uid == targetUid) { "Not authorized to remove member" }
            require(targetUid != team.captainUid) { "Captain cannot leave without deleting the team" }
            val newMembers = team.memberUids.filterNot { it == targetUid }
            val newNames = team.memberNames.filterNot { it == targetName }
            db.collection("teams").document(team.id).update(
                mapOf(
                    "memberUids" to newMembers,
                    "memberNames" to newNames,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "teams/${team.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteTeam(teamId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("teams").document(teamId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "teams/$teamId")
            Result.failure(e)
        }
    }

    // --- MATCH ROOMS & GATED CREDENTIALS ---

    fun observeMyMatches(userId: String): Flow<List<MatchRoom>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("matches")
                .whereArrayContains("eligibleUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.matchStartTimeMillis }
                }
                .wrapFirestoreFlow(OperationType.LIST, "matches", uid)
        )
    }

    suspend fun fetchMatchCredentials(matchId: String): Result<MatchCredentials> {
        val path = "matches/$matchId/credentials/access"
        return try {
            requireUserId()
            val snap = db.document(path).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Room credentials have not been configured yet."))
            }
            val creds = snap.toObject(MatchCredentials::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Invalid room credential data"))
            Result.success(creds)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    // --- MATCH RESULTS & LEADERBOARDS ---

    fun observeMyMatchResults(userId: String): Flow<List<MatchResult>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("matchResults")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MatchResult::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapFirestoreFlow(OperationType.LIST, "matchResults", uid)
        )
    }

    suspend fun submitMatchResult(
        match: MatchRoom,
        playerUsername: String,
        teamId: String,
        teamName: String,
        placement: Long,
        kills: Long,
        screenshotData: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val resultId = "res_${match.id}_${uid.take(8)}"
        return try {
            require(placement in 1L..100L) { "Placement must be between 1 and 100" }
            require(kills in 0L..99L) { "Kills must be between 0 and 99" }
            val payload = mutableMapOf<String, Any>(
                "matchId" to match.id,
                "tournamentId" to match.tournamentId,
                "tournamentTitle" to match.tournamentTitle,
                "gameName" to match.gameName,
                "userId" to uid,
                "playerUsername" to playerUsername.ifBlank { "Player" },
                "placement" to placement,
                "kills" to kills,
                "calculatedPoints" to 0L,
                "screenshotData" to screenshotData,
                "status" to "PENDING",
                "adminNotes" to "",
                "disputeReason" to "",
                "verifiedBy" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (teamId.isNotBlank()) payload["teamId"] = teamId
            if (teamName.isNotBlank()) payload["teamName"] = teamName

            db.collection("matchResults").document(resultId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "matchResults/$resultId")
            Result.failure(e)
        }
    }

    suspend fun disputeMatchResult(resultId: String, reason: String): Result<Unit> {
        return try {
            requireUserId()
            require(reason.trim().length in 3..400) { "Dispute reason must be 3 to 400 characters" }
            db.collection("matchResults").document(resultId).update(
                mapOf(
                    "status" to "DISPUTED",
                    "disputeReason" to reason.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "matchResults/$resultId")
            Result.failure(e)
        }
    }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("leaderboards")
                .whereEqualTo("publicVisible", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<LeaderboardEntry> { it.tournamentPoints }
                                .thenByDescending { it.wins }
                                .thenByDescending { it.totalKills }
                        )
                }
                .wrapFirestoreFlow(OperationType.LIST, "leaderboards", uid)
        )
    }

    // --- NOTIFICATIONS ---

    fun observeMyNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("notifications")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapFirestoreFlow(OperationType.LIST, "notifications", uid)
        )
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("notifications").document(notificationId)
                .update(mapOf("readFlag" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications/$notificationId")
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(notifications: List<AppNotification>): Result<Unit> {
        return try {
            requireUserId()
            val unread = notifications.filter { !it.readFlag }
            if (unread.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            unread.take(50).forEach { n ->
                batch.update(db.collection("notifications").document(n.id), mapOf("readFlag" to true))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "notifications")
            Result.failure(e)
        }
    }

    // --- ADMIN STREAMS & ACTIONS ---

    fun observeAllUsersAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.rankingPoints }
                }
                .wrapFirestoreFlow(OperationType.LIST, "users", uid)
        )
    }

    fun observeAllTournamentsAdmin(): Flow<List<Tournament>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("tournaments")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapFirestoreFlow(OperationType.LIST, "tournaments", uid)
        )
    }

    fun observeAllRegistrationsAdmin(): Flow<List<Registration>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("registrations")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Registration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapFirestoreFlow(OperationType.LIST, "registrations", uid)
        )
    }

    fun observeAllMatchesAdmin(): Flow<List<MatchRoom>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("matches")
                .snapshots()
                .map { snap ->
                    snap.toObjects(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.matchStartTimeMillis }
                }
                .wrapFirestoreFlow(OperationType.LIST, "matches", uid)
        )
    }

    fun observeAllMatchResultsAdmin(): Flow<List<MatchResult>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("matchResults")
                .snapshots()
                .map { snap ->
                    snap.toObjects(MatchResult::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapFirestoreFlow(OperationType.LIST, "matchResults", uid)
        )
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("auditLogs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapFirestoreFlow(OperationType.LIST, "auditLogs", uid)
        )
    }

    suspend fun adminSaveTournament(
        existingId: String?,
        title: String,
        tournamentCode: String,
        gameId: String,
        gameName: String,
        bannerKey: String,
        description: String,
        rules: String,
        entryRequirements: String,
        prizePoolPoints: Long,
        perKillPoints: Long,
        prizeDistribution: List<String>,
        tournamentType: String,
        perspective: String,
        mapName: String,
        mode: String,
        totalSlots: Long,
        startTimeMillis: Long,
        registrationDeadlineMillis: Long,
        status: String,
        manualApproval: Boolean,
        featured: Boolean,
        published: Boolean
    ): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "admin@futuresesports.gg"
        val docId = existingId?.takeIf { it.isNotBlank() } ?: "tour_${UUID.randomUUID().toString().take(10)}"
        return try {
            require(title.trim().length in 3..80) { "Title must be 3-80 characters" }
            require(totalSlots in 2L..1000L) { "Total slots must be 2-1000" }
            val ref = db.collection("tournaments").document(docId)
            val batch = db.batch()
            if (existingId.isNullOrBlank()) {
                batch.set(
                    ref,
                    mapOf(
                        "title" to title.trim(),
                        "tournamentCode" to tournamentCode.trim().uppercase().ifBlank { "FE-${docId.takeLast(4).uppercase()}" },
                        "gameId" to gameId,
                        "gameName" to gameName,
                        "bannerKey" to bannerKey,
                        "description" to description.trim(),
                        "rules" to rules.trim(),
                        "entryRequirements" to entryRequirements.trim(),
                        "organizerName" to "FUTURES ESPORTS Official",
                        "prizePoolPoints" to prizePoolPoints.coerceAtLeast(0L),
                        "perKillPoints" to perKillPoints.coerceAtLeast(0L),
                        "prizeDistribution" to prizeDistribution.take(10),
                        "entryFeePoints" to 0L,
                        "monetaryEnabled" to false,
                        "tournamentType" to tournamentType,
                        "perspective" to perspective,
                        "mapName" to mapName.trim(),
                        "mode" to mode.trim(),
                        "totalSlots" to totalSlots,
                        "registeredCount" to 0L,
                        "startTimeMillis" to startTimeMillis,
                        "registrationDeadlineMillis" to registrationDeadlineMillis,
                        "status" to status,
                        "manualApproval" to manualApproval,
                        "featured" to featured,
                        "published" to published,
                        "createdBy" to actorUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    ref,
                    mapOf(
                        "title" to title.trim(),
                        "tournamentCode" to tournamentCode.trim().uppercase(),
                        "gameId" to gameId,
                        "gameName" to gameName,
                        "bannerKey" to bannerKey,
                        "description" to description.trim(),
                        "rules" to rules.trim(),
                        "entryRequirements" to entryRequirements.trim(),
                        "prizePoolPoints" to prizePoolPoints.coerceAtLeast(0L),
                        "perKillPoints" to perKillPoints.coerceAtLeast(0L),
                        "prizeDistribution" to prizeDistribution.take(10),
                        "entryFeePoints" to 0L,
                        "monetaryEnabled" to false,
                        "tournamentType" to tournamentType,
                        "perspective" to perspective,
                        "mapName" to mapName.trim(),
                        "mode" to mode.trim(),
                        "totalSlots" to totalSlots,
                        "startTimeMillis" to startTimeMillis,
                        "registrationDeadlineMillis" to registrationDeadlineMillis,
                        "status" to status,
                        "manualApproval" to manualApproval,
                        "featured" to featured,
                        "published" to published,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val logRef = db.collection("auditLogs").document("log_${UUID.randomUUID().toString().take(12)}")
            batch.set(
                logRef,
                mapOf(
                    "actorUid" to actorUid,
                    "actorEmail" to actorEmail,
                    "action" to if (existingId.isNullOrBlank()) "CREATE_TOURNAMENT" else "UPDATE_TOURNAMENT",
                    "targetCollection" to "tournaments",
                    "targetId" to docId,
                    "summary" to "Saved tournament '${title.trim()}' ($status)",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "tournaments/$docId")
            Result.failure(e)
        }
    }

    suspend fun adminDeleteTournament(tournament: Tournament): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "admin@futuresesports.gg"
        return try {
            val batch = db.batch()
            batch.delete(db.collection("tournaments").document(tournament.id))
            batch.set(
                db.collection("auditLogs").document("log_${UUID.randomUUID().toString().take(12)}"),
                mapOf(
                    "actorUid" to actorUid,
                    "actorEmail" to actorEmail,
                    "action" to "DELETE_TOURNAMENT",
                    "targetCollection" to "tournaments",
                    "targetId" to tournament.id,
                    "summary" to "Deleted tournament '${tournament.title}'",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "tournaments/${tournament.id}")
            Result.failure(e)
        }
    }

    suspend fun adminUpdateRegistrationStatus(reg: Registration, newStatus: String): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "admin@futuresesports.gg"
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("registrations").document(reg.id),
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val notifType = if (newStatus == "APPROVED") "APPROVAL" else "REJECTION"
            batch.set(
                db.collection("notifications").document("notif_${UUID.randomUUID().toString().take(12)}"),
                mapOf(
                    "userId" to reg.userId,
                    "title" to "Registration $newStatus",
                    "message" to "Your registration for ${reg.tournamentTitle} has been marked $newStatus.",
                    "type" to notifType,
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
                    "action" to "REVIEW_REGISTRATION",
                    "targetCollection" to "registrations",
                    "targetId" to reg.id,
                    "summary" to "Set registration for ${reg.playerUsername} to $newStatus",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "registrations/${reg.id}")
            Result.failure(e)
        }
    }

    suspend fun adminCreateOrUpdateMatchRoom(
        existingMatchId: String?,
        tournament: Tournament,
        matchNumber: Long,
        roomId: String,
        roomPassword: String,
        releaseTimeMillis: Long,
        releasedNow: Boolean,
        status: String,
        eligibleUids: List<String>,
        registeredTeamNames: List<String>
    ): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "admin@futuresesports.gg"
        val matchDocId = existingMatchId?.takeIf { it.isNotBlank() } ?: "match_${UUID.randomUUID().toString().take(10)}"
        return try {
            require(roomId.trim().length in 2..60) { "Room ID must be 2-60 characters" }
            require(roomPassword.trim().length in 1..60) { "Room password must be 1-60 characters" }
            val safeUids = eligibleUids.distinct().take(100)
            val safeTeams = registeredTeamNames.distinct().take(100)
            val matchRef = db.collection("matches").document(matchDocId)
            val credRef = matchRef.collection("credentials").document("access")
            val batch = db.batch()
            if (existingMatchId.isNullOrBlank()) {
                batch.set(
                    matchRef,
                    mapOf(
                        "tournamentId" to tournament.id,
                        "tournamentTitle" to tournament.title,
                        "gameName" to tournament.gameName,
                        "mapName" to tournament.mapName,
                        "perspective" to tournament.perspective,
                        "matchNumber" to matchNumber,
                        "credentialsReleased" to releasedNow,
                        "credentialsReleaseTimeMillis" to releaseTimeMillis,
                        "matchStartTimeMillis" to tournament.startTimeMillis,
                        "status" to status,
                        "eligibleUids" to safeUids,
                        "registeredTeamNames" to safeTeams,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    matchRef,
                    mapOf(
                        "matchNumber" to matchNumber,
                        "credentialsReleased" to releasedNow,
                        "credentialsReleaseTimeMillis" to releaseTimeMillis,
                        "status" to status,
                        "eligibleUids" to safeUids,
                        "registeredTeamNames" to safeTeams,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                credRef,
                mapOf(
                    "roomId" to roomId.trim(),
                    "roomPassword" to roomPassword.trim(),
                    "eligibleUids" to safeUids,
                    "releaseTimeMillis" to releaseTimeMillis,
                    "released" to releasedNow,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (releasedNow) {
                safeUids.take(25).forEach { targetUid ->
                    batch.set(
                        db.collection("notifications").document("notif_${UUID.randomUUID().toString().take(12)}"),
                        mapOf(
                            "userId" to targetUid,
                            "title" to "Room Credentials Live!",
                            "message" to "Match #$matchNumber Room ID & Password for ${tournament.title} are now available in My Matches.",
                            "type" to "ROOM_READY",
                            "relatedId" to matchDocId,
                            "readFlag" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.set(
                db.collection("auditLogs").document("log_${UUID.randomUUID().toString().take(12)}"),
                mapOf(
                    "actorUid" to actorUid,
                    "actorEmail" to actorEmail,
                    "action" to if (releasedNow) "RELEASE_MATCH_ROOM" else "CONFIGURE_MATCH_ROOM",
                    "targetCollection" to "matches",
                    "targetId" to matchDocId,
                    "summary" to "Match #$matchNumber for '${tournament.title}' (${if (releasedNow) "Released" else "Locked"})",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "matches/$matchDocId")
            Result.failure(e)
        }
    }

    suspend fun adminVerifyMatchResult(
        result: MatchResult,
        approve: Boolean,
        verifiedPlacement: Long,
        verifiedKills: Long,
        awardedPoints: Long,
        adminNotes: String
    ): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "admin@futuresesports.gg"
        return try {
            val batch = db.batch()
            val newStatus = if (approve) "APPROVED" else "REJECTED"
            val resultRef = db.collection("matchResults").document(result.id)
            batch.update(
                resultRef,
                mapOf(
                    "placement" to verifiedPlacement.coerceIn(1L, 100L),
                    "kills" to verifiedKills.coerceIn(0L, 99L),
                    "calculatedPoints" to if (approve) awardedPoints.coerceAtLeast(0L) else 0L,
                    "status" to newStatus,
                    "adminNotes" to adminNotes.trim().take(400),
                    "verifiedBy" to actorUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (approve) {
                val isWin = if (verifiedPlacement == 1L) 1L else 0L
                val pointsDelta = awardedPoints - (if (result.status == "APPROVED") result.calculatedPoints else 0L)
                val killsDelta = verifiedKills - (if (result.status == "APPROVED") result.kills else 0L)
                val matchesDelta = if (result.status == "APPROVED") 0L else 1L
                val winsDelta = if (result.status == "APPROVED") 0L else isWin

                val userRef = db.collection("users").document(result.userId)
                batch.update(
                    userRef,
                    mapOf(
                        "matchesPlayed" to FieldValue.increment(matchesDelta),
                        "wins" to FieldValue.increment(winsDelta),
                        "totalKills" to FieldValue.increment(killsDelta),
                        "rankingPoints" to FieldValue.increment(pointsDelta),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val lbRef = db.collection("leaderboards").document(result.userId)
                batch.update(
                    lbRef,
                    mapOf(
                        "wins" to FieldValue.increment(winsDelta),
                        "totalKills" to FieldValue.increment(killsDelta),
                        "matchPoints" to FieldValue.increment(pointsDelta),
                        "tournamentPoints" to FieldValue.increment(pointsDelta),
                        "matchesPlayed" to FieldValue.increment(matchesDelta),
                        "recentForm" to "#$verifiedPlacement - ${verifiedKills}K (${awardedPoints}pts)",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                if (result.teamId.isNotBlank()) {
                    val teamRef = db.collection("teams").document(result.teamId)
                    batch.update(
                        teamRef,
                        mapOf(
                            "wins" to FieldValue.increment(winsDelta),
                            "totalKills" to FieldValue.increment(killsDelta),
                            "tournamentPoints" to FieldValue.increment(pointsDelta),
                            "matchesPlayed" to FieldValue.increment(matchesDelta),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.set(
                db.collection("notifications").document("notif_${UUID.randomUUID().toString().take(12)}"),
                mapOf(
                    "userId" to result.userId,
                    "title" to if (approve) "Result Verified: +$awardedPoints Pts!" else "Result Rejected",
                    "message" to if (approve) {
                        "Your match result for ${result.tournamentTitle} (#$verifiedPlacement, ${verifiedKills}K) was verified for $awardedPoints points."
                    } else {
                        "Your submission for ${result.tournamentTitle} was rejected. ${adminNotes.ifBlank { "Please check screenshot clarity." }}"
                    },
                    "type" to if (approve) "PRIZE" else "RESULT",
                    "relatedId" to result.id,
                    "readFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("auditLogs").document("log_${UUID.randomUUID().toString().take(12)}"),
                mapOf(
                    "actorUid" to actorUid,
                    "actorEmail" to actorEmail,
                    "action" to if (result.status == "APPROVED") "CORRECT_SCORE" else "VERIFY_RESULT",
                    "targetCollection" to "matchResults",
                    "targetId" to result.id,
                    "summary" to "$newStatus result for ${result.playerUsername} (#$verifiedPlacement, ${verifiedKills}K, ${awardedPoints}pts)",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "matchResults/${result.id}")
            Result.failure(e)
        }
    }

    suspend fun adminSetUserAccountStatus(targetUser: UserProfile, suspended: Boolean, makeAdmin: Boolean): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "admin@futuresesports.gg"
        return try {
            val batch = db.batch()
            val newStatus = if (suspended) "suspended" else "active"
            val newRole = if (makeAdmin) "admin" else "player"
            batch.update(
                db.collection("users").document(targetUser.userId),
                mapOf(
                    "status" to newStatus,
                    "role" to newRole,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val adminRef = db.collection("admins").document(targetUser.userId)
            if (makeAdmin) {
                batch.set(
                    adminRef,
                    mapOf(
                        "userId" to targetUser.userId,
                        "email" to targetUser.email,
                        "grantedBy" to actorUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.delete(adminRef)
            }
            batch.set(
                db.collection("auditLogs").document("log_${UUID.randomUUID().toString().take(12)}"),
                mapOf(
                    "actorUid" to actorUid,
                    "actorEmail" to actorEmail,
                    "action" to "UPDATE_USER_ROLE_STATUS",
                    "targetCollection" to "users",
                    "targetId" to targetUser.userId,
                    "summary" to "Updated ${targetUser.username}: status=$newStatus, role=$newRole",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${targetUser.userId}")
            Result.failure(e)
        }
    }

    suspend fun adminPublishAnnouncement(title: String, body: String, category: String, pinned: Boolean): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "admin@futuresesports.gg"
        val docId = "ann_${UUID.randomUUID().toString().take(10)}"
        return try {
            require(title.trim().length in 3..120) { "Announcement title must be 3-120 characters" }
            require(body.trim().length in 3..1000) { "Announcement body must be 3-1000 characters" }
            val batch = db.batch()
            batch.set(
                db.collection("announcements").document(docId),
                mapOf(
                    "title" to title.trim(),
                    "body" to body.trim(),
                    "category" to category,
                    "pinned" to pinned,
                    "published" to true,
                    "createdBy" to actorUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("auditLogs").document("log_${UUID.randomUUID().toString().take(12)}"),
                mapOf(
                    "actorUid" to actorUid,
                    "actorEmail" to actorEmail,
                    "action" to "PUBLISH_ANNOUNCEMENT",
                    "targetCollection" to "announcements",
                    "targetId" to docId,
                    "summary" to "Published announcement '${title.trim()}'",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "announcements/$docId")
            Result.failure(e)
        }
    }

    // --- IDEMPOTENT OFFICIAL CATALOG SEED (ADMIN ONLY) ---

    suspend fun seedOfficialCatalogIfEmpty(): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "admin@futuresesports.gg"
        return try {
            val existingGames = db.collection("games").limit(1).get().await()
            if (!existingGames.isEmpty) return Result.success(Unit)

            val now = System.currentTimeMillis()
            val batch = db.batch()

            val games = listOf(
                "game_bgmi" to mapOf(
                    "name" to "BGMI",
                    "shortCode" to "BGMI",
                    "genre" to "Battle Royale",
                    "bannerKey" to "banner_battle_royale",
                    "maps" to listOf("Erangel", "Miramar", "Sanhok", "Vikendi"),
                    "modes" to listOf("Classic", "TDM Arena"),
                    "active" to true,
                    "popularityOrder" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                "game_ffm" to mapOf(
                    "name" to "Free Fire Max",
                    "shortCode" to "FFMAX",
                    "genre" to "Battle Royale",
                    "bannerKey" to "banner_battle_royale",
                    "maps" to listOf("Bermuda", "Purgatory", "Kalahari"),
                    "modes" to listOf("Clash Squad", "Full Map"),
                    "active" to true,
                    "popularityOrder" to 2L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                "game_valorant" to mapOf(
                    "name" to "Valorant",
                    "shortCode" to "VAL",
                    "genre" to "Tactical Shooter",
                    "bannerKey" to "banner_tactical",
                    "maps" to listOf("Ascent", "Haven", "Bind", "Lotus"),
                    "modes" to listOf("5v5 Competitive", "Swiftplay"),
                    "active" to true,
                    "popularityOrder" to 3L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                "game_codm" to mapOf(
                    "name" to "COD Mobile",
                    "shortCode" to "CODM",
                    "genre" to "FPS / Battle Royale",
                    "bannerKey" to "banner_tactical",
                    "maps" to listOf("Isolated", "Nuketown", "Firing Range"),
                    "modes" to listOf("Search & Destroy", "BR Squad"),
                    "active" to true,
                    "popularityOrder" to 4L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            games.forEach { (id, data) ->
                batch.set(db.collection("games").document(id), data)
            }

            val tournaments = listOf(
                "tour_pg_squad_1826" to mapOf(
                    "title" to "PG SQUAD 1826",
                    "tournamentCode" to "PG-1826",
                    "gameId" to "game_bgmi",
                    "gameName" to "BGMI",
                    "bannerKey" to "banner_battle_royale",
                    "description" to "Flagship FUTURES ESPORTS BGMI Squad Championship on Erangel. Battle 95 contenders for non-cash ranking points, per-kill bonuses, and seasonal glory.",
                    "rules" to "1. No emulators, hacks, or third-party scripts.\n2. Squad captains must verify all 4 player IGNs before lobby lock.\n3. Screenshots of final standings must be uploaded within 20 minutes of match end.\n4. Room credentials unlock 15 minutes before match start.",
                    "entryRequirements" to "Registered FUTURES ESPORTS account & BGMI Level 35+",
                    "organizerName" to "FUTURES ESPORTS Official",
                    "prizePoolPoints" to 1000L,
                    "perKillPoints" to 8L,
                    "prizeDistribution" to listOf(
                        "1st Place: 500 pts + MVP Badge",
                        "2nd Place: 300 pts",
                        "3rd Place: 200 pts",
                        "Per Kill Bonus: 8 pts / elimination"
                    ),
                    "entryFeePoints" to 0L,
                    "monetaryEnabled" to false,
                    "tournamentType" to "SQUAD",
                    "perspective" to "TPP",
                    "mapName" to "Erangel",
                    "mode" to "Classic",
                    "totalSlots" to 95L,
                    "registeredCount" to 73L,
                    "startTimeMillis" to (now + 3_600_000L * 3),
                    "registrationDeadlineMillis" to (now + 3_600_000L * 2),
                    "status" to "OPEN",
                    "manualApproval" to false,
                    "featured" to true,
                    "published" to true,
                    "createdBy" to actorUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                "tour_apex_solo_404" to mapOf(
                    "title" to "CYBER SOLO SHOWDOWN",
                    "tournamentCode" to "CS-404",
                    "gameId" to "game_bgmi",
                    "gameName" to "BGMI",
                    "bannerKey" to "banner_hero",
                    "description" to "High-tempo Solo FPP elimination showdown on Miramar. Every elimination counts toward the weekly leaderboard.",
                    "rules" to "1. Solo FPP strictly enforced.\n2. Teaming results in permanent account suspension.\n3. Submit end-screen screenshot in My Matches.",
                    "entryRequirements" to "Valid BGMI UID in Player Profile",
                    "organizerName" to "FUTURES ESPORTS Official",
                    "prizePoolPoints" to 600L,
                    "perKillPoints" to 10L,
                    "prizeDistribution" to listOf("1st Place: 350 pts", "2nd Place: 150 pts", "3rd Place: 100 pts"),
                    "entryFeePoints" to 0L,
                    "monetaryEnabled" to false,
                    "tournamentType" to "SOLO",
                    "perspective" to "FPP",
                    "mapName" to "Miramar",
                    "mode" to "Classic",
                    "totalSlots" to 100L,
                    "registeredCount" to 88L,
                    "startTimeMillis" to (now + 3_600_000L * 6),
                    "registrationDeadlineMillis" to (now + 3_600_000L * 5),
                    "status" to "ALMOST_FULL",
                    "manualApproval" to false,
                    "featured" to true,
                    "published" to true,
                    "createdBy" to actorUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                "tour_val_duo_live" to mapOf(
                    "title" to "NEON DUO CLASH",
                    "tournamentCode" to "ND-909",
                    "gameId" to "game_valorant",
                    "gameName" to "Valorant",
                    "bannerKey" to "banner_tactical",
                    "description" to "Live tactical 2v2 / Duo wingman cup on Ascent. Fast-paced bracket rounds with live admin verification.",
                    "rules" to "1. Standard competitive ruleset.\n2. Both Duo players must be linked via Team Roster.",
                    "entryRequirements" to "Registered Riot ID & Duo Partner",
                    "organizerName" to "FUTURES ESPORTS Arena",
                    "prizePoolPoints" to 1500L,
                    "perKillPoints" to 5L,
                    "prizeDistribution" to listOf("1st Duo: 900 pts", "2nd Duo: 400 pts", "3rd Duo: 200 pts"),
                    "entryFeePoints" to 0L,
                    "monetaryEnabled" to false,
                    "tournamentType" to "DUO",
                    "perspective" to "FPP",
                    "mapName" to "Ascent",
                    "mode" to "Wingman",
                    "totalSlots" to 32L,
                    "registeredCount" to 32L,
                    "startTimeMillis" to (now - 1_200_000L),
                    "registrationDeadlineMillis" to (now - 1_800_000L),
                    "status" to "LIVE",
                    "manualApproval" to true,
                    "featured" to false,
                    "published" to true,
                    "createdBy" to actorUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                "tour_ff_bermuda_cup" to mapOf(
                    "title" to "BERMUDA TITAN CUP",
                    "tournamentCode" to "BT-221",
                    "gameId" to "game_ffm",
                    "gameName" to "Free Fire Max",
                    "bannerKey" to "banner_battle_royale",
                    "description" to "Free-entry Squad scrimmage with verified seasonal ranking points and Top Fragger awards.",
                    "rules" to "1. Mobile devices only.\n2. Gun skin attributes disabled for fair play.",
                    "entryRequirements" to "Free Fire Max UID",
                    "organizerName" to "FUTURES ESPORTS Community",
                    "prizePoolPoints" to 800L,
                    "perKillPoints" to 6L,
                    "prizeDistribution" to listOf("1st Squad: 450 pts", "2nd Squad: 250 pts", "3rd Squad: 100 pts"),
                    "entryFeePoints" to 0L,
                    "monetaryEnabled" to false,
                    "tournamentType" to "SQUAD",
                    "perspective" to "TPP",
                    "mapName" to "Bermuda",
                    "mode" to "Full Map",
                    "totalSlots" to 48L,
                    "registeredCount" to 19L,
                    "startTimeMillis" to (now + 3_600_000L * 18),
                    "registrationDeadlineMillis" to (now + 3_600_000L * 16),
                    "status" to "OPEN",
                    "manualApproval" to true,
                    "featured" to false,
                    "published" to true,
                    "createdBy" to actorUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                "tour_codm_winter_completed" to mapOf(
                    "title" to "OBSIDIAN PRO INVITATIONAL",
                    "tournamentCode" to "OP-101",
                    "gameId" to "game_codm",
                    "gameName" to "COD Mobile",
                    "bannerKey" to "banner_tactical",
                    "description" to "Completed pro invitational showcasing verified leaderboard champions.",
                    "rules" to "Completed event archive.",
                    "entryRequirements" to "COD Mobile IGN",
                    "organizerName" to "FUTURES ESPORTS Official",
                    "prizePoolPoints" to 2000L,
                    "perKillPoints" to 10L,
                    "prizeDistribution" to listOf("1st: 1200 pts", "2nd: 500 pts", "3rd: 300 pts"),
                    "entryFeePoints" to 0L,
                    "monetaryEnabled" to false,
                    "tournamentType" to "SQUAD",
                    "perspective" to "FPP",
                    "mapName" to "Isolated",
                    "mode" to "BR Squad",
                    "totalSlots" to 64L,
                    "registeredCount" to 64L,
                    "startTimeMillis" to (now - 86_400_000L * 2),
                    "registrationDeadlineMillis" to (now - 86_400_000L * 3),
                    "status" to "COMPLETED",
                    "manualApproval" to false,
                    "featured" to false,
                    "published" to true,
                    "createdBy" to actorUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            tournaments.forEach { (id, data) ->
                batch.set(db.collection("tournaments").document(id), data)
            }

            batch.set(
                db.collection("announcements").document("ann_welcome_season1"),
                mapOf(
                    "title" to "Season 01 Championship Qualifiers Are Live!",
                    "body" to "Register your squad for PG SQUAD 1826 and earn verified ranking points. All entry fees remain Free / Non-Cash while competitive season rules are active.",
                    "category" to "TOURNAMENT",
                    "pinned" to true,
                    "published" to true,
                    "createdBy" to actorUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("announcements").document("ann_fair_play"),
                mapOf(
                    "title" to "Room Security & Score Verification Update",
                    "body" to "Match Room ID & Passwords remain encrypted until release time for eligible players only. Upload your post-match screenshot in My Matches for rapid admin verification.",
                    "category" to "UPDATE",
                    "pinned" to false,
                    "published" to true,
                    "createdBy" to actorUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("auditLogs").document("log_seed_${now}"),
                mapOf(
                    "actorUid" to actorUid,
                    "actorEmail" to actorEmail,
                    "action" to "SEED_CATALOG",
                    "targetCollection" to "tournaments",
                    "targetId" to "tour_pg_squad_1826",
                    "summary" to "Initialized official FUTURES ESPORTS games, tournaments, and announcements",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "tournaments")
            Result.failure(e)
        }
    }

    // --- OPEN PLAYER REGISTRATION & TEAM ALLOCATION ---

    fun observeTournamentPlayerRegistrations(tournamentId: String): Flow<List<PlayerRegistration>> =
        OpenRegistrationOps.observeTournamentPlayerRegistrations(db, auth, tournamentId)

    fun observeMyPlayerRegistrations(userId: String): Flow<List<PlayerRegistration>> =
        OpenRegistrationOps.observeMyPlayerRegistrations(db, auth, userId)

    fun observeAllPlayerRegistrationsAdmin(): Flow<List<PlayerRegistration>> =
        OpenRegistrationOps.observeAllPlayerRegistrationsAdmin(db, auth)

    fun observeAllocationsForTournament(tournamentId: String): Flow<List<PlayerAllocation>> =
        OpenRegistrationOps.observeAllocationsForTournament(db, auth, tournamentId)

    fun observeAllAllocationsAdmin(): Flow<List<PlayerAllocation>> =
        OpenRegistrationOps.observeAllAllocationsAdmin(db, auth)

    fun observeMyMatchAssignments(userId: String): Flow<List<MatchAssignment>> =
        OpenRegistrationOps.observeMyMatchAssignments(db, auth, userId)

    suspend fun registerOpenPlayer(
        tournament: Tournament,
        playerUsername: String,
        inGameName: String,
        inGameId: String
    ): Result<PlayerRegistration> =
        OpenRegistrationOps.registerOpenPlayer(db, auth, tournament, playerUsername, inGameName, inGameId)

    suspend fun cancelOpenRegistration(registrationId: String): Result<Unit> =
        OpenRegistrationOps.cancelOpenRegistration(db, auth, registrationId)

    suspend fun adminUpdatePlayerRegistrationStatus(reg: PlayerRegistration, newStatus: String): Result<Unit> =
        OpenRegistrationOps.adminUpdatePlayerRegistrationStatus(db, auth, reg, newStatus)

    suspend fun adminAssignDuoOrSquad(
        tournament: Tournament,
        existingAllocationId: String?,
        teamNumber: Long,
        teamName: String,
        selectedRegs: List<PlayerRegistration>,
        matchNumber: Long,
        existingMatchRoom: MatchRoom?
    ): Result<Unit> = OpenRegistrationOps.adminAssignDuoOrSquad(
        db, auth, tournament, existingAllocationId, teamNumber, teamName, selectedRegs, matchNumber, existingMatchRoom
    )

    suspend fun adminRemoveAllocation(allocation: PlayerAllocation): Result<Unit> =
        OpenRegistrationOps.adminRemoveAllocation(db, auth, allocation)

    // --- ADMIN UPLOAD RESULTS & PUBLISHED STANDINGS ---

    fun observeTournamentResultsAdmin(): Flow<List<TournamentResultEntry>> =
        AdminResultsOps.observeTournamentResultsAdmin(db, auth)

    fun observePublishedResults(): Flow<List<PublishedResult>> =
        AdminResultsOps.observePublishedResults(db, auth)

    fun observeResultAuditLogs(): Flow<List<ResultAuditLog>> =
        AdminResultsOps.observeResultAuditLogs(db, auth)

    suspend fun adminSaveTournamentResultDraft(
        existingResultId: String?,
        tournament: Tournament,
        matchNumber: Long,
        category: String,
        mapName: String,
        matchDateMillis: Long,
        playerUid: String,
        playerName: String,
        teamName: String,
        allocationId: String,
        inGameId: String,
        rank: Long,
        kills: Long,
        placementPointsOverride: Long?,
        killPointsOverride: Long?,
        screenshotData: String
    ): Result<TournamentResultEntry> = AdminResultsOps.adminSaveTournamentResultDraft(
        db = db,
        auth = auth,
        existingResultId = existingResultId,
        tournament = tournament,
        matchNumber = matchNumber,
        category = category,
        mapName = mapName,
        matchDateMillis = matchDateMillis,
        playerUid = playerUid,
        playerName = playerName,
        teamName = teamName,
        allocationId = allocationId,
        inGameId = inGameId,
        rank = rank,
        kills = kills,
        placementPointsOverride = placementPointsOverride,
        killPointsOverride = killPointsOverride,
        screenshotData = screenshotData
    )

    suspend fun adminPublishTournamentResults(entries: List<TournamentResultEntry>): Result<Int> =
        AdminResultsOps.adminPublishTournamentResults(db, auth, entries)

    suspend fun adminDeleteTournamentResult(entry: TournamentResultEntry): Result<Unit> =
        AdminResultsOps.adminDeleteTournamentResult(db, auth, entry)

    companion object {
        const val BOOTSTRAP_ADMIN_EMAIL = "piyushbhardwaj2522007@gmail.com"
    }
}
