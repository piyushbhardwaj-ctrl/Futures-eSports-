package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditLog
import com.example.data.model.Game
import com.example.data.model.MatchResult
import com.example.data.model.MatchRoom
import com.example.data.model.PlayerAllocation
import com.example.data.model.PlayerRegistration
import com.example.data.model.Registration
import com.example.data.model.ResultAuditLog
import com.example.data.model.Team
import com.example.data.model.Tournament
import com.example.data.model.TournamentResultEntry
import com.example.data.model.TournamentStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.ImageUtils
import com.example.ui.components.EmptyArenaState
import com.example.ui.screens.admin.AdminPlayerAllocationTab
import com.example.ui.screens.admin.AdminUploadResultsTab
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianCardElevated
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    isAdmin: Boolean,
    gamesState: UiState<List<Game>>,
    usersState: UiState<List<UserProfile>>,
    tournamentsState: UiState<List<Tournament>>,
    registrationsState: UiState<List<Registration>>,
    playerRegistrationsState: UiState<List<PlayerRegistration>>,
    playerAllocationsState: UiState<List<PlayerAllocation>>,
    matchesState: UiState<List<MatchRoom>>,
    resultsState: UiState<List<MatchResult>>,
    tournamentResultsState: UiState<List<TournamentResultEntry>>,
    teamsState: UiState<List<Team>>,
    auditLogsState: UiState<List<AuditLog>>,
    resultAuditLogsState: UiState<List<ResultAuditLog>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSeedCatalog: () -> Unit,
    onSaveTournament: (
        existingId: String?,
        title: String,
        code: String,
        gameId: String,
        gameName: String,
        bannerKey: String,
        description: String,
        rules: String,
        requirements: String,
        prizePool: Long,
        perKill: Long,
        distribution: List<String>,
        type: String,
        perspective: String,
        mapName: String,
        mode: String,
        totalSlots: Long,
        startMillis: Long,
        deadlineMillis: Long,
        status: String,
        manualApproval: Boolean,
        featured: Boolean,
        published: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteTournament: (Tournament) -> Unit,
    onReviewRegistration: (Registration, String) -> Unit,
    onReviewOpenRegistration: (PlayerRegistration, String) -> Unit,
    onAssignDuoOrSquad: (
        tournament: Tournament,
        existingAllocationId: String?,
        teamNumber: Long,
        teamName: String,
        selectedRegs: List<PlayerRegistration>,
        matchNumber: Long,
        existingMatchRoom: MatchRoom?,
        onDone: () -> Unit
    ) -> Unit,
    onRemoveAllocation: (PlayerAllocation) -> Unit,
    onSaveResultDraft: (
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
    ) -> Unit,
    onPublishTournamentResults: (List<TournamentResultEntry>, () -> Unit) -> Unit,
    onDeleteTournamentResult: (TournamentResultEntry) -> Unit,
    onSaveMatchRoom: (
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
    ) -> Unit,
    onVerifyResult: (MatchResult, Boolean, Long, Long, Long, String) -> Unit,
    onUpdateUserStatus: (UserProfile, Boolean, Boolean) -> Unit,
    onPublishAnnouncement: (String, String, String, Boolean) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingTournament by remember { mutableStateOf<Tournament?>(null) }
    var showCreateTournament by remember { mutableStateOf(false) }
    var showCreateMatchRoom by remember { mutableStateOf(false) }
    var verifyTargetResult by remember { mutableStateOf<MatchResult?>(null) }

    val users = (usersState as? UiState.Success)?.data ?: emptyList()
    val tournaments = (tournamentsState as? UiState.Success)?.data ?: emptyList()
    val registrations = (registrationsState as? UiState.Success)?.data ?: emptyList()
    val playerRegistrations = (playerRegistrationsState as? UiState.Success)?.data ?: emptyList()
    val playerAllocations = (playerAllocationsState as? UiState.Success)?.data ?: emptyList()
    val matches = (matchesState as? UiState.Success)?.data ?: emptyList()
    val results = (resultsState as? UiState.Success)?.data ?: emptyList()
    val tournamentResults = (tournamentResultsState as? UiState.Success)?.data ?: emptyList()
    val teams = (teamsState as? UiState.Success)?.data ?: emptyList()
    val games = (gamesState as? UiState.Success)?.data ?: emptyList()
    val auditLogs = (auditLogsState as? UiState.Success)?.data ?: emptyList()
    val resultAuditLogs = (resultAuditLogsState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        containerColor = ObsidianBlack,
        topBar = {
            TopAppBar(
                title = { Text("ADMIN COMMAND CENTER", style = MaterialTheme.typography.titleLarge, color = ChampionshipGold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ElectricBlue)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBlack)
            )
        }
    ) { innerPadding ->
        if (!isAdmin) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp)
            ) {
                EmptyArenaState(
                    icon = Icons.Default.Security,
                    title = "Restricted Administrator Area",
                    subtitle = "Only authorized FUTURES ESPORTS administrators can access tournament management and verification tools."
                )
            }
        } else {
            val adminTabs = listOf(
                "Analytics",
                "Tournaments",
                "Player Allocation",
                "Upload Results",
                "Match Rooms",
                "Entries & Teams",
                "Users & News"
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = ObsidianCard,
                    contentColor = ChampionshipGold,
                    edgePadding = 12.dp
                ) {
                    adminTabs.forEachIndexed { idx, title ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text(title, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("admin_tab_$idx")
                        )
                    }
                }

                when (selectedTab) {
                    0 -> AdminAnalyticsTab(
                        users = users,
                        tournaments = tournaments,
                        registrationsCount = registrations.size + playerRegistrations.size,
                        results = results,
                        auditLogs = auditLogs,
                        onSeedCatalog = onSeedCatalog
                    )
                    1 -> AdminTournamentsTab(
                        tournaments = tournaments,
                        onNewTournament = { showCreateTournament = true },
                        onEditTournament = { editingTournament = it },
                        onDeleteTournament = onDeleteTournament
                    )
                    2 -> AdminPlayerAllocationTab(
                        tournaments = tournaments,
                        playerRegistrations = playerRegistrations,
                        allocations = playerAllocations,
                        matches = matches,
                        isBusy = isBusy,
                        onAssignDuoOrSquad = onAssignDuoOrSquad,
                        onRemoveAllocation = onRemoveAllocation
                    )
                    3 -> AdminUploadResultsTab(
                        tournaments = tournaments,
                        playerRegistrations = playerRegistrations,
                        allocations = playerAllocations,
                        tournamentResults = tournamentResults,
                        resultAuditLogs = resultAuditLogs,
                        isBusy = isBusy,
                        onSaveDraft = onSaveResultDraft,
                        onPublishResults = onPublishTournamentResults,
                        onDeleteResult = onDeleteTournamentResult
                    )
                    4 -> AdminMatchesAndResultsTab(
                        matches = matches,
                        results = results,
                        onNewMatchRoom = { showCreateMatchRoom = true },
                        onReviewResult = { verifyTargetResult = it }
                    )
                    5 -> AdminEntriesAndTeamsTab(
                        playerRegistrations = playerRegistrations,
                        registrations = registrations,
                        teams = teams,
                        onReviewOpenRegistration = onReviewOpenRegistration,
                        onReviewRegistration = onReviewRegistration
                    )
                    6 -> AdminUsersAndAnnouncementsTab(
                        users = users,
                        onUpdateUserStatus = onUpdateUserStatus,
                        onPublishAnnouncement = onPublishAnnouncement
                    )
                }
            }
        }
    }

    if (showCreateTournament || editingTournament != null) {
        AdminTournamentDialog(
            existing = editingTournament,
            games = games,
            isBusy = isBusy,
            onDismiss = {
                showCreateTournament = false
                editingTournament = null
            },
            onSave = { title, code, gameId, gameName, bannerKey, desc, rules, reqs, prize, perKill, type, persp, map, mode, slots, status, manual, featured, published ->
                val now = System.currentTimeMillis()
                onSaveTournament(
                    editingTournament?.id,
                    title,
                    code,
                    gameId,
                    gameName,
                    bannerKey,
                    desc,
                    rules,
                    reqs,
                    prize,
                    perKill,
                    listOf("1st: ${(prize * 0.5).toLong()} pts", "2nd: ${(prize * 0.3).toLong()} pts", "3rd: ${(prize * 0.2).toLong()} pts"),
                    type,
                    persp,
                    map,
                    mode,
                    slots,
                    editingTournament?.startTimeMillis ?: (now + 3_600_000L * 4),
                    editingTournament?.registrationDeadlineMillis ?: (now + 3_600_000L * 3),
                    status,
                    manual,
                    featured,
                    published
                ) {
                    showCreateTournament = false
                    editingTournament = null
                }
            }
        )
    }

    if (showCreateMatchRoom) {
        AdminMatchRoomDialog(
            tournaments = tournaments,
            registrations = registrations,
            playerRegistrations = playerRegistrations,
            allocations = playerAllocations,
            isBusy = isBusy,
            onDismiss = { showCreateMatchRoom = false },
            onSave = { tour, matchNum, roomId, roomPass, releasedNow, status, uids, teamNames ->
                val now = System.currentTimeMillis()
                val releaseMillis = if (releasedNow) now - 60_000L else (tour.startTimeMillis - 900_000L).coerceAtLeast(now + 300_000L)
                onSaveMatchRoom(null, tour, matchNum, roomId, roomPass, releaseMillis, releasedNow, status, uids, teamNames) {
                    showCreateMatchRoom = false
                }
            }
        )
    }

    verifyTargetResult?.let { res ->
        AdminVerifyResultDialog(
            result = res,
            isBusy = isBusy,
            onDismiss = { verifyTargetResult = null },
            onSubmit = { approve, placement, kills, points, notes ->
                onVerifyResult(res, approve, placement, kills, points, notes)
                verifyTargetResult = null
            }
        )
    }
}

@Composable
private fun AdminAnalyticsTab(
    users: List<UserProfile>,
    tournaments: List<Tournament>,
    registrationsCount: Int,
    results: List<MatchResult>,
    auditLogs: List<AuditLog>,
    onSeedCatalog: () -> Unit
) {
    val activeUsers = users.count { it.status == "active" }
    val upcomingCount = tournaments.count { it.parsedStatus in listOf(TournamentStatus.OPEN, TournamentStatus.ALMOST_FULL) }
    val completedCount = tournaments.count { it.parsedStatus == TournamentStatus.COMPLETED }
    val pendingResults = results.count { it.status == "PENDING" || it.status == "DISPUTED" }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminMetricCard("TOTAL USERS", "${users.size}", ElectricBlue, Modifier.weight(1f))
                AdminMetricCard("ACTIVE USERS", "$activeUsers", LiveEmerald, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminMetricCard("TOURNAMENTS", "${tournaments.size}", ChampionshipGold, Modifier.weight(1f))
                AdminMetricCard("UPCOMING", "$upcomingCount", NeonPurple, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminMetricCard("COMPLETED", "$completedCount", ElectricBlue, Modifier.weight(1f))
                AdminMetricCard("REGISTRATIONS", "$registrationsCount", LiveEmerald, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminMetricCard("PENDING SCORES", "$pendingResults", WarningAmber, Modifier.weight(1f))
                Button(
                    onClick = onSeedCatalog,
                    modifier = Modifier.weight(1f).height(76.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = ObsidianBlack)
                ) {
                    Text("Seed Catalog", fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Text("IMMUTABLE AUDIT LOGS", style = MaterialTheme.typography.titleMedium, color = ChampionshipGold)
        }
        items(auditLogs.take(20), key = { it.id }) { log ->
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${log.action} • ${log.targetCollection}", style = MaterialTheme.typography.labelLarge, color = ElectricBlue)
                    Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                    Text("By: ${log.actorEmail}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun AdminMetricCard(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, ObsidianBorder),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineLarge, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}

@Composable
private fun AdminTournamentsTab(
    tournaments: List<Tournament>,
    onNewTournament: () -> Unit,
    onEditTournament: (Tournament) -> Unit,
    onDeleteTournament: (Tournament) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = onNewTournament,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_create_tournament_button"),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = ObsidianBlack)
            ) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.width(8.dp))
                Text("Create New Tournament", fontWeight = FontWeight.Bold)
            }
        }
        items(tournaments, key = { it.id }) { t ->
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(t.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${t.gameName} • ${t.tournamentType} • ${t.registeredCount}/${t.totalSlots} • ${t.status}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Row {
                        IconButton(onClick = { onEditTournament(t) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = ElectricBlue)
                        }
                        IconButton(onClick = { onDeleteTournament(t) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = CrimsonDanger)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminMatchesAndResultsTab(
    matches: List<MatchRoom>,
    results: List<MatchResult>,
    onNewMatchRoom: () -> Unit,
    onReviewResult: (MatchResult) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = onNewMatchRoom,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_create_room_button"),
                colors = ButtonDefaults.buttonColors(containerColor = NeonPurple)
            ) {
                Icon(Icons.Default.Key, null)
                Spacer(Modifier.width(8.dp))
                Text("Create / Release Match Room", fontWeight = FontWeight.Bold)
            }
        }
        item {
            Text("MATCH ROOMS (${matches.size})", style = MaterialTheme.typography.titleMedium, color = ElectricBlue)
        }
        items(matches, key = { it.id }) { m ->
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${m.tournamentTitle} • Match #${m.matchNumber}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Status: ${m.status} • Eligible Players: ${m.eligibleUids.size} • Released: ${m.credentialsReleased}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }
        item {
            Text("SUBMITTED MATCH RESULTS (${results.size})", style = MaterialTheme.typography.titleMedium, color = ChampionshipGold)
        }
        items(results, key = { it.id }) { r ->
            val bitmap = remember(r.screenshotData) { ImageUtils.decodeBase64ToImageBitmap(r.screenshotData) }
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCardElevated),
                border = BorderStroke(1.dp, if (r.status == "PENDING" || r.status == "DISPUTED") WarningAmber else ObsidianBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${r.playerUsername} • ${r.tournamentTitle}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(r.status, color = ChampionshipGold, fontWeight = FontWeight.Bold)
                    }
                    Text("Claimed: #${r.placement} • ${r.kills} Kills • Awarded: ${r.calculatedPoints} pts", color = TextSecondary)
                    if (r.disputeReason.isNotBlank()) {
                        Text("Dispute: ${r.disputeReason}", color = WarningAmber)
                    }
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = "Submitted screenshot",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Button(
                        onClick = { onReviewResult(r) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = ObsidianBlack)
                    ) {
                        Text(if (r.status == "APPROVED") "Correct Verified Score" else "Verify / Reject Submission", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminEntriesAndTeamsTab(
    playerRegistrations: List<PlayerRegistration>,
    registrations: List<Registration>,
    teams: List<Team>,
    onReviewOpenRegistration: (PlayerRegistration, String) -> Unit,
    onReviewRegistration: (Registration, String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("OPEN PLAYER REGISTRATIONS (${playerRegistrations.size})", style = MaterialTheme.typography.titleMedium, color = ElectricBlue)
        }
        items(playerRegistrations, key = { "open_${it.id}" }) { reg ->
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${reg.inGameName} (@${reg.playerUsername}) • ${reg.tournamentTitle}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(reg.status, color = ElectricBlue, fontWeight = FontWeight.Bold)
                    }
                    Text("${reg.tournamentType} • UID: ${reg.inGameId} • Slot #${reg.slotNumber}", color = TextSecondary)
                    if (reg.assignedTeamName.isNotBlank()) {
                        Text("Assigned Team: ${reg.assignedTeamName}", style = MaterialTheme.typography.labelSmall, color = ChampionshipGold)
                    }
                    if (reg.status == "PENDING") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onReviewOpenRegistration(reg, "APPROVED") },
                                colors = ButtonDefaults.buttonColors(containerColor = LiveEmerald, contentColor = ObsidianBlack),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Approve")
                            }
                            OutlinedButton(
                                onClick = { onReviewOpenRegistration(reg, "REJECTED") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Close, null, tint = CrimsonDanger, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reject", color = CrimsonDanger)
                            }
                        }
                    }
                }
            }
        }
        if (registrations.isNotEmpty()) {
            item {
                Text("LEGACY REGISTRATIONS (${registrations.size})", style = MaterialTheme.typography.titleMedium, color = TextSecondary)
            }
            items(registrations, key = { it.id }) { reg ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${reg.playerUsername} • ${reg.tournamentTitle}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(reg.status, color = ElectricBlue, fontWeight = FontWeight.Bold)
                        }
                        Text("IGN: ${reg.inGameName} (${reg.inGameId}) • Slot #${reg.slotNumber}", color = TextSecondary)
                        if (reg.squadMembers.isNotEmpty()) {
                            Text("Squad: ${reg.squadMembers.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        if (reg.status == "PENDING") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onReviewRegistration(reg, "APPROVED") },
                                    colors = ButtonDefaults.buttonColors(containerColor = LiveEmerald, contentColor = ObsidianBlack),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Approve")
                                }
                                OutlinedButton(
                                    onClick = { onReviewRegistration(reg, "REJECTED") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Close, null, tint = CrimsonDanger, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reject", color = CrimsonDanger)
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            Text("CLAN & SOCIAL TEAMS (${teams.size})", style = MaterialTheme.typography.titleMedium, color = NeonPurple)
        }
        items(teams, key = { it.id }) { team ->
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("[${team.tag}] ${team.name}", style = MaterialTheme.typography.titleMedium)
                    Text("Captain: ${team.captainName} • Roster: ${team.memberNames.joinToString(", ")}", color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun AdminUsersAndAnnouncementsTab(
    users: List<UserProfile>,
    onUpdateUserStatus: (UserProfile, Boolean, Boolean) -> Unit,
    onPublishAnnouncement: (String, String, String, Boolean) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var annTitle by remember { mutableStateOf("") }
    var annBody by remember { mutableStateOf("") }
    var annPinned by remember { mutableStateOf(true) }

    val filteredUsers = remember(users, search) {
        users.filter {
            search.isBlank() ||
                it.username.contains(search, true) ||
                it.fullName.contains(search, true) ||
                it.email.contains(search, true)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("PUBLISH PLATFORM ANNOUNCEMENT", style = MaterialTheme.typography.titleMedium, color = NeonPurple)
                    OutlinedTextField(annTitle, { annTitle = it }, label = { Text("Headline") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(annBody, { annBody = it }, label = { Text("Message") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pin to top")
                        Switch(checked = annPinned, onCheckedChange = { annPinned = it })
                    }
                    Button(
                        onClick = {
                            if (annTitle.trim().length >= 3 && annBody.trim().length >= 3) {
                                onPublishAnnouncement(annTitle.trim(), annBody.trim(), "TOURNAMENT", annPinned)
                                annTitle = ""
                                annBody = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonPurple)
                    ) {
                        Text("Publish Announcement", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search players by name, username, or email...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        items(filteredUsers, key = { it.id }) { u ->
            val isSuspended = u.status == "suspended"
            val isUserAdmin = u.role == "admin"
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${u.fullName} (@${u.username})", style = MaterialTheme.typography.titleMedium)
                            Text("${u.email} • ${u.rankingPoints} pts", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        Text(u.role.uppercase(), color = if (isUserAdmin) ChampionshipGold else ElectricBlue)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onUpdateUserStatus(u, !isSuspended, isUserAdmin) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isSuspended) "Reactivate" else "Suspend", color = if (isSuspended) LiveEmerald else CrimsonDanger)
                        }
                        OutlinedButton(
                            onClick = { onUpdateUserStatus(u, isSuspended, !isUserAdmin) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isUserAdmin) "Revoke Admin" else "Grant Admin", color = ChampionshipGold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminTournamentDialog(
    existing: Tournament?,
    games: List<Game>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String, Long, Long, String, String, String, String, Long, String, Boolean, Boolean, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var code by remember { mutableStateOf(existing?.tournamentCode ?: "FE-${(1000..9999).random()}") }
    var gameName by remember { mutableStateOf(existing?.gameName ?: games.firstOrNull()?.name ?: "BGMI") }
    var gameId by remember { mutableStateOf(existing?.gameId ?: games.firstOrNull()?.id ?: "game_bgmi") }
    var mapName by remember { mutableStateOf(existing?.mapName ?: "Erangel") }
    var mode by remember { mutableStateOf(existing?.mode ?: "Classic") }
    var prizePool by remember { mutableStateOf((existing?.prizePoolPoints ?: 1000L).toString()) }
    var perKill by remember { mutableStateOf((existing?.perKillPoints ?: 8L).toString()) }
    var totalSlots by remember { mutableStateOf((existing?.totalSlots ?: 95L).toString()) }
    var type by remember { mutableStateOf(existing?.tournamentType ?: "SQUAD") }
    var perspective by remember { mutableStateOf(existing?.perspective ?: "TPP") }
    var status by remember { mutableStateOf(existing?.status ?: "OPEN") }
    var manualApproval by remember { mutableStateOf(existing?.manualApproval ?: false) }
    var featured by remember { mutableStateOf(existing?.featured ?: true) }
    var description by remember { mutableStateOf(existing?.description ?: "Official FUTURES ESPORTS championship tournament.") }
    var rules by remember { mutableStateOf(existing?.rules ?: "Fair play required. Submit screenshots promptly after match completion.") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text(if (existing == null) "Create Tournament" else "Edit Tournament") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { OutlinedTextField(title, { title = it }, label = { Text("Tournament Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(code, { code = it }, label = { Text("Tournament Code *") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(gameName, { gameName = it }, label = { Text("Game (BGMI / Free Fire Max / Valorant / COD Mobile)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(mapName, { mapName = it }, label = { Text("Map") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(mode, { mode = it }, label = { Text("Mode") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(prizePool, { prizePool = it.filter(Char::isDigit) }, label = { Text("Prize Pts") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(perKill, { perKill = it.filter(Char::isDigit) }, label = { Text("Per Kill") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(totalSlots, { totalSlots = it.filter(Char::isDigit) }, label = { Text("Slots") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SOLO", "DUO", "SQUAD").forEach { t ->
                            OutlinedButton(
                                onClick = { type = t },
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, if (type == t) ElectricBlue else ObsidianBorder)
                            ) { Text(t, color = if (type == t) ElectricBlue else TextSecondary) }
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("TPP", "FPP").forEach { p ->
                            OutlinedButton(
                                onClick = { perspective = p },
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, if (perspective == p) NeonPurple else ObsidianBorder)
                            ) { Text(p, color = if (perspective == p) NeonPurple else TextSecondary) }
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("OPEN", "LIVE", "CLOSED", "COMPLETED").forEach { s ->
                            OutlinedButton(
                                onClick = { status = s },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(4.dp),
                                border = BorderStroke(1.dp, if (status == s) ChampionshipGold else ObsidianBorder)
                            ) { Text(s, style = MaterialTheme.typography.labelSmall, color = if (status == s) ChampionshipGold else TextSecondary) }
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Manual Reg. Approval")
                        Switch(checked = manualApproval, onCheckedChange = { manualApproval = it })
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Featured Banner")
                        Switch(checked = featured, onCheckedChange = { featured = it })
                    }
                }
                item { OutlinedTextField(description, { description = it }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(rules, { rules = it }, label = { Text("Rules") }, minLines = 2, modifier = Modifier.fillMaxWidth()) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val banner = if (gameName.contains("Valorant", true) || gameName.contains("COD", true)) "banner_tactical" else "banner_battle_royale"
                    if (title.trim().length >= 3) {
                        onSave(
                            title.trim(),
                            code.trim(),
                            gameId,
                            gameName.trim(),
                            banner,
                            description.trim(),
                            rules.trim(),
                            "Registered platform profile & valid In-Game ID",
                            prizePool.toLongOrNull() ?: 1000L,
                            perKill.toLongOrNull() ?: 8L,
                            type,
                            perspective,
                            mapName.trim().ifBlank { "Erangel" },
                            mode.trim().ifBlank { "Classic" },
                            (totalSlots.toLongOrNull() ?: 95L).coerceIn(2L, 1000L),
                            status,
                            manualApproval,
                            featured,
                            true
                        )
                    }
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = ObsidianBlack)
            ) { Text("Save", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminMatchRoomDialog(
    tournaments: List<Tournament>,
    registrations: List<Registration>,
    playerRegistrations: List<PlayerRegistration>,
    allocations: List<PlayerAllocation>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Tournament, Long, String, String, Boolean, String, List<String>, List<String>) -> Unit
) {
    var selectedTour by remember { mutableStateOf(tournaments.firstOrNull()) }
    var expanded by remember { mutableStateOf(false) }
    var matchNum by remember { mutableStateOf("1") }
    var roomId by remember { mutableStateOf("FE-${(100000..999999).random()}") }
    var roomPass by remember { mutableStateOf("WIN${(100..999).random()}") }
    var releasedNow by remember { mutableStateOf(true) }

    val matchingLegacyRegs = remember(selectedTour, registrations) {
        registrations.filter { it.tournamentId == selectedTour?.id && it.status == "APPROVED" }
    }
    val matchingOpenRegs = remember(selectedTour, playerRegistrations) {
        playerRegistrations.filter { it.tournamentId == selectedTour?.id && it.status == "APPROVED" }
    }
    val matchingAllocs = remember(selectedTour, allocations) {
        allocations.filter { it.tournamentId == selectedTour?.id }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text("Configure Match Room") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                    OutlinedTextField(
                        value = selectedTour?.title ?: "Select Tournament",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Tournament") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        tournaments.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t.title) },
                                onClick = { selectedTour = t; expanded = false }
                            )
                        }
                    }
                }
                OutlinedTextField(matchNum, { matchNum = it.filter(Char::isDigit) }, label = { Text("Match #") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(roomId, { roomId = it }, label = { Text("Room ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(roomPass, { roomPass = it }, label = { Text("Room Password") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                val totalEligible = (matchingOpenRegs.map { it.userId } + matchingLegacyRegs.flatMap { it.memberUids }).distinct().size
                Text("Eligible Approved Participants: $totalEligible", color = ElectricBlue, style = MaterialTheme.typography.bodyMedium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Release Credentials Immediately")
                    Switch(checked = releasedNow, onCheckedChange = { releasedNow = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val tour = selectedTour ?: return@Button
                    val uids = (matchingOpenRegs.map { it.userId } + matchingLegacyRegs.flatMap { it.memberUids }).distinct()
                    val names = (
                        matchingAllocs.map { it.teamName } +
                            matchingOpenRegs.map { it.assignedTeamName.ifBlank { it.inGameName } } +
                            matchingLegacyRegs.map { it.teamName.ifBlank { it.playerUsername } }
                        ).filter { it.isNotBlank() }.distinct()
                    onSave(
                        tour,
                        matchNum.toLongOrNull() ?: 1L,
                        roomId,
                        roomPass,
                        releasedNow,
                        if (releasedNow) "ROOM_READY" else "SCHEDULED",
                        uids,
                        names
                    )
                },
                enabled = !isBusy && selectedTour != null && roomId.isNotBlank() && roomPass.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = ObsidianBlack)
            ) { Text("Save Room", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AdminVerifyResultDialog(
    result: MatchResult,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (Boolean, Long, Long, Long, String) -> Unit
) {
    var placement by remember { mutableStateOf(result.placement.toString()) }
    var kills by remember { mutableStateOf(result.kills.toString()) }
    var points by remember { mutableStateOf(((101L - result.placement).coerceAtLeast(5L) + result.kills * 8L).toString()) }
    var notes by remember { mutableStateOf(result.adminNotes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text("Verify Match Result") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${result.playerUsername} • ${result.tournamentTitle}", color = ElectricBlue)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(placement, { placement = it.filter(Char::isDigit) }, label = { Text("Rank") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(kills, { kills = it.filter(Char::isDigit) }, label = { Text("Kills") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(points, { points = it.filter(Char::isDigit) }, label = { Text("Points") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(notes, { notes = it }, label = { Text("Admin Verification Notes / Audit Reason") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        onSubmit(false, placement.toLongOrNull() ?: 1L, kills.toLongOrNull() ?: 0L, 0L, notes)
                    },
                    enabled = !isBusy
                ) { Text("Reject", color = CrimsonDanger) }
                Button(
                    onClick = {
                        onSubmit(true, placement.toLongOrNull() ?: 1L, kills.toLongOrNull() ?: 0L, points.toLongOrNull() ?: 0L, notes)
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = LiveEmerald, contentColor = ObsidianBlack)
                ) { Text("Approve & Credit", fontWeight = FontWeight.Bold) }
            }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
