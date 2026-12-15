package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TournamentType(val label: String, val requiredPlayers: Int) {
    SOLO("Solo", 1),
    DUO("Duo", 2),
    SQUAD("Squad", 4);

    companion object {
        fun fromRaw(raw: String): TournamentType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SQUAD
    }
}

enum class TournamentPerspective(val label: String) {
    TPP("TPP"),
    FPP("FPP");

    companion object {
        fun fromRaw(raw: String): TournamentPerspective =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TPP
    }
}

enum class TournamentStatus(val displayLabel: String) {
    OPEN("Registration Open"),
    ALMOST_FULL("Almost Full"),
    CLOSED("Registration Closed"),
    LIVE("Live"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String): TournamentStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

enum class RegistrationStatus(val displayLabel: String) {
    PENDING("Pending Approval"),
    APPROVED("Confirmed"),
    REJECTED("Rejected"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String): RegistrationStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class MatchStatus(val displayLabel: String) {
    SCHEDULED("Scheduled"),
    ROOM_READY("Room Ready"),
    LIVE("Live Match"),
    COMPLETED("Completed");

    companion object {
        fun fromRaw(raw: String): MatchStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SCHEDULED
    }
}

enum class ResultStatus(val displayLabel: String) {
    PENDING("Under Review"),
    APPROVED("Verified"),
    REJECTED("Rejected"),
    DISPUTED("Disputed");

    companion object {
        fun fromRaw(raw: String): ResultStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val username: String = "",
    val email: String = "",
    val mobileNumber: String = "",
    val dateOfBirth: String = "",
    val avatarKey: String = "avatar_cyber",
    val avatarData: String = "",
    val gamingIds: Map<String, String> = emptyMap(),
    val tournamentsJoined: Long = 0L,
    val matchesPlayed: Long = 0L,
    val wins: Long = 0L,
    val totalKills: Long = 0L,
    val rankingPoints: Long = 0L,
    val achievements: List<String> = emptyList(),
    val rememberQuickLogin: Boolean = true,
    val status: String = "active",
    val role: String = "player",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Game(
    @DocumentId val id: String = "",
    val name: String = "",
    val shortCode: String = "",
    val genre: String = "",
    val bannerKey: String = "banner_battle_royale",
    val maps: List<String> = emptyList(),
    val modes: List<String> = emptyList(),
    val active: Boolean = true,
    val popularityOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Tournament(
    @DocumentId val id: String = "",
    val title: String = "",
    val tournamentCode: String = "",
    val gameId: String = "",
    val gameName: String = "",
    val bannerKey: String = "banner_battle_royale",
    val description: String = "",
    val rules: String = "",
    val entryRequirements: String = "Registered platform account & valid In-Game ID",
    val organizerName: String = "FUTURES ESPORTS Official",
    val prizePoolPoints: Long = 0L,
    val perKillPoints: Long = 0L,
    val placementPointsMap: Map<String, Long> = emptyMap(),
    val prizeDistribution: List<String> = emptyList(),
    val entryFeePoints: Long = 0L,
    val monetaryEnabled: Boolean = false,
    val tournamentType: String = "SQUAD",
    val perspective: String = "TPP",
    val mapName: String = "Erangel",
    val mode: String = "Classic",
    val totalSlots: Long = 100L,
    val registeredCount: Long = 0L,
    val startTimeMillis: Long = 0L,
    val registrationDeadlineMillis: Long = 0L,
    val status: String = "OPEN",
    val manualApproval: Boolean = false,
    val featured: Boolean = false,
    val published: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val remainingSlots: Long
        get() = (totalSlots - registeredCount).coerceAtLeast(0L)

    val fillProgress: Float
        get() = if (totalSlots <= 0L) 0f else (registeredCount.toFloat() / totalSlots.toFloat()).coerceIn(0f, 1f)

    val parsedType: TournamentType
        get() = TournamentType.fromRaw(tournamentType)

    val parsedPerspective: TournamentPerspective
        get() = TournamentPerspective.fromRaw(perspective)

    val parsedStatus: TournamentStatus
        get() = TournamentStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class Registration(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val tournamentTitle: String = "",
    val gameName: String = "",
    val userId: String = "",
    val playerUsername: String = "",
    val inGameName: String = "",
    val inGameId: String = "",
    val tournamentType: String = "SQUAD",
    val teamId: String = "",
    val teamName: String = "",
    val squadMembers: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val slotNumber: Long = 1L,
    val status: String = "PENDING",
    val startTimeMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: RegistrationStatus
        get() = RegistrationStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class Team(
    @DocumentId val id: String = "",
    val name: String = "",
    val tag: String = "",
    val description: String = "",
    val logoKey: String = "avatar_cyber",
    val logoData: String = "",
    val captainUid: String = "",
    val captainName: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: List<String> = emptyList(),
    val invitedUids: List<String> = emptyList(),
    val wins: Long = 0L,
    val totalKills: Long = 0L,
    val tournamentPoints: Long = 0L,
    val matchesPlayed: Long = 0L,
    val publicVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchRoom(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val tournamentTitle: String = "",
    val gameName: String = "",
    val mapName: String = "",
    val perspective: String = "TPP",
    val matchNumber: Long = 1L,
    val credentialsReleased: Boolean = false,
    val credentialsReleaseTimeMillis: Long = 0L,
    val matchStartTimeMillis: Long = 0L,
    val status: String = "SCHEDULED",
    val eligibleUids: List<String> = emptyList(),
    val registeredTeamNames: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: MatchStatus
        get() = MatchStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class MatchCredentials(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val roomPassword: String = "",
    val eligibleUids: List<String> = emptyList(),
    val releaseTimeMillis: Long = 0L,
    val released: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchResult(
    @DocumentId val id: String = "",
    val matchId: String = "",
    val tournamentId: String = "",
    val tournamentTitle: String = "",
    val gameName: String = "",
    val userId: String = "",
    val playerUsername: String = "",
    val teamId: String = "",
    val teamName: String = "",
    val placement: Long = 1L,
    val kills: Long = 0L,
    val calculatedPoints: Long = 0L,
    val screenshotData: String = "",
    val status: String = "PENDING",
    val adminNotes: String = "",
    val disputeReason: String = "",
    val verifiedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: ResultStatus
        get() = ResultStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val fullName: String = "",
    val avatarKey: String = "avatar_cyber",
    val primaryGame: String = "BGMI",
    val wins: Long = 0L,
    val totalKills: Long = 0L,
    val matchPoints: Long = 0L,
    val tournamentPoints: Long = 0L,
    val matchesPlayed: Long = 0L,
    val recentForm: String = "Ready to compete",
    val publicVisible: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = "ANNOUNCEMENT",
    val relatedId: String = "",
    val readFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "UPDATE",
    val pinned: Boolean = false,
    val published: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetCollection: String = "",
    val targetId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlayerRegistration(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val tournamentTitle: String = "",
    val gameName: String = "",
    val userId: String = "",
    val playerUsername: String = "",
    val inGameName: String = "",
    val inGameId: String = "",
    val tournamentType: String = "SQUAD",
    val slotNumber: Long = 1L,
    val allocationId: String = "",
    val assignedTeamNumber: Long = 0L,
    val assignedTeamName: String = "",
    val status: String = "PENDING",
    val startTimeMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: RegistrationStatus
        get() = RegistrationStatus.fromRaw(status)

    val allocatedFlag: Boolean
        get() = allocationId.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class PlayerAllocation(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val tournamentTitle: String = "",
    val gameName: String = "",
    val tournamentType: String = "SQUAD",
    val matchNumber: Long = 1L,
    val teamNumber: Long = 1L,
    val teamName: String = "",
    val playerUids: List<String> = emptyList(),
    val playerSummaries: List<String> = emptyList(),
    val wins: Long = 0L,
    val totalKills: Long = 0L,
    val tournamentPoints: Long = 0L,
    val matchesPlayed: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchAssignment(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val tournamentTitle: String = "",
    val gameName: String = "",
    val tournamentType: String = "SQUAD",
    val matchId: String = "",
    val matchNumber: Long = 1L,
    val mapName: String = "Erangel",
    val matchStartTimeMillis: Long = 0L,
    val userId: String = "",
    val playerUsername: String = "",
    val inGameName: String = "",
    val inGameId: String = "",
    val allocationId: String = "",
    val teamNumber: Long = 0L,
    val teamName: String = "",
    val teammateUids: List<String> = emptyList(),
    val teammateLabels: List<String> = emptyList(),
    val status: String = "ASSIGNED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TournamentResultEntry(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val tournamentTitle: String = "",
    val gameName: String = "",
    val matchNumber: Long = 1L,
    val category: String = "SQUAD",
    val mapName: String = "Erangel",
    val matchDateMillis: Long = 0L,
    val playerUid: String = "",
    val playerName: String = "",
    val teamName: String = "",
    val allocationId: String = "",
    val inGameId: String = "",
    val rank: Long = 1L,
    val kills: Long = 0L,
    val placementPoints: Long = 0L,
    val killPoints: Long = 0L,
    val totalPoints: Long = 0L,
    val screenshotData: String = "",
    val status: String = "DRAFT",
    val uploadedBy: String = "",
    val uploadedByEmail: String = "",
    val auditSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublishedResult(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val tournamentTitle: String = "",
    val gameName: String = "",
    val matchNumber: Long = 1L,
    val category: String = "SQUAD",
    val mapName: String = "Erangel",
    val matchDateMillis: Long = 0L,
    val playerUid: String = "",
    val playerName: String = "",
    val teamName: String = "",
    val allocationId: String = "",
    val inGameId: String = "",
    val rank: Long = 1L,
    val kills: Long = 0L,
    val placementPoints: Long = 0L,
    val killPoints: Long = 0L,
    val totalPoints: Long = 0L,
    val screenshotData: String = "",
    val publishedBy: String = "",
    @ServerTimestamp val publishedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ResultAuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val tournamentId: String = "",
    val matchNumber: Long = 1L,
    val resultId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

object ScoringCalculator {
    val DEFAULT_BGMI_PLACEMENT_POINTS: Map<Int, Long> = mapOf(
        1 to 15L,
        2 to 12L,
        3 to 10L,
        4 to 8L,
        5 to 6L,
        6 to 4L,
        7 to 2L,
        8 to 1L,
        9 to 1L,
        10 to 1L,
        11 to 1L,
        12 to 1L
    )

    fun placementPointsForRank(rank: Long, tournament: Tournament? = null): Long {
        val custom = tournament?.placementPointsMap?.get(rank.toString())
        if (custom != null) return custom.coerceAtLeast(0L)
        return DEFAULT_BGMI_PLACEMENT_POINTS[rank.toInt()] ?: 0L
    }

    fun killPointsForKills(kills: Long, perKillPoints: Long): Long {
        val safeKills = kills.coerceAtLeast(0L)
        val safePerKill = perKillPoints.coerceAtLeast(0L)
        return safeKills * safePerKill
    }

    fun totalPoints(placementPoints: Long, killPoints: Long): Long =
        placementPoints.coerceAtLeast(0L) + killPoints.coerceAtLeast(0L)

    fun buildResultDocId(
        tournamentId: String,
        matchNumber: Long,
        playerUid: String,
        inGameId: String
    ): String {
        val rawKey = playerUid.ifBlank { inGameId }.ifBlank { "entry" }
        val cleanTour = tournamentId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40)
        val cleanKey = rawKey.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(50)
        return "tr_${cleanTour}_m${matchNumber}_$cleanKey"
    }

    fun canManageAllocations(tournament: Tournament, nowMillis: Long = System.currentTimeMillis()): Boolean =
        tournament.registrationDeadlineMillis <= 0L || nowMillis <= tournament.registrationDeadlineMillis
}
