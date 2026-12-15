package com.example.data.repository

import com.example.data.model.PublishedResult
import com.example.data.model.ResultAuditLog
import com.example.data.model.ScoringCalculator
import com.example.data.model.Tournament
import com.example.data.model.TournamentResultEntry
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

internal object AdminResultsOps {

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

    fun observeTournamentResultsAdmin(
        db: FirebaseFirestore,
        auth: FirebaseAuth
    ): Flow<List<TournamentResultEntry>> = flow {
        val uid = requireUid(auth)
        emitAll(
            db.collection("tournamentResults")
                .snapshots()
                .map { snap ->
                    snap.toObjects(TournamentResultEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<TournamentResultEntry> { it.updatedAt ?: Timestamp(0, 0) }
                                .thenBy { it.matchNumber }
                                .thenBy { it.rank }
                        )
                }
                .wrapFlow(auth, OperationType.LIST, "tournamentResults", uid)
        )
    }

    fun observePublishedResults(
        db: FirebaseFirestore,
        auth: FirebaseAuth
    ): Flow<List<PublishedResult>> = flow {
        val uid = requireUid(auth)
        emitAll(
            db.collection("publishedResults")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PublishedResult::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<PublishedResult> { it.matchDateMillis }
                                .thenBy { it.matchNumber }
                                .thenBy { it.rank }
                        )
                }
                .wrapFlow(auth, OperationType.LIST, "publishedResults", uid)
        )
    }

    fun observeResultAuditLogs(
        db: FirebaseFirestore,
        auth: FirebaseAuth
    ): Flow<List<ResultAuditLog>> = flow {
        val uid = requireUid(auth)
        emitAll(
            db.collection("resultAuditLogs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ResultAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapFlow(auth, OperationType.LIST, "resultAuditLogs", uid)
        )
    }

    suspend fun adminSaveTournamentResultDraft(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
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
    ): Result<TournamentResultEntry> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "admin@futuresesports.gg"
        val safeMatch = matchNumber.coerceIn(1L, 100L)
        val cleanName = playerName.trim()
        val cleanInGameId = inGameId.trim()
        val resultDocId = existingResultId?.takeIf { it.isNotBlank() }
            ?: ScoringCalculator.buildResultDocId(tournament.id, safeMatch, playerUid, cleanInGameId)

        return try {
            require(cleanName.length in 2..60) { "Player or team name must be 2 to 60 characters" }
            require(cleanInGameId.length in 2..50) { "BGMI Character ID (UID) must be 2 to 50 characters" }
            require(rank in 1L..100L) { "Rank / Position must be between 1 and 100" }
            require(kills in 0L..99L) { "Total kills must be between 0 and 99" }

            val placementPts = (placementPointsOverride ?: ScoringCalculator.placementPointsForRank(rank, tournament)).coerceAtLeast(0L)
            val killPts = (killPointsOverride ?: ScoringCalculator.killPointsForKills(kills, tournament.perKillPoints)).coerceAtLeast(0L)
            val totalPts = ScoringCalculator.totalPoints(placementPts, killPts)
            val cleanCategory = category.uppercase().takeIf { it in listOf("SOLO", "DUO", "SQUAD") } ?: tournament.tournamentType
            val cleanMap = mapName.trim().ifBlank { tournament.mapName }.take(50)
            val cleanTeamName = teamName.trim().take(60)
            val safeDateMillis = matchDateMillis.coerceAtLeast(1L)

            val resultRef = db.collection("tournamentResults").document(resultDocId)
            val existingSnap = resultRef.get().await()
            if (existingResultId.isNullOrBlank() && existingSnap.exists()) {
                return Result.failure(
                    IllegalStateException("Duplicate submission blocked: result already exists for $cleanInGameId in Match #$safeMatch. Edit the existing entry instead.")
                )
            }

            val currentStatus = existingSnap.getString("status") ?: "DRAFT"
            val summary = if (existingSnap.exists()) {
                "Edited Match #$safeMatch entry for $cleanName (#$rank, ${kills}K, ${totalPts}pts)"
            } else {
                "Saved Match #$safeMatch draft for $cleanName (#$rank, ${kills}K, ${totalPts}pts)"
            }

            val batch = db.batch()
            if (!existingSnap.exists()) {
                batch.set(
                    resultRef,
                    mapOf(
                        "tournamentId" to tournament.id,
                        "tournamentTitle" to tournament.title,
                        "gameName" to tournament.gameName,
                        "matchNumber" to safeMatch,
                        "category" to cleanCategory,
                        "mapName" to cleanMap,
                        "matchDateMillis" to safeDateMillis,
                        "playerUid" to playerUid.trim(),
                        "playerName" to cleanName,
                        "teamName" to cleanTeamName,
                        "allocationId" to allocationId.trim(),
                        "inGameId" to cleanInGameId,
                        "rank" to rank,
                        "kills" to kills,
                        "placementPoints" to placementPts,
                        "killPoints" to killPts,
                        "totalPoints" to totalPts,
                        "screenshotData" to screenshotData,
                        "status" to "DRAFT",
                        "uploadedBy" to actorUid,
                        "uploadedByEmail" to actorEmail,
                        "auditSummary" to summary.take(400),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    resultRef,
                    mapOf(
                        "matchNumber" to safeMatch,
                        "category" to cleanCategory,
                        "mapName" to cleanMap,
                        "matchDateMillis" to safeDateMillis,
                        "playerUid" to playerUid.trim(),
                        "playerName" to cleanName,
                        "teamName" to cleanTeamName,
                        "allocationId" to allocationId.trim(),
                        "inGameId" to cleanInGameId,
                        "rank" to rank,
                        "kills" to kills,
                        "placementPoints" to placementPts,
                        "killPoints" to killPts,
                        "totalPoints" to totalPts,
                        "screenshotData" to screenshotData,
                        "status" to currentStatus,
                        "uploadedBy" to actorUid,
                        "uploadedByEmail" to actorEmail,
                        "auditSummary" to summary.take(400),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.set(
                db.collection("resultAuditLogs").document("rlog_${UUID.randomUUID().toString().take(12)}"),
                mapOf(
                    "actorUid" to actorUid,
                    "actorEmail" to actorEmail,
                    "action" to if (existingSnap.exists()) "EDIT_RESULT" else "SAVE_DRAFT",
                    "tournamentId" to tournament.id,
                    "matchNumber" to safeMatch,
                    "resultId" to resultDocId,
                    "summary" to summary.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            Result.success(
                TournamentResultEntry(
                    id = resultDocId,
                    tournamentId = tournament.id,
                    tournamentTitle = tournament.title,
                    gameName = tournament.gameName,
                    matchNumber = safeMatch,
                    category = cleanCategory,
                    mapName = cleanMap,
                    matchDateMillis = safeDateMillis,
                    playerUid = playerUid.trim(),
                    playerName = cleanName,
                    teamName = cleanTeamName,
                    allocationId = allocationId.trim(),
                    inGameId = cleanInGameId,
                    rank = rank,
                    kills = kills,
                    placementPoints = placementPts,
                    killPoints = killPts,
                    totalPoints = totalPts,
                    screenshotData = screenshotData,
                    status = currentStatus,
                    uploadedBy = actorUid,
                    uploadedByEmail = actorEmail,
                    auditSummary = summary
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "tournamentResults/$resultDocId")
            Result.failure(e)
        }
    }

    suspend fun adminPublishTournamentResults(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        entries: List<TournamentResultEntry>
    ): Result<Int> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "admin@futuresesports.gg"
        if (entries.isEmpty()) return Result.failure(IllegalStateException("No results selected to publish"))

        return try {
            var publishedCount = 0
            for (entry in entries) {
                val resRef = db.collection("tournamentResults").document(entry.id)
                val pubRef = db.collection("publishedResults").document(entry.id)
                val logRef = db.collection("resultAuditLogs").document("rlog_${UUID.randomUUID().toString().take(12)}")
                val auditRef = db.collection("auditLogs").document("log_${UUID.randomUUID().toString().take(12)}")
                val notifRef = db.collection("notifications").document("notif_${UUID.randomUUID().toString().take(12)}")

                db.runTransaction { tx ->
                    val prevPub = tx.get(pubRef)
                    val wasPublished = prevPub.exists()
                    val oldTotal = if (wasPublished) (prevPub.getLong("totalPoints") ?: 0L) else 0L
                    val oldKills = if (wasPublished) (prevPub.getLong("kills") ?: 0L) else 0L
                    val oldRank = if (wasPublished) (prevPub.getLong("rank") ?: 99L) else 99L
                    val oldWin = if (wasPublished && oldRank == 1L) 1L else 0L

                    val newWin = if (entry.rank == 1L) 1L else 0L
                    val pointsDelta = entry.totalPoints - oldTotal
                    val killsDelta = entry.kills - oldKills
                    val winsDelta = newWin - oldWin
                    val matchesDelta = if (wasPublished) 0L else 1L

                    val userSnap = if (entry.playerUid.isNotBlank()) tx.get(db.collection("users").document(entry.playerUid)) else null
                    val lbSnap = if (entry.playerUid.isNotBlank()) tx.get(db.collection("leaderboards").document(entry.playerUid)) else null
                    val allocSnap = if (entry.allocationId.isNotBlank()) tx.get(db.collection("playerAllocations").document(entry.allocationId)) else null

                    val auditAction = if (wasPublished) "EDIT_RESULT" else "PUBLISH_RESULT"
                    val summary = "${if (wasPublished) "Republished" else "Published"} Match #${entry.matchNumber} result: #${entry.rank} ${entry.playerName} (${entry.kills}K, ${entry.totalPoints}pts)"

                    tx.update(
                        resRef,
                        mapOf(
                            "status" to "PUBLISHED",
                            "auditSummary" to summary.take(400),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )

                    if (!wasPublished) {
                        tx.set(
                            pubRef,
                            mapOf(
                                "tournamentId" to entry.tournamentId,
                                "tournamentTitle" to entry.tournamentTitle,
                                "gameName" to entry.gameName,
                                "matchNumber" to entry.matchNumber,
                                "category" to entry.category,
                                "mapName" to entry.mapName,
                                "matchDateMillis" to entry.matchDateMillis,
                                "playerUid" to entry.playerUid,
                                "playerName" to entry.playerName,
                                "teamName" to entry.teamName,
                                "allocationId" to entry.allocationId,
                                "inGameId" to entry.inGameId,
                                "rank" to entry.rank,
                                "kills" to entry.kills,
                                "placementPoints" to entry.placementPoints,
                                "killPoints" to entry.killPoints,
                                "totalPoints" to entry.totalPoints,
                                "screenshotData" to entry.screenshotData,
                                "publishedBy" to actorUid,
                                "publishedAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.update(
                            pubRef,
                            mapOf(
                                "category" to entry.category,
                                "mapName" to entry.mapName,
                                "matchDateMillis" to entry.matchDateMillis,
                                "playerName" to entry.playerName,
                                "teamName" to entry.teamName,
                                "allocationId" to entry.allocationId,
                                "inGameId" to entry.inGameId,
                                "rank" to entry.rank,
                                "kills" to entry.kills,
                                "placementPoints" to entry.placementPoints,
                                "killPoints" to entry.killPoints,
                                "totalPoints" to entry.totalPoints,
                                "screenshotData" to entry.screenshotData,
                                "publishedBy" to actorUid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }

                    if (userSnap != null && userSnap.exists()) {
                        val curMatches = ((userSnap.getLong("matchesPlayed") ?: 0L) + matchesDelta).coerceAtLeast(0L)
                        val curWins = ((userSnap.getLong("wins") ?: 0L) + winsDelta).coerceAtLeast(0L)
                        val curKills = ((userSnap.getLong("totalKills") ?: 0L) + killsDelta).coerceAtLeast(0L)
                        val curPoints = ((userSnap.getLong("rankingPoints") ?: 0L) + pointsDelta).coerceAtLeast(0L)
                        tx.update(
                            userSnap.reference,
                            mapOf(
                                "matchesPlayed" to curMatches,
                                "wins" to curWins,
                                "totalKills" to curKills,
                                "rankingPoints" to curPoints,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }

                    if (lbSnap != null && lbSnap.exists()) {
                        val curMatches = ((lbSnap.getLong("matchesPlayed") ?: 0L) + matchesDelta).coerceAtLeast(0L)
                        val curWins = ((lbSnap.getLong("wins") ?: 0L) + winsDelta).coerceAtLeast(0L)
                        val curKills = ((lbSnap.getLong("totalKills") ?: 0L) + killsDelta).coerceAtLeast(0L)
                        val curMatchPts = ((lbSnap.getLong("matchPoints") ?: 0L) + pointsDelta).coerceAtLeast(0L)
                        val curTourPts = ((lbSnap.getLong("tournamentPoints") ?: 0L) + pointsDelta).coerceAtLeast(0L)
                        tx.update(
                            lbSnap.reference,
                            mapOf(
                                "matchesPlayed" to curMatches,
                                "wins" to curWins,
                                "totalKills" to curKills,
                                "matchPoints" to curMatchPts,
                                "tournamentPoints" to curTourPts,
                                "recentForm" to "#${entry.rank} - ${entry.kills}K (${entry.totalPoints}pts)",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }

                    if (allocSnap != null && allocSnap.exists()) {
                        val curMatches = ((allocSnap.getLong("matchesPlayed") ?: 0L) + matchesDelta).coerceAtLeast(0L)
                        val curWins = ((allocSnap.getLong("wins") ?: 0L) + winsDelta).coerceAtLeast(0L)
                        val curKills = ((allocSnap.getLong("totalKills") ?: 0L) + killsDelta).coerceAtLeast(0L)
                        val curPts = ((allocSnap.getLong("tournamentPoints") ?: 0L) + pointsDelta).coerceAtLeast(0L)
                        tx.update(
                            allocSnap.reference,
                            mapOf(
                                "matchesPlayed" to curMatches,
                                "wins" to curWins,
                                "totalKills" to curKills,
                                "tournamentPoints" to curPts,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }

                    if (entry.playerUid.isNotBlank()) {
                        tx.set(
                            notifRef,
                            mapOf(
                                "userId" to entry.playerUid,
                                "title" to "Match #${entry.matchNumber} Results Published",
                                "message" to "${entry.tournamentTitle}: Rank #${entry.rank}, ${entry.kills} Kills, ${entry.totalPoints} Total Points.",
                                "type" to "RESULT",
                                "relatedId" to entry.tournamentId,
                                "readFlag" to false,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }

                    tx.set(
                        logRef,
                        mapOf(
                            "actorUid" to actorUid,
                            "actorEmail" to actorEmail,
                            "action" to auditAction,
                            "tournamentId" to entry.tournamentId,
                            "matchNumber" to entry.matchNumber,
                            "resultId" to entry.id,
                            "summary" to summary.take(500),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        auditRef,
                        mapOf(
                            "actorUid" to actorUid,
                            "actorEmail" to actorEmail,
                            "action" to auditAction,
                            "targetCollection" to "publishedResults",
                            "targetId" to entry.id,
                            "summary" to summary.take(500),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }.await()
                publishedCount++
            }
            Result.success(publishedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "publishedResults")
            Result.failure(e)
        }
    }

    suspend fun adminDeleteTournamentResult(
        db: FirebaseFirestore,
        auth: FirebaseAuth,
        entry: TournamentResultEntry
    ): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "admin@futuresesports.gg"
        return try {
            val resRef = db.collection("tournamentResults").document(entry.id)
            val pubRef = db.collection("publishedResults").document(entry.id)
            val logRef = db.collection("resultAuditLogs").document("rlog_${UUID.randomUUID().toString().take(12)}")
            val auditRef = db.collection("auditLogs").document("log_${UUID.randomUUID().toString().take(12)}")

            db.runTransaction { tx ->
                val pubSnap = tx.get(pubRef)
                val wasPublished = pubSnap.exists()
                val oldTotal = if (wasPublished) (pubSnap.getLong("totalPoints") ?: 0L) else 0L
                val oldKills = if (wasPublished) (pubSnap.getLong("kills") ?: 0L) else 0L
                val oldWin = if (wasPublished && (pubSnap.getLong("rank") ?: 99L) == 1L) 1L else 0L

                val userSnap = if (wasPublished && entry.playerUid.isNotBlank()) tx.get(db.collection("users").document(entry.playerUid)) else null
                val lbSnap = if (wasPublished && entry.playerUid.isNotBlank()) tx.get(db.collection("leaderboards").document(entry.playerUid)) else null
                val allocSnap = if (wasPublished && entry.allocationId.isNotBlank()) tx.get(db.collection("playerAllocations").document(entry.allocationId)) else null

                if (userSnap != null && userSnap.exists()) {
                    tx.update(
                        userSnap.reference,
                        mapOf(
                            "matchesPlayed" to ((userSnap.getLong("matchesPlayed") ?: 0L) - 1L).coerceAtLeast(0L),
                            "wins" to ((userSnap.getLong("wins") ?: 0L) - oldWin).coerceAtLeast(0L),
                            "totalKills" to ((userSnap.getLong("totalKills") ?: 0L) - oldKills).coerceAtLeast(0L),
                            "rankingPoints" to ((userSnap.getLong("rankingPoints") ?: 0L) - oldTotal).coerceAtLeast(0L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (lbSnap != null && lbSnap.exists()) {
                    tx.update(
                        lbSnap.reference,
                        mapOf(
                            "matchesPlayed" to ((lbSnap.getLong("matchesPlayed") ?: 0L) - 1L).coerceAtLeast(0L),
                            "wins" to ((lbSnap.getLong("wins") ?: 0L) - oldWin).coerceAtLeast(0L),
                            "totalKills" to ((lbSnap.getLong("totalKills") ?: 0L) - oldKills).coerceAtLeast(0L),
                            "matchPoints" to ((lbSnap.getLong("matchPoints") ?: 0L) - oldTotal).coerceAtLeast(0L),
                            "tournamentPoints" to ((lbSnap.getLong("tournamentPoints") ?: 0L) - oldTotal).coerceAtLeast(0L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (allocSnap != null && allocSnap.exists()) {
                    tx.update(
                        allocSnap.reference,
                        mapOf(
                            "matchesPlayed" to ((allocSnap.getLong("matchesPlayed") ?: 0L) - 1L).coerceAtLeast(0L),
                            "wins" to ((allocSnap.getLong("wins") ?: 0L) - oldWin).coerceAtLeast(0L),
                            "totalKills" to ((allocSnap.getLong("totalKills") ?: 0L) - oldKills).coerceAtLeast(0L),
                            "tournamentPoints" to ((allocSnap.getLong("tournamentPoints") ?: 0L) - oldTotal).coerceAtLeast(0L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.delete(resRef)
                if (wasPublished) tx.delete(pubRef)

                val summary = "Deleted Match #${entry.matchNumber} result for ${entry.playerName} (${entry.inGameId})"
                tx.set(
                    logRef,
                    mapOf(
                        "actorUid" to actorUid,
                        "actorEmail" to actorEmail,
                        "action" to "DELETE_RESULT",
                        "tournamentId" to entry.tournamentId,
                        "matchNumber" to entry.matchNumber,
                        "resultId" to entry.id,
                        "summary" to summary.take(500),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    auditRef,
                    mapOf(
                        "actorUid" to actorUid,
                        "actorEmail" to actorEmail,
                        "action" to "DELETE_RESULT",
                        "targetCollection" to "tournamentResults",
                        "targetId" to entry.id,
                        "summary" to summary.take(500),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "tournamentResults/${entry.id}")
            Result.failure(e)
        }
    }
}
