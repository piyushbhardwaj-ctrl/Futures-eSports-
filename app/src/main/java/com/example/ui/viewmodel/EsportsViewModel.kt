package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.EsportsRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class EsportsViewModel(
    private val repository: EsportsRepository,
    val currentUserId: String
) : ViewModel() {

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _credentialsCache = MutableStateFlow<Map<String, Result<MatchCredentials>>>(emptyMap())
    val credentialsCache: StateFlow<Map<String, Result<MatchCredentials>>> = _credentialsCache.asStateFlow()

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiStateFlow("profile")

    val games: StateFlow<UiState<List<Game>>> =
        repository.observeGames().toUiStateFlow("games")

    val tournaments: StateFlow<UiState<List<Tournament>>> =
        repository.observeTournaments().toUiStateFlow("tournaments")

    val announcements: StateFlow<UiState<List<Announcement>>> =
        repository.observeAnnouncements().toUiStateFlow("announcements")

    val myRegistrations: StateFlow<UiState<List<Registration>>> =
        repository.observeMyRegistrations(currentUserId).toUiStateFlow("registrations")

    val myPlayerRegistrations: StateFlow<UiState<List<PlayerRegistration>>> =
        repository.observeMyPlayerRegistrations(currentUserId).toUiStateFlow("playerRegistrations")

    val myMatchAssignments: StateFlow<UiState<List<MatchAssignment>>> =
        repository.observeMyMatchAssignments(currentUserId).toUiStateFlow("matchAssignments")

    val publishedResults: StateFlow<UiState<List<PublishedResult>>> =
        repository.observePublishedResults().toUiStateFlow("publishedResults")

    private val _selectedTournamentId = MutableStateFlow<String?>(null)

    val selectedTournamentPlayers: StateFlow<UiState<List<PlayerRegistration>>> = _selectedTournamentId
        .flatMapLatest { tourId ->
            if (tourId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else repository.observeTournamentPlayerRegistrations(tourId)
                .map<List<PlayerRegistration>, UiState<List<PlayerRegistration>>> { UiState.Success(it) }
        }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).message ?: "Failed to load tournament players"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val selectedTournamentAllocations: StateFlow<UiState<List<PlayerAllocation>>> = _selectedTournamentId
        .flatMapLatest { tourId ->
            if (tourId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else repository.observeAllocationsForTournament(tourId)
                .map<List<PlayerAllocation>, UiState<List<PlayerAllocation>>> { UiState.Success(it) }
        }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).message ?: "Failed to load allocations"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val publicTeams: StateFlow<UiState<List<Team>>> =
        repository.observePublicTeams().toUiStateFlow("teams")

    val myTeams: StateFlow<UiState<List<Team>>> =
        repository.observeMyTeams(currentUserId).toUiStateFlow("myTeams")

    val teamInvites: StateFlow<UiState<List<Team>>> =
        repository.observeTeamInvites(currentUserId).toUiStateFlow("teamInvites")

    val myMatches: StateFlow<UiState<List<MatchRoom>>> =
        repository.observeMyMatches(currentUserId).toUiStateFlow("matches")

    val myMatchResults: StateFlow<UiState<List<MatchResult>>> =
        repository.observeMyMatchResults(currentUserId).toUiStateFlow("matchResults")

    val leaderboard: StateFlow<UiState<List<LeaderboardEntry>>> =
        repository.observeLeaderboard().toUiStateFlow("leaderboard")

    val notifications: StateFlow<UiState<List<AppNotification>>> =
        repository.observeMyNotifications(currentUserId).toUiStateFlow("notifications")

    // Admin-only streams gated behind isAdmin == true so non-admin users never trigger admin-only list queries
    val adminUsers: StateFlow<UiState<List<UserProfile>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllUsersAdmin().map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).message ?: "Failed to load users"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val adminTournaments: StateFlow<UiState<List<Tournament>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllTournamentsAdmin().map<List<Tournament>, UiState<List<Tournament>>> { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).message ?: "Failed to load admin tournaments"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val adminRegistrations: StateFlow<UiState<List<Registration>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllRegistrationsAdmin().map<List<Registration>, UiState<List<Registration>>> { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).message ?: "Failed to load registrations"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val adminMatches: StateFlow<UiState<List<MatchRoom>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllMatchesAdmin().map<List<MatchRoom>, UiState<List<MatchRoom>>> { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).message ?: "Failed to load matches"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val adminMatchResults: StateFlow<UiState<List<MatchResult>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllMatchResultsAdmin().map<List<MatchResult>, UiState<List<MatchResult>>> { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).message ?: "Failed to load results"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val adminAuditLogs: StateFlow<UiState<List<AuditLog>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAuditLogs().map<List<AuditLog>, UiState<List<AuditLog>>> { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).message ?: "Failed to load audit logs"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val adminPlayerRegistrations: StateFlow<UiState<List<PlayerRegistration>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllPlayerRegistrationsAdmin().map<List<PlayerRegistration>, UiState<List<PlayerRegistration>>> { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).message ?: "Failed to load open registrations"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val adminPlayerAllocations: StateFlow<UiState<List<PlayerAllocation>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllAllocationsAdmin().map<List<PlayerAllocation>, UiState<List<PlayerAllocation>>> { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).message ?: "Failed to load player allocations"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val adminTournamentResults: StateFlow<UiState<List<TournamentResultEntry>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeTournamentResultsAdmin().map<List<TournamentResultEntry>, UiState<List<TournamentResultEntry>>> { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).message ?: "Failed to load tournament results"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val adminResultAuditLogs: StateFlow<UiState<List<ResultAuditLog>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeResultAuditLogs().map<List<ResultAuditLog>, UiState<List<ResultAuditLog>>> { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).message ?: "Failed to load result audit logs"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    init {
        viewModelScope.launch {
            val admin = repository.checkIsAdmin(currentUserId)
            _isAdmin.value = admin
            if (admin) {
                repository.seedOfficialCatalogIfEmpty()
            }
        }
    }

    fun selectTournamentForDetail(tournamentId: String) {
        if (_selectedTournamentId.value != tournamentId) {
            _selectedTournamentId.value = tournamentId
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun createUserProfile(
        fullName: String,
        username: String,
        mobileNumber: String,
        dateOfBirth: String,
        avatarKey: String,
        avatarData: String,
        gamingIds: Map<String, String>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createUserProfile(
                fullName = fullName,
                username = username,
                mobileNumber = mobileNumber,
                dateOfBirth = dateOfBirth,
                avatarKey = avatarKey,
                avatarData = avatarData,
                gamingIds = gamingIds,
                rememberQuickLogin = true
            )
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Welcome to FUTURES ESPORTS!" },
                onFailure = { it.localizedMessage ?: "Failed to create profile" }
            )
        }
    }

    fun updateUserProfile(
        fullName: String,
        username: String,
        mobileNumber: String,
        dateOfBirth: String,
        avatarKey: String,
        avatarData: String,
        gamingIds: Map<String, String>,
        rememberQuickLogin: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateUserProfile(
                fullName, username, mobileNumber, dateOfBirth, avatarKey, avatarData, gamingIds, rememberQuickLogin
            )
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Profile updated successfully" },
                onFailure = { it.localizedMessage ?: "Failed to update profile" }
            )
        }
    }

    fun registerForTournament(
        tournament: Tournament,
        playerUsername: String,
        inGameName: String,
        inGameId: String,
        team: Team?,
        squadMembers: List<String>,
        memberUids: List<String>,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.registerForTournament(
                tournament, playerUsername, inGameName, inGameId, team, squadMembers, memberUids
            )
            _isBusy.value = false
            res.fold(
                onSuccess = { reg ->
                    _actionMessage.value = "Registered! Slot #${reg.slotNumber} (${reg.parsedStatus.displayLabel})"
                    onSuccess()
                },
                onFailure = {
                    _actionMessage.value = it.localizedMessage ?: "Registration failed"
                }
            )
        }
    }

    fun registerOpenPlayer(
        tournament: Tournament,
        playerUsername: String,
        inGameName: String,
        inGameId: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.registerOpenPlayer(
                tournament = tournament,
                playerUsername = playerUsername,
                inGameName = inGameName,
                inGameId = inGameId
            )
            _isBusy.value = false
            res.fold(
                onSuccess = { reg ->
                    _actionMessage.value = "Registered! Slot #${reg.slotNumber} (${reg.parsedStatus.displayLabel})"
                    onSuccess()
                },
                onFailure = {
                    _actionMessage.value = it.localizedMessage ?: "Registration failed"
                }
            )
        }
    }

    fun cancelRegistration(registrationId: String) {
        viewModelScope.launch {
            val res = repository.cancelRegistration(registrationId)
            _actionMessage.value = res.fold(
                onSuccess = { "Registration cancelled" },
                onFailure = { it.localizedMessage ?: "Failed to cancel registration" }
            )
        }
    }

    fun cancelOpenRegistration(registrationId: String) {
        viewModelScope.launch {
            val res = repository.cancelOpenRegistration(registrationId)
            _actionMessage.value = res.fold(
                onSuccess = { "Registration cancelled" },
                onFailure = { it.localizedMessage ?: "Failed to cancel registration" }
            )
        }
    }

    fun createTeam(name: String, tag: String, description: String, captainName: String, logoData: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createTeam(name, tag, description, captainName, "avatar_cyber", logoData)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Team [$tag] $name created!" },
                onFailure = { it.localizedMessage ?: "Failed to create team" }
            )
        }
    }

    fun invitePlayerToTeam(team: Team, targetUid: String, targetUsername: String) {
        viewModelScope.launch {
            val res = repository.invitePlayerToTeam(team, targetUid, targetUsername)
            _actionMessage.value = res.fold(
                onSuccess = { "Invited $targetUsername to ${team.name}" },
                onFailure = { it.localizedMessage ?: "Invite failed" }
            )
        }
    }

    fun respondToTeamInvite(team: Team, playerName: String, accept: Boolean) {
        viewModelScope.launch {
            val res = repository.respondToTeamInvite(team, playerName, accept)
            _actionMessage.value = res.fold(
                onSuccess = { if (accept) "Joined ${team.name}!" else "Declined invitation" },
                onFailure = { it.localizedMessage ?: "Failed to update invite" }
            )
        }
    }

    fun removeTeamMember(team: Team, targetUid: String, targetName: String) {
        viewModelScope.launch {
            val res = repository.removeTeamMember(team, targetUid, targetName)
            _actionMessage.value = res.fold(
                onSuccess = { "Removed $targetName from roster" },
                onFailure = { it.localizedMessage ?: "Failed to remove member" }
            )
        }
    }

    fun deleteTeam(teamId: String) {
        viewModelScope.launch {
            val res = repository.deleteTeam(teamId)
            _actionMessage.value = res.fold(
                onSuccess = { "Team disbanded" },
                onFailure = { it.localizedMessage ?: "Failed to delete team" }
            )
        }
    }

    fun loadMatchCredentials(matchId: String) {
        viewModelScope.launch {
            val res = repository.fetchMatchCredentials(matchId)
            _credentialsCache.value = _credentialsCache.value + (matchId to res)
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Room credentials are still locked."
            }
        }
    }

    fun submitMatchResult(
        match: MatchRoom,
        playerUsername: String,
        teamId: String,
        teamName: String,
        placement: Long,
        kills: Long,
        screenshotData: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitMatchResult(
                match, playerUsername, teamId, teamName, placement, kills, screenshotData
            )
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    _actionMessage.value = "Match result submitted for admin verification!"
                    onSuccess()
                },
                onFailure = {
                    _actionMessage.value = it.localizedMessage ?: "Failed to submit result"
                }
            )
        }
    }

    fun disputeMatchResult(resultId: String, reason: String) {
        viewModelScope.launch {
            val res = repository.disputeMatchResult(resultId, reason)
            _actionMessage.value = res.fold(
                onSuccess = { "Dispute submitted to tournament admins" },
                onFailure = { it.localizedMessage ?: "Failed to submit dispute" }
            )
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun markAllNotificationsRead(list: List<AppNotification>) {
        viewModelScope.launch {
            repository.markAllNotificationsRead(list)
        }
    }

    // --- ADMIN ACTIONS ---

    fun seedCatalog() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.seedOfficialCatalogIfEmpty()
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Official FUTURES ESPORTS catalog ready" },
                onFailure = { it.localizedMessage ?: "Seeding failed" }
            )
        }
    }

    fun adminSaveTournament(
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
        published: Boolean,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminSaveTournament(
                existingId, title, tournamentCode, gameId, gameName, bannerKey, description, rules,
                entryRequirements, prizePoolPoints, perKillPoints, prizeDistribution, tournamentType,
                perspective, mapName, mode, totalSlots, startTimeMillis, registrationDeadlineMillis,
                status, manualApproval, featured, published
            )
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    _actionMessage.value = "Tournament saved"
                    onDone()
                },
                onFailure = { _actionMessage.value = it.localizedMessage ?: "Failed to save tournament" }
            )
        }
    }

    fun adminDeleteTournament(tournament: Tournament) {
        viewModelScope.launch {
            val res = repository.adminDeleteTournament(tournament)
            _actionMessage.value = res.fold(
                onSuccess = { "Tournament deleted" },
                onFailure = { it.localizedMessage ?: "Delete failed" }
            )
        }
    }

    fun adminReviewRegistration(reg: Registration, status: String) {
        viewModelScope.launch {
            val res = repository.adminUpdateRegistrationStatus(reg, status)
            _actionMessage.value = res.fold(
                onSuccess = { "Registration marked $status" },
                onFailure = { it.localizedMessage ?: "Update failed" }
            )
        }
    }

    fun adminSaveMatchRoom(
        existingMatchId: String?,
        tournament: Tournament,
        matchNumber: Long,
        roomId: String,
        roomPassword: String,
        releaseTimeMillis: Long,
        releasedNow: Boolean,
        status: String,
        eligibleUids: List<String>,
        registeredTeamNames: List<String>,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminCreateOrUpdateMatchRoom(
                existingMatchId, tournament, matchNumber, roomId, roomPassword,
                releaseTimeMillis, releasedNow, status, eligibleUids, registeredTeamNames
            )
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    _actionMessage.value = "Match Room saved"
                    onDone()
                },
                onFailure = { _actionMessage.value = it.localizedMessage ?: "Failed to save match room" }
            )
        }
    }

    fun adminVerifyResult(
        result: MatchResult,
        approve: Boolean,
        placement: Long,
        kills: Long,
        awardedPoints: Long,
        notes: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminVerifyMatchResult(result, approve, placement, kills, awardedPoints, notes)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { if (approve) "Result verified & leaderboard updated" else "Submission rejected" },
                onFailure = { it.localizedMessage ?: "Verification failed" }
            )
        }
    }

    fun adminUpdateUserStatus(user: UserProfile, suspended: Boolean, makeAdmin: Boolean) {
        viewModelScope.launch {
            val res = repository.adminSetUserAccountStatus(user, suspended, makeAdmin)
            _actionMessage.value = res.fold(
                onSuccess = { "Updated ${user.username}" },
                onFailure = { it.localizedMessage ?: "User update failed" }
            )
        }
    }

    fun adminPublishAnnouncement(title: String, body: String, category: String, pinned: Boolean) {
        viewModelScope.launch {
            val res = repository.adminPublishAnnouncement(title, body, category, pinned)
            _actionMessage.value = res.fold(
                onSuccess = { "Announcement published" },
                onFailure = { it.localizedMessage ?: "Publish failed" }
            )
        }
    }

    fun adminReviewOpenRegistration(reg: PlayerRegistration, status: String) {
        viewModelScope.launch {
            val res = repository.adminUpdatePlayerRegistrationStatus(reg, status)
            _actionMessage.value = res.fold(
                onSuccess = { "Open entry marked $status" },
                onFailure = { it.localizedMessage ?: "Update failed" }
            )
        }
    }

    fun adminAssignDuoOrSquad(
        tournament: Tournament,
        existingAllocationId: String?,
        teamNumber: Long,
        teamName: String,
        selectedRegs: List<PlayerRegistration>,
        matchNumber: Long,
        existingMatchRoom: MatchRoom?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminAssignDuoOrSquad(
                tournament, existingAllocationId, teamNumber, teamName, selectedRegs, matchNumber, existingMatchRoom
            )
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    _actionMessage.value = "Assigned ${selectedRegs.size} players to Team #$teamNumber"
                    onDone()
                },
                onFailure = {
                    _actionMessage.value = it.localizedMessage ?: "Allocation failed"
                }
            )
        }
    }

    fun adminRemoveAllocation(allocation: PlayerAllocation) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminRemoveAllocation(allocation)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Removed team allocation ${allocation.teamName}" },
                onFailure = { it.localizedMessage ?: "Failed to remove allocation" }
            )
        }
    }

    fun adminSaveTournamentResultDraft(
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
        screenshotData: String,
        onSaved: (TournamentResultEntry) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminSaveTournamentResultDraft(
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
            _isBusy.value = false
            res.fold(
                onSuccess = { saved ->
                    _actionMessage.value = "Saved draft for ${saved.playerName} (${saved.totalPoints} pts)"
                    onSaved(saved)
                },
                onFailure = {
                    _actionMessage.value = it.localizedMessage ?: "Failed to save result draft"
                }
            )
        }
    }

    fun adminPublishTournamentResults(entries: List<TournamentResultEntry>, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminPublishTournamentResults(entries)
            _isBusy.value = false
            res.fold(
                onSuccess = { count ->
                    _actionMessage.value = "Published $count match result${if (count == 1) "" else "s"} & updated standings!"
                    onDone()
                },
                onFailure = {
                    _actionMessage.value = it.localizedMessage ?: "Publish failed"
                }
            )
        }
    }

    fun adminDeleteTournamentResult(entry: TournamentResultEntry) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminDeleteTournamentResult(entry)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Deleted result for ${entry.playerName}" },
                onFailure = { it.localizedMessage ?: "Delete failed" }
            )
        }
    }

    companion object {
        private const val TAG = "EsportsVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
