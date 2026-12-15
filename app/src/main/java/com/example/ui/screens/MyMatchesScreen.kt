package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.MatchAssignment
import com.example.data.model.MatchCredentials
import com.example.data.model.MatchResult
import com.example.data.model.MatchRoom
import com.example.data.model.PlayerRegistration
import com.example.data.model.PublishedResult
import com.example.data.model.Registration
import com.example.data.model.RegistrationStatus
import com.example.data.model.ResultStatus
import com.example.data.model.Team
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.ImageUtils
import com.example.ui.components.EmptyArenaState
import com.example.ui.components.formatCountdown
import com.example.ui.components.formatEpochMillis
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
import kotlinx.coroutines.delay

@Composable
fun MyMatchesScreen(
    profile: UserProfile?,
    registrationsState: UiState<List<Registration>>,
    playerRegistrationsState: UiState<List<PlayerRegistration>>,
    matchAssignmentsState: UiState<List<MatchAssignment>>,
    matchesState: UiState<List<MatchRoom>>,
    resultsState: UiState<List<MatchResult>>,
    publishedResultsState: UiState<List<PublishedResult>>,
    myTeams: List<Team>,
    credentialsCache: Map<String, Result<MatchCredentials>>,
    isBusy: Boolean,
    onRevealCredentials: (String) -> Unit,
    onCancelRegistration: (String) -> Unit,
    onCancelOpenRegistration: (String) -> Unit,
    onSubmitResult: (
        match: MatchRoom,
        teamId: String,
        teamName: String,
        placement: Long,
        kills: Long,
        screenshotData: String,
        onDone: () -> Unit
    ) -> Unit,
    onDisputeResult: (String, String) -> Unit,
    onCopiedToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var submitTargetMatch by remember { mutableStateOf<MatchRoom?>(null) }
    var disputeTargetResult by remember { mutableStateOf<MatchResult?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val tabs = listOf("Assigned & Rooms", "Registrations", "Published Results")

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("MY MATCHES", style = MaterialTheme.typography.headlineLarge)
            Text(
                text = "Assigned teams, match schedules, room credentials & official standings",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = ObsidianCard,
            contentColor = ElectricBlue
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1) }
                )
            }
        }

        when (selectedTab) {
            0 -> MatchRoomsTab(
                currentUserId = profile?.userId.orEmpty(),
                matchAssignmentsState = matchAssignmentsState,
                matchesState = matchesState,
                credentialsCache = credentialsCache,
                nowMillis = nowMillis,
                onRevealCredentials = onRevealCredentials,
                onOpenSubmitResult = { submitTargetMatch = it },
                onCopiedToast = onCopiedToast
            )
            1 -> RegistrationsTab(
                playerRegistrationsState = playerRegistrationsState,
                registrationsState = registrationsState,
                onCancelOpenRegistration = onCancelOpenRegistration,
                onCancelRegistration = onCancelRegistration
            )
            2 -> ResultsTab(
                publishedResultsState = publishedResultsState,
                resultsState = resultsState,
                onOpenDispute = { disputeTargetResult = it }
            )
        }
    }

    submitTargetMatch?.let { match ->
        SubmitResultDialog(
            match = match,
            myTeams = myTeams,
            isBusy = isBusy,
            onDismiss = { submitTargetMatch = null },
            onSubmit = { teamId, teamName, placement, kills, screenshot ->
                onSubmitResult(match, teamId, teamName, placement, kills, screenshot) {
                    submitTargetMatch = null
                    selectedTab = 2
                }
            }
        )
    }

    disputeTargetResult?.let { result ->
        DisputeDialog(
            result = result,
            onDismiss = { disputeTargetResult = null },
            onConfirm = { reason ->
                onDisputeResult(result.id, reason)
                disputeTargetResult = null
            }
        )
    }
}

@Composable
private fun MatchRoomsTab(
    currentUserId: String,
    matchAssignmentsState: UiState<List<MatchAssignment>>,
    matchesState: UiState<List<MatchRoom>>,
    credentialsCache: Map<String, Result<MatchCredentials>>,
    nowMillis: Long,
    onRevealCredentials: (String) -> Unit,
    onOpenSubmitResult: (MatchRoom) -> Unit,
    onCopiedToast: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val assignments = (matchAssignmentsState as? UiState.Success)?.data ?: emptyList()

    when (matchesState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = ElectricBlue)
        }
        is UiState.Error -> Box(Modifier.padding(16.dp)) {
            EmptyArenaState(Icons.Default.SportsEsports, "Unable to load rooms", matchesState.message)
        }
        is UiState.Success -> {
            if (matchesState.data.isEmpty() && assignments.isEmpty()) {
                Box(Modifier.padding(16.dp)) {
                    EmptyArenaState(
                        icon = Icons.Default.Lock,
                        title = "No assigned matches or rooms yet",
                        subtitle = "Join a tournament first. Once organizers pair teams and assign lobbies, your Assigned Team, Schedule, and Match Room appear here."
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (assignments.isNotEmpty()) {
                        item {
                            Text(
                                text = "MY ASSIGNED MATCH & TEAM (${assignments.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = ChampionshipGold
                            )
                        }
                        items(assignments, key = { "assign_${it.id}" }) { assign ->
                            val isDuo = assign.tournamentType.equals("DUO", true)
                            Card(
                                colors = CardDefaults.cardColors(containerColor = ObsidianCardElevated),
                                border = BorderStroke(1.dp, ChampionshipGold.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(assign.tournamentTitle, style = MaterialTheme.typography.titleLarge)
                                            Text(
                                                "Match #${assign.matchNumber} • ${assign.tournamentType} • ${assign.mapName}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = ElectricBlue
                                            )
                                        }
                                        Surface(
                                            color = ChampionshipGold.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = assign.teamName.ifBlank { "Team #${assign.teamNumber}" },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ChampionshipGold,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    if (assign.matchStartTimeMillis > 0L) {
                                        Text(
                                            text = "Scheduled Start: ${formatEpochMillis(assign.matchStartTimeMillis)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary
                                        )
                                    }
                                    Surface(
                                        color = ObsidianBlack,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, ObsidianBorder)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = if (isDuo) "MY ASSIGNED DUO PARTNER" else "MY ASSIGNED SQUAD ROSTER",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NeonPurple,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "• ${assign.inGameName.ifBlank { assign.playerUsername }} (UID: ${assign.inGameId}) — You",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = ElectricBlue
                                            )
                                            assign.teammateLabels.forEach { label ->
                                                val roleTag = if (isDuo) "Partner" else "Teammate"
                                                Text(
                                                    text = "• $label — $roleTag",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (matchesState.data.isNotEmpty()) {
                        item {
                            Text(
                                text = "MATCH ROOM CREDENTIALS (${matchesState.data.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = ElectricBlue
                            )
                        }
                    }
                    items(matchesState.data, key = { it.id }) { match ->
                        val credResult = credentialsCache[match.id]
                        val creds = credResult?.getOrNull()
                        val isReleased = match.credentialsReleased || nowMillis >= match.credentialsReleaseTimeMillis

                        Card(
                            colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                            border = BorderStroke(1.dp, if (isReleased) ElectricBlue.copy(alpha = 0.6f) else ObsidianBorder),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(match.tournamentTitle, style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            text = "Match #${match.matchNumber} • ${match.gameName} • ${match.mapName} (${match.perspective})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary
                                        )
                                    }
                                    Surface(
                                        color = NeonPurple.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = match.parsedStatus.displayLabel.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonPurple,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = "Match ID: ${match.id} • Tournament ID: ${match.tournamentId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricBlue
                                )
                                Text(
                                    text = "Start: ${formatEpochMillis(match.matchStartTimeMillis)} • Teams: ${match.registeredTeamNames.size.coerceAtLeast(match.eligibleUids.size)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )

                                // Gated Room Credentials Box
                                Surface(
                                    color = ObsidianCardElevated,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, if (creds != null) LiveEmerald else ObsidianBorder)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (creds != null) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column {
                                                    Text("ROOM ID", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                                    Text(creds.roomId, style = MaterialTheme.typography.titleLarge, color = ElectricBlue)
                                                }
                                                IconButton(onClick = {
                                                    clipboard.setText(AnnotatedString(creds.roomId))
                                                    onCopiedToast("Room ID copied")
                                                }) {
                                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Room ID", tint = ElectricBlue)
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column {
                                                    Text("PASSWORD", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                                    Text(creds.roomPassword, style = MaterialTheme.typography.titleLarge, color = ChampionshipGold)
                                                }
                                                IconButton(onClick = {
                                                    clipboard.setText(AnnotatedString(creds.roomPassword))
                                                    onCopiedToast("Password copied")
                                                }) {
                                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Password", tint = ChampionshipGold)
                                                }
                                            }
                                        } else {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = if (isReleased) Icons.Default.Key else Icons.Default.Lock,
                                                    contentDescription = null,
                                                    tint = if (isReleased) LiveEmerald else WarningAmber
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = if (isReleased) {
                                                        "Room credentials are unlocked for eligible players."
                                                    } else {
                                                        "Hidden until release (${formatCountdown(match.credentialsReleaseTimeMillis, nowMillis)})"
                                                    },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (isReleased) LiveEmerald else TextSecondary
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { onRevealCredentials(match.id) },
                                        modifier = Modifier.weight(1f).testTag("reveal_room_button_${match.id}"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isReleased) ElectricBlue else ObsidianCardElevated,
                                            contentColor = if (isReleased) ObsidianBlack else TextSecondary
                                        )
                                    ) {
                                        Icon(Icons.Default.Key, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (creds != null) "Refresh Room" else "Access Room")
                                    }

                                    OutlinedButton(
                                        onClick = { onOpenSubmitResult(match) },
                                        modifier = Modifier.weight(1f).testTag("submit_result_button_${match.id}"),
                                        border = BorderStroke(1.dp, ChampionshipGold)
                                    ) {
                                        Icon(Icons.Default.UploadFile, null, tint = ChampionshipGold, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Submit Score", color = ChampionshipGold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RegistrationsTab(
    playerRegistrationsState: UiState<List<PlayerRegistration>>,
    registrationsState: UiState<List<Registration>>,
    onCancelOpenRegistration: (String) -> Unit,
    onCancelRegistration: (String) -> Unit
) {
    val openRegs = (playerRegistrationsState as? UiState.Success)?.data ?: emptyList()
    val legacyRegs = (registrationsState as? UiState.Success)?.data ?: emptyList()

    if (playerRegistrationsState is UiState.Loading && registrationsState is UiState.Loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = ElectricBlue)
        }
        return
    }

    if (openRegs.isEmpty() && legacyRegs.isEmpty()) {
        Box(Modifier.padding(16.dp)) {
            EmptyArenaState(
                icon = Icons.Default.EmojiEvents,
                title = "No tournament entries yet",
                subtitle = "Explore live & upcoming tournaments to secure your individual Solo, Duo, or Squad slot."
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (openRegs.isNotEmpty()) {
            item {
                Text("TOURNAMENT ENTRIES (${openRegs.size})", style = MaterialTheme.typography.titleMedium, color = ElectricBlue)
            }
            items(openRegs, key = { "open_${it.id}" }) { reg ->
                val statusColor = when (reg.status.uppercase()) {
                    "APPROVED" -> LiveEmerald
                    "PENDING" -> WarningAmber
                    else -> CrimsonDanger
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(reg.tournamentTitle, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            Surface(color = statusColor.copy(alpha = 0.18f), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = reg.status.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = "${reg.gameName} • ${reg.tournamentType} • Slot #${reg.slotNumber}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ElectricBlue
                        )
                        Text(
                            text = "IGN: ${reg.inGameName} (UID: ${reg.inGameId})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        if (reg.tournamentType.uppercase() in listOf("DUO", "SQUAD")) {
                            val assignmentLabel = if (reg.assignedTeamName.isNotBlank()) {
                                "Assigned Team: ${reg.assignedTeamName} (Team #${reg.assignedTeamNumber})"
                            } else {
                                "Pairing Status: Awaiting admin Duo/Squad allocation"
                            }
                            Text(
                                text = assignmentLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (reg.assignedTeamName.isNotBlank()) ChampionshipGold else NeonPurple,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (reg.status == "PENDING" || reg.status == "APPROVED") {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { onCancelOpenRegistration(reg.id) }) {
                                    Text("Cancel Entry", color = CrimsonDanger)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (legacyRegs.isNotEmpty()) {
            item {
                Text("PREVIOUS REGISTRATIONS (${legacyRegs.size})", style = MaterialTheme.typography.titleMedium, color = TextSecondary)
            }
            items(legacyRegs, key = { it.id }) { reg ->
                val status = reg.parsedStatus
                val badgeColor = when (status) {
                    RegistrationStatus.APPROVED -> LiveEmerald
                    RegistrationStatus.PENDING -> WarningAmber
                    RegistrationStatus.REJECTED, RegistrationStatus.CANCELLED -> CrimsonDanger
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(reg.tournamentTitle, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            Surface(color = badgeColor.copy(alpha = 0.18f), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = status.displayLabel.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = "${reg.gameName} • ${reg.tournamentType} • Slot #${reg.slotNumber}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ElectricBlue
                        )
                        Text(
                            text = "IGN: ${reg.inGameName} (ID: ${reg.inGameId})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        if (reg.teamName.isNotBlank()) {
                            Text(
                                text = "Team: ${reg.teamName} • Roster: ${reg.squadMembers.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        if (status == RegistrationStatus.PENDING || status == RegistrationStatus.APPROVED) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { onCancelRegistration(reg.id) }) {
                                    Text("Cancel Entry", color = CrimsonDanger)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultsTab(
    publishedResultsState: UiState<List<PublishedResult>>,
    resultsState: UiState<List<MatchResult>>,
    onOpenDispute: (MatchResult) -> Unit
) {
    val published = (publishedResultsState as? UiState.Success)?.data ?: emptyList()
    val claimed = (resultsState as? UiState.Success)?.data ?: emptyList()

    if (publishedResultsState is UiState.Loading && resultsState is UiState.Loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = ElectricBlue)
        }
        return
    }

    if (published.isEmpty() && claimed.isEmpty()) {
        Box(Modifier.padding(16.dp)) {
            EmptyArenaState(
                icon = Icons.Default.EmojiEvents,
                title = "No published tournament results yet",
                subtitle = "Official BGMI match standings published by admins and your submitted match claims will appear here."
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (published.isNotEmpty()) {
            item {
                Text(
                    text = "OFFICIAL PUBLISHED RESULTS (${published.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = ChampionshipGold
                )
            }
            items(published, key = { "pub_${it.id}" }) { pub ->
                val bitmap = remember(pub.screenshotData) {
                    ImageUtils.decodeBase64ToImageBitmap(pub.screenshotData)
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (pub.rank == 1L) ObsidianCardElevated else ObsidianCard),
                    border = BorderStroke(1.dp, if (pub.rank == 1L) ChampionshipGold else ObsidianBorder),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "#${pub.rank} • ${pub.teamName.ifBlank { pub.playerName }}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (pub.rank == 1L) ChampionshipGold else ElectricBlue
                                )
                                Text(
                                    text = "${pub.tournamentTitle} • Match #${pub.matchNumber} (${pub.category} • ${pub.mapName})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            Surface(color = ChampionshipGold.copy(alpha = 0.2f), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = "${pub.totalPoints} PTS",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ChampionshipGold,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        Text(
                            text = "Player: ${pub.playerName} • UID: ${pub.inGameId} • Kills: ${pub.kills}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Placement Pts: ${pub.placementPoints} + Kill Pts: ${pub.killPoints} = Total: ${pub.totalPoints} PTS",
                            style = MaterialTheme.typography.labelLarge,
                            color = LiveEmerald
                        )
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = "Published match result screenshot",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            }
        }

        if (claimed.isNotEmpty()) {
            item {
                Text(
                    text = "MY SUBMITTED SCORE CLAIMS (${claimed.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = ElectricBlue
                )
            }
            items(claimed, key = { it.id }) { res ->
                val status = res.parsedStatus
                val color = when (status) {
                    ResultStatus.APPROVED -> LiveEmerald
                    ResultStatus.PENDING -> ElectricBlue
                    ResultStatus.DISPUTED -> WarningAmber
                    ResultStatus.REJECTED -> CrimsonDanger
                }
                val bitmap = remember(res.screenshotData) {
                    ImageUtils.decodeBase64ToImageBitmap(res.screenshotData)
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(res.tournamentTitle, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Surface(color = color.copy(alpha = 0.18f), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = status.displayLabel.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = color,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = "Placement: #${res.placement} • Kills: ${res.kills} • Verified Points: ${res.calculatedPoints} PTS",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChampionshipGold
                        )
                        if (res.adminNotes.isNotBlank()) {
                            Text("Admin Note: ${res.adminNotes}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = "Submitted match screenshot",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                        if (status == ResultStatus.PENDING || status == ResultStatus.REJECTED) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { onOpenDispute(res) }) {
                                    Icon(Icons.Default.ReportProblem, null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Raise Dispute", color = WarningAmber)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubmitResultDialog(
    match: MatchRoom,
    myTeams: List<Team>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (teamId: String, teamName: String, placement: Long, kills: Long, screenshotData: String) -> Unit
) {
    val context = LocalContext.current
    var placementText by remember { mutableStateOf("1") }
    var killsText by remember { mutableStateOf("5") }
    var screenshotData by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    val team = myTeams.firstOrNull()

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            screenshotData = ImageUtils.uriToCompressedBase64(context, uri, 540) ?: ""
        }
    }
    val previewBitmap = remember(screenshotData) { ImageUtils.decodeBase64ToImageBitmap(screenshotData) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text("Submit Match Result", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${match.tournamentTitle} • Match #${match.matchNumber}", color = ElectricBlue)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = placementText,
                        onValueChange = { placementText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Placement (1-100)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = killsText,
                        onValueChange = { killsText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Total Kills") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (screenshotData.isBlank()) "Pick Match Screenshot" else "Change Screenshot")
                }
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap,
                        contentDescription = "Screenshot preview",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
                if (errorText != null) {
                    Text(errorText!!, color = CrimsonDanger, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val p = placementText.toLongOrNull()
                    val k = killsText.toLongOrNull()
                    if (p == null || p !in 1L..100L) {
                        errorText = "Placement must be 1 to 100"
                        return@Button
                    }
                    if (k == null || k !in 0L..99L) {
                        errorText = "Kills must be 0 to 99"
                        return@Button
                    }
                    errorText = null
                    onSubmit(team?.id ?: "", team?.name ?: "", p, k, screenshotData)
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = ObsidianBlack)
            ) {
                Text("SUBMIT", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun DisputeDialog(
    result: MatchResult,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text("Dispute Result") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Explain the discrepancy for ${result.tournamentTitle}:")
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Dispute details") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (reason.trim().length >= 3) onConfirm(reason.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = WarningAmber, contentColor = ObsidianBlack)
            ) {
                Text("Submit Dispute", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
